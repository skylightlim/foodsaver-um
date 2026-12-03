package foodsaver;

/**
 * Thrown when a food item, reservation or user ID does not exist.
 */
public class NotFoundException extends FoodSaverException {

    public NotFoundException(String what, String id) {
        super("No " + what + " with ID '" + id + "' was found.");
    }

    public NotFoundException(String message) {
        super(message);
    }
}
