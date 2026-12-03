package foodsaver;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Creates demo data on the very first run. All times are relative to now,
 * so there is always food on sale, some past history for the reports,
 * pending pickups, and a student (S003) one no-show away from being blocked.
 *
 * The food is what UM residential college (KK) cafeterias really sell, plus free
 * leftovers from student events. The stalls, people and events are made up, and the
 * photos are stand-ins from Wikimedia Commons (credits in web/food/CREDITS.txt).
 */
public class SampleData {

    public static void populate(DataStore store, LocalDateTime now) {
        try {
            store.addUser(new Admin("A001", "Campus Sustainability Office", "9999"));
            store.addUser(new Vendor("V001", "Mak Cik Ros", "1111", "Nasi Campur Mak Cik Ros", "KK12 Cafeteria"));
            store.addUser(new Vendor("V002", "Encik Ali", "2222", "Ali Shawarma & Western", "KK8 Cafeteria"));
            store.addUser(new Vendor("V003", "Kak Yati", "3333", "Nasi Kukus Kak Yati", "KK5 Cafeteria"));
            store.addUser(new Vendor("V004", "Uncle Lim", "4444", "Lim's Chicken Rice", "KK10 Cafeteria"));
            store.addUser(new Vendor("V005", "Puan Siti", "5555", "Siti Kuih & Bakery", "KK3 Cafeteria"));
            store.addUser(new Student("S001", "Aisyah Rahman", "1234", 0));
            store.addUser(new Student("S002", "Tan Wei Jie", "2345", 0));
            store.addUser(new Student("S003", "Arjun Nair", "3456", 2));

            // ----- on sale right now, from the stalls -----
            stall(store, "COOKED", "F001", "V001", "Nasi Campur (rice + 3 lauk)", 8.00, 6, 8, 0.45,
                    now.minusHours(1), now.plusHours(3), "nasi-campur");
            stall(store, "COOKED", "F002", "V001", "Nasi Ayam Kunyit", 7.00, 4, 5, 0.40,
                    now.minusMinutes(40), now.plusMinutes(50), "nasi-ayam-kunyit");
            stall(store, "COOKED", "F003", "V002", "Chicken Shawarma", 9.00, 5, 6, 0.30,
                    now.minusMinutes(30), now.plusMinutes(150), "shawarma");
            stall(store, "COOKED", "F004", "V002", "Chicken Chop with Fries", 12.00, 3, 3, 0.45,
                    now.minusMinutes(20), now.plusMinutes(100), "chicken-chop");
            stall(store, "COOKED", "F005", "V003", "Nasi Kukus Ayam Berempah", 8.50, 7, 9, 0.45,
                    now.minusHours(1), now.plusMinutes(270), "nasi-kukus");
            stall(store, "COOKED", "F006", "V003", "Nasi Goreng Kampung", 6.50, 5, 5, 0.40,
                    now.minusMinutes(15), now.plusHours(2), "nasi-goreng-kampung");
            stall(store, "COOKED", "F007", "V004", "Nasi Ayam (roasted chicken rice)", 7.50, 9, 10, 0.40,
                    now.minusMinutes(50), now.plusMinutes(200), "nasi-ayam");
            stall(store, "PACKAGED", "F008", "V005", "Kuih Box (6 pcs)", 5.00, 8, 8, 0.25,
                    now.minusHours(1), now.toLocalDate().atTime(23, 59), "kuih");
            stall(store, "PACKAGED", "F009", "V005", "Wholemeal Bread Loaf", 5.50, 5, 5, 0.40,
                    now.minusHours(2), now.toLocalDate().plusDays(2).atTime(23, 59), "bread");

            // ----- on sale right now: free leftovers from student events (no stall) -----
            event(store, "F010", "Cheese Pizza (slices)", 10, 12, 0.12, now.minusMinutes(25), now.plusHours(2),
                    "Hafiz, KK11 Welcome Night", "KK11 Main Hall", "pizza",
                    "Leftover from our welcome night. Take a slice or two!");
            event(store, "F011", "Spaghetti Bolognese", 6, 6, 0.35, now.minusMinutes(10), now.plusMinutes(90),
                    "Mei Ling, KK4 Cooking Club", "KK4 Pantry", "spaghetti",
                    "We cooked too much for our potluck. Please bring a container.");
            event(store, "F012", "Curry Puffs", 15, 15, 0.08, now.minusMinutes(45), now.plusMinutes(165),
                    "Aina, KK2 Programme Committee", "KK2 Lobby", "karipap",
                    "Left over from this afternoon's talk.");

            // ----- history for the reports -----
            stall(store, "COOKED", "F013", "V001", "Nasi Lemak Bungkus", 4.00, 0, 12, 0.35,
                    now.minusDays(3), now.minusDays(3).plusHours(4), null);
            stall(store, "COOKED", "F014", "V003", "Nasi Goreng Kampung", 6.50, 4, 9, 0.40,
                    now.minusDays(2), now.minusDays(2).plusHours(3), null);
            stall(store, "PACKAGED", "F015", "V005", "Kuih Box (6 pcs)", 5.00, 0, 6, 0.25,
                    now.minusDays(5), now.minusDays(3), null);
            event(store, "F016", "Nasi Ayam Kunyit Box", 2, 16, 0.40, now.minusDays(4), now.minusDays(4).plusHours(3),
                    "Faris, KK12 Sports Day", "KK12 Main Hall", null, "Extra boxes from our sports day lunch.");

            res(store, "R001", "F013", "S001", "V001", 2, 2.00, 4.00, now.minusDays(3).plusHours(3), Reservation.COLLECTED);
            res(store, "R002", "F013", "S002", "V001", 3, 2.00, 4.00, now.minusDays(3).plusHours(3), Reservation.COLLECTED);
            res(store, "R003", "F013", "S003", "V001", 2, 2.00, 4.00, now.minusDays(3).plusHours(3), Reservation.NO_SHOW);
            res(store, "R004", "F013", "S002", "V001", 5, 2.00, 4.00, now.minusDays(3).plusHours(3), Reservation.COLLECTED);
            res(store, "R005", "F014", "S001", "V003", 2, 4.23, 6.50, now.minusDays(2).plusHours(1), Reservation.COLLECTED);
            res(store, "R006", "F014", "S003", "V003", 2, 4.23, 6.50, now.minusDays(2).plusHours(1), Reservation.COLLECTED);
            res(store, "R007", "F014", "S003", "V003", 1, 4.23, 6.50, now.minusDays(2).plusHours(2), Reservation.NO_SHOW);
            res(store, "R008", "F015", "S001", "V005", 3, 3.25, 5.00, now.minusDays(4), Reservation.COLLECTED);
            res(store, "R009", "F015", "S002", "V005", 3, 3.25, 5.00, now.minusDays(4), Reservation.COLLECTED);
            res(store, "R010", "F016", "S001", "-", 5, 0, 0, now.minusDays(4).plusHours(1), Reservation.COLLECTED);
            res(store, "R011", "F016", "S002", "-", 5, 0, 0, now.minusDays(4).plusHours(1), Reservation.COLLECTED);
            res(store, "R012", "F016", "S003", "-", 4, 0, 0, now.minusDays(4).plusHours(2), Reservation.COLLECTED);

            // ----- pending pickups -----
            res(store, "R013", "F001", "S001", "V001", 2, 5.20, 8.00, now.minusMinutes(30), Reservation.RESERVED);
            res(store, "R014", "F007", "S003", "V004", 1, 4.88, 7.50, now.minusMinutes(10), Reservation.RESERVED);
            res(store, "R015", "F010", "S002", "-", 2, 0, 0, now.minusMinutes(5), Reservation.RESERVED);
        } catch (InvalidInputException e) {
            System.out.println("  ! Could not create sample data: " + e.getMessage());
        }
        populateCalendar(store, now.toLocalDate());
        populateDishes(store, now);
    }

