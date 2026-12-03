package foodsaver;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Scanner;

/**
 * Wires everything together: data, files, input, AI and reports.
 * Runs the main menu and hands control to the logged-in user's role menu.
 */
public class FoodSaverApp {

    private static final DateTimeFormatter SHOW_TIME = DateTimeFormatter.ofPattern("dd MMM HH:mm");

    private final DataStore store = new DataStore();
    private final FileManager files = new FileManager("data");
    private final InputHelper input = new InputHelper(new Scanner(System.in));
    private final AIHelper ai = new AIHelper("config.txt", "ai_log.txt");
    private final ReportGenerator reports = new ReportGenerator("reports");
    private final PhotoStore photos = new PhotoStore("data/photos", "web/food");

    private boolean loadedFromFiles;
    private String loadMessage = "";
    private LocalDateTime startedAt;

    /**
     * Loads data/ if it exists, otherwise creates the sample data and saves it.
     * Used by both the console and the web GUI. Returns a one-line message.
     */
    public String loadData() {
        startedAt = now();
        store.clear();
        if (files.hasSavedData()) {
            files.loadAll(store);
            loadedFromFiles = true;
            loadMessage = "Loaded " + store.getUserCount() + " users, " + store.getItemCount() + " listings, "
                    + store.getReservationCount() + " reservations, " + store.getCalendarCount()
                    + " calendar entries and " + store.getDishCount() + " dishes from data/.";
            // data folders saved by an older version have no calendar or dishes yet
            boolean added = false;
            if (!files.hasCalendar()) {
                SampleData.populateCalendar(store, now().toLocalDate());
                added = true;
            }
            if (!files.hasDishes()) {
                SampleData.populateDishes(store, now());
                added = true;
            }
            if (added) {
                save();
                loadMessage += " Added the campus calendar and sample dishes (new in this version).";
            }
        } else {
            SampleData.populate(store, now());
            save();
            loadedFromFiles = false;
            loadMessage = "First run: sample data created in the data/ folder.";
        }
        return loadMessage;
    }

    /** Console version of the program (java foodsaver.Main --console). */
    public void run() {
        System.out.println("==============================================================");
        System.out.println("  FOODSAVER UM - rescue cafeteria leftovers, eat for less");
        System.out.println("==============================================================");

        System.out.println(loadData());
        if (!loadedFromFiles) {
            System.out.println("Demo logins  ->  Admin A001 / PIN 9999");
            System.out.println("                 Stalls V001 / 1111 ... V005 / 5555");
            System.out.println("                 Students S001 / 1234, S002 / 2345, S003 / 3456 (2 no-shows)");
            System.out.println("(The web GUI needs no login: anyone can share and reserve food there.)");
        }

        if (ai.isConfigured()) {
            System.out.println("AI: config.txt found - AI features are on.");
        } else {
            System.out.println("AI: no usable config.txt - AI features will show offline fallbacks.");
        }

        boolean running = true;
        while (running) {
            System.out.println();
            System.out.println("=== MAIN MENU ===");
            System.out.println(" 1. Login");
            System.out.println(" 2. Register as a student");
            System.out.println(" 3. Browse available food (guest)");
            System.out.println(" 4. About FoodSaver UM (track & SDG)");
            System.out.println(" 0. Exit");
            int choice = input.readInt("Choose: ", 0, 4);
            switch (choice) {
                case 1: login(); break;
                case 2: register(); break;
                case 3: printItems(store.getAvailableItems(now())); break;
                case 4: about(); break;
                default: running = false;
            }
        }
        save();
        System.out.println("All data saved. Goodbye!");
    }

    // ===================== login and register (console + GUI) =====================

    /** Checks the ID and PIN. */
    public User authenticate(String id, String pin) throws InvalidInputException {
        User user = store.findUser(id == null ? "" : id.trim());
        if (user == null || pin == null || !user.checkPin(pin.trim())) {
            throw new InvalidInputException("Wrong user ID or PIN.");
        }
        return user;
    }

