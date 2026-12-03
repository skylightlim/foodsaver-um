package foodsaver;

/**
 * Thrown when a student asks for more portions than are left.
 */
public class InsufficientStockException extends FoodSaverException {

    public InsufficientStockException(String itemName, int available, int requested) {
        super("Only " + available + " portion(s) of " + itemName + " left, but you asked for " + requested + ".");
    }
}
