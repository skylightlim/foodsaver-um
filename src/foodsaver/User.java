package foodsaver;

/**
 * Abstract parent of every account (Student, Vendor, Admin).
 * The menu loop lives here; each subclass overrides which options it
 * prints and how it handles them, so one call to showMenu() behaves
 * differently for each role (polymorphism).
 */
public abstract class User {

    private final String id;
    private String name;
    private final String pin; // "-" = no PIN: this account can not log in (e.g. a student's browser)

    protected User(String id, String name, String pin) {
        this.id = id;
        this.name = name;
        this.pin = pin;
    }

    /** "STUDENT", "VENDOR" or "ADMIN" - also the first field in users.txt. */
    public abstract String getRole();

    /** Highest menu number this role accepts. */
    protected abstract int getMaxOption();

    /** Prints this role's menu lines. */
    protected abstract void printMenuOptions();

    /** Runs one menu option. Business-rule problems are thrown, not printed. */
    protected abstract void handleOption(int choice, FoodSaverApp app) throws FoodSaverException;

    /** The two role-specific fields stored at the end of a users.txt line. */
    protected abstract String extraFields();

    /** Role-specific fields sent to the web GUI (no-shows, stall, ...). */
    protected abstract void writeExtraJson(JsonWriter json, FoodSaverApp app);

    /** This user as a JSON object for the web GUI. The PIN is never sent. */
    public void writeJson(JsonWriter json, FoodSaverApp app) {
        json.beginObject();
        json.field("id", id);
        json.field("name", name);
        json.field("role", getRole());
        writeExtraJson(json, app); // polymorphism: each role adds its own fields
        json.endObject();
    }

    /** The shared menu loop. Errors are shown and the loop continues - the program never crashes. */
    public void showMenu(FoodSaverApp app) {
        while (true) {
            System.out.println();
            System.out.println("=== " + getRole() + " MENU - " + name + " (" + id + ") ===");
            printMenuOptions();
            System.out.println(" 0. Logout");
            int choice = app.getInput().readInt("Choose: ", 0, getMaxOption());
            if (choice == 0) {
                return;
            }
            try {
                handleOption(choice, app);
            } catch (FoodSaverException e) {
                System.out.println("  ! " + e.getMessage());
            }
        }
    }

    public boolean checkPin(String attempt) {
        return !pin.equals("-") && pin.equals(attempt);
    }

    /** Changes the name shown to others (e.g. a student types a different name when reserving). */
    protected void setName(String name) {
        this.name = name;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getPin() { return pin; }

    /** One line of users.txt. */
    public String toFileLine() {
        return getRole() + "|" + id + "|" + name + "|" + pin + "|" + extraFields();
    }
}
