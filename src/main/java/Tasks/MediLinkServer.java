package Tasks;

import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.nio.charset.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

public class MediLinkServer {
    private static HttpServer server;

    public static void main(String[] args) throws IOException {
        if (server != null) {
            System.out.println("Server is already running at http://localhost:8080");
            return;
        }

        RateLimiter limiter = new RateLimiter(10, 5000, 100);
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 8080), 0);
        server.setExecutor(Executors.newCachedThreadPool());

        server.createContext("/", ex -> {
            Path page = Paths.get("src/main/java/Tasks/index.html");
            send(ex, 200, "text/html", Files.exists(page)
                    ? Files.readString(page)
                    : "The interface file could not be found.");
        });

        route("/search", limiter, ex -> {
            Map<String, String> params = params(ex.getRequestURI().getRawQuery());
            return "Search result for test record: " + params.getOrDefault("name", "unknown");
        });
        route("/api/sqli", limiter, ex -> {
            Map<String, String> params = params(ex.getRequestURI().getRawQuery());
            return SqlInjectionDemo.search(
                    params.getOrDefault("mode", "safe"),
                    params.getOrDefault("name", ""));
        });
        route("/api/integrity", limiter, ex -> {
            Map<String, String> params = params(ex.getRequestURI().getRawQuery());
            return IntegrityChecker.run(params.getOrDefault("mode", "verify"));
        });

        server.start();
        System.out.println("Portal is live at http://localhost:8080");
    }

    @FunctionalInterface
    private interface RouteAction {
        String run(HttpExchange exchange) throws IOException;
    }

    private static void route(String path, RateLimiter limiter, RouteAction action) {
        server.createContext(path, ex -> {
            if (!limiter.allowRequest(ex.getRemoteAddress().getAddress().getHostAddress())) {
                send(ex, 429, "text/plain",
                        "Rate limit reached. Wait a few seconds, then try again.");
                return;
            }
            send(ex, 200, "text/plain", action.run(ex));
        });
    }

    private static Map<String, String> params(String query) {
        Map<String, String> map = new HashMap<>();
        if (query != null)
            for (String pair : query.split("&")) {
                String[] kv = pair.split("=", 2);
                if (kv.length == 2) map.put(kv[0], URLDecoder.decode(kv[1], StandardCharsets.UTF_8));
            }
        return map;
    }

    private static void send(HttpExchange ex, int code, String type, String text) throws IOException {
        byte[] body = text.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", type + "; charset=UTF-8");
        ex.sendResponseHeaders(code, body.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(body); }
    }
}
