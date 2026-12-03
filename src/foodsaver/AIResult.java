package foodsaver;

/**
 * What an AI feature hands back to the console menu or the web GUI: either the
 * AI's own answer, or an offline fallback when AIHelper threw AIServiceException.
 * Each subclass carries the data its feature needs and describes itself
 * (getFeature / getSummary are overridden - polymorphism).
 */
public abstract class AIResult {

    private final boolean fromAI;
    private final String fallbackReason; // null when the AI answered

    protected AIResult(boolean fromAI, String fallbackReason) {
        this.fromAI = fromAI;
        this.fallbackReason = fallbackReason;
    }

    /** MEAL, DISCOUNT or REPORT. */
    public abstract String getFeature();

    /** One line describing the result, shown in the console and the GUI. */
    public abstract String getSummary();

    public boolean isFromAI() {
        return fromAI;
    }

    public String getFallbackReason() {
        return fallbackReason;
    }

    public String getSourceLabel() {
        return fromAI ? "AI" : "Offline fallback";
    }
}
