package foodsaver;

import java.time.LocalDateTime;

/**
 * A student's booking of some portions. The reservation ID doubles as the
 * pickup code the student shows at the stall. The price is locked when reserved.
 */
public class Reservation {

    public static final String RESERVED = "RESERVED";
    public static final String COLLECTED = "COLLECTED";
    public static final String CANCELLED = "CANCELLED";
    public static final String NO_SHOW = "NO_SHOW";

    private final String id;
    private final String itemId;
    private final String studentId;
    private final String vendorId;
    private final int quantity;
    private final double unitPrice;
    private final double originalUnitPrice;
    private final LocalDateTime reservedAt;
    private String status;

    public Reservation(String id, String itemId, String studentId, String vendorId, int quantity, double unitPrice,
                       double originalUnitPrice, LocalDateTime reservedAt, String status) throws InvalidInputException {
        if (!status.equals(RESERVED) && !status.equals(COLLECTED) && !status.equals(CANCELLED)
                && !status.equals(NO_SHOW)) {
            throw new InvalidInputException("Unknown reservation status: " + status);
        }
        this.id = id;
        this.itemId = itemId;
        this.studentId = studentId;
        this.vendorId = vendorId;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.originalUnitPrice = originalUnitPrice;
        this.reservedAt = reservedAt;
        this.status = status;
    }

    private void requirePending() throws InvalidInputException {
        if (!status.equals(RESERVED)) {
            throw new InvalidInputException("Reservation " + id + " is already " + status + ".");
        }
    }

    public void markCollected() throws InvalidInputException {
        requirePending();
        status = COLLECTED;
    }

    public void markNoShow() throws InvalidInputException {
        requirePending();
        status = NO_SHOW;
    }

    public void cancel() throws InvalidInputException {
        requirePending();
        status = CANCELLED;
    }

    public boolean isPending() {
        return status.equals(RESERVED);
    }

    public double getTotal() {
        return quantity * unitPrice;
    }

    /** Money the student saved compared with the normal price. */
    public double getSavings() {
        return quantity * (originalUnitPrice - unitPrice);
    }

    public String getId() { return id; }
    public String getItemId() { return itemId; }
    public String getStudentId() { return studentId; }
    public String getVendorId() { return vendorId; }
    public int getQuantity() { return quantity; }
    public double getUnitPrice() { return unitPrice; }
    public double getOriginalUnitPrice() { return originalUnitPrice; }
    public LocalDateTime getReservedAt() { return reservedAt; }
    public String getStatus() { return status; }

    /** One line of reservations.txt. */
    public String toFileLine() {
        return id + "|" + itemId + "|" + studentId + "|" + vendorId + "|" + quantity + "|" + unitPrice + "|"
                + originalUnitPrice + "|" + reservedAt + "|" + status;
    }
}
