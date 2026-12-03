package foodsaver;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Abstract parent for every surplus food listing.
 * Each subclass decides its own discount schedule (getRuleDiscount),
 * its carbon footprint (getCarbonFactor) and a handling tip.
 *
 * Anyone can share food, not only stalls: vendorId is the stall's ID, or "-" when a
 * student or club shares leftovers from an event. Food with a normal price of RM0 is free.
 */
public abstract class FoodItem {

    public static final String ACTIVE = "ACTIVE";
    public static final String REMOVED = "REMOVED";
    public static final int MAX_DISCOUNT = 80;
    /** Written in the text files for "not set" (no photo, no note, no stall). */
    public static final String NONE = "-";

    private final String id;
    private final String vendorId;
    private final String name;
    private final double originalPrice;
    private int quantity;          // portions still available
    private int quantityListed;    // portions ever listed (for reports)
    private final double weightKg; // weight of one portion
    private final LocalDateTime listedAt;
    private final LocalDateTime expiresAt;
    private int customDiscount;    // -1 = none; set when a vendor accepts the AI suggestion
    private String status;
    private String sharedBy = NONE; // who is giving it away: a stall's name, or a student or club
    private String place = NONE;    // where to collect it, e.g. "KK12 Cafeteria"
    private String photo = NONE;    // "food/nasi-campur.jpg" (sample) or "photos/P0001.jpg" (uploaded)
    private String note = NONE;     // optional short note from whoever shared it
    private String ownerKey = NONE; // the device key (or stall ID) that may change this listing

    protected FoodItem(String id, String vendorId, String name, double originalPrice, int quantity,
                       int quantityListed, double weightKg, LocalDateTime listedAt, LocalDateTime expiresAt,
                       int customDiscount, String status) {
        this.id = id;
        this.vendorId = vendorId;
        this.name = name;
        this.originalPrice = originalPrice;
        this.quantity = quantity;
        this.quantityListed = quantityListed;
        this.weightKg = weightKg;
        this.listedAt = listedAt;
        this.expiresAt = expiresAt;
        this.customDiscount = customDiscount;
        this.status = status;
    }

    // ----- overridden by each subclass (polymorphism) -----

    /** "COOKED" or "PACKAGED" - also the first field in items.txt. */
    public abstract String getType();

    /** Automatic discount (%) based on how close the food is to expiring. */
    public abstract int getRuleDiscount(LocalDateTime now);

    /** kg of CO2 avoided per kg of this food saved from the bin. */
    public abstract double getCarbonFactor();

    /** Food-safety tip shown to the student after reserving. */
    public abstract String getHandlingTip();

    /** "Cooked meal" or "Packaged food" - for the GUI. */
    public abstract String getTypeLabel();

    /**
     * The discount schedule as steps, in order (e.g. 20, 35, 50, 60 for a cooked meal).
     * Must match getRuleDiscount: the GUI draws these as the stops on the item's price line.
     */
    public abstract int[] getStepPercents();

    /** When each step of getStepPercents() starts. Step 0 starts when the food is listed. */
    public abstract LocalDateTime[] getStepStarts();

    // ----- schedule helpers used by the GUI -----

    /** Index of the schedule step the automatic discount is on now. */
    public int getCurrentStep(LocalDateTime now) {
        LocalDateTime[] starts = getStepStarts();
        int step = 0;
        for (int i = 1; i < starts.length; i++) {
            if (!now.isBefore(starts[i])) {
                step = i;
            }
        }
        return step;
    }

    /** Index of the next step that has not started yet, or -1 if the last step is already on. */
    public int getNextStep(LocalDateTime now) {
        LocalDateTime[] starts = getStepStarts();
        for (int i = 1; i < starts.length; i++) {
            if (now.isBefore(starts[i]) && starts[i].isBefore(expiresAt)) {
                return i;
            }
        }
        return -1;
    }

    /** Price at a given discount, taking an accepted AI discount into account. */
    public double priceAtPercent(int rulePercent) {
        int percent = Math.min(MAX_DISCOUNT, Math.max(rulePercent, customDiscount));
        return Math.round(originalPrice * (100 - percent)) / 100.0;
    }

    // ----- factory used by FileManager, Vendor and SampleData -----

    public static FoodItem create(String type, String id, String vendorId, String name, double originalPrice,
                                  int quantity, int quantityListed, double weightKg, LocalDateTime listedAt,
                                  LocalDateTime expiresAt, int customDiscount, String status)
            throws InvalidInputException {
        if (!status.equals(ACTIVE) && !status.equals(REMOVED)) {
            throw new InvalidInputException("Unknown item status: " + status);
        }
        if (type.equals("COOKED")) {
            return new CookedMeal(id, vendorId, name, originalPrice, quantity, quantityListed, weightKg,
                    listedAt, expiresAt, customDiscount, status);
        } else if (type.equals("PACKAGED")) {
            return new PackagedFood(id, vendorId, name, originalPrice, quantity, quantityListed, weightKg,
                    listedAt, expiresAt, customDiscount, status);
        }
        throw new InvalidInputException("Unknown food type: " + type);
    }

