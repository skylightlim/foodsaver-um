package foodsaver;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * The ONLY class that talks to the AI. Every feature calls ask(prompt).
 *
 * - Reads API_KEY, API_URL and MODEL from config.txt (never hard-coded).
 * - Sends an OpenAI-compatible "chat completions" request with HttpURLConnection.
 * - Builds and parses JSON by hand using indexOf / substring (no external libraries).
 * - Throws AIServiceException for ANY failure so callers can show a fallback.
 * - Appends every reply shown to the user to ai_log.txt.
 */
public class AIHelper {

    private static final DateTimeFormatter LOG_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final int CONNECT_TIMEOUT_MS = 15000;
    private static final int READ_TIMEOUT_MS = 60000;

    private final String configPath;
    private final String logPath;
    private String apiKey;
    private String apiUrl;
    private String model;
    private String currentUser = "-";

    public AIHelper(String configPath, String logPath) {
        this.configPath = configPath;
        this.logPath = logPath;
    }

    public void setCurrentUser(String userId) {
        this.currentUser = userId;
    }

    /** True if config.txt exists and has a key (does not call the internet). */
    public boolean isConfigured() {
        try {
            loadConfig();
            return true;
        } catch (AIServiceException e) {
            return false;
        }
    }

    /** Why the AI is off (e.g. "No API key in config.txt."), or null if config.txt looks usable. */
    public String getConfigProblem() {
        try {
            loadConfig();
            return null;
        } catch (AIServiceException e) {
            return e.getMessage();
        }
    }

    public String getLogPath() {
        return logPath;
    }

    /**
     * Sends the prompt and returns the AI's text reply.
     * @throws AIServiceException if there is no key, no connection, an HTTP error or an unreadable reply
     */
    public String ask(String prompt) throws AIServiceException {
        loadConfig(); // re-read each time so config.txt can be fixed without restarting

        String body = "{\"model\":\"" + escapeJson(model) + "\","
                + "\"max_tokens\":800,"
                + "\"messages\":[{\"role\":\"user\",\"content\":\"" + escapeJson(prompt) + "\"}]}";

        HttpURLConnection conn = null;
        try {
            URL url = URI.create(apiUrl).toURL();
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            conn.setRequestProperty("Authorization", "Bearer " + apiKey);

            try (OutputStream os = conn.getOutputStream()) {
                os.write(body.getBytes(StandardCharsets.UTF_8));
            }

            int code = conn.getResponseCode();
            boolean ok = code >= 200 && code < 300;
            String response = readAll(ok ? conn.getInputStream() : conn.getErrorStream());

            if (!ok) {
                String detail = extractStringField(response, "message");
                throw new AIServiceException("AI service returned HTTP " + code
                        + (detail == null ? "" : ": " + detail));
            }

            String reply = extractReply(response);
            if (reply == null || reply.trim().isEmpty()) {
                throw new AIServiceException("The AI reply was empty or in an unexpected format.");
            }
            reply = reply.trim();
            appendLog("REPLY", "PROMPT: " + oneLine(prompt, 300) + "\nREPLY:\n" + reply);
            return reply;

        } catch (SocketTimeoutException e) {
            throw new AIServiceException("The AI service took too long to answer.", e);
        } catch (IOException e) {
            throw new AIServiceException("Could not reach the AI service (" + e.getMessage() + ").", e);
        } catch (IllegalArgumentException e) {
            throw new AIServiceException("API_URL in config.txt is not a valid URL.", e);
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    /** Records that a fallback was shown instead of an AI reply. */
    public void logFallback(String reason) {
        appendLog("FALLBACK", "AI unavailable: " + reason);
    }

    // =========================== CONFIG ===========================

    private void loadConfig() throws AIServiceException {
        File file = new File(configPath);
        if (!file.exists()) {
            throw new AIServiceException("config.txt not found. Copy config.example.txt to config.txt and add your API key.");
        }
        String key = "";
        String url = "";
        String mdl = "";
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                int eq = line.indexOf('=');
                if (eq < 0) {
                    continue;
                }
                String name = line.substring(0, eq).trim();
                String value = line.substring(eq + 1).trim();
                if (name.equals("API_KEY")) {
                    key = value;
                } else if (name.equals("API_URL")) {
                    url = value;
                } else if (name.equals("MODEL")) {
                    mdl = value;
                }
            }
        } catch (IOException e) {
            throw new AIServiceException("Could not read config.txt: " + e.getMessage(), e);
        }
        if (key.isEmpty() || key.startsWith("PASTE")) {
            throw new AIServiceException("No API key in config.txt.");
        }
        if (url.isEmpty() || url.indexOf("YOUR-") >= 0) {
            throw new AIServiceException("API_URL is not set in config.txt.");
        }
        if (mdl.isEmpty()) {
            throw new AIServiceException("MODEL is not set in config.txt.");
        }
        apiKey = key;
        apiUrl = url;
        model = mdl;
    }