    // =========================== CAMPUS CALENDAR ===========================

    private static final String UM = "UM Academic Calendar 2026/2027, Senate 22 Jul 2026";
    private static final String JPM = "JPM Hari Kelepasan Am 2027 (Kuala Lumpur)";
    private static final String JPM_MOON = JPM + ", date may change";
    private static final String MADE_UP = "Made-up sample event, replace with real ones";

    /**
     * Real dates for Universiti Malaya in Kuala Lumpur, from the UM bachelor's degree academic
     * calendar 2026/2027 (aasd.um.edu.my) and the Prime Minister's Department public holiday list
     * for 2027 (kabinet.gov.my). The crowd effects are our own estimates; the admin can change them.
     * Two made-up campus events are placed a few days after the first run so the demo always has one.
     */
    public static void populateCalendar(DataStore store, LocalDate today) {
        try {
            // UM academic calendar 2026/2027 (bachelor's degree)
            cal(store, "TERM", "Mid-Semester I Break", "2026-11-30", "2026-12-06", -50, UM);
            cal(store, "TERM", "Hybrid classes before Christmas", "2026-12-24", "2026-12-24", -20, UM);
            cal(store, "TERM", "Revision Week (Semester I)", "2027-01-18", "2027-01-24", -10, UM);
            cal(store, "TERM", "Semester I Final Examination", "2027-01-25", "2027-02-04", -20, UM);
            cal(store, "TERM", "Semester I Break", "2027-02-05", "2027-02-28", -70, UM);
            cal(store, "TERM", "Hybrid classes for Hari Raya", "2027-03-01", "2027-03-12", -30, UM);
            cal(store, "TERM", "Mid-Semester II Break", "2027-04-19", "2027-04-25", -50, UM);
            cal(store, "TERM", "Revision Week (Semester II)", "2027-06-14", "2027-06-20", -10, UM);
            cal(store, "TERM", "Semester II Final Examination", "2027-06-21", "2027-07-04", -20, UM);
            cal(store, "TERM", "Semester II Break", "2027-07-05", "2027-07-25", -70, UM);
            cal(store, "TERM", "Special Semester lectures", "2027-07-19", "2027-09-05", -60, UM);
            cal(store, "TERM", "Special Semester Final Examination", "2027-09-06", "2027-09-12", -60, UM);
            cal(store, "TERM", "Special Semester Break", "2027-09-13", "2027-09-19", -70, UM);
            calEvent(store, "UM iFest 2027", "2027-06-08", "2027-06-11", CalendarEntry.WHOLE_CAMPUS, 20, UM);

            // Public holidays in Kuala Lumpur
            cal(store, "HOLIDAY", "Christmas Day", "2026-12-25", "2026-12-25", -40, UM);
            cal(store, "HOLIDAY", "New Year's Day", "2027-01-01", "2027-01-01", -40, JPM);
            cal(store, "HOLIDAY", "Thaipusam", "2027-01-22", "2027-01-22", -40, JPM);
            cal(store, "HOLIDAY", "Federal Territory Day", "2027-02-01", "2027-02-01", -40, JPM);
            cal(store, "HOLIDAY", "Chinese New Year", "2027-02-06", "2027-02-07", -60, JPM);
            cal(store, "HOLIDAY", "Nuzul Al-Quran", "2027-02-24", "2027-02-24", -40, JPM);
            cal(store, "HOLIDAY", "Hari Raya Aidilfitri", "2027-03-10", "2027-03-11", -60, JPM_MOON);
            cal(store, "HOLIDAY", "Labour Day", "2027-05-01", "2027-05-01", -40, JPM);
            cal(store, "HOLIDAY", "Hari Raya Haji", "2027-05-17", "2027-05-17", -40, JPM_MOON);
            cal(store, "HOLIDAY", "Wesak Day", "2027-05-20", "2027-05-20", -40, JPM);
            cal(store, "HOLIDAY", "Awal Muharram", "2027-06-06", "2027-06-06", -40, JPM);
            cal(store, "HOLIDAY", "Agong's Birthday", "2027-06-07", "2027-06-07", -40, JPM);
            cal(store, "HOLIDAY", "Maulidur Rasul", "2027-08-15", "2027-08-15", -40, JPM);
            cal(store, "HOLIDAY", "National Day", "2027-08-31", "2027-08-31", -40, JPM);
            cal(store, "HOLIDAY", "Malaysia Day", "2027-09-16", "2027-09-16", -40, JPM);
            cal(store, "HOLIDAY", "Deepavali", "2027-10-28", "2027-10-28", -40, JPM_MOON);
            cal(store, "HOLIDAY", "Christmas Day", "2027-12-25", "2027-12-25", -40, JPM);

            // made-up campus events near the first run, so the demo always shows one
            LocalDate karnival = today.plusDays(2);
            LocalDate futsal = today.plusDays(3);
            calEvent(store, "Sample: KK8 Food Karnival", karnival.toString(), karnival.toString(), "KK8", 30,
                    MADE_UP);
            calEvent(store, "Sample: Inter-college futsal finals", futsal.toString(), futsal.toString(), "KK12", 20,
                    MADE_UP);
        } catch (InvalidInputException e) {
            System.out.println("  ! Could not create the sample calendar: " + e.getMessage());
        }
    }

