package foodsaver;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;

/**
 * Saves and loads every array in DataStore to pipe-separated .txt files.
 * Lines starting with '#' are comments that document the format.
 * A broken line is skipped with a warning instead of stopping the program.
 *
 *   users.txt         ROLE|id|name|pin|field1|field2
 *                     STUDENT: field1 = no-show count, field2 = device key of the browser it uses ('-' = none)
 *                     VENDOR:  field1 = stall name,    field2 = location
 *                     ADMIN:   '-' and '-'
 *                     pin '-' = cannot log in (students created by the web GUI, which has no login)
 *   items.txt         TYPE|id|vendorId|name|originalPrice|quantity|quantityListed|weightKg|listedAt|expiresAt|
 *                     customDiscount|status|sharedBy|place|photo|note|ownerKey
 *                     vendorId '-' = shared by a student or club; originalPrice 0 = free;
 *                     photo = photos/P0001.jpg (in data/photos/) or '-'; ownerKey = who may change it
 *                     (older 12-field lines still load: the stall's name and location are filled in)
 *   reservations.txt  id|itemId|studentId|vendorId|quantity|unitPrice|originalUnitPrice|reservedAt|status
 *   calendar.txt      TYPE|id|startDate|endDate|name|place|effectPercent|source
 *                     TYPE = HOLIDAY, TERM (UM semester dates) or EVENT
 *   dishes.txt        id|vendorId|name|TYPE|usualPortions
 */
public class FileManager {

    private static final String USERS = "users.txt";
    private static final String ITEMS = "items.txt";
    private static final String RESERVATIONS = "reservations.txt";
    private static final String CALENDAR = "calendar.txt";
    private static final String DISHES = "dishes.txt";

    private final File dataDir;

    public FileManager(String dataDirName) {
        this.dataDir = new File(dataDirName);
        if (!dataDir.exists()) {
            dataDir.mkdirs();
        }
    }

    public boolean hasSavedData() {
        return new File(dataDir, USERS).exists();
    }

    /** True if calendar.txt exists (data folders from older versions do not have it). */
    public boolean hasCalendar() {
        return new File(dataDir, CALENDAR).exists();
    }

    public boolean hasDishes() {
        return new File(dataDir, DISHES).exists();
    }

    /** The data files, in the order they are loaded. */
    public File[] getDataFiles() {
        return new File[] {new File(dataDir, USERS), new File(dataDir, ITEMS), new File(dataDir, RESERVATIONS),
                new File(dataDir, CALENDAR), new File(dataDir, DISHES)};
    }

    /** Deletes every data file (used by "reset to sample data"). Returns how many were deleted. */
    public int deleteDataFiles() {
        File[] files = getDataFiles();
        int deleted = 0;
        for (int i = 0; i < files.length; i++) {
            if (files[i].exists() && files[i].delete()) {
                deleted++;
            }
        }
        return deleted;
    }

    /**
     * Reads a whole text file (used by the GUI's Files screen to show what is saved).
     * Returns at most maxChars characters from the END of the file, or "" if it does not exist.
     */
    public static String readText(File file, int maxChars) {
        if (!file.exists()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
        } catch (IOException e) {
            return "(could not read " + file.getName() + ": " + e.getMessage() + ")";
        }
        if (sb.length() > maxChars) {
            return "...\n" + sb.substring(sb.length() - maxChars);
        }
        return sb.toString();
    }

    // =========================== LOAD ===========================

    public void loadAll(DataStore store) {
        loadFile(USERS, 6, store);
        loadFile(ITEMS, 17, store);
        loadFile(RESERVATIONS, 9, store);
        loadFile(CALENDAR, 8, store);
        loadFile(DISHES, 5, store);
    }

