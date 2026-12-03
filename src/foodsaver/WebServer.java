package foodsaver;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.BindException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

/**
 * Connects the web GUI to the Java backend, using the HTTP server that ships
 * with the JDK (com.sun.net.httpserver) - no libraries.
 *
 *   /api/...     -> ApiHandler: every action runs in the Java classes and answers in JSON
 *   /photos/...  -> photos people took of the food they shared (data/photos/, see PhotoStore)
 *   /...         -> the built frontend in web/ (index.html, JavaScript, CSS, sample food photos)
 *
 * Requests are handled one at a time on the server's single thread, so the
 * DataStore arrays are never changed by two requests at once.
 */
public class WebServer {

    private final FoodSaverApp app;
    private final File webRoot;
    private HttpServer server;

    public WebServer(FoodSaverApp app, File webRoot) {
        this.app = app;
        this.webRoot = webRoot;
    }

    /**
     * Starts on the first free port from 'preferredPort' (tries 10 ports).
     * 'lan' = true listens on every network interface so phones on the same Wi-Fi can open it.
     */
    public int start(int preferredPort, boolean lan) throws IOException {
        IOException last = null;
        for (int port = preferredPort; port < preferredPort + 10; port++) {
            try {
                InetSocketAddress address = lan ? new InetSocketAddress(port) : new InetSocketAddress("127.0.0.1", port);
                server = HttpServer.create(address, 0);
                break;
            } catch (BindException e) {
                last = e; // port in use: try the next one
            }
        }
        if (server == null) {
            throw last == null ? new IOException("No free port") : last;
        }
        server.createContext("/api/", new ApiHandler(app));
        server.createContext("/photos/", this::servePhoto);
        server.createContext("/", this::serveStatic);
        server.setExecutor(null); // one request at a time
        server.start();
        return server.getAddress().getPort();
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    /** Lets a frontend hosted elsewhere (e.g. GitHub Pages) call this backend on localhost. */
    static void addCorsHeaders(HttpExchange exchange) {
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type, X-Session, X-Device");
        exchange.getResponseHeaders().set("Access-Control-Allow-Private-Network", "true");
    }

    // =========================== STATIC FILES ===========================

    /** An uploaded photo, e.g. /photos/P0003.jpg. PhotoStore only accepts names it created. */
    private void servePhoto(HttpExchange exchange) throws IOException {
        try {
            addCorsHeaders(exchange);
            String name = exchange.getRequestURI().getPath().substring("/photos/".length());
            File file = app.getPhotos().findUpload(name);
            if (file == null || !(exchange.getRequestMethod().equals("GET") || exchange.getRequestMethod().equals("HEAD"))) {
                sendText(exchange, 404, "No photo " + name);
                return;
            }
            sendFile(exchange, file, "public, max-age=86400");
        } finally {
            exchange.close();
        }
    }

    private void serveStatic(HttpExchange exchange) throws IOException {
        try {
            String method = exchange.getRequestMethod();
            if (!method.equals("GET") && !method.equals("HEAD")) {
                sendText(exchange, 405, "Method not allowed");
                return;
            }
            String path = exchange.getRequestURI().getPath();
            if (path.equals("/") || path.isEmpty()) {
                path = "/index.html";
            }
            File file = new File(webRoot, path.substring(1));
            String rootPath = webRoot.getCanonicalPath() + File.separator;
            if (!file.getCanonicalPath().startsWith(rootPath) || !file.isFile()) {
                if (path.equals("/index.html")) {
                    sendText(exchange, 500, "The frontend has not been built: web/index.html is missing.\n"
                            + "Run 'npm install' and 'npm run build' in the frontend folder, then restart.");
                } else {
                    sendText(exchange, 404, "Not found: " + path);
                }
                return;
            }
            sendFile(exchange, file, path.startsWith("/assets/") ? "public, max-age=31536000, immutable" : "no-cache");
        } finally {
            exchange.close();
        }
    }

    private static void sendFile(HttpExchange exchange, File file, String cacheControl) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", contentType(file.getName()));
        exchange.getResponseHeaders().set("Cache-Control", cacheControl);
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        if (exchange.getRequestMethod().equals("HEAD")) {
            exchange.sendResponseHeaders(200, -1);
            return;
        }
        exchange.sendResponseHeaders(200, file.length());
        try (InputStream in = new FileInputStream(file); OutputStream out = exchange.getResponseBody()) {
            byte[] buffer = new byte[16384];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
        }
    }

    private static void sendText(HttpExchange exchange, int status, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private static String contentType(String name) {
        String n = name.toLowerCase();
        if (n.endsWith(".html")) return "text/html; charset=utf-8";
        if (n.endsWith(".js") || n.endsWith(".mjs")) return "text/javascript; charset=utf-8";
        if (n.endsWith(".css")) return "text/css; charset=utf-8";
        if (n.endsWith(".json") || n.endsWith(".webmanifest")) return "application/json; charset=utf-8";
        if (n.endsWith(".svg")) return "image/svg+xml";
        if (n.endsWith(".png")) return "image/png";
        if (n.endsWith(".jpg") || n.endsWith(".jpeg")) return "image/jpeg";
        if (n.endsWith(".webp")) return "image/webp";
        if (n.endsWith(".ico")) return "image/x-icon";
        if (n.endsWith(".woff2")) return "font/woff2";
        if (n.endsWith(".woff")) return "font/woff";
        if (n.endsWith(".txt")) return "text/plain; charset=utf-8";
        return "application/octet-stream";
    }
}
