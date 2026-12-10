package hcp.web;

import com.sun.net.httpserver.*;
import hcp.ApiException;
import hcp.hw.DeviceHub;
import hcp.service.BookingService;
import java.io.*;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.Executors;

/** HTTP server (JDK built-in) exposing the REST API and serving the front end. */
public class Api {
    private final BookingService svc;
    private final DeviceHub hub;
    private final int port;
    private final String pin;

    public Api(BookingService svc, DeviceHub hub, int port, String pin) { this.svc = svc; this.hub = hub; this.port = port; this.pin = pin; }

    public void start() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);   // 0.0.0.0 so the ESP32 can reach it
        server.createContext("/", this::handle);
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();
        System.out.println("\n  Vitalis Health is running  ->  http://localhost:" + port + "\n");
    }

    private void handle(HttpExchange ex) throws IOException {
        try {
            String path = ex.getRequestURI().getPath(), method = ex.getRequestMethod();
            Map<String, String> p = new HashMap<>(parse(ex.getRequestURI().getRawQuery()));
            if (method.equals("POST")) p.putAll(parse(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
            Object out;
            switch (method + " " + path) {
                case "GET /", "GET /index.html" -> { serveIndex(ex); return; }
                case "GET /api/packages" -> out = svc.packages();
                case "GET /api/slots" -> out = svc.slots(p.get("date"));
                case "POST /api/book" -> out = svc.book(p);
                case "POST /api/pay" -> out = svc.pay(p);
                case "GET /api/track" -> out = svc.track(p.get("code"), p.get("phone"));
                case "POST /api/cancel" -> out = svc.cancel(p.get("code"), p.get("phone"));
                case "GET /api/report" -> out = svc.report(p.get("code"), p.get("phone"));
                case "GET /api/stats" -> out = svc.stats();
                case "GET /api/device/poll" -> out = devicePoll(p);
                case "GET /api/device/text" -> { send(ex, 200, deviceText(p), "text/plain; charset=utf-8"); return; }
                case "GET /api/admin/bookings" -> { admin(ex); out = svc.adminList(); }
                case "POST /api/admin/report" -> { admin(ex); out = svc.generateReport(p.get("code")); }
                default -> throw new ApiException(404, "Not found");
            }
            send(ex, 200, Json.of(out), "application/json; charset=utf-8");
        } catch (ApiException e) {
            send(ex, e.status, Json.of(Map.of("error", e.getMessage())), "application/json; charset=utf-8");
        } catch (Exception e) {
            e.printStackTrace();
            send(ex, 500, Json.of(Map.of("error", "Something went wrong on the server. Check the terminal for details.")), "application/json; charset=utf-8");
        } finally {
            ex.close();
        }
    }

    private void admin(HttpExchange ex) {
        if (!pin.equals(ex.getRequestHeaders().getFirst("X-Admin-Pin"))) throw new ApiException(401, "Wrong admin PIN.");
    }

    private static int afterParam(Map<String, String> p) {
        try { return Integer.parseInt(p.getOrDefault("after", "-1")); } catch (NumberFormatException e) { return -1; }
    }

    private Object devicePoll(Map<String, String> p) {
        List<Map<String, Object>> cmds = new ArrayList<>();
        for (DeviceHub.Command c : hub.since(afterParam(p))) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.id()); m.put("cmd", c.cmd()); m.put("line1", c.line1()); m.put("line2", c.line2());
            cmds.add(m);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("last", hub.lastId()); out.put("commands", cmds);
        return out;
    }

    /** Plain-text feed for microcontrollers:  last=N  then one line per command  id|CMD|line1|line2 */
    private String deviceText(Map<String, String> p) {
        StringBuilder sb = new StringBuilder("last=").append(hub.lastId()).append('\n');
        for (DeviceHub.Command c : hub.since(afterParam(p)))
            sb.append(c.id()).append('|').append(c.cmd()).append('|').append(c.line1()).append('|').append(c.line2()).append('\n');
        return sb.toString();
    }

    private void serveIndex(HttpExchange ex) throws IOException {
        try (InputStream in = Api.class.getResourceAsStream("/static/index.html")) {
            if (in == null) throw new ApiException(500, "index.html is missing from src/main/resources/static");
            send(ex, 200, new String(in.readAllBytes(), StandardCharsets.UTF_8), "text/html; charset=utf-8");
        }
    }

    private static Map<String, String> parse(String raw) {
        Map<String, String> m = new HashMap<>();
        if (raw == null || raw.isEmpty()) return m;
        for (String pair : raw.split("&")) {
            if (pair.isEmpty()) continue;
            int i = pair.indexOf('=');
            String k = i < 0 ? pair : pair.substring(0, i), v = i < 0 ? "" : pair.substring(i + 1);
            m.put(URLDecoder.decode(k, StandardCharsets.UTF_8), URLDecoder.decode(v, StandardCharsets.UTF_8));
        }
        return m;
    }

    private static void send(HttpExchange ex, int status, String body, String type) throws IOException {
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", type);
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(status, b.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(b); }
    }
}