    // =========================== JSON (by hand) ===========================

    /** Escapes text so it can sit inside a JSON string. */
    static String escapeJson(String text) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.toString();
    }

    /**
     * Finds the reply text. OpenAI-style replies look like
     *   {"choices":[{"message":{"role":"assistant","content":"HELLO"}}]}
     * so we look for "content" after "message". Falls back to a "text" field.
     */
    static String extractReply(String json) {
        int messageAt = json.indexOf("\"message\"");
        if (messageAt >= 0) {
            String content = extractStringField(json.substring(messageAt), "content");
            if (content != null) {
                return content;
            }
        }
        return extractStringField(json, "text");
    }

    /** Returns the string value of the first "field":"..." in json, or null. */
    static String extractStringField(String json, String field) {
        if (json == null) {
            return null;
        }
        int keyAt = json.indexOf("\"" + field + "\"");
        if (keyAt < 0) {
            return null;
        }
        int colon = json.indexOf(':', keyAt + field.length() + 2);
        if (colon < 0) {
            return null;
        }
        int pos = colon + 1;
        while (pos < json.length() && Character.isWhitespace(json.charAt(pos))) {
            pos++;
        }
        if (pos >= json.length() || json.charAt(pos) != '"') {
            return null; // value is null, a number or an object
        }
        return readJsonString(json, pos + 1);
    }

    /** Reads characters until the closing quote, decoding escapes such as \n and é. */
    private static String readJsonString(String json, int pos) {
        StringBuilder sb = new StringBuilder();
        while (pos < json.length()) {
            char c = json.charAt(pos);
            if (c == '"') {
                return sb.toString();
            }
            if (c == '\\' && pos + 1 < json.length()) {
                char next = json.charAt(pos + 1);
                switch (next) {
                    case 'n': sb.append('\n'); break;
                    case 't': sb.append('\t'); break;
                    case 'r': sb.append('\r'); break;
                    case 'b': sb.append('\b'); break;
                    case 'f': sb.append('\f'); break;
                    case 'u':
                        if (pos + 5 < json.length()) {
                            try {
                                sb.append((char) Integer.parseInt(json.substring(pos + 2, pos + 6), 16));
                            } catch (NumberFormatException e) {
                                sb.append('?');
                            }
                            pos += 4;
                        }
                        break;
                    default: sb.append(next); // covers \" \\ and \/
                }
                pos += 2;
                continue;
            }
            sb.append(c);
            pos++;
        }
        return sb.toString();
    }

    // =========================== HELPERS ===========================

    private static String readAll(InputStream in) throws IOException {
        if (in == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
        }
        return sb.toString();
    }

    private static String oneLine(String text, int max) {
        String flat = text.replace('\n', ' ').replace('\r', ' ');
        return flat.length() <= max ? flat : flat.substring(0, max) + "...";
    }

    private void appendLog(String type, String text) {
        try (PrintWriter out = new PrintWriter(new OutputStreamWriter(
                new FileOutputStream(logPath, true), StandardCharsets.UTF_8))) {
            out.println("[" + LocalDateTime.now().format(LOG_TIME) + "] user=" + currentUser + " " + type);
            out.println(text);
            out.println("------------------------------------------------------------");
        } catch (IOException e) {
            System.out.println("  ! Could not write " + logPath + ": " + e.getMessage());
        }
    }
}
