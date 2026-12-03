package foodsaver;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * A cafeteria stall. Lists surplus food near closing time, manages stock and pickups,
 * can ask the AI for a discount, and plans how much to cook (dishes + PrepPlanner).
 *
 * In the web GUI stalls do not log in: whoever shares food picks the stall from a list,
 * and the browser that shared it manages it (FoodBoard). The console menu below still
 * logs in with the stall's PIN and uses the same FoodBoard rules.
 */
public class Vendor extends User {

    private final String stallName;
    private final String location;

    public Vendor(String id, String name, String pin, String stallName, String location) {
        super(id, name, pin);
        this.stallName = stallName;
        this.location = location;
    }

    @Override
    public String getRole() {
        return "VENDOR";
    }

    @Override
    protected int getMaxOption() {
        return 10;
    }

    @Override
    protected String extraFields() {
        return stallName + "|" + location;
    }

    @Override
    protected void writeExtraJson(JsonWriter json, FoodSaverApp app) {
        json.field("stallName", stallName);
        json.field("location", location);
    }

    // =========================== ACTIONS (console + GUI) ===========================

    /**
     * Lists surplus food from this stall. A cooked meal closes after 'hours'; packaged food at
     * 23:59 on 'bestBefore'. The shared rules are in FoodBoard (the web GUI uses them too).
     */
    public FoodItem addListing(FoodSaverApp app, boolean cooked, String name, double price, int quantity,
                               double weight, double hours, LocalDate bestBefore) throws InvalidInputException {
        return FoodBoard.share(app, cooked, name, price, quantity, weight, hours, bestBefore, getId(), stallName,
                location, FoodItem.NONE, FoodItem.NONE, getId());
    }

    /** Finds one of this stall's own listings (shared from the console or from the GUI as this stall). */
    public FoodItem findMyItem(FoodSaverApp app, String itemId) throws FoodSaverException {
        FoodItem item = app.getStore().findItem(itemId);
        if (!item.getVendorId().equals(getId())) {
            throw new InvalidInputException("That listing belongs to someone else.");
        }
        return item;
    }

    public FoodItem updateQuantity(FoodSaverApp app, String itemId, int quantity) throws FoodSaverException {
        return FoodBoard.updateQuantity(app, findMyItem(app, itemId), quantity);
    }

    /**
     * Removes a listing. Returns true if it was deleted from the array (never reserved),
     * false if it was kept as REMOVED for the reports.
     */
    public boolean removeListing(FoodSaverApp app, String itemId) throws FoodSaverException {
        return FoodBoard.remove(app, findMyItem(app, itemId));
    }

    /** Finds a reservation by pickup code and checks it is for this stall. */
    public Reservation findMyReservation(FoodSaverApp app, String code) throws FoodSaverException {
        Reservation reservation = app.getStore().findReservation(code);
        if (!reservation.getVendorId().equals(getId())) {
            throw new InvalidInputException("That reservation is for someone else's food.");
        }
        return reservation;
    }

    public Reservation confirmPickup(FoodSaverApp app, String code) throws FoodSaverException {
        return FoodBoard.confirmPickup(app, findMyReservation(app, code));
    }

    /** Marks a no-show and returns the student (who may now be blocked), or null if unknown. */
    public Student markNoShow(FoodSaverApp app, String code) throws FoodSaverException {
        return FoodBoard.markNoShow(app, findMyReservation(app, code));
    }

    public ImpactStats getImpact(FoodSaverApp app) {
        return ImpactStats.calculate(app.getStore(), ImpactStats.ALL_TIME, app.now(), getId(), null);
    }

    /** [AI] Suggest a discount. Falls back to the time-based rule if the AI is unavailable. */
    public DiscountAdvice suggestDiscount(FoodSaverApp app, String itemId) throws FoodSaverException {
        return FoodBoard.suggestDiscount(app, findMyItem(app, itemId));
    }

    /** Accepts a deeper discount (max 80%). The price never goes back up. */
    public FoodItem applyDiscount(FoodSaverApp app, String itemId, int percent) throws FoodSaverException {
        return FoodBoard.applyDiscount(app, findMyItem(app, itemId), percent);
    }

    // =========================== CONSOLE MENU ===========================

