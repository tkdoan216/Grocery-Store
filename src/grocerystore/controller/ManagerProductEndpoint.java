package grocerystore.controller;

import grocerystore.model.product.Product;
import grocerystore.model.product.CreateProductRequest;
import grocerystore.dao.ProductDAO;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

public class ManagerProductEndpoint implements HttpHandler {
    private final Gson gson = new Gson();
    private final LoginSessions sessions;
    private final ProductDAO productDAO;

    public ManagerProductEndpoint(LoginSessions sessions, ProductDAO productDAO) {
        this.sessions = sessions;
        this.productDAO = productDAO;
    }

    private record UpdateRequest(int id, CreateProductRequest product) {}
    private record RestockRequest(int id, int quantity, String expirationDate) {}
    private record RemovalRequest(int id, Integer batchId) {}

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            String path = exchange.getRequestURI().getPath();
            boolean batchRoute = "/api/manager/batches".equals(path);
            if (!"/api/manager/products".equals(path) && !batchRoute) {
                sendJson(exchange, 404, Map.of("message", "Not found."));
                return;
            }

            String method = exchange.getRequestMethod();
            String allowed = batchRoute ? "DELETE" : "GET, POST, PUT, PATCH, DELETE";
            if (!java.util.Arrays.asList(allowed.split(", ")).contains(method)) {
                exchange.getResponseHeaders().set("Allow", allowed);
                sendJson(exchange, 405, Map.of("message", "Method not allowed."));
                return;
            }

            String token = LoginSessions.readToken(exchange.getRequestHeaders().get("Cookie"));
            var user = sessions.findUser(token);

            if (user.isEmpty()) {
                sendJson(exchange, 401, Map.of("message", "Please log in again."));
                return;
            }

            String role = user.get().getRole();
            if (!"MANAGER".equals(role) && !"ADMIN".equals(role)) {
                sendJson(exchange, 403, Map.of("message", "Manager access required."));
                return;
            }

            if ("GET".equals(method)) {
                try {
                    sendJson(exchange, 200, productDAO.findForManager());
                } catch (IllegalStateException e) {
                    sendJson(exchange, 503, Map.of("message", "Could not load products."));
                }
                return;
            }

            byte[] body = exchange.getRequestBody().readNBytes(8193);
            if (body.length > 8192) {
                sendJson(exchange, 413, Map.of("message", "Product request is too large."));
                return;
            }

            try {
                String json = new String(body, StandardCharsets.UTF_8);
                if ("DELETE".equals(method)) {
                    RemovalRequest removal = gson.fromJson(json, RemovalRequest.class);
                    if (removal == null || removal.id() <= 0
                            || (batchRoute && (removal.batchId() == null || removal.batchId() <= 0))) {
                        sendJson(exchange, 400, Map.of("message", "Enter a valid product or lot ID."));
                        return;
                    }
                    boolean removed = batchRoute
                            ? productDAO.discardBatch(removal.id(), removal.batchId())
                            : productDAO.delete(removal.id());
                    sendJson(exchange, removed ? 200 : 404, Map.of(
                            "message", removed ? (batchRoute ? "Lot removed." : "Product deleted from the active catalog.")
                                    : "That product or lot is no longer available."));
                    return;
                }

                if ("PATCH".equals(method)) {
                    RestockRequest restock = gson.fromJson(json, RestockRequest.class);
                    if (restock == null || restock.id() <= 0 || restock.quantity() <= 0) {
                        sendJson(exchange, 400, Map.of("message", "Enter a valid product and a positive quantity."));
                    } else if (productDAO.updateStock(restock.id(), restock.quantity(), restock.expirationDate())) {
                        sendJson(exchange, 200, Map.of("id", restock.id()));
                    } else {
                        sendJson(exchange, 404, Map.of("message", "Product not found."));
                    }
                    return;
                }

                if ("PUT".equals(method)) {
                    UpdateRequest update = gson.fromJson(json, UpdateRequest.class);
                    if (update == null || update.id() <= 0 || update.product() == null) {
                        sendJson(exchange, 400, Map.of("message", "Enter valid product details and ID."));
                    } else if (productDAO.update(update.id(), update.product())) {
                        sendJson(exchange, 200, Map.of("id", update.id()));
                    } else {
                        sendJson(exchange, 404, Map.of("message", "Product not found."));
                    }
                    return;
                }

                var request = gson.fromJson(json, CreateProductRequest.class);
                if (request == null) {
                    sendJson(exchange, 400, Map.of("message", "Enter the product details."));
                    return;
                }

                int productId = productDAO.insert(request);
                sendJson(exchange, 201, Map.of("id", productId));
            } catch (JsonParseException e) {
                sendJson(exchange, 400, Map.of("message", "Invalid product request."));
            } catch (IllegalArgumentException e) {
                sendJson(exchange, 400, Map.of("message", e.getMessage()));
            } catch (IllegalStateException e) {
                sendJson(exchange, 503, Map.of("message", "Could not save the product."));
            }
        }
    }

    private void sendJson(HttpExchange exchange, int status, Object data)
            throws IOException {
        byte[] body = gson.toJson(data).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
    }
}
