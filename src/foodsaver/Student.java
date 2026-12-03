package foodsaver;

import java.time.LocalDateTime;

/**
 * A student who browses discounted surplus food, reserves portions and
 * collects them. Three no-shows block new reservations until an admin unblocks.
 *
 * In the web GUI nobody logs in: the first time a browser reserves food, the backend
 * creates a Student for that browser's private device key (FoodSaverApp.studentForDevice),
 * with no PIN. The sample students S001-S003 still have PINs for the console menu.
 *
 * The rules live in the public action methods (reserve, cancel, suggestMeal...),
 * which both the console menu below and the web GUI (ApiHandler) call.
 */
public class Student extends User {

    public static final int MAX_PENDING = 3;
    public static final int MAX_PORTIONS = 5;
    public static final int NO_SHOW_LIMIT = 3;

    private int noShowCount;
    private final String deviceKey; // the browser this student uses in the GUI, or "-"

    public Student(String id, String name, String pin, int noShowCount) {
        this(id, name, pin, noShowCount, "-");
    }

    public Student(String id, String name, String pin, int noShowCount, String deviceKey) {
        super(id, name, pin);
        this.noShowCount = noShowCount;
        this.deviceKey = deviceKey == null || deviceKey.isEmpty() ? "-" : deviceKey;
    }

    @Override
    public String getRole() {
        return "STUDENT";
    }

    @Override
    protected int getMaxOption() {
        return 8;
    }

    @Override
    protected String extraFields() {
        return noShowCount + "|" + deviceKey;
    }

    @Override
    protected void writeExtraJson(JsonWriter json, FoodSaverApp app) {
        json.field("noShows", noShowCount);
        json.field("noShowLimit", NO_SHOW_LIMIT);
        json.field("blocked", isBlocked());
        json.field("pending", app.getStore().countPendingForStudent(getId()));
        json.field("maxPending", MAX_PENDING);
        json.field("maxPortions", MAX_PORTIONS);
    }

    // =========================== ACTIONS (console + GUI) ===========================

    /** Throws if this student may not make another reservation right now. */
    public void checkCanReserve(DataStore store) throws InvalidInputException {
        if (isBlocked()) {
            throw new InvalidInputException("You have " + noShowCount + " no-shows and are blocked from "
                    + "reserving. Please contact the admin.");
        }
        if (store.countPendingForStudent(getId()) >= MAX_PENDING) {
            throw new InvalidInputException("You already have " + MAX_PENDING
                    + " pending reservations. Collect or cancel one first.");
        }
    }

    /** Reserves portions of one item. The price is locked at today's discount. */
    public Reservation reserve(FoodSaverApp app, String itemId, int portions) throws FoodSaverException {
        DataStore store = app.getStore();
        LocalDateTime now = app.now();
        checkCanReserve(store);
        if (portions < 1 || portions > MAX_PORTIONS) {
            throw new InvalidInputException("You can reserve 1 to " + MAX_PORTIONS + " portions at a time.");
        }
        FoodItem item = store.findItem(itemId);   // may throw NotFoundException
        if (!deviceKey.equals("-") && item.isOwnedBy(deviceKey)) {
            throw new InvalidInputException("You shared " + item.getName() + " yourself, so you can't reserve it.");
        }

        double price = item.getCurrentPrice(now); // lock the price before stock changes
        item.reserve(portions, now);              // may throw InsufficientStockException
        Reservation reservation = new Reservation(store.nextReservationId(), item.getId(), getId(),
                item.getVendorId(), portions, price, item.getOriginalPrice(), now, Reservation.RESERVED);
        try {
            store.addReservation(reservation);
        } catch (InvalidInputException e) {
            item.restock(portions); // undo if storage is full
            throw e;
        }
        app.save();
        return reservation;
    }

    /** Cancels one of this student's pending reservations and gives the portions back. */
    public Reservation cancel(FoodSaverApp app, String code) throws FoodSaverException {
        DataStore store = app.getStore();
        Reservation reservation = store.findReservation(code);
        if (!reservation.getStudentId().equals(getId())) {
            throw new InvalidInputException("That reservation is not yours.");
        }
        reservation.cancel();
        FoodItem item = store.findItemOrNull(reservation.getItemId());
        if (item != null && item.getStatus().equals(FoodItem.ACTIVE) && !item.isExpired(app.now())) {
            item.restock(reservation.getQuantity()); // give the portions back to other students
        }
        app.save();
        return reservation;
    }

    public ImpactStats getImpact(FoodSaverApp app) {
        return ImpactStats.calculate(app.getStore(), ImpactStats.ALL_TIME, app.now(), null, getId());
    }

