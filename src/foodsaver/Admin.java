package foodsaver;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Campus sustainability admin: registers vendors, oversees listings and
 * students, and produces impact / waste reports.
 *
 * The rules live in the public action methods, which both the console menu
 * below and the web GUI (ApiHandler) call.
 */
public class Admin extends User {

    public Admin(String id, String name, String pin) {
        super(id, name, pin);
    }

    @Override
    public String getRole() {
        return "ADMIN";
    }

    @Override
    protected int getMaxOption() {
        return 9;
    }

    @Override
    protected String extraFields() {
        return "-|-";
    }

    @Override
    protected void writeExtraJson(JsonWriter json, FoodSaverApp app) {
        json.field("vendors", app.getStore().getVendors().length);
        json.field("students", app.getStore().getStudents().length);
    }

    // =========================== ACTIONS (console + GUI) ===========================

    public Vendor registerVendor(FoodSaverApp app, String name, String stall, String location, String pin)
            throws InvalidInputException {
        name = InputHelper.clean(name == null ? "" : name);
        stall = InputHelper.clean(stall == null ? "" : stall);
        location = InputHelper.clean(location == null ? "" : location);
        pin = pin == null ? "" : pin.trim();
        if (name.isEmpty() || stall.isEmpty() || location.isEmpty()) {
            throw new InvalidInputException("Owner name, stall name and location are all needed.");
        }
        if (stall.length() > FoodBoard.MAX_NAME || location.length() > FoodBoard.MAX_PLACE) {
            throw new InvalidInputException("Stall names can be at most " + FoodBoard.MAX_NAME
                    + " characters and locations at most " + FoodBoard.MAX_PLACE + ".");
        }
        if (!pin.matches("\\d{4}")) {
            throw new InvalidInputException("PIN must be exactly 4 digits.");
        }
        Vendor vendor = new Vendor(app.getStore().nextUserId("V"), name, pin, stall, location);
        app.getStore().addUser(vendor);
        app.save();
        return vendor;
    }

    // ===================== campus calendar =====================

    /**
     * Adds a public holiday, UM semester period or campus event. When no effect is given,
     * each type uses its own default (getDefaultEffect is overridden per subclass).
     */
    public CalendarEntry addCalendarEntry(FoodSaverApp app, String type, String name, LocalDate start,
                                          LocalDate end, String place, Integer effect) throws InvalidInputException {
        type = type == null ? "" : type.trim().toUpperCase();
        name = InputHelper.clean(name == null ? "" : name);
        place = InputHelper.clean(place == null ? "" : place);
        DataStore store = app.getStore();
        int crowd = effect != null ? effect
                : CalendarEntry.create(type, "-", name, start, end, place, 0, "").getDefaultEffect();
        CalendarEntry entry = CalendarEntry.create(type, store.nextCalendarId(), name, start, end, place, crowd,
                "Added by " + getName());
        store.addCalendarEntry(entry);
        app.save();
        return entry;
    }

    public CalendarEntry removeCalendarEntry(FoodSaverApp app, String entryId) throws NotFoundException {
        CalendarEntry removed = app.getStore().deleteCalendarEntry(entryId == null ? "" : entryId.trim());
        app.save();
        return removed;
    }

    /** Replaces everything in data/ with fresh sample data (for demos and for the marker). */
    public String resetToSampleData(FoodSaverApp app) {
        return app.resetToSampleData();
    }

    public Student unblockStudent(FoodSaverApp app, String studentId) throws FoodSaverException {
        Student student = app.getStore().findStudent(studentId == null ? "" : studentId.trim());
        if (student == null) {
            throw new NotFoundException("student", studentId);
        }
        student.resetNoShows();
        app.save();
        return student;
    }

