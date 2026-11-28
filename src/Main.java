import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import java.sql.SQLException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import customer.login.JdbcUserDAO;
import customer.login.LoginController;
import customer.login.LoginEndpoint;
import customer.login.LoginSessions;
import customer.order.JdbcOrderDAO;
import customer.order.OrderEndpoint;
import product.JdbcProductDAO;
import product.ProductEndpoint;

public class Main {
    private static final Path WEB_ROOT = Path.of("grocerystore-web-main");
    private static final Map<String, String> WEB_ALIASES = Map.ofEntries(
            Map.entry("/", "auth/index.html"),
            Map.entry("/index.html", "auth/index.html"),
            Map.entry("/customer/", "customer/index.html"),
            Map.entry("/customer.html", "customer/index.html"),
            Map.entry("/manager/", "manager/index.html"),
            Map.entry("/manager.html", "manager/index.html"),
            Map.entry("/deliveryman/", "deliveryman/index.html"),
            Map.entry("/deliveryman.html", "deliveryman/index.html"),
            Map.entry("/css/style.css", "shared/style.css"),
            Map.entry("/js/api.js", "shared/api.js"),
            Map.entry("/js/common.js", "shared/common.js"),
            Map.entry("/js/login.js", "auth/login.js"),
            Map.entry("/js/customer.js", "customer/customer.js"),
            Map.entry("/js/manager.js", "manager/manager.js"),
            Map.entry("/js/deliveryman.js", "deliveryman/deliveryman.js")
    );
    private static final Set<String> WEB_FILES = Set.copyOf(WEB_ALIASES.values());

    public static void main(String[] args) throws IOException {
        DatabaseConfig db = databaseConfig();
        var config = new HikariConfig();
        config.setJdbcUrl(db.url());
        config.setUsername(db.user());
        config.setPassword(db.password());
        config.setMaximumPoolSize(4);
        config.setMinimumIdle(0);
        config.setConnectionTimeout(12000);
        config.setKeepaliveTime(0);
        config.setInitializationFailTimeout(-1);
        config.addDataSourceProperty("connectTimeout", "8000");
        var dataSource = new HikariDataSource(config);
        Runtime.getRuntime().addShutdownHook(new Thread(dataSource::close));
        var userDAO = new JdbcUserDAO(dataSource);
        var loginController = new LoginController(userDAO);
        var productDAO = new JdbcProductDAO(dataSource);
        var orderDAO = new JdbcOrderDAO(dataSource);
        var sessions = new LoginSessions(userDAO::isActive);
        boolean secureCookies = Boolean.parseBoolean(System.getenv("GROCERY_SECURE_COOKIES"));
        var accountEndpoint = new LoginEndpoint(loginController, sessions, secureCookies);

        String host = System.getenv().getOrDefault("GROCERY_BIND_HOST", "127.0.0.1");
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        HttpServer server = HttpServer.create(new InetSocketAddress(host, port), 0);
        server.setExecutor(new ThreadPoolExecutor(4, 4, 0, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(32), new ThreadPoolExecutor.CallerRunsPolicy()));
        server.createContext("/healthz", exchange -> checkHealth(exchange, dataSource));
        server.createContext("/", Main::servePage);
        server.createContext("/api/login", accountEndpoint);
        server.createContext("/api/session", accountEndpoint);
        server.createContext("/api/register", accountEndpoint);
        server.createContext("/api/logout", accountEndpoint);
        server.createContext("/api/products", new ProductEndpoint(productDAO));
        server.createContext("/api/orders", new OrderEndpoint(sessions, orderDAO));
        var managerOrders = new manager.ManagerOrderEndpoint(sessions, orderDAO);
        server.createContext("/api/manager/orders", managerOrders);
        server.createContext("/api/manager/order-options", managerOrders);
        server.createContext("/api/deliveryman/orders", new deliveryman.DeliveryOrderEndpoint(sessions, orderDAO));
        var managerProducts = new manager.ManagerProductEndpoint(sessions, productDAO);
        server.createContext("/api/manager/products", managerProducts);
        server.createContext("/api/manager/batches", managerProducts);
        server.createContext("/api/manager/categories", new manager.ManagerCategoryEndpoint(sessions, productDAO));
        server.start();
        System.out.println("Open http://" + host + ":" + server.getAddress().getPort());
    }

    private static void checkHealth(HttpExchange exchange, DataSource dataSource) throws IOException {
        try (exchange) {
            if (!"/healthz".equals(exchange.getRequestURI().getPath())) {
                exchange.sendResponseHeaders(404, -1);
                return;
            }
            if (!"GET".equals(exchange.getRequestMethod())) {
                exchange.getResponseHeaders().set("Allow", "GET");
                exchange.sendResponseHeaders(405, -1);
                return;
            }
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            try (var conn = dataSource.getConnection()) {
                exchange.sendResponseHeaders(conn.isValid(3) ? 200 : 503, -1);
            } catch (SQLException e) {
                exchange.sendResponseHeaders(503, -1);
            }
        }
    }

    private static void servePage(HttpExchange exchange) throws IOException {
        try (exchange) {
            String path = exchange.getRequestURI().getPath();
            String file = WEB_ALIASES.getOrDefault(path, path.substring(1));
            if (!WEB_FILES.contains(file) || !Files.isRegularFile(WEB_ROOT.resolve(file))) {
                exchange.sendResponseHeaders(404, -1);
                return;
            }

            String contentType = file.endsWith(".css") ? "text/css"
                    : file.endsWith(".js") ? "text/javascript" : "text/html";
            byte[] body = Files.readAllBytes(WEB_ROOT.resolve(file));
            exchange.getResponseHeaders().set("Content-Type", contentType + "; charset=UTF-8");
            exchange.getResponseHeaders().set("Cache-Control", "no-cache");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
        }
    }

    private record DatabaseConfig(String url, String user, String password) {}

    private static DatabaseConfig databaseConfig() {
        String url = System.getenv().getOrDefault(
                "GROCERY_DB_URL", "jdbc:mysql://localhost:3306/grocery_store");
        String user = System.getenv("GROCERY_DB_USER");
        String password = System.getenv("GROCERY_DB_PASSWORD");

        if (user == null || user.isBlank() || password == null) {
            throw new IllegalStateException(
                    "Set GROCERY_DB_USER and GROCERY_DB_PASSWORD before starting the server.");
        }

        return new DatabaseConfig(url, user, password);
    }
}
