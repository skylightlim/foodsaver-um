package foodsaver;

/**
 * Thrown by the web API when someone may not do something: changing food that another
 * phone or browser shared, using an admin feature without signing in as the campus office,
 * or sending no device key.
 */
public class AccessDeniedException extends FoodSaverException {

    private final boolean loginNeeded;

    public AccessDeniedException(String message, boolean loginNeeded) {
        super(message);
        this.loginNeeded = loginNeeded;
    }

    /** True when the admin must sign in (HTTP 401); false when it is simply not allowed (403). */
    public boolean isLoginNeeded() {
        return loginNeeded;
    }
}
