package foodsaver;

import java.time.LocalDate;

/**
 * A period from the UM academic calendar, such as a semester break, revision
 * week or exam weeks. It applies to every stall; the reason depends on whether
 * students are leaving campus (negative effect) or staying on it.
 */
public class SemesterPeriod extends CalendarEntry {

    public SemesterPeriod(String id, String name, LocalDate start, LocalDate end, int effect, String source) {
        super(id, name, start, end, WHOLE_CAMPUS, effect, source);
    }

    @Override
    public String getType() {
        return "TERM";
    }

    @Override
    public String getTypeLabel() {
        return "UM academic calendar";
    }

    /** Semester dates change who is on campus everywhere, so every stall is affected. */
    @Override
    public boolean appliesTo(Vendor vendor) {
        return true;
    }

    @Override
    public String getReason() {
        if (getEffect() <= -50) {
            return getName() + ": most students are away from campus.";
        }
        if (getEffect() < 0) {
            return getName() + ": fewer students are around, and many eat at odd hours.";
        }
        return getName() + ": more students than usual are on campus.";
    }

    @Override
    public int getDefaultEffect() {
        return -50;
    }
}
