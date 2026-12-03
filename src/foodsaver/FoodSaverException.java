package foodsaver;

/**
 * Base class for the app's own business-rule errors.
 * Menus catch this one type, show the message, and keep running.
 */
public class FoodSaverException extends Exception {

    public FoodSaverException(String message) {
        super(message);
    }
}
