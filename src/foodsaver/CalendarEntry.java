package foodsaver;

import java.time.LocalDate;

/**
 * Abstract parent for anything on the campus calendar that changes how many
 * people eat at the cafeterias: public holidays, UM semester dates and campus events.
 *
 * Each entry has a crowd effect in percent (e.g. -40 = about 40% fewer customers,
 * +25 = about 25% more). The subclasses decide which stalls an entry affects
 * (appliesTo) and how to explain it to a stall owner (getReason) - polymorphism.
 */
public abstract class CalendarEntry {

    public static final String WHOLE_CAMPUS = "Whole campus";
    public static final int MIN_EFFECT = -90;
    public static final int MAX_EFFECT = 200;

    private final String id;
    private final String name;
    private final LocalDate start;
    private final LocalDate end;     // inclusive; same as start for a one-day entry
    private final String place;
    private final int effect;        // % change in customers
    private final String source;     // where the date comes from

    protected CalendarEntry(String id, String name, LocalDate start, LocalDate end, String place, int effect,
                            String source) {
        this.id = id;
        this.name = name;
        this.start = start;
        this.end = end;
        this.place = place;
        this.effect = effect;
        this.source = source;
    }

    // ----- overridden by each subclass (polymorphism) -----

    /** HOLIDAY, TERM or EVENT - also the first field in calendar.txt. */
    public abstract String getType();

    /** "Public holiday", "UM academic calendar" or "Campus event" - for the GUI. */
    public abstract String getTypeLabel();

    /** Does this entry change the number of customers at this stall? */
    public abstract boolean appliesTo(Vendor vendor);

    /** One plain sentence explaining why the crowd changes. */
    public abstract String getReason();

    /** The effect used when the admin does not give one. */
    public abstract int getDefaultEffect();

    // ----- shared logic -----

    /** Factory used by FileManager, Admin and SampleData. Validates every field. */
    public static CalendarEntry create(String type, String id, String name, LocalDate start, LocalDate end,
                                       String place, int effect, String source) throws InvalidInputException {
        if (name == null || name.trim().isEmpty()) {
            throw new InvalidInputException("Please give the holiday or event a name.");
        }
        if (start == null || end == null) {
            throw new InvalidInputException("Please give a start and an end date.");
        }
        if (end.isBefore(start)) {
            throw new InvalidInputException("The end date (" + end + ") is before the start date (" + start + ").");
        }
        if (start.plusDays(120).isBefore(end)) {
            throw new InvalidInputException("One calendar entry can last at most 120 days.");
        }
        if (effect < MIN_EFFECT || effect > MAX_EFFECT) {
            throw new InvalidInputException("Crowd effect must be between " + MIN_EFFECT + "% and +" + MAX_EFFECT
                    + "%.");
        }
        String where = (place == null || place.trim().isEmpty()) ? WHOLE_CAMPUS : place.trim();
        if (type.equals("HOLIDAY")) {
            return new PublicHoliday(id, name.trim(), start, end, effect, source);
        } else if (type.equals("TERM")) {
            return new SemesterPeriod(id, name.trim(), start, end, effect, source);
        } else if (type.equals("EVENT")) {
            return new CampusEvent(id, name.trim(), start, end, where, effect, source);
        }
        throw new InvalidInputException("Calendar type must be HOLIDAY, TERM or EVENT, not '" + type + "'.");
    }

    /** True if the day falls between start and end (both included). */
    public boolean covers(LocalDate day) {
        return !day.isBefore(start) && !day.isAfter(end);
    }

    /** True if the entry has not finished before the given day. */
    public boolean isCurrentOrUpcoming(LocalDate today) {
        return !end.isBefore(today);
    }

    /** "about 40% fewer customers" / "about 25% more customers" / "no change expected". */
    public String describeEffect() {
        return describeEffect(effect);
    }

    public static String describeEffect(int percent) {
        if (percent == 0) {
            return "no change expected";
        }
        return "about " + Math.abs(percent) + "% " + (percent < 0 ? "fewer" : "more") + " customers";
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public LocalDate getStart() { return start; }
    public LocalDate getEnd() { return end; }
    public String getPlace() { return place; }
    public int getEffect() { return effect; }
    public String getSource() { return source; }

    /** One line of calendar.txt. */
    public String toFileLine() {
        return getType() + "|" + id + "|" + start + "|" + end + "|" + name + "|" + place + "|" + effect + "|" + source;
    }
}