    /** [AI] Waste report for the last 'days' days, saved to reports/. Template text if the AI is unavailable. */
    public WasteReport generateWasteReport(FoodSaverApp app, int days) throws InvalidInputException {
        if (days < 1 || days > 365) {
            throw new InvalidInputException("Report period must be 1 to 365 days.");
        }
        LocalDateTime now = app.now();
        LocalDateTime since = now.minusDays(days);
        ReportGenerator reports = app.getReports();
        ImpactStats stats = ImpactStats.calculate(app.getStore(), since, now, null, null);
        String body = reports.buildImpactText(stats) + "\n" + reports.buildVendorTable(app.getStore(), since, now);

        String prompt = "You write short sustainability updates for a Malaysian university's campus sustainability "
                + "office about a food-rescue app that sells cafeteria leftovers to students at a discount. Using ONLY "
                + "the numbers below (period: last " + days + " days), write a report of under 180 words: a one-line "
                + "headline, 3 highlights, and 2 practical suggestions to reduce waste further (for example, for the "
                + "stall with the most wasted portions). Link the result to UN SDG 12.3. Plain text, no markdown.\n\n"
                + body;
        String narrative;
        String source;
        boolean fromAI;
        String fallbackReason = null;
        try {
            narrative = app.getAi().ask(prompt);
            source = "AI-written from the figures above";
            fromAI = true;
        } catch (AIServiceException e) {
            app.getAi().logFallback(e.getMessage());
            narrative = reports.buildFallbackNarrative(stats, days);
            source = "template, AI unavailable";
            fromAI = false;
            fallbackReason = e.getMessage();
        }
        String report = reports.buildFullReport("Food Waste Report - last " + days + " day(s)", body, narrative,
                source, now);
        String path = reports.saveReport("waste_report", report);
        return new WasteReport(days, stats, narrative, report, path, fromAI, fallbackReason);
    }

    // =========================== CONSOLE MENU ===========================

    @Override
    protected void printMenuOptions() {
        System.out.println(" 1. View vendors");
        System.out.println(" 2. Register a new vendor");
        System.out.println(" 3. View all listings");
        System.out.println(" 4. View students and no-shows");
        System.out.println(" 5. Impact summary");
        System.out.println(" 6. [AI] Generate waste report (saved to reports/)");
        System.out.println(" 7. Unblock a student");
        System.out.println(" 8. Campus calendar (holidays, semester dates, events)");
        System.out.println(" 9. Reset to sample data");
    }

    @Override
    protected void handleOption(int choice, FoodSaverApp app) throws FoodSaverException {
        switch (choice) {
            case 1: viewVendors(app); break;
            case 2: registerVendorFromMenu(app); break;
            case 3: app.printItems(app.getStore().getAllItems()); break;
            case 4: viewStudents(app); break;
            case 5: impactSummary(app); break;
            case 6: aiWasteReport(app); break;
            case 7: unblockFromMenu(app); break;
            case 8: calendarFromMenu(app); break;
            case 9: resetFromMenu(app); break;
            default: System.out.println("  Invalid option.");
        }
    }

    private void viewVendors(FoodSaverApp app) {
        Vendor[] vendors = app.getStore().getVendors();
        System.out.printf("  %-5s %-20s %-24s %s%n", "ID", "Owner", "Stall", "Location");
        for (int i = 0; i < vendors.length; i++) {
            System.out.printf("  %-5s %-20s %-24s %s%n", vendors[i].getId(),
                    FoodSaverApp.shorten(vendors[i].getName(), 20),
                    FoodSaverApp.shorten(vendors[i].getStallName(), 24), vendors[i].getLocation());
        }
    }

    private void registerVendorFromMenu(FoodSaverApp app) throws InvalidInputException {
        InputHelper in = app.getInput();
        String name = in.readNonEmpty("Owner name: ");
        String stall = in.readNonEmpty("Stall name: ");
        String location = in.readNonEmpty("Location (e.g. KK12 Cafeteria): ");
        String pin = in.readNonEmpty("4-digit PIN for the vendor: ");
        Vendor vendor = registerVendor(app, name, stall, location, pin);
        System.out.println("  Registered vendor " + vendor.getId() + " (" + vendor.getStallLabel() + ").");
    }

    private void viewStudents(FoodSaverApp app) {
        Student[] students = app.getStore().getStudents();
        System.out.printf("  %-5s %-22s %8s %8s %s%n", "ID", "Name", "Pending", "NoShows", "Status");
        for (int i = 0; i < students.length; i++) {
            Student s = students[i];
            System.out.printf("  %-5s %-22s %8d %8d %s%n", s.getId(), FoodSaverApp.shorten(s.getName(), 22),
                    app.getStore().countPendingForStudent(s.getId()), s.getNoShowCount(),
                    s.isBlocked() ? "BLOCKED" : "ok");
        }
    }

