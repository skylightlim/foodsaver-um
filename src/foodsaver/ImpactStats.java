package foodsaver;

import java.time.LocalDateTime;

/**
 * Totals for a time period: portions listed, saved, wasted, kg of food,
 * CO2 avoided and money saved. Can be filtered to one vendor or one student.
 *
 * Saved  = portions in COLLECTED reservations.
 * Wasted = portions left on expired listings + portions in NO_SHOW reservations.
 */
public class ImpactStats {

    public static final LocalDateTime ALL_TIME = LocalDateTime.of(2000, 1, 1, 0, 0);

    private int listings;
    private int portionsListed;
    private int portionsSaved;
    private int portionsPending;
    private int portionsWasted;
    private int noShowPortions;
    private double kgSaved;
    private double co2Avoided;
    private double moneySaved;
    private double revenue;

    /**
     * @param vendorId  only this vendor, or null for everyone
     * @param studentId only this student's reservations, or null for everyone
     */
    public static ImpactStats calculate(DataStore store, LocalDateTime since, LocalDateTime now,
                                        String vendorId, String studentId) {
        ImpactStats s = new ImpactStats();

        if (studentId == null) { // listing figures only make sense for campus / vendor reports
            for (int i = 0; i < store.getItemCount(); i++) {
                FoodItem item = store.getItem(i);
                if (item.getListedAt().isBefore(since) || (vendorId != null && !item.getVendorId().equals(vendorId))) {
                    continue;
                }
                s.listings++;
                s.portionsListed += item.getQuantityListed();
                if (item.getStatus().equals(FoodItem.ACTIVE) && item.isExpired(now)) {
                    s.portionsWasted += item.getQuantity();
                }
            }
        }

        for (int i = 0; i < store.getReservationCount(); i++) {
            Reservation r = store.getReservation(i);
            if (r.getReservedAt().isBefore(since)
                    || (vendorId != null && !r.getVendorId().equals(vendorId))
                    || (studentId != null && !r.getStudentId().equals(studentId))) {
                continue;
            }
            if (r.getStatus().equals(Reservation.COLLECTED)) {
                s.portionsSaved += r.getQuantity();
                s.moneySaved += r.getSavings();
                s.revenue += r.getTotal();
                FoodItem item = store.findItemOrNull(r.getItemId());
                if (item != null) {
                    double kg = r.getQuantity() * item.getWeightKg();
                    s.kgSaved += kg;
                    s.co2Avoided += kg * item.getCarbonFactor(); // polymorphic factor per food type
                }
            } else if (r.getStatus().equals(Reservation.RESERVED)) {
                s.portionsPending += r.getQuantity();
            } else if (r.getStatus().equals(Reservation.NO_SHOW)) {
                s.noShowPortions += r.getQuantity();
                s.portionsWasted += r.getQuantity();
            }
        }
        return s;
    }

    /** Saved portions as a percentage of saved + wasted. */
    public double getRescueRate() {
        int total = portionsSaved + portionsWasted;
        return total == 0 ? 0 : 100.0 * portionsSaved / total;
    }

    public int getListings() { return listings; }
    public int getPortionsListed() { return portionsListed; }
    public int getPortionsSaved() { return portionsSaved; }
    public int getPortionsPending() { return portionsPending; }
    public int getPortionsWasted() { return portionsWasted; }
    public int getNoShowPortions() { return noShowPortions; }
    public double getKgSaved() { return kgSaved; }
    public double getCo2Avoided() { return co2Avoided; }
    public double getMoneySaved() { return moneySaved; }
    public double getRevenue() { return revenue; }
}
