package foodsaver;

import java.security.SecureRandom;

/**
 * Remembers who is logged in to the web GUI. Each login gets a random token;
 * the browser sends it back with every request. Plain arrays + counter.
 * Sessions live in memory only, so restarting the backend logs everyone out
 * (the data itself is always in the .txt files).
 */
public class SessionStore {

    private static final int MAX = 200;
    private static final char[] HEX = "0123456789abcdef".toCharArray();

    private final String[] tokens = new String[MAX];
    private final String[] userIds = new String[MAX];
    private int count = 0;
    private final SecureRandom random = new SecureRandom();

    /** Starts a session and returns its token. The oldest session is dropped when full. */
    public String create(User user) {
        if (count == MAX) {
            removeAt(0);
        }
        byte[] bytes = new byte[18];
        random.nextBytes(bytes);
        char[] text = new char[bytes.length * 2];
        for (int i = 0; i < bytes.length; i++) {
            text[i * 2] = HEX[(bytes[i] >> 4) & 0xF];
            text[i * 2 + 1] = HEX[bytes[i] & 0xF];
        }
        String token = new String(text);
        tokens[count] = token;
        userIds[count] = user.getId();
        count++;
        return token;
    }

    /** The user ID for a token, or null. */
    public String findUserId(String token) {
        if (token == null || token.isEmpty()) {
            return null;
        }
        for (int i = 0; i < count; i++) {
            if (tokens[i].equals(token)) {
                return userIds[i];
            }
        }
        return null;
    }

    public void remove(String token) {
        for (int i = 0; i < count; i++) {
            if (tokens[i].equals(token)) {
                removeAt(i);
                return;
            }
        }
    }

    /** Deletes by shifting every later element one place to the left. */
    private void removeAt(int index) {
        for (int i = index; i < count - 1; i++) {
            tokens[i] = tokens[i + 1];
            userIds[i] = userIds[i + 1];
        }
        tokens[count - 1] = null;
        userIds[count - 1] = null;
        count--;
    }
}
