package foodsaver;

import java.time.LocalDate;

/**
 * A public holiday in Kuala Lumpur (federal or Federal Territory).
 * Many students go home or eat off campus, so every stall is affected.
 */
public class PublicHoliday extends CalendarEntry {

    public PublicHoliday(String id, String name, LocalDate start, LocalDate end, int effect, String source) {
        super(id, name, start, end, WHOLE_CAMPUS, effect, source);
    }

    @Override
    public String getType() {
        return "HOLIDAY";
    }

    @Override
    public String getTypeLabel() {
        return "Public holiday";
    }

    /** A holiday empties the whole campus, so it applies to every stall. */
    @Override
    public boolean appliesTo(Vendor vendor) {
        return true;
    }

    @Override
    public String getReason() {
        return getName() + " is a public holiday: many students go home or eat off campus.";
    }

    @Override
    public int getDefaultEffect() {
        return -40;
    }
}
