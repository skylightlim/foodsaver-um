package foodsaver;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Packaged food (bread, kuih in boxes, drinks...). Lasts days,
 * so the discount is based on days until the best-before date.
 */
public class PackagedFood extends FoodItem {

    public PackagedFood(String id, String vendorId, String name, double originalPrice, int quantity,
                        int quantityListed, double weightKg, LocalDateTime listedAt, LocalDateTime expiresAt,
                        int customDiscount, String status) {
        super(id, vendorId, name, originalPrice, quantity, quantityListed, weightKg, listedAt, expiresAt,
                customDiscount, status);
    }

    @Override
    public String getType() {
        return "PACKAGED";
    }

    @Override
    public int getRuleDiscount(LocalDateTime now) {
        long days = ChronoUnit.DAYS.between(now.toLocalDate(), getExpiresAt().toLocalDate());
        if (days >= 7) {
            return 10;
        } else if (days >= 3) {
            return 20;
        } else if (days >= 1) {
            return 35;
        }
        return 50; // best before today
    }

    @Override
    public double getCarbonFactor() {
        return 1.5;
    }

    @Override
    public String getHandlingTip() {
        return "Packaged food: keep sealed and cool, and finish it before the best-before date.";
    }

    @Override
    public String getTypeLabel() {
        return "Packaged food";
    }

    @Override
    public int[] getStepPercents() {
        return new int[] {10, 20, 35, 50};
    }

    /** Same thresholds as getRuleDiscount: 20% from 6 days before, 35% from 2 days before, 50% on the day. */
    @Override
    public LocalDateTime[] getStepStarts() {
        LocalDate day = getExpiresAt().toLocalDate();
        return new LocalDateTime[] {getListedAt(), day.minusDays(6).atStartOfDay(), day.minusDays(2).atStartOfDay(),
                day.atStartOfDay()};
    }
}