    /**
     * [AI] Best meal for a budget. Uses the AI, or the cheapest-first combination if it is unavailable.
     * Static: in the GUI anyone can ask, before they have reserved anything.
     */
    public static MealPlan suggestMeal(FoodSaverApp app, double budget) throws InvalidInputException {
        if (budget < 1 || budget > 100) {
            throw new InvalidInputException("Budget must be between RM1 and RM100.");
        }
        LocalDateTime now = app.now();
        FoodItem[] affordable = app.getStore().search("", budget, now);
        if (affordable.length == 0) {
            return new MealPlan(budget, new FoodItem[0], 0, null, false, null);
        }

        String menu = "";
        for (int i = 0; i < affordable.length && i < 20; i++) {
            FoodItem f = affordable[i];
            menu += "- " + f.getId() + ": " + f.getName() + " (" + f.getType() + "), "
                    + (f.isFree() ? "FREE" : FoodSaverApp.money(f.getCurrentPrice(now))) + ", " + f.getQuantity()
                    + " left, from " + f.getSharedBy() + " at " + f.getPlace() + "\n";
        }
        String prompt = "You help university students in Malaysia eat well on a tight budget using discounted "
                + "surplus food. Budget: " + FoodSaverApp.money(budget) + ". Choose the best combination from ONLY "
                + "this list, aiming for a filling, balanced meal and staying within budget. Give the item IDs, the "
                + "total price and one short reason. Max 80 words.\nAvailable food:\n" + menu;
        try {
            String reply = app.getAi().ask(prompt);
            FoodItem[] picks = itemsMentioned(reply, affordable);
            return new MealPlan(budget, picks, totalOf(picks, now), reply, true, null);
        } catch (AIServiceException e) {
            app.getAi().logFallback(e.getMessage());
            FoodItem[] picks = greedyCombo(affordable, budget, now);
            return new MealPlan(budget, picks, totalOf(picks, now), null, false, e.getMessage());
        }
    }

    /** The items whose IDs appear in the AI's reply (so the GUI can offer to reserve them). */
    private static FoodItem[] itemsMentioned(String reply, FoodItem[] list) {
        String text = reply.toUpperCase();
        int count = 0;
        for (int i = 0; i < list.length; i++) {
            if (text.indexOf(list[i].getId().toUpperCase()) >= 0) {
                count++;
            }
        }
        FoodItem[] result = new FoodItem[count];
        int index = 0;
        for (int i = 0; i < list.length; i++) {
            if (text.indexOf(list[i].getId().toUpperCase()) >= 0) {
                result[index] = list[i];
                index++;
            }
        }
        return result;
    }

    /** Offline fallback: one portion of each cheapest item while the budget allows. */
    private static FoodItem[] greedyCombo(FoodItem[] cheapestFirst, double budget, LocalDateTime now) {
        FoodItem[] chosen = new FoodItem[cheapestFirst.length];
        int count = 0;
        double left = budget;
        for (int i = 0; i < cheapestFirst.length; i++) {
            double price = cheapestFirst[i].getCurrentPrice(now);
            if (price <= left) {
                chosen[count] = cheapestFirst[i];
                count++;
                left -= price;
            }
        }
        FoodItem[] result = new FoodItem[count];
        for (int i = 0; i < count; i++) {
            result[i] = chosen[i];
        }
        return result;
    }

    private static double totalOf(FoodItem[] items, LocalDateTime now) {
        double total = 0;
        for (int i = 0; i < items.length; i++) {
            total += items[i].getCurrentPrice(now);
        }
        return total;
    }

    // =========================== CONSOLE MENU ===========================

    @Override
    protected void printMenuOptions() {
        System.out.println(" 1. Browse available food (cheapest first)");
        System.out.println(" 2. Search by food, stall or location");
        System.out.println(" 3. Show food within my budget");
        System.out.println(" 4. Reserve food");
        System.out.println(" 5. My reservations");
        System.out.println(" 6. Cancel a reservation");
        System.out.println(" 7. My impact (food saved, CO2, money)");
        System.out.println(" 8. [AI] Best meal for my budget");
    }

    @Override
    protected void handleOption(int choice, FoodSaverApp app) throws FoodSaverException {
        switch (choice) {
            case 1: app.printItems(app.getStore().getAvailableItems(app.now())); break;
            case 2: search(app); break;
            case 3: budgetFilter(app); break;
            case 4: reserveFromMenu(app); break;
            case 5: viewReservations(app); break;
            case 6: cancelFromMenu(app); break;
            case 7: viewImpact(app); break;
            case 8: aiBudgetMeal(app); break;
            default: System.out.println("  Invalid option.");
        }
    }

    private void search(FoodSaverApp app) {
        String keyword = app.getInput().readNonEmpty("Keyword (e.g. nasi, bakery, KK12): ");
        FoodItem[] found = app.getStore().search(keyword, Double.MAX_VALUE, app.now());
        System.out.println("  " + found.length + " result(s) for '" + keyword + "':");
        app.printItems(found);
    }

