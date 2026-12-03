package foodsaver;

/**
 * Result of the student's "[AI] Best meal for my budget".
 * picks holds one portion of each suggested item (plain array, exact size).
 */
public class MealPlan extends AIResult {

    private final double budget;
    private final FoodItem[] picks;
    private final double total;
    private final String aiText; // the AI's own words, or null for the offline fallback

    public MealPlan(double budget, FoodItem[] picks, double total, String aiText, boolean fromAI,
                    String fallbackReason) {
        super(fromAI, fallbackReason);
        this.budget = budget;
        this.picks = picks;
        this.total = total;
        this.aiText = aiText;
    }

    @Override
    public String getFeature() {
        return "MEAL";
    }

    @Override
    public String getSummary() {
        if (picks.length == 0) {
            return "Nothing available within " + FoodSaverApp.money(budget) + " right now.";
        }
        return picks.length + " item(s) for " + FoodSaverApp.money(total) + ", "
                + FoodSaverApp.money(budget - total) + " left of " + FoodSaverApp.money(budget) + ".";
    }

    public double getBudget() { return budget; }
    public FoodItem[] getPicks() { return picks; }
    public double getTotal() { return total; }
    public String getAiText() { return aiText; }
}