    /**
     * Reserves food for a browser (web GUI, no login). The first time a browser reserves,
     * a Student is created for its device key with the name typed in; if that first
     * reservation fails, the new Student is removed again. Later, a different name just
     * updates the student's name.
     */
    public Reservation reserveForDevice(String deviceKey, String name, String itemId, int portions)
            throws FoodSaverException {
        name = InputHelper.clean(name == null ? "" : name);
        if (name.length() > 40) {
            throw new InvalidInputException("Your name can be at most 40 characters.");
        }
        Student student = store.findStudentByDevice(deviceKey);
        boolean isNew = student == null;
        if (isNew) {
            if (name.isEmpty()) {
                throw new InvalidInputException("Please enter your name, so the person sharing the food knows "
                        + "who is coming.");
            }
            student = new Student(store.nextUserId("S"), name, "-", 0, deviceKey);
            store.addUser(student);
        } else if (!name.isEmpty() && !name.equals(student.getName())) {
            student.rename(name);
        }
        try {
            return student.reserve(this, itemId, portions); // saves everything when it succeeds
        } catch (FoodSaverException e) {
            if (isNew) {
                store.deleteUser(student.getId()); // nothing was reserved: forget this browser again
            }
            throw e;
        }
    }

    /** Registers a new student with the next free S-number. */
    public Student registerStudent(String name, String pin) throws InvalidInputException {
        name = InputHelper.clean(name == null ? "" : name);
        pin = pin == null ? "" : pin.trim();
        if (name.isEmpty()) {
            throw new InvalidInputException("Please enter your full name.");
        }
        if (!pin.matches("\\d{4}")) {
            throw new InvalidInputException("PIN must be exactly 4 digits.");
        }
        Student student = new Student(store.nextUserId("S"), name, pin, 0);
        store.addUser(student);
        save();
        return student;
    }

    private void login() {
        String id = input.readNonEmpty("User ID: ");
        String pin = input.readNonEmpty("PIN: ");
        User user;
        try {
            user = authenticate(id, pin);
        } catch (InvalidInputException e) {
            System.out.println("  ! " + e.getMessage());
            return;
        }
        System.out.println("Welcome, " + user.getName() + "!");
        ai.setCurrentUser(user.getId());
        user.showMenu(this); // polymorphism: Student, Vendor and Admin each show their own menu
        ai.setCurrentUser("-");
        save();
    }

    private void register() {
        String name = input.readNonEmpty("Full name: ");
        String pin = input.readNonEmpty("Choose a 4-digit PIN: ");
        while (!pin.matches("\\d{4}")) {
            System.out.println("  PIN must be exactly 4 digits.");
            pin = input.readNonEmpty("Choose a 4-digit PIN: ");
        }
        try {
            Student student = registerStudent(name, pin);
            System.out.println("Registered! Your user ID is " + student.getId() + ".");
        } catch (InvalidInputException e) {
            System.out.println("  ! " + e.getMessage());
        }
    }

    private void about() {
        System.out.println();
        System.out.println("Cafeterias and student events throw away good food every night while many");
        System.out.println("students skip meals to save money. On FoodSaver UM anyone can share leftovers:");
        System.out.println("stalls at a discount that grows as closing time approaches, students and clubs");
        System.out.println("often for free. Everyone reserves and collects with a pickup code.");
        System.out.println();
        System.out.println("Track: Environment & Sustainability");
        System.out.println("SDG 12 Responsible Consumption - target 12.3: halve food waste. Every rescued");
        System.out.println("       portion is tracked in kg and CO2 avoided.");
        System.out.println("SDG 2  Zero Hunger - affordable meals for students on a tight budget.");
    }

