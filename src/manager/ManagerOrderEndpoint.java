package manager;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import customer.login.LoginSessions;
import customer.order.JdbcOrderDAO;
import customer.order.PlaceOrderRequest;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

public class ManagerOrderEndpoint implements HttpHandler {
    private final Gson gson = new Gson();
    private final LoginSessions sessions;
    private final JdbcOrderDAO orderDAO;

    private record CreateOrder(int customerId, List<PlaceOrderRequest.Item> items) {}
    private record AssignDeliveryman(int orderId, int deliverymanId, Integer previousDeliverymanId) {}

    public ManagerOrderEndpoint(LoginSessions sessions, JdbcOrderDAO orderDAO) {
        this.sessions = sessions;
        this.orderDAO = orderDAO;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            String path = exchange.getRequestURI().getPath();
            boolean options = "/api/manager/order-options".equals(path);
            if (!options && !"/api/manager/orders".equals(path)) {
                sendJson(exchange, 404, Map.of("message", "Not found."));
                return;
            }

            String method = exchange.getRequestMethod();
            if (!"GET".equals(method) && (options || (!"POST".equals(method) && !"PATCH".equals(method)))) {
                exchange.getResponseHeaders().set("Allow", options ? "GET" : "GET, POST, PATCH");
                sendJson(exchange, 405, Map.of("message", "Method not allowed."));
                return;
            }

            String token = LoginSessions.readToken(
                    exchange.getRequestHeaders().get("Cookie"));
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
                if (options) {
                    sendJson(exchange, 200, Map.of("customers", orderDAO.findOrderContacts(false),
                            "deliverymen", orderDAO.findOrderContacts(true)));
                    return;
                }
                if ("GET".equals(method)) {
                    sendJson(exchange, 200, orderDAO.findAllForManager());
                    return;
                }

                byte[] body = exchange.getRequestBody().readNBytes(8193);
                if (body.length > 8192) {
                    sendJson(exchange, 413, Map.of("message", "Order request is too large."));
                    return;
                }
                String json = new String(body, StandardCharsets.UTF_8);
                if ("POST".equals(method)) {
                    createOrder(exchange, gson.fromJson(json, CreateOrder.class));
                } else {
                    assignDeliveryman(exchange, gson.fromJson(json, AssignDeliveryman.class));
                }
            } catch (JsonParseException e) {
                sendJson(exchange, 400, Map.of("message", "Invalid order request."));
            } catch (IllegalArgumentException e) {
                sendJson(exchange, 400, Map.of("message", e.getMessage()));
            } catch (IllegalStateException e) {
                sendJson(exchange, 503, Map.of("message", e.getMessage()));
            }
        }
    }

    private void createOrder(HttpExchange exchange, CreateOrder request) throws IOException {
        if (request == null || request.customerId() <= 0) {
            throw new IllegalArgumentException("Choose a customer.");
        }
        int id = orderDAO.createOrder(request.customerId(), new PlaceOrderRequest(request.items()));
        sendJson(exchange, 201, Map.of("id", id));
    }

    private void assignDeliveryman(HttpExchange exchange, AssignDeliveryman request) throws IOException {
        if (request == null || request.orderId() <= 0 || request.deliverymanId() <= 0) {
            throw new IllegalArgumentException("Choose an order and a deliveryman.");
        }
        if (!orderDAO.assignDeliveryman(request.orderId(), request.deliverymanId(), request.previousDeliverymanId())) {
            sendJson(exchange, 409, Map.of("message", "The order changed or the deliveryman is unavailable. Refresh and try again."));
            return;
        }
        sendJson(exchange, 200, Map.of("message", "Deliveryman assigned."));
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