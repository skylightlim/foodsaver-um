package foodsaver;

import java.time.LocalDateTime;

/**
 * Freshly cooked food (nasi campur, mee goreng...). Expires within hours,
 * so the discount grows quickly as closing time approaches.
 */
public class CookedMeal extends FoodItem {

    public CookedMeal(String id, String vendorId, String name, double originalPrice, int quantity,
                      int quantityListed, double weightKg, LocalDateTime listedAt, LocalDateTime expiresAt,
                      int customDiscount, String status) {
        super(id, vendorId, name, originalPrice, quantity, quantityListed, weightKg, listedAt, expiresAt,
                customDiscount, status);
    }

    @Override
    public String getType() {
        return "COOKED";
    }

    @Override
    public int getRuleDiscount(LocalDateTime now) {
        long minutes = minutesLeft(now);
        if (minutes >= 240) {
            return 20;
        } else if (minutes >= 120) {
            return 35;
        } else if (minutes >= 60) {
            return 50;
        }
        return 60;
    }

    @Override
    public double getCarbonFactor() {
        return 2.5; // cooked meals carry farming + cooking emissions
    }

    @Override
    public String getHandlingTip() {
        return "Cooked food: eat within 2 hours of pickup, or refrigerate and reheat until steaming hot.";
    }

    @Override
    public String getTypeLabel() {
        return "Cooked meal";
    }

    @Override
    public int[] getStepPercents() {
        return new int[] {20, 35, 50, 60};
    }

    /**
     * Same thresholds as getRuleDiscount: 35% once fewer than 240 minutes are left,
     * i.e. from 239 minutes before closing (times are whole minutes).
     */
    @Override
    public LocalDateTime[] getStepStarts() {
        LocalDateTime end = getExpiresAt();
        return new LocalDateTime[] {getListedAt(), end.minusMinutes(239), end.minusMinutes(119), end.minusMinutes(59)};
    }
}