    /**
     * Deletes the data files and creates fresh sample data with times relative to now,
     * so there is food on sale again (sample listings close a few hours after they are made).
     */
    public String resetToSampleData() {
        int deleted = files.deleteDataFiles();
        int photosDeleted = photos.deleteAll();
        loadData();
        loadMessage = "Reset: deleted " + deleted + " data file(s)"
                + (photosDeleted > 0 ? " and " + photosDeleted + " uploaded photo(s)" : "")
                + " and created fresh sample data in data/.";
        return loadMessage;
    }

    // ===================== shared helpers used by the role menus =====================

    public void save() {
        files.saveAll(store);
    }

    /** Current time without seconds, so saved timestamps stay short. */
    public LocalDateTime now() {
        return LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES);
    }

    /** Prints the console message shown when the AI is unavailable (the fallback is already logged). */
    public void showFallbackMessage(String reason) {
        System.out.println("  [AI unavailable] " + reason);
        System.out.println("  Showing the offline version instead.");
    }

    public String getStallLabel(String vendorId) {
        Vendor vendor = store.findVendor(vendorId);
        return vendor == null ? vendorId : vendor.getStallLabel();
    }

    public void printItems(FoodItem[] items) {
        if (items.length == 0) {
            System.out.println("  (no food to show)");
            return;
        }
        LocalDateTime now = now();
        String format = "  %-5s %-8s %-22s %-22s %-6s %8s %8s %4s %5s %-9s %s%n";
        System.out.printf(format, "ID", "Type", "Food", "Shared by", "Where", "Was", "Now", "Off", "Left",
                "Ends in", "Status");
        for (int i = 0; i < items.length; i++) {
            FoodItem f = items[i];
            System.out.printf(format, f.getId(), f.getType(), shorten(f.getName(), 22), shorten(f.getSharedBy(), 22),
                    shorten(f.getPlace(), 6), f.isFree() ? "FREE" : money(f.getOriginalPrice()),
                    f.isFree() ? "FREE" : money(f.getCurrentPrice(now)), f.getDiscountPercent(now) + "%",
                    f.getQuantity(), formatDuration(f.minutesLeft(now)), f.getDisplayStatus(now));
        }
    }

    public void printReservations(Reservation[] list) {
        if (list.length == 0) {
            System.out.println("  (no reservations)");
            return;
        }
        String format = "  %-5s %-20s %-18s %4s %9s %-13s %s%n";
        System.out.printf(format, "Code", "Food", "Student", "Qty", "Total", "Reserved", "Status");
        for (int i = 0; i < list.length; i++) {
            Reservation r = list[i];
            FoodItem item = store.findItemOrNull(r.getItemId());
            String food = item == null ? r.getItemId() : item.getName();
            System.out.printf(format, r.getId(), shorten(food, 20), shorten(store.getUserName(r.getStudentId()), 18),
                    r.getQuantity(), money(r.getTotal()), formatTime(r.getReservedAt()), r.getStatus());
        }
    }

    public static String money(double amount) {
        return String.format("RM%.2f", amount);
    }

    public static String formatTime(LocalDateTime time) {
        return time.format(SHOW_TIME);
    }

    public static String formatDuration(long minutes) {
        if (minutes <= 0) {
            return "expired";
        }
        if (minutes < 60) {
            return minutes + "m";
        }
        if (minutes < 24 * 60) {
            return (minutes / 60) + "h " + (minutes % 60) + "m";
        }
        return (minutes / (24 * 60)) + " days";
    }

    public static String shorten(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 2) + "..";
    }

    public DataStore getStore() { return store; }
    public InputHelper getInput() { return input; }
    public AIHelper getAi() { return ai; }
    public ReportGenerator getReports() { return reports; }
    public PhotoStore getPhotos() { return photos; }
    public FileManager getFiles() { return files; }
    public boolean isLoadedFromFiles() { return loadedFromFiles; }
    public String getLoadMessage() { return loadMessage; }
    public LocalDateTime getStartedAt() { return startedAt; }
}
