package foodsaver;

/**
 * Result of the vendor's "[AI] Suggest a discount for a listing".
 */
public class DiscountAdvice extends AIResult {

    private final FoodItem item;
    private final int suggested;
    private final String reason;
    private final int ruleDiscount;
    private final int currentDiscount;
    private final double newPrice;

    public DiscountAdvice(FoodItem item, int suggested, String reason, int ruleDiscount, int currentDiscount,
                          boolean fromAI, String fallbackReason) {
        super(fromAI, fallbackReason);
        this.item = item;
        this.suggested = suggested;
        this.reason = reason;
        this.ruleDiscount = ruleDiscount;
        this.currentDiscount = currentDiscount;
        this.newPrice = Math.round(item.getOriginalPrice() * (100 - suggested)) / 100.0;
    }

    @Override
    public String getFeature() {
        return "DISCOUNT";
    }

    @Override
    public String getSummary() {
        return "Suggested discount: " + suggested + "% -> " + FoodSaverApp.money(newPrice);
    }

    /** True if applying it would make the food cheaper than it is now. */
    public boolean isDeeper() {
        return suggested > currentDiscount;
    }

    public FoodItem getItem() { return item; }
    public int getSuggested() { return suggested; }
    public String getReason() { return reason; }
    public int getRuleDiscount() { return ruleDiscount; }
    public int getCurrentDiscount() { return currentDiscount; }
    public double getNewPrice() { return newPrice; }
}