    private static void cal(DataStore store, String type, String name, String start, String end, int effect,
                            String source) throws InvalidInputException {
        store.addCalendarEntry(CalendarEntry.create(type, store.nextCalendarId(), name, LocalDate.parse(start),
                LocalDate.parse(end), CalendarEntry.WHOLE_CAMPUS, effect, source));
    }

    private static void calEvent(DataStore store, String name, String start, String end, String place, int effect,
                                 String source) throws InvalidInputException {
        store.addCalendarEntry(CalendarEntry.create("EVENT", store.nextCalendarId(), name, LocalDate.parse(start),
                LocalDate.parse(end), place, effect, source));
    }

    // =========================== DISHES + LEFTOVER HISTORY ===========================

    /**
     * The dishes each sample stall cooks most days, and four weeks of leftover listings
     * (8 to 26 days ago, so the default 7-day report is not affected). In each one a student
     * collected 3 to 5 portions and the rest ended up in the bin. The prep planner learns
     * each dish's usual waste from the portions that were not sold.
     */
    public static void populateDishes(DataStore store, LocalDateTime now) {
        //                 vendor  name                                type        usual price weight waste
        Object[][] dishes = {
            {"V001", "Nasi Campur (rice + 3 lauk)", "COOKED", 60, 8.00, 0.45, 5},
            {"V001", "Nasi Ayam Kunyit", "COOKED", 35, 7.00, 0.40, 3},
            {"V001", "Nasi Lemak Bungkus", "COOKED", 40, 4.00, 0.35, 4},
            {"V002", "Chicken Shawarma", "COOKED", 40, 9.00, 0.30, 4},
            {"V002", "Chicken Chop with Fries", "COOKED", 30, 12.00, 0.45, 3},
            {"V002", "Spaghetti Bolognese", "COOKED", 25, 10.00, 0.40, 2},
            {"V003", "Nasi Kukus Ayam Berempah", "COOKED", 50, 8.50, 0.45, 5},
            {"V003", "Nasi Goreng Kampung", "COOKED", 35, 6.50, 0.40, 3},
            {"V004", "Nasi Ayam (roasted chicken rice)", "COOKED", 45, 7.50, 0.40, 4},
            {"V005", "Kuih Box (6 pcs)", "PACKAGED", 20, 5.00, 0.25, 4},
            {"V005", "Wholemeal Bread Loaf", "PACKAGED", 12, 5.50, 0.40, 2},
        };
        String[] students = {"S001", "S002", "S003"};
        try {
            for (int k = 0; k < dishes.length; k++) {
                String vendorId = (String) dishes[k][0];
                if (store.findVendor(vendorId) == null) {
                    continue; // an older data folder without this sample stall
                }
                String name = (String) dishes[k][1];
                String type = (String) dishes[k][2];
                store.addDish(new Dish(store.nextDishId(), vendorId, name, type, (Integer) dishes[k][3]));
                for (int j = 0; j < 5; j++) {
                    int daysAgo = 8 + (k % 3) + 4 * j;                       // spread over different weekdays
                    int wasted = Math.max(1, (Integer) dishes[k][6] + (j + k) % 3 - 1);
                    int sold = 3 + (j + 2 * k) % 3;
                    String student = students[(5 * k + j) % 3];
                    boolean hasStudent = store.findStudent(student) != null;
                    LocalDate day = now.toLocalDate().minusDays(daysAgo);
                    boolean cooked = type.equals("COOKED");
                    LocalDateTime listed = cooked ? day.atTime(16, 0) : day.minusDays(2).atTime(9, 0);
                    LocalDateTime closed = cooked ? day.atTime(21, 0) : day.atTime(23, 59);
                    double price = (Double) dishes[k][4];
                    String itemId = store.nextItemId();
                    Vendor stall = store.findVendor(vendorId);
                    FoodItem item = FoodItem.create(type, itemId, vendorId, name, price, wasted,
                            wasted + (hasStudent ? sold : 0), (Double) dishes[k][5], listed, closed, -1,
                            FoodItem.ACTIVE);
                    item.setSharing(stall.getStallName(), stall.getLocation(), FoodItem.NONE, FoodItem.NONE, vendorId);
                    store.addItem(item);
                    if (hasStudent) { // half price, collected before closing
                        store.addReservation(new Reservation(store.nextReservationId(), itemId, student, vendorId,
                                sold, Math.round(price * 50) / 100.0, price,
                                cooked ? day.atTime(19, 30) : day.atTime(18, 0), Reservation.COLLECTED));
                    }
                }
            }
        } catch (InvalidInputException e) {
            System.out.println("  ! Could not create the sample dishes: " + e.getMessage());
        }
    }

