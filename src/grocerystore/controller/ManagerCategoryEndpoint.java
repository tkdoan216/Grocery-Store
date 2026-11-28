package grocerystore.controller;

import grocerystore.dao.ProductDAO;
import grocerystore.dao.jdbc.JdbcProductDAO;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

public class ManagerCategoryEndpoint implements HttpHandler {
    private final Gson gson = new Gson();
    private final LoginSessions sessions;
    private final ProductDAO productDAO;

    public ManagerCategoryEndpoint(LoginSessions sessions, ProductDAO productDAO) {
        this.sessions = sessions;
        this.productDAO = productDAO;
    }

    private record NewCategory(String name, String description) {}
    private record CategoryRemoval(int id, Integer replacementId, String replacementName) {}

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            if (!"/api/manager/categories".equals(exchange.getRequestURI().getPath())) {
                sendJson(exchange, 404, Map.of("message", "Not found."));
                return;
            }
            String method = exchange.getRequestMethod();
            if (!"GET".equals(method) && !"POST".equals(method) && !"DELETE".equals(method)) {
                exchange.getResponseHeaders().set("Allow", "GET, POST, DELETE");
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

            try {
                if ("GET".equals(method)) {
                    sendJson(exchange, 200, productDAO.findCategories());
                    return;
                }

                byte[] body = exchange.getRequestBody().readNBytes(8193);
                if (body.length > 8192) {
                    sendJson(exchange, 413, Map.of("message", "Category request is too large."));
                    return;
                }
                String json = new String(body, StandardCharsets.UTF_8);
                if ("POST".equals(method)) {
                    addCategory(exchange, gson.fromJson(json, NewCategory.class));
                } else {
                    removeCategory(exchange, gson.fromJson(json, CategoryRemoval.class));
                }
            } catch (JsonParseException e) {
                sendJson(exchange, 400, Map.of("message", "Invalid category request."));
            } catch (JdbcProductDAO.CategoryConflictException e) {
                sendJson(exchange, 409, Map.of("message", e.getMessage()));
            } catch (IllegalStateException e) {
                sendJson(exchange, 503, Map.of("message", e.getMessage()));
            }
        }
    }

    private void addCategory(HttpExchange exchange, NewCategory request) throws IOException {
        String name = request == null || request.name() == null ? "" : request.name().strip();
        if (name.isEmpty() || name.codePointCount(0, name.length()) > 100) {
            sendJson(exchange, 400, Map.of("message", "Enter a category name of 1 to 100 characters."));
            return;
        }
        String description = request.description() == null ? "" : request.description().strip();
        if (description.codePointCount(0, description.length()) > 255) {
            sendJson(exchange, 400, Map.of("message", "Description must be 255 characters or fewer."));
            return;
        }
        productDAO.insertCategory(name, description.isEmpty() ? null : description);
        sendJson(exchange, 201, Map.of("message", "Category added."));
    }

    private void removeCategory(HttpExchange exchange, CategoryRemoval request) throws IOException {
        if (request == null || request.id() <= 0) {
            sendJson(exchange, 400, Map.of("message", "Enter a valid category ID."));
            return;
        }
        Integer replacementId = request.replacementId();
        String replacementName = request.replacementName() == null ? null : request.replacementName().strip();
        if (replacementId != null && (replacementId <= 0 || replacementId == request.id() || replacementName != null)) {
            sendJson(exchange, 400, Map.of("message", "Choose a different category for the products."));
            return;
        }
        if (replacementName != null
                && (replacementName.isEmpty() || replacementName.codePointCount(0, replacementName.length()) > 100)) {
            sendJson(exchange, 400, Map.of("message", "Enter a replacement name of 1 to 100 characters."));
            return;
        }
        if (!productDAO.deleteCategory(request.id(), replacementId, replacementName)) {
            sendJson(exchange, 404, Map.of("message", "Category no longer exists."));
            return;
        }
        sendJson(exchange, 200, Map.of("message", "Category deleted."));
    }

    private void sendJson(HttpExchange exchange, int status, Object data) throws IOException {
        byte[] body = gson.toJson(data).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
    }
}
