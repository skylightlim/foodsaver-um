package foodsaver;

/**
 * Result of the admin's "[AI] Generate waste report": the full text that was
 * saved to reports/, plus the figures it was written from.
 */
public class WasteReport extends AIResult {

    private final int days;
    private final ImpactStats stats;
    private final String narrative;
    private final String fullText;
    private final String savedPath; // null if saving failed

    public WasteReport(int days, ImpactStats stats, String narrative, String fullText, String savedPath,
                       boolean fromAI, String fallbackReason) {
        super(fromAI, fallbackReason);
        this.days = days;
        this.stats = stats;
        this.narrative = narrative;
        this.fullText = fullText;
        this.savedPath = savedPath;
    }

    @Override
    public String getFeature() {
        return "REPORT";
    }

    @Override
    public String getSummary() {
        return "Waste report for the last " + days + " day(s)"
                + (savedPath == null ? " (could not be saved)" : ", saved to " + savedPath);
    }

    public int getDays() { return days; }
    public ImpactStats getStats() { return stats; }
    public String getNarrative() { return narrative; }
    public String getFullText() { return fullText; }
    public String getSavedPath() { return savedPath; }
}