    @Override
    protected void printMenuOptions() {
        System.out.println(" 1. View my listings");
        System.out.println(" 2. List surplus food");
        System.out.println(" 3. Update quantity");
        System.out.println(" 4. Remove a listing");
        System.out.println(" 5. View reservations at my stall");
        System.out.println(" 6. Confirm pickup (enter student's code)");
        System.out.println(" 7. Mark a reservation as no-show");
        System.out.println(" 8. [AI] Suggest a discount for a listing");
        System.out.println(" 9. [AI] Plan ahead: how much to cook on a day");
        System.out.println("10. My usual dishes (for planning)");
    }

    @Override
    protected void handleOption(int choice, FoodSaverApp app) throws FoodSaverException {
        switch (choice) {
            case 1: app.printItems(app.getStore().getItemsByVendor(getId())); break;
            case 2: addListingFromMenu(app); break;
            case 3: updateQuantityFromMenu(app); break;
            case 4: removeListingFromMenu(app); break;
            case 5: viewReservations(app); break;
            case 6: confirmPickupFromMenu(app); break;
            case 7: markNoShowFromMenu(app); break;
            case 8: aiSuggestDiscount(app); break;
            case 9: planFromMenu(app); break;
            case 10: dishesFromMenu(app); break;
            default: System.out.println("  Invalid option.");
        }
    }

    private void addListingFromMenu(FoodSaverApp app) throws InvalidInputException {
        InputHelper in = app.getInput();
        System.out.println(" 1. Cooked meal (expires in hours)   2. Packaged food (best-before date)");
        int type = in.readInt("Type: ", 1, 2);
        String name = in.readNonEmpty("Food name: ");
        double price = in.readDouble("Normal price per portion (RM, 0 = free): ", 0, 100);
        int quantity = in.readInt("Portions left over: ", 1, 500);
        double weight = in.readDouble("Weight per portion in kg (e.g. 0.4 for a plate of rice): ", 0.05, 3);
        double hours = 0;
        LocalDate bestBefore = null;
        if (type == 1) {
            hours = in.readDouble("Pickup closes in how many hours? (0.5-12): ", 0.5, 12);
        } else {
            bestBefore = in.readDate("Best-before date (yyyy-mm-dd): ");
        }
        LocalDateTime now = app.now();
        FoodItem item = addListing(app, type == 1, name, price, quantity, weight, hours, bestBefore);
        if (item.isFree()) {
            System.out.println("  Listed " + item.getId() + ": " + name + ", free for anyone who reserves it.");
        } else {
            System.out.println("  Listed " + item.getId() + ": " + name + ", now "
                    + FoodSaverApp.money(item.getCurrentPrice(now)) + " (" + item.getDiscountPercent(now)
                    + "% off, gets cheaper closer to expiry).");
        }
    }

    private FoodItem chooseMyItem(FoodSaverApp app) throws FoodSaverException {
        FoodItem[] mine = app.getStore().getItemsByVendor(getId());
        if (mine.length == 0) {
            throw new InvalidInputException("You have no listings yet. Use option 2.");
        }
        app.printItems(mine);
        return findMyItem(app, app.getInput().readNonEmpty("Food ID: "));
    }

    private void updateQuantityFromMenu(FoodSaverApp app) throws FoodSaverException {
        FoodItem item = chooseMyItem(app);
        if (!item.getStatus().equals(FoodItem.ACTIVE) || item.isExpired(app.now())) {
            throw new InvalidInputException("Only active, unexpired listings can be changed.");
        }
        int quantity = app.getInput().readInt("New number of portions left (0-500): ", 0, 500);
        updateQuantity(app, item.getId(), quantity);
        System.out.println("  " + item.getName() + " now has " + quantity + " portion(s).");
    }

    private void removeListingFromMenu(FoodSaverApp app) throws FoodSaverException {
        FoodItem item = chooseMyItem(app);
        FoodBoard.checkCanRemove(app, item);
        if (!app.getInput().readYesNo("Remove '" + item.getName() + "'? (y/n): ")) {
            System.out.println("  Cancelled.");
            return;
        }
        if (removeListing(app, item.getId())) {
            System.out.println("  Deleted " + item.getId() + ".");
        } else {
            System.out.println("  Removed " + item.getId() + " (kept in history for reports).");
        }
    }