    private void impactSummary(FoodSaverApp app) {
        int days = app.getInput().readInt("Report on the last how many days? (1-365): ", 1, 365);
        LocalDateTime now = app.now();
        ImpactStats stats = ImpactStats.calculate(app.getStore(), now.minusDays(days), now, null, null);
        System.out.println();
        System.out.println("  Campus impact, last " + days + " day(s)");
        System.out.print(app.getReports().buildImpactText(stats));
        System.out.println();
        System.out.print(app.getReports().buildVendorTable(app.getStore(), now.minusDays(days), now));
    }

    private void aiWasteReport(FoodSaverApp app) throws InvalidInputException {
        int days = app.getInput().readInt("Report on the last how many days? (1-365, 7 = weekly): ", 1, 365);
        System.out.println("  Asking the AI to write the report...");
        WasteReport report = generateWasteReport(app, days);
        if (!report.isFromAI()) {
            app.showFallbackMessage(report.getFallbackReason());
        }
        System.out.println();
        System.out.println(report.getFullText());
        if (report.getSavedPath() != null) {
            System.out.println("  Report saved to " + report.getSavedPath());
        }
    }

    private void calendarFromMenu(FoodSaverApp app) throws FoodSaverException {
        DataStore store = app.getStore();
        LocalDate today = app.now().toLocalDate();
        System.out.printf("  %-5s %-8s %-10s %-10s %6s  %s%n", "ID", "Type", "From", "To", "Effect", "Name (place)");
        for (int i = 0; i < store.getCalendarCount(); i++) {
            CalendarEntry e = store.getCalendarEntry(i);
            if (e.isCurrentOrUpcoming(today)) {
                System.out.printf("  %-5s %-8s %-10s %-10s %5d%%  %s (%s)%n", e.getId(), e.getType(), e.getStart(),
                        e.getEnd(), e.getEffect(), e.getName(), e.getPlace());
            }
        }
        InputHelper in = app.getInput();
        System.out.println(" 1. Add an entry   2. Remove an entry   0. Back");
        int choice = in.readInt("Choice: ", 0, 2);
        if (choice == 1) {
            System.out.println(" 1. Public holiday   2. UM semester period   3. Campus event");
            int t = in.readInt("Type: ", 1, 3);
            String type = t == 1 ? "HOLIDAY" : t == 2 ? "TERM" : "EVENT";
            String name = in.readNonEmpty("Name: ");
            LocalDate start = in.readDate("Start date (YYYY-MM-DD): ");
            LocalDate end = in.readDate("End date (YYYY-MM-DD, same as start for one day): ");
            String place = t == 3 ? in.readLine("Place (e.g. FSKTM, Enter = whole campus): ") : "";
            String effect = in.readLine("Crowd effect in % (e.g. -40 or 25, Enter = usual): ");
            Integer crowd = null;
            if (!effect.isEmpty()) {
                try {
                    crowd = Integer.valueOf(Integer.parseInt(effect.replace("%", "").replace("+", "").trim()));
                } catch (NumberFormatException e) {
                    throw new InvalidInputException("Crowd effect must be a whole number like -40 or 25.");
                }
            }
            CalendarEntry added = addCalendarEntry(app, type, name, start, end, place, crowd);
            System.out.println("  Added " + added.getId() + ": " + added.getName() + " (" + added.describeEffect()
                    + ").");
        } else if (choice == 2) {
            CalendarEntry removed = removeCalendarEntry(app, in.readNonEmpty("Entry ID: "));
            System.out.println("  Removed " + removed.getName() + ".");
        }
    }

    private void resetFromMenu(FoodSaverApp app) {
        if (app.getInput().readYesNo("Delete everything in data/ and load fresh sample data? (y/n): ")) {
            System.out.println("  " + resetToSampleData(app));
        }
    }

    private void unblockFromMenu(FoodSaverApp app) throws FoodSaverException {
        viewStudents(app);
        Student student = unblockStudent(app, app.getInput().readNonEmpty("Student ID to unblock: "));
        System.out.println("  " + student.getName() + "'s no-shows were reset. They can reserve again.");
    }
}