    // ----- business rules -----

    /** The bigger of the automatic discount and any AI discount the vendor accepted (0 for free food). */
    public int getDiscountPercent(LocalDateTime now) {
        if (isFree()) {
            return 0;
        }
        return Math.min(MAX_DISCOUNT, Math.max(getRuleDiscount(now), customDiscount));
    }

    /** Free food: shared with a normal price of RM0, so there is nothing to discount. */
    public boolean isFree() {
        return originalPrice == 0;
    }

    /** True if this device key (or stall ID, in the console) is the one that shared it. */
    public boolean isOwnedBy(String key) {
        return key != null && !key.equals(NONE) && key.equals(ownerKey);
    }

    /** True if a cafeteria stall shared it (false for a student or club). */
    public boolean isFromStall() {
        return !vendorId.equals(NONE);
    }

    /** Who shared it, where to collect it, its photo and note, and who may change it. "-" = not set. */
    public void setSharing(String sharedBy, String place, String photo, String note, String ownerKey) {
        this.sharedBy = orNone(sharedBy);
        this.place = orNone(place);
        this.photo = orNone(photo);
        this.note = orNone(note);
        this.ownerKey = orNone(ownerKey);
    }

    private static String orNone(String text) {
        return text == null || text.trim().isEmpty() ? NONE : text.trim();
    }

    /** Current price rounded to the nearest sen. */
    public double getCurrentPrice(LocalDateTime now) {
        return Math.round(originalPrice * (100 - getDiscountPercent(now))) / 100.0;
    }

    public long minutesLeft(LocalDateTime now) {
        return ChronoUnit.MINUTES.between(now, expiresAt);
    }

    public boolean isExpired(LocalDateTime now) {
        return !now.isBefore(expiresAt);
    }

    public boolean isAvailable(LocalDateTime now) {
        return status.equals(ACTIVE) && quantity > 0 && !isExpired(now);
    }

    /** AVAILABLE, SOLD OUT, EXPIRED or REMOVED - for display. */
    public String getDisplayStatus(LocalDateTime now) {
        if (status.equals(REMOVED)) {
            return "REMOVED";
        }
        if (isExpired(now)) {
            return "EXPIRED";
        }
        return quantity == 0 ? "SOLD OUT" : "AVAILABLE";
    }

    /** Takes portions out of stock. */
    public void reserve(int portions, LocalDateTime now) throws InvalidInputException, InsufficientStockException {
        if (!isAvailable(now)) {
            throw new InvalidInputException(name + " is no longer available.");
        }
        if (portions > quantity) {
            throw new InsufficientStockException(name, quantity, portions);
        }
        quantity -= portions;
    }

    /** Puts portions back after a cancellation. */
    public void restock(int portions) {
        quantity += portions;
    }

    public void setQuantity(int newQuantity) throws InvalidInputException {
        if (newQuantity < 0) {
            throw new InvalidInputException("Quantity cannot be negative.");
        }
        if (newQuantity > quantity) {
            quantityListed += newQuantity - quantity; // extra portions count as newly listed
        }
        quantity = newQuantity;
    }

    public void setCustomDiscount(int percent) throws InvalidInputException {
        if (isFree()) {
            throw new InvalidInputException(name + " is free, so there is no price to discount.");
        }
        if (percent < 0 || percent > MAX_DISCOUNT) {
            throw new InvalidInputException("Discount must be between 0 and " + MAX_DISCOUNT + "%.");
        }
        customDiscount = percent;
    }

    public void remove() {
        status = REMOVED;
    }

    // ----- getters -----

    public String getId() { return id; }
    public String getVendorId() { return vendorId; }
    public String getName() { return name; }
    public double getOriginalPrice() { return originalPrice; }
    public int getQuantity() { return quantity; }
    public int getQuantityListed() { return quantityListed; }
    public double getWeightKg() { return weightKg; }
    public LocalDateTime getListedAt() { return listedAt; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public int getCustomDiscount() { return customDiscount; }
    public String getStatus() { return status; }
    public String getSharedBy() { return sharedBy; }
    public String getPlace() { return place; }
    public String getPhoto() { return photo; }
    public String getNote() { return note; }
    public String getOwnerKey() { return ownerKey; }

    /** One line of items.txt. */
    public String toFileLine() {
        return getType() + "|" + id + "|" + vendorId + "|" + name + "|" + originalPrice + "|" + quantity + "|"
                + quantityListed + "|" + weightKg + "|" + listedAt + "|" + expiresAt + "|" + customDiscount + "|"
                + status + "|" + sharedBy + "|" + place + "|" + photo + "|" + note + "|" + ownerKey;
    }
}
