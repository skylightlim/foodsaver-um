package foodsaver;

import java.time.LocalDate;

/**
 * How much a stall should cook on one day: one line per dish, plus the calendar
 * entries (holidays, semester dates, events) that change the crowd that day.
 * Built by PrepPlanner. Plain arrays, no collections.
 */
public class PrepPlan {

    private final Vendor vendor;
    private final LocalDate day;
    private final CalendarEntry[] entries;
    private final int effect;           // combined % change in customers
    private final Dish[] dishes;
    private final double[] typicalWaste; // portions usually thrown away, per dish
    private final int[] wasteSamples;    // how many past days that average comes from
    private final int[] suggested;       // portions to cook

    public PrepPlan(Vendor vendor, LocalDate day, CalendarEntry[] entries, int effect, Dish[] dishes,
                    double[] typicalWaste, int[] wasteSamples, int[] suggested) {
        this.vendor = vendor;
        this.day = day;
        this.entries = entries;
        this.effect = effect;
        this.dishes = dishes;
        this.typicalWaste = typicalWaste;
        this.wasteSamples = wasteSamples;
        this.suggested = suggested;
    }

    public int getUsualTotal() {
        int total = 0;
        for (int i = 0; i < dishes.length; i++) {
            total += dishes[i].getUsualPortions();
        }
        return total;
    }

    public int getSuggestedTotal() {
        int total = 0;
        for (int i = 0; i < suggested.length; i++) {
            total += suggested[i];
        }
        return total;
    }

    /** Plain-English plan, used as the offline fallback and in the console. */
    public String toAdviceText() {
        StringBuilder sb = new StringBuilder();
        String dayText = PrepPlanner.dayLabel(day);
        if (entries.length == 0) {
            sb.append(dayText).append(" looks like a normal day on campus. ");
        } else {
            for (int i = 0; i < entries.length; i++) {
                sb.append(entries[i].getReason()).append(' ');
            }
            sb.append(entries.length > 1 ? "Together, expect " : "Expect ")
                    .append(CalendarEntry.describeEffect(effect)).append(" on ").append(dayText).append(". ");
        }
        if (dishes.length == 0) {
            sb.append("Add the dishes you cook most days to get portion suggestions.");
            return sb.toString().trim();
        }
        int biggest = -1;
        for (int i = 0; i < dishes.length; i++) {
            if (biggest < 0 || Math.abs(suggested[i] - dishes[i].getUsualPortions())
                    > Math.abs(suggested[biggest] - dishes[biggest].getUsualPortions())) {
                biggest = i;
            }
        }
        Dish d = dishes[biggest];
        int change = suggested[biggest] - d.getUsualPortions();
        if (change == 0) {
            sb.append("Cook your usual amounts.");
        } else {
            sb.append("Cook about ").append(suggested[biggest]).append(' ').append(d.getName())
                    .append(" instead of ").append(d.getUsualPortions());
            if (typicalWaste[biggest] >= 1) {
                sb.append(" (you usually throw away about ").append(Math.round(typicalWaste[biggest])).append(")");
            }
            sb.append(". In total: ").append(getSuggestedTotal()).append(" portions instead of ")
                    .append(getUsualTotal()).append('.');
        }
        return sb.toString().trim();
    }

    public Vendor getVendor() { return vendor; }
    public LocalDate getDay() { return day; }
    public CalendarEntry[] getEntries() { return entries; }
    public int getEffect() { return effect; }
    public Dish[] getDishes() { return dishes; }
    public double[] getTypicalWaste() { return typicalWaste; }
    public int[] getWasteSamples() { return wasteSamples; }
    public int[] getSuggested() { return suggested; }
}
