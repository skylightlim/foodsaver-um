package foodsaver;

/**
 * Result of the stall's "Plan ahead" AI feature: the planner's numbers plus the
 * advice text, written by the AI or (offline) by PrepPlan.toAdviceText().
 */
public class PrepAdvice extends AIResult {

    private final PrepPlan plan;
    private final String text;

    public PrepAdvice(PrepPlan plan, String text, boolean fromAI, String fallbackReason) {
        super(fromAI, fallbackReason);
        this.plan = plan;
        this.text = text;
    }

    @Override
    public String getFeature() {
        return "PREP";
    }

    @Override
    public String getSummary() {
        return "Plan for " + PrepPlanner.dayLabel(plan.getDay()) + ": cook " + plan.getSuggestedTotal()
                + " portions instead of " + plan.getUsualTotal() + ".";
    }

    public PrepPlan getPlan() { return plan; }
    public String getText() { return text; }
}