    /** A listing from a stall: its name and place come from the stall. photo = a file in web/food/, or null. */
    private static void stall(DataStore store, String type, String id, String vendorId, String name, double price,
                              int quantity, int listed, double weight, LocalDateTime listedAt,
                              LocalDateTime expiresAt, String photo) throws InvalidInputException {
        Vendor stall = store.findVendor(vendorId);
        FoodItem item = FoodItem.create(type, id, vendorId, name, price, quantity, listed, weight, listedAt,
                expiresAt, -1, FoodItem.ACTIVE);
        item.setSharing(stall.getStallName(), stall.getLocation(), samplePhoto(photo), FoodItem.NONE, vendorId);
        store.addItem(item);
    }

    /** Free cooked leftovers shared by a student or club after an event (no stall, so vendorId "-"). */
    private static void event(DataStore store, String id, String name, int quantity, int listed, double weight,
                              LocalDateTime listedAt, LocalDateTime expiresAt, String sharedBy, String place,
                              String photo, String note) throws InvalidInputException {
        FoodItem item = FoodItem.create("COOKED", id, FoodItem.NONE, name, 0, quantity, listed, weight, listedAt,
                expiresAt, -1, FoodItem.ACTIVE);
        item.setSharing(sharedBy, place, samplePhoto(photo), note, FoodItem.NONE);
        store.addItem(item);
    }

    private static String samplePhoto(String name) {
        return name == null ? FoodItem.NONE : PhotoStore.SAMPLE_PREFIX + name + ".jpg";
    }

    private static void res(DataStore store, String id, String itemId, String studentId, String vendorId,
                            int quantity, double unitPrice, double originalPrice, LocalDateTime at, String status)
            throws InvalidInputException {
        store.addReservation(new Reservation(id, itemId, studentId, vendorId, quantity, unitPrice, originalPrice,
                at, status));
    }
}