    private void viewReservations(FoodSaverApp app) {
        Reservation[] list = app.getStore().getReservationsByVendor(getId());
        if (list.length == 0) {
            System.out.println("  No reservations yet.");
            return;
        }
        app.printReservations(list);
    }

    private void confirmPickupFromMenu(FoodSaverApp app) throws FoodSaverException {
        Reservation reservation = confirmPickup(app, app.getInput().readNonEmpty("Pickup code (reservation ID): "));
        System.out.println("  Collected: " + reservation.getQuantity() + " portion(s) for "
                + app.getStore().getUserName(reservation.getStudentId()) + ", "
                + FoodSaverApp.money(reservation.getTotal()) + ". Food saved!");
    }

    private void markNoShowFromMenu(FoodSaverApp app) throws FoodSaverException {
        String code = app.getInput().readNonEmpty("Pickup code (reservation ID): ");
        Student student = markNoShow(app, code);
        if (student != null && student.isBlocked()) {
            System.out.println("  " + student.getName() + " reached " + Student.NO_SHOW_LIMIT
                    + " no-shows and is now blocked from reserving.");
        }
        System.out.println("  Marked " + code.toUpperCase() + " as no-show.");
    }

    private void planFromMenu(FoodSaverApp app) throws FoodSaverException {
        LocalDate today = app.now().toLocalDate();
        CalendarEntry[] soon = app.getStore().getCalendarBetween(this, today, today.plusDays(13));
        System.out.println("  Coming up in the next two weeks:");
        if (soon.length == 0) {
            System.out.println("    nothing special");
        }
        for (int i = 0; i < soon.length; i++) {
            System.out.println("    " + soon[i].getStart() + " to " + soon[i].getEnd() + "  " + soon[i].getName()
                    + " (" + soon[i].describeEffect() + ")");
        }
        String text = app.getInput().readLine("Day to plan (YYYY-MM-DD, Enter for today): ");
        LocalDate day = today;
        if (!text.isEmpty()) {
            try {
                day = LocalDate.parse(text);
            } catch (java.time.format.DateTimeParseException e) {
                throw new InvalidInputException("Day must be a date like " + today + ".");
            }
        }
        PrepAdvice advice = askPrepAdvice(app, day);
        PrepPlan plan = advice.getPlan();
        if (!advice.isFromAI()) {
            app.showFallbackMessage(advice.getFallbackReason());
        }
        System.out.println();
        System.out.println("  " + advice.getSummary());
        System.out.printf("  %-24s %8s %10s %8s%n", "Dish", "Usually", "Left over", "Cook");
        for (int i = 0; i < plan.getDishes().length; i++) {
            System.out.printf("  %-24s %8d %10.1f %8d%n", FoodSaverApp.shorten(plan.getDishes()[i].getName(), 24),
                    plan.getDishes()[i].getUsualPortions(), plan.getTypicalWaste()[i], plan.getSuggested()[i]);
        }
        System.out.println();
        System.out.println("  " + advice.getText());
    }

    private void dishesFromMenu(FoodSaverApp app) throws FoodSaverException {
        Dish[] dishes = app.getStore().getDishesByVendor(getId());
        for (int i = 0; i < dishes.length; i++) {
            System.out.printf("  %-5s %-24s %-9s usually %d%n", dishes[i].getId(),
                    FoodSaverApp.shorten(dishes[i].getName(), 24), dishes[i].getType(), dishes[i].getUsualPortions());
        }
        InputHelper in = app.getInput();
        System.out.println(" 1. Add a dish   2. Change usual portions   3. Remove a dish   0. Back");
        int choice = in.readInt("Choice: ", 0, 3);
        if (choice == 1) {
            String name = in.readNonEmpty("Dish name: ");
            String type = in.readInt("1. Cooked  2. Packaged: ", 1, 2) == 1 ? "COOKED" : "PACKAGED";
            Dish dish = addDish(app, name, type, in.readInt("Usual portions a day: ", 1, Dish.MAX_PORTIONS));
            System.out.println("  Added " + dish.getId() + " " + dish.getName() + ".");
        } else if (choice == 2) {
            Dish dish = updateDish(app, in.readNonEmpty("Dish ID: "),
                    in.readInt("New usual portions: ", 1, Dish.MAX_PORTIONS));
            System.out.println("  " + dish.getName() + ": usually " + dish.getUsualPortions() + ".");
        } else if (choice == 3) {
            removeDish(app, in.readNonEmpty("Dish ID: "));
            System.out.println("  Removed.");
        }
    }

