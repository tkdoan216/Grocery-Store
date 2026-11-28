package grocerystore.controller;

import com.sun.net.httpserver.HttpServer;
import grocerystore.dao.OrderDAO;
import grocerystore.dao.ProductDAO;

public final class ManagerController {
    private final ManagerOrderEndpoint orders;
    private final ManagerProductEndpoint products;
    private final ManagerCategoryEndpoint categories;

    public ManagerController(LoginSessions sessions, OrderDAO orderDAO, ProductDAO productDAO) {
        orders = new ManagerOrderEndpoint(sessions, orderDAO);
        products = new ManagerProductEndpoint(sessions, productDAO);
        categories = new ManagerCategoryEndpoint(sessions, productDAO);
    }

    public void registerRoutes(HttpServer server) {
        server.createContext("/api/manager/orders", orders);
        server.createContext("/api/manager/order-options", orders);
        server.createContext("/api/manager/products", products);
        server.createContext("/api/manager/batches", products);
        server.createContext("/api/manager/categories", categories);
    }
}
