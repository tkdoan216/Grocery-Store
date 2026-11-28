package grocerystore.controller;

import grocerystore.dao.ProductDAO;

import com.google.gson.Gson;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

public class ProductEndpoint implements HttpHandler {
    private final Gson gson = new Gson();
    private final ProductDAO productDAO;

    public ProductEndpoint(ProductDAO productDAO) {
        this.productDAO = productDAO;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            if (!"/api/products".equals(exchange.getRequestURI().getPath())) {
                sendJson(exchange, 404, Map.of("message", "Not found."));
                return;
            }

            if (!"GET".equals(exchange.getRequestMethod())) {
                exchange.getResponseHeaders().set("Allow", "GET");
                sendJson(exchange, 405, Map.of("message", "Use GET to load products."));
                return;
            }

            try {
                sendJson(exchange, 200, productDAO.findAll());
            } catch (IllegalStateException e) {
                sendJson(exchange, 503, Map.of("message", "Could not load products."));
            }
        }
    }

    private void sendJson(HttpExchange exchange, int status, Object data)
            throws IOException {
        byte[] body = gson.toJson(data).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
    }
}