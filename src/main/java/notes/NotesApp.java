package notes;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.atomic.AtomicInteger;

public class NotesApp {
    private final Map<Integer, String> notes = new ConcurrentSkipListMap<>();
    private final AtomicInteger seq = new AtomicInteger();
    private final String greeting =
            System.getenv().getOrDefault("GREETING", "Notes API");

    public static void main(String[] args) throws IOException {
        int port = parsePort(System.getenv("PORT"));
        new NotesApp().start(port);
        System.out.println("Listening on port " + port);
    }

    static int parsePort(String value) {
        try {
            return (value == null || value.isBlank()) ? 8080 : Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return 8080;
        }
    }

    public HttpServer start(int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        RequestMetrics metrics = new RequestMetrics();
        server.createContext("/healthz", ex -> send(ex, 200, "text/plain", "ok"))
                .getFilters().add(metrics);
        server.createContext("/notes", this::handleNotes).getFilters().add(metrics);
        server.createContext("/", ex -> {
            switch (ex.getRequestURI().getPath()) {
                case "/":
                    send(ex, 200, "text/plain", greeting + ": GET/POST /notes, GET /healthz");
                    break;
                case "/metrics":
                    if ("GET".equals(ex.getRequestMethod())) {
                        metrics.writeResponse(ex);
                    } else {
                        ex.getResponseHeaders().set("Allow", "GET");
                        send(ex, 405, "text/plain", "method not allowed");
                    }
                    break;
                default:
                    send(ex, 404, "text/plain", "not found");
            }
        }).getFilters().add(metrics);
        server.start();
        return server;
    }

    private void handleNotes(HttpExchange ex) throws IOException {
        String method = ex.getRequestMethod();
        if (method.equals("GET")) {
            StringBuilder sb = new StringBuilder("[");
            boolean first = true;
            for (Map.Entry<Integer, String> e : notes.entrySet()) {
                if (!first) sb.append(",");
                sb.append(json(e.getKey(), e.getValue()));
                first = false;
            }
            sb.append("]");
            send(ex, 200, "application/json", sb.toString());
        } else if (method.equals("POST")) {
            String expectedKey = System.getenv("API_KEY");

            if (expectedKey != null && !expectedKey.isBlank()
                    && !expectedKey.equals(
                    ex.getRequestHeaders().getFirst("X-API-Key"))) {
                send(ex, 401, "text/plain", "unauthorized");
                return;
            }

            String text = new String(
                    ex.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8
            ).trim();

            if (text.isEmpty()) {
                send(ex, 400, "text/plain", "empty note");
                return;
            }
            int id = seq.incrementAndGet();
            notes.put(id, text);
            send(ex, 201, "application/json", json(id, text));
        } else {
            send(ex, 405, "text/plain", "method not allowed");
        }
    }

    private static String json(int id, String text) {
        String esc = text.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t");
        return "{\"id\":" + id + ",\"text\":\"" + esc + "\"}";
    }

    private static void send(HttpExchange ex, int code, String type, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", type + "; charset=utf-8");
        ex.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }
}
