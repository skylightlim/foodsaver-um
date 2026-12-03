package foodsaver;

/**
 * Thrown by AIHelper whenever the AI cannot answer: no API key, no internet,
 * timeout, HTTP error or an unreadable reply. Every caller catches it and
 * shows an offline fallback so the rest of the program keeps working.
 */
public class AIServiceException extends Exception {

    public AIServiceException(String message) {
        super(message);
    }

    public AIServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}