    private void aiSuggestDiscount(FoodSaverApp app) throws FoodSaverException {
        FoodItem item = chooseMyItem(app);
        DiscountAdvice advice = suggestDiscount(app, item.getId());
        if (!advice.isFromAI()) {
            app.showFallbackMessage(advice.getFallbackReason());
        }
        System.out.println();
        System.out.println("  " + advice.getSummary());
        System.out.println("  Reason: " + advice.getReason());
        if (!advice.isDeeper()) {
            System.out.println("  This is not deeper than the current " + advice.getCurrentDiscount()
                    + "%, so nothing changes.");
            return;
        }
        if (app.getInput().readYesNo("Apply this discount? (y/n): ")) {
            applyDiscount(app, item.getId(), advice.getSuggested());
            System.out.println("  Applied. " + item.getName() + " now costs "
                    + FoodSaverApp.money(item.getCurrentPrice(app.now())) + ".");
        }
    }

    // ===================== waste prevention: dishes and the prep planner =====================

    /** Adds a dish the stall cooks most days, with how many portions it usually makes. */
    public Dish addDish(FoodSaverApp app, String name, String type, int usualPortions) throws InvalidInputException {
        name = InputHelper.clean(name == null ? "" : name);
        if (name.isEmpty()) {
            throw new InvalidInputException("Please enter the dish's name.");
        }
        type = type == null ? "" : type.trim().toUpperCase();
        DataStore store = app.getStore();
        Dish dish = new Dish(store.nextDishId(), getId(), name, type, usualPortions);
        store.addDish(dish);
        app.save();
        return dish;
    }

    public Dish updateDish(FoodSaverApp app, String dishId, int usualPortions) throws FoodSaverException {
        Dish dish = findMyDish(app, dishId);
        dish.setUsualPortions(usualPortions);
        app.save();
        return dish;
    }

    public void removeDish(FoodSaverApp app, String dishId) throws FoodSaverException {
        Dish dish = findMyDish(app, dishId);
        app.getStore().deleteDish(dish.getId());
        app.save();
    }

    /** How much to cook on a day from today up to two weeks ahead. */
    public PrepPlan planDay(FoodSaverApp app, LocalDate day) throws InvalidInputException {
        checkPlanDay(app, day);
        return PrepPlanner.plan(app, this, day);
    }

    /** [AI] The same plan, explained by the AI (or the offline text when the AI is unavailable). */
    public PrepAdvice askPrepAdvice(FoodSaverApp app, LocalDate day) throws InvalidInputException {
        checkPlanDay(app, day);
        return PrepPlanner.advise(app, this, day);
    }

    private void checkPlanDay(FoodSaverApp app, LocalDate day) throws InvalidInputException {
        LocalDate today = app.now().toLocalDate();
        if (day.isBefore(today)) {
            throw new InvalidInputException("You can only plan from today onwards, not " + day + ".");
        }
        if (day.isAfter(today.plusDays(PrepPlanner.PLAN_AHEAD_DAYS - 1))) {
            throw new InvalidInputException("You can plan up to " + PrepPlanner.PLAN_AHEAD_DAYS
                    + " days ahead (until " + today.plusDays(PrepPlanner.PLAN_AHEAD_DAYS - 1) + ").");
        }
    }

    private Dish findMyDish(FoodSaverApp app, String dishId) throws NotFoundException {
        Dish dish = app.getStore().findDish(dishId == null ? "" : dishId.trim());
        if (!dish.getVendorId().equals(getId())) {
            throw new NotFoundException("No dish " + dish.getId() + " at your stall.");
        }
        return dish;
    }

    public String getStallName() { return stallName; }
    public String getLocation() { return location; }

    public String getStallLabel() {
        return stallName + " @ " + location;
    }
}
