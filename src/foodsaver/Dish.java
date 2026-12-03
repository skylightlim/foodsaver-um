package foodsaver;

/**
 * A dish a stall cooks most days, and how many portions it usually makes.
 * The prep planner compares this with what the stall usually throws away and
 * with the campus calendar to suggest how much to cook on a given day.
 */
public class Dish {

    public static final int MAX_PORTIONS = 1000;

    private final String id;
    private final String vendorId;
    private final String name;
    private final String type;      // COOKED or PACKAGED
    private int usualPortions;

    public Dish(String id, String vendorId, String name, String type, int usualPortions)
            throws InvalidInputException {
        if (!type.equals("COOKED") && !type.equals("PACKAGED")) {
            throw new InvalidInputException("Dish type must be COOKED or PACKAGED.");
        }
        this.id = id;
        this.vendorId = vendorId;
        this.name = name;
        this.type = type;
        checkPortions(usualPortions);
        this.usualPortions = usualPortions;
    }

    public void setUsualPortions(int portions) throws InvalidInputException {
        checkPortions(portions);
        usualPortions = portions;
    }

    private static void checkPortions(int portions) throws InvalidInputException {
        if (portions < 1 || portions > MAX_PORTIONS) {
            throw new InvalidInputException("Usual portions must be between 1 and " + MAX_PORTIONS + ".");
        }
    }

    public String getId() { return id; }
    public String getVendorId() { return vendorId; }
    public String getName() { return name; }
    public String getType() { return type; }
    public int getUsualPortions() { return usualPortions; }

    /** One line of dishes.txt. */
    public String toFileLine() {
        return id + "|" + vendorId + "|" + name + "|" + type + "|" + usualPortions;
    }
}