    private void loadFile(String fileName, int expectedFields, DataStore store) {
        File file = new File(dataDir, fileName);
        if (!file.exists()) {
            return;
        }
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            int lineNumber = 0;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (line.trim().isEmpty() || line.startsWith("#")) {
                    continue;
                }
                try {
                    String[] p = line.split("\\|", -1);
                    boolean olderItemLine = fileName.equals(ITEMS) && p.length == 12;
                    if (p.length != expectedFields && !olderItemLine) {
                        throw new InvalidInputException("expected " + expectedFields + " fields, found " + p.length);
                    }
                    parseLine(fileName, p, store);
                } catch (FoodSaverException | NumberFormatException | DateTimeParseException e) {
                    System.out.println("  ! Skipped " + fileName + " line " + lineNumber + ": " + e.getMessage());
                }
            }
        } catch (IOException e) {
            System.out.println("  ! Could not read " + fileName + ": " + e.getMessage());
        }
    }

    private void parseLine(String fileName, String[] p, DataStore store) throws FoodSaverException {
        if (fileName.equals(USERS)) {
            store.addUser(createUser(p));
        } else if (fileName.equals(ITEMS)) {
            FoodItem item = FoodItem.create(p[0], p[1], p[2], p[3], Double.parseDouble(p[4]),
                    Integer.parseInt(p[5]), Integer.parseInt(p[6]), Double.parseDouble(p[7]),
                    LocalDateTime.parse(p[8]), LocalDateTime.parse(p[9]), Integer.parseInt(p[10]), p[11]);
            if (p.length == 17) {
                item.setSharing(p[12], p[13], p[14], p[15], p[16]);
            } else { // saved by an older version: every listing came from a logged-in stall
                Vendor vendor = store.findVendor(p[2]);
                item.setSharing(vendor == null ? p[2] : vendor.getStallName(),
                        vendor == null ? FoodItem.NONE : vendor.getLocation(), FoodItem.NONE, FoodItem.NONE, p[2]);
            }
            store.addItem(item);
        } else if (fileName.equals(RESERVATIONS)) {
            store.addReservation(new Reservation(p[0], p[1], p[2], p[3], Integer.parseInt(p[4]),
                    Double.parseDouble(p[5]), Double.parseDouble(p[6]), LocalDateTime.parse(p[7]), p[8]));
        } else if (fileName.equals(CALENDAR)) {
            store.addCalendarEntry(CalendarEntry.create(p[0], p[1], p[4], LocalDate.parse(p[2]),
                    LocalDate.parse(p[3]), p[5], Integer.parseInt(p[6]), p[7]));
        } else if (fileName.equals(DISHES)) {
            if (store.findVendor(p[1]) == null) {
                throw new NotFoundException("stall", p[1]);
            }
            store.addDish(new Dish(p[0], p[1], p[2], p[3], Integer.parseInt(p[4])));
        }
    }

    private User createUser(String[] p) throws InvalidInputException {
        String role = p[0];
        if (role.equals("STUDENT")) {
            return new Student(p[1], p[2], p[3], Integer.parseInt(p[4]), p[5]);
        } else if (role.equals("VENDOR")) {
            return new Vendor(p[1], p[2], p[3], p[4], p[5]);
        } else if (role.equals("ADMIN")) {
            return new Admin(p[1], p[2], p[3]);
        }
        throw new InvalidInputException("unknown role " + role);
    }

    // =========================== SAVE ===========================

    public void saveAll(DataStore store) {
        try {
            PrintWriter out = open(USERS, "ROLE|id|name|pin|field1|field2  "
                    + "(STUDENT: noShows|deviceKey   VENDOR: stallName|location   ADMIN: -|-; pin - = no login)");
            for (int i = 0; i < store.getUserCount(); i++) {
                out.println(store.getUser(i).toFileLine());
            }
            out.close();

            out = open(ITEMS, "TYPE|id|vendorId(-=student or club)|name|originalPrice(0=free)|quantity|"
                    + "quantityListed|weightKg|listedAt|expiresAt|customDiscount(-1=none)|status|sharedBy|place|"
                    + "photo|note|ownerKey");
            for (int i = 0; i < store.getItemCount(); i++) {
                out.println(store.getItem(i).toFileLine());
            }
            out.close();

            out = open(RESERVATIONS, "id|itemId|studentId|vendorId|quantity|unitPrice|originalUnitPrice|"
                    + "reservedAt|status");
            for (int i = 0; i < store.getReservationCount(); i++) {
                out.println(store.getReservation(i).toFileLine());
            }
            out.close();

            out = open(CALENDAR, "TYPE|id|startDate|endDate|name|place|effectPercent|source  "
                    + "(TYPE: HOLIDAY, TERM = UM semester dates, EVENT; effect -40 = about 40% fewer customers)");
            for (int i = 0; i < store.getCalendarCount(); i++) {
                out.println(store.getCalendarEntry(i).toFileLine());
            }
            out.close();

            out = open(DISHES, "id|vendorId|name|TYPE|usualPortions  (TYPE: COOKED or PACKAGED)");
            for (int i = 0; i < store.getDishCount(); i++) {
                out.println(store.getDish(i).toFileLine());
            }
            out.close();
        } catch (IOException e) {
            System.out.println("  ! Could not save data: " + e.getMessage());
        }
    }

    private PrintWriter open(String fileName, String formatComment) throws IOException {
        PrintWriter out = new PrintWriter(new OutputStreamWriter(
                new FileOutputStream(new File(dataDir, fileName)), StandardCharsets.UTF_8));
        out.println("# FoodSaver UM data file - format: " + formatComment);
        return out;
    }
}
