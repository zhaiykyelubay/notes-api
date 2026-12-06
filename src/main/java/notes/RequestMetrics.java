package notes;

import com.sun.net.httpserver.Filter;
import com.sun.net.httpserver.HttpExchange;
import io.prometheus.metrics.config.EscapingScheme;
import io.prometheus.metrics.core.metrics.Counter;
import io.prometheus.metrics.core.metrics.Histogram;
import io.prometheus.metrics.expositionformats.PrometheusTextFormatWriter;
import io.prometheus.metrics.model.registry.PrometheusRegistry;

import java.io.IOException;
import java.io.OutputStream;
import java.util.Locale;
import java.util.Set;

final class RequestMetrics extends Filter {
    private static final Set<String> HTTP_METHODS = Set.of(
            "GET", "HEAD", "POST", "PUT", "PATCH", "DELETE", "OPTIONS", "TRACE", "CONNECT");

    private final PrometheusRegistry registry = new PrometheusRegistry();
    private final PrometheusTextFormatWriter writer = PrometheusTextFormatWriter.create();
    private final Counter requests = Counter.builder()
            .name("http_requests_total")
            .help("Number of HTTP requests handled by the Notes API.")
            .labelNames("method", "route", "code")
            .register(registry);
    private final Histogram duration = Histogram.builder()
            .name("http_request_duration_seconds")
            .help("Time spent handling HTTP requests in seconds.")
            .labelNames("method", "route")
            .classicOnly()
            .register(registry);

    RequestMetrics() {
        for (String route : Set.of("/", "/healthz", "/notes", "unmatched")) {
            requests.initLabelValues("GET", route, "unmatched".equals(route) ? "404" : "200");
            duration.initLabelValues("GET", route);
        }
    }

    @Override
    public String description() {
        return "Records Notes API request counts, latency and status.";
    }

    @Override
    public void doFilter(HttpExchange exchange, Chain chain) throws IOException {
        String path = exchange.getRequestURI().getPath();
        if ("/metrics".equals(path)) {
            chain.doFilter(exchange);
            return;
        }

        String route = exchange.getHttpContext().getPath();
        if ("/".equals(route) && !"/".equals(path)) {
            route = "unmatched";
        }
        String method = exchange.getRequestMethod();
        if (!HTTP_METHODS.contains(method)) {
            method = "OTHER";
        }

        long start = System.nanoTime();
        try {
            chain.doFilter(exchange);
        } finally {
            double seconds = (System.nanoTime() - start) / 1_000_000_000.0;
            int code = exchange.getResponseCode();
            if (code == -1) {
                code = 500; // The handler failed before sending headers.
            }
            requests.labelValues(method, route, Integer.toString(code)).inc();
            duration.labelValues(method, route).observe(seconds);
            System.out.printf(Locale.ROOT,
                    "{\"method\":\"%s\",\"route\":\"%s\",\"code\":%d,\"duration_seconds\":%.6f}%n",
                    method, route, code, seconds);
        }
    }

    void writeResponse(HttpExchange exchange) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", writer.getContentType());
        exchange.sendResponseHeaders(200, 0);
        try (OutputStream output = exchange.getResponseBody()) {
            writer.write(output, registry.scrape(), EscapingScheme.DEFAULT);
        }
    }
}