    private void budgetFilter(FoodSaverApp app) {
        double budget = app.getInput().readDouble("Max price per portion (RM): ", 0.5, 100);
        app.printItems(app.getStore().search("", budget, app.now()));
    }

    private void reserveFromMenu(FoodSaverApp app) throws FoodSaverException {
        DataStore store = app.getStore();
        checkCanReserve(store);
        FoodItem[] available = store.getAvailableItems(app.now());
        if (available.length == 0) {
            System.out.println("  No food is available right now. Check back near closing time!");
            return;
        }
        app.printItems(available);
        String itemId = app.getInput().readNonEmpty("Food ID: ");
        int portions = app.getInput().readInt("Portions (1-" + MAX_PORTIONS + "): ", 1, MAX_PORTIONS);
        Reservation reservation = reserve(app, itemId, portions);

        FoodItem item = store.findItem(reservation.getItemId());
        System.out.println();
        System.out.println("  Reserved! Pickup code: " + reservation.getId());
        System.out.printf("  %d x %s = %s (you save %s)%n", portions, item.getName(),
                FoodSaverApp.money(reservation.getTotal()), FoodSaverApp.money(reservation.getSavings()));
        System.out.println("  Collect from " + item.getSharedBy() + " at " + item.getPlace()
                + " before " + FoodSaverApp.formatTime(item.getExpiresAt()));
        System.out.println("  Tip: " + item.getHandlingTip());
    }

    private void viewReservations(FoodSaverApp app) {
        Reservation[] mine = app.getStore().getReservationsByStudent(getId());
        if (mine.length == 0) {
            System.out.println("  You have no reservations yet.");
            return;
        }
        app.printReservations(mine);
    }

    private void cancelFromMenu(FoodSaverApp app) throws FoodSaverException {
        app.printReservations(app.getStore().getReservationsByStudent(getId()));
        Reservation reservation = cancel(app, app.getInput().readNonEmpty("Reservation ID to cancel: "));
        System.out.println("  Cancelled " + reservation.getId() + ". Thanks for letting someone else have it!");
    }

    private void viewImpact(FoodSaverApp app) {
        ImpactStats stats = getImpact(app);
        System.out.println();
        System.out.println("  Your FoodSaver impact");
        System.out.println("  Meals saved from the bin : " + stats.getPortionsSaved());
        System.out.printf("  Food saved               : %.2f kg%n", stats.getKgSaved());
        System.out.printf("  CO2 avoided              : %.2f kg%n", stats.getCo2Avoided());
        System.out.println("  Money saved              : " + FoodSaverApp.money(stats.getMoneySaved()));
        System.out.println("  Pending pickups          : " + stats.getPortionsPending());
        System.out.println("  No-shows                 : " + noShowCount + " (limit " + NO_SHOW_LIMIT + ")");
    }

    private void aiBudgetMeal(FoodSaverApp app) throws InvalidInputException {
        LocalDateTime now = app.now();
        double budget = app.getInput().readDouble("Your budget for this meal (RM): ", 1, 100);
        MealPlan plan = suggestMeal(app, budget);
        if (plan.getPicks().length == 0 && plan.getFallbackReason() == null && plan.getAiText() == null) {
            System.out.println("  " + plan.getSummary());
            return;
        }
        if (plan.isFromAI()) {
            System.out.println("\n--- AI meal suggestion ---");
            System.out.println(plan.getAiText());
        } else {
            app.showFallbackMessage(plan.getFallbackReason());
            System.out.println("\n--- Cheapest combination within " + FoodSaverApp.money(budget) + " ---");
            FoodItem[] picks = plan.getPicks();
            for (int i = 0; i < picks.length; i++) {
                System.out.println("  " + picks[i].getId() + "  " + picks[i].getName()
                        + "  " + FoodSaverApp.money(picks[i].getCurrentPrice(now)));
            }
            System.out.println("  Total " + FoodSaverApp.money(plan.getTotal()) + ", "
                    + FoodSaverApp.money(budget - plan.getTotal()) + " left over.");
        }
        System.out.println("  Reserve with option 4.");
    }

    // =========================== NO-SHOW RULES ===========================

    public boolean isBlocked() {
        return noShowCount >= NO_SHOW_LIMIT;
    }

    public void addNoShow() {
        noShowCount++;
    }

    public void resetNoShows() {
        noShowCount = 0;
    }

    public int getNoShowCount() {
        return noShowCount;
    }

    public String getDeviceKey() {
        return deviceKey;
    }

    /** Updates the name the person sharing the food sees. */
    public void rename(String newName) {
        setName(newName);
    }
}
