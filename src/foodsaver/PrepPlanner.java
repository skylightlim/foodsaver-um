package foodsaver;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Waste PREVENTION: tells a stall how much to cook on a given day, before any
 * food is left over.
 *
 *   expected sales = usual portions - portions usually thrown away
 *   to cook        = expected sales x crowd factor for that day
 *
 * "Thrown away" comes from the stall's own history (leftover listings that
 * closed unsold, plus no-shows) over the last 28 days. The crowd factor comes
 * from the campus calendar: public holidays, UM semester dates and campus
 * events. Several entries on one day multiply, e.g. a holiday (-40%) during a
 * semester break (-70%) gives 0.6 x 0.3 = 0.18, so about 82% fewer customers.
 *
 * The numbers are always worked out here, in Java. The AI only writes the advice
 * around them; without it, PrepPlan.toAdviceText() is shown instead.
 */
public class PrepPlanner {

    public static final int HISTORY_DAYS = 28;
    public static final int PLAN_AHEAD_DAYS = 31;
    public static final int LOOK_AHEAD_DAYS = 42; // how far the "coming up" list reaches

    private static final String[] MONTHS = {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct",
            "Nov", "Dec"};

    public static PrepPlan plan(FoodSaverApp app, Vendor vendor, LocalDate day) {
        DataStore store = app.getStore();
        LocalDateTime now = app.now();
        CalendarEntry[] entries = store.getCalendarFor(vendor, day);
        int effect = combinedEffect(entries);
        Dish[] dishes = store.getDishesByVendor(vendor.getId());

        double[] waste = new double[dishes.length];
        int[] samples = new int[dishes.length];
        int[] suggested = new int[dishes.length];
        for (int i = 0; i < dishes.length; i++) {
            double[] history = typicalWaste(store, vendor, dishes[i], now);
            waste[i] = history[0];
            samples[i] = (int) history[1];
            double expectedSales = Math.max(0, dishes[i].getUsualPortions() - waste[i]);
            suggested[i] = Math.max(0, (int) Math.round(expectedSales * (100 + effect) / 100.0));
        }
        return new PrepPlan(vendor, day, entries, effect, dishes, waste, samples, suggested);
    }

    /** Asks the AI to explain the plan; falls back to a written-out version of the same numbers. */
    public static PrepAdvice advise(FoodSaverApp app, Vendor vendor, LocalDate day) {
        PrepPlan plan = plan(app, vendor, day);
        try {
            String reply = app.getAi().ask(buildPrompt(plan));
            return new PrepAdvice(plan, reply, true, null);
        } catch (AIServiceException e) {
            app.getAi().logFallback(e.getMessage());
            return new PrepAdvice(plan, plan.toAdviceText(), false, e.getMessage());
        }
    }

    /** Multiplies the crowd factors of every entry on the same day. */
    public static int combinedEffect(CalendarEntry[] entries) {
        double factor = 1.0;
        for (int i = 0; i < entries.length; i++) {
            factor *= (100 + entries[i].getEffect()) / 100.0;
        }
        int percent = (int) Math.round((factor - 1) * 100);
        return Math.max(CalendarEntry.MIN_EFFECT, Math.min(CalendarEntry.MAX_EFFECT, percent));
    }

    /**
     * Average portions of this dish thrown away per day it was listed in the last 28 days.
     * Returns {average, number of days it is based on}.
     */
    private static double[] typicalWaste(DataStore store, Vendor vendor, Dish dish, LocalDateTime now) {
        LocalDateTime since = now.minusDays(HISTORY_DAYS);
        FoodItem[] items = store.getItemsByVendor(vendor.getId());
        int days = 0;
        int wasted = 0;
        for (int i = 0; i < items.length; i++) {
            FoodItem item = items[i];
            boolean sameDish = item.getName().equalsIgnoreCase(dish.getName());
            boolean closedRecently = item.isExpired(now) && item.getExpiresAt().isAfter(since);
            if (sameDish && closedRecently && item.getStatus().equals(FoodItem.ACTIVE)) {
                days++;
                wasted += item.getQuantity() + store.sumPortionsForItem(item.getId(), Reservation.NO_SHOW);
            }
        }
        double average = days == 0 ? 0 : (double) wasted / days;
        return new double[] {Math.round(average * 10) / 10.0, days};
    }

    private static String buildPrompt(PrepPlan plan) {
        Vendor v = plan.getVendor();
        StringBuilder sb = new StringBuilder();
        sb.append("You help a university cafeteria stall at Universiti Malaya in Kuala Lumpur, Malaysia cook the ")
                .append("right amount of food, so less is thrown away. Stall: ").append(v.getStallName())
                .append(" at ").append(v.getLocation()).append(". Day: ").append(dayLabel(plan.getDay()))
                .append(".\nWhat is happening that day:");
        CalendarEntry[] entries = plan.getEntries();
        if (entries.length == 0) {
            sb.append(" nothing special, a normal day.");
        }
        for (int i = 0; i < entries.length; i++) {
            sb.append("\n- ").append(entries[i].getName()).append(" (").append(entries[i].getTypeLabel())
                    .append(", ").append(entries[i].describeEffect()).append(")");
        }
        sb.append("\nCombined: ").append(CalendarEntry.describeEffect(plan.getEffect())).append(".\nDishes:");
        Dish[] dishes = plan.getDishes();
        for (int i = 0; i < dishes.length; i++) {
            sb.append("\n- ").append(dishes[i].getName()).append(": usually cooks ")
                    .append(dishes[i].getUsualPortions()).append(", usually throws away ")
                    .append(plan.getTypicalWaste()[i]).append(", suggested to cook ").append(plan.getSuggested()[i]);
        }
        sb.append("\nWrite 2 to 4 short sentences of practical advice for the stall owner for that day, in plain ")
                .append("English. Mention the holiday or event by name if there is one. Use the suggested numbers ")
                .append("exactly as given. You may add one idea for using up leftovers. No headings, no lists.");
        return sb.toString();
    }

    /** "Friday 25 Dec 2026" without any locale classes. */
    public static String dayLabel(LocalDate day) {
        String weekday = day.getDayOfWeek().toString();
        weekday = weekday.charAt(0) + weekday.substring(1).toLowerCase();
        return weekday + " " + day.getDayOfMonth() + " " + MONTHS[day.getMonthValue() - 1] + " " + day.getYear();
    }
}
