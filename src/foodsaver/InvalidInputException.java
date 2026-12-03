package foodsaver;

/**
 * Thrown when input breaks a rule (price out of range, wrong owner, item expired...).
 */
public class InvalidInputException extends FoodSaverException {

    public InvalidInputException(String message) {
        super(message);
    }
}
