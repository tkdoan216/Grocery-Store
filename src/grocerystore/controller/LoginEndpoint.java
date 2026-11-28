package grocerystore.controller;

import grocerystore.model.user.User;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

public class LoginEndpoint implements HttpHandler {
    private final Gson gson = new Gson();
    private final LoginController controller;
    private final LoginSessions sessions;
    private final String cookieAttributes;

    public LoginEndpoint(LoginController controller, LoginSessions sessions, boolean secureCookies) {
        this.controller = controller;
        this.sessions = sessions;
        this.cookieAttributes = "; Path=/; HttpOnly; SameSite=Strict" + (secureCookies ? "; Secure" : "");
    }
    private record LoginRequest(String username, String password) {}
    private record Registration(String name, String username, String phone, String address, String password) {}
    private record LoginResponse(int id, String username, String role, String name, String address) {}

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            String path = exchange.getRequestURI().getPath();
            if (!"/api/login".equals(path) && !"/api/register".equals(path)
                    && !"/api/logout".equals(path) && !"/api/session".equals(path)) {
                sendJson(exchange, 404, Map.of("message", "Not found."));
                return;
            }
            if ("/api/session".equals(path)) {
                if (!"GET".equals(exchange.getRequestMethod())) {
                    exchange.getResponseHeaders().set("Allow", "GET");
                    sendJson(exchange, 405, Map.of("message", "Use GET to check the session."));
                    return;
                }
                var user = sessions.findUser(LoginSessions.readToken(exchange.getRequestHeaders().get("Cookie")));
                if (user.isEmpty()) {
                    sendJson(exchange, 401, Map.of("message", "Your session has expired. Please log in again."));
                } else {
                    sendJson(exchange, 200, accountDetails(user.get()));
                }
                return;
            }

            if (!"POST".equals(exchange.getRequestMethod())) {
                exchange.getResponseHeaders().set("Allow", "POST");
                sendJson(exchange, 405, Map.of("message", "Use POST to log in."));
                return;
            }

            if ("/api/logout".equals(path)) {
                sessions.remove(LoginSessions.readToken(exchange.getRequestHeaders().get("Cookie")));
                exchange.getResponseHeaders().add("Set-Cookie",
                        "grocery_session=" + cookieAttributes + "; Max-Age=0");
                exchange.sendResponseHeaders(204, -1);
                return;
            }

            byte[] body = exchange.getRequestBody().readNBytes(8193);
            if (body.length > 8192) {
                sendJson(exchange, 413, Map.of("message", "Request is too large."));
                return;
            }

            try {
                String json = new String(body, StandardCharsets.UTF_8);
                if ("/api/register".equals(path)) {
                    Registration request = gson.fromJson(json, Registration.class);
                    if (request == null) {
                        sendJson(exchange, 400, Map.of("message", "Enter your account details."));
                        return;
                    }
                    boolean created = controller.register(
                            request.name(), request.username(), request.phone(),
                            request.address(), request.password());
                    if (created) {
                        sendJson(exchange, 201, Map.of("message", "Account created."));
                    } else {
                        sendJson(exchange, 409, Map.of("message", "That username or phone number is already registered."));
                    }
                    return;
                }
                LoginRequest request = gson.fromJson(json, LoginRequest.class);
                if (request == null) {
                    sendJson(exchange, 400, Map.of("message", "Enter username and password."));
                    return;
                }

                User user = controller.logIn(request.username(), request.password()).orElse(null);
                if (user == null) {
                    sendJson(exchange, 401, Map.of("message", "Wrong username or password."));
                    return;
                }
                sessions.remove(LoginSessions.readToken(exchange.getRequestHeaders().get("Cookie")));
                String token = sessions.create(user);
                exchange.getResponseHeaders().add("Set-Cookie",
                        "grocery_session=" + token + cookieAttributes + "; Max-Age=28800");
                sendJson(exchange, 200, accountDetails(user));
            } catch (JsonParseException e) {
                sendJson(exchange, 400, Map.of("message", "Invalid request."));
            } catch (IllegalArgumentException e) {
                sendJson(exchange, 400, Map.of("message", e.getMessage()));
            } catch (IllegalStateException e) {
                sendJson(exchange, 503, Map.of("message", "Login is temporarily unavailable."));
            }
        }
    }

    private LoginResponse accountDetails(User user) {
        return new LoginResponse(user.getId(), user.getUsername(),
                user.getRole(), user.getName(), user.getAddress());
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