package foodsaver;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Holds all application data in PLAIN ARRAYS, each with its own counter.
 * (The assignment forbids ArrayList/LinkedList/HashMap, so adding, searching,
 * sorting and deleting are written by hand with loops.)
 */
public class DataStore {

    public static final int MAX_USERS = 300;
    public static final int MAX_ITEMS = 1000;
    public static final int MAX_RESERVATIONS = 3000;
    public static final int MAX_CALENDAR = 300;
    public static final int MAX_DISHES = 300;

    private final User[] users = new User[MAX_USERS];
    private int userCount = 0;

    private final FoodItem[] items = new FoodItem[MAX_ITEMS];
    private int itemCount = 0;

    private final Reservation[] reservations = new Reservation[MAX_RESERVATIONS];
    private int reservationCount = 0;

    private final CalendarEntry[] calendar = new CalendarEntry[MAX_CALENDAR];
    private int calendarCount = 0;

    private final Dish[] dishes = new Dish[MAX_DISHES];
    private int dishCount = 0;

    /** Empties every array (used before loading and when resetting to sample data). */
    public void clear() {
        for (int i = 0; i < userCount; i++) {
            users[i] = null;
        }
        for (int i = 0; i < itemCount; i++) {
            items[i] = null;
        }
        for (int i = 0; i < reservationCount; i++) {
            reservations[i] = null;
        }
        for (int i = 0; i < calendarCount; i++) {
            calendar[i] = null;
        }
        for (int i = 0; i < dishCount; i++) {
            dishes[i] = null;
        }
        userCount = 0;
        itemCount = 0;
        reservationCount = 0;
        calendarCount = 0;
        dishCount = 0;
    }

    // =========================== USERS ===========================

    public void addUser(User user) throws InvalidInputException {
        if (userCount >= users.length) {
            throw new InvalidInputException("User storage is full (" + MAX_USERS + ").");
        }
        if (findUser(user.getId()) != null) {
            throw new InvalidInputException("User ID " + user.getId() + " already exists.");
        }
        users[userCount] = user;
        userCount++;
    }

    /** Linear search. Returns null if not found. */
    public User findUser(String id) {
        for (int i = 0; i < userCount; i++) {
            if (users[i].getId().equalsIgnoreCase(id)) {
                return users[i];
            }
        }
        return null;
    }

    public Vendor findVendor(String id) {
        User user = findUser(id);
        return (user instanceof Vendor) ? (Vendor) user : null;
    }

    public Student findStudent(String id) {
        User user = findUser(id);
        return (user instanceof Student) ? (Student) user : null;
    }

    /** The student created for this browser's device key, or null if it has not reserved anything yet. */
    public Student findStudentByDevice(String deviceKey) {
        if (deviceKey == null || deviceKey.equals("-")) {
            return null;
        }
        for (int i = 0; i < userCount; i++) {
            if (users[i] instanceof Student && ((Student) users[i]).getDeviceKey().equals(deviceKey)) {
                return (Student) users[i];
            }
        }
        return null;
    }

    /** Deletes by shifting every later user one place to the left. */
    public void deleteUser(String id) throws NotFoundException {
        int found = -1;
        for (int i = 0; i < userCount; i++) {
            if (users[i].getId().equalsIgnoreCase(id)) {
                found = i;
                break;
            }
        }
        if (found == -1) {
            throw new NotFoundException("user", id);
        }
        for (int i = found; i < userCount - 1; i++) {
            users[i] = users[i + 1];
        }
        users[userCount - 1] = null;
        userCount--;
    }

    public String getUserName(String id) {
        User user = findUser(id);
        return user == null ? "(unknown " + id + ")" : user.getName();
    }

    public Vendor[] getVendors() {
        int count = 0;
        for (int i = 0; i < userCount; i++) {
            if (users[i] instanceof Vendor) {
                count++;
            }
        }
        Vendor[] result = new Vendor[count];
        int index = 0;
        for (int i = 0; i < userCount; i++) {
            if (users[i] instanceof Vendor) {
                result[index] = (Vendor) users[i];
                index++;
            }
        }
        return result;
    }

    public Student[] getStudents() {
        int count = 0;
        for (int i = 0; i < userCount; i++) {
            if (users[i] instanceof Student) {
                count++;
            }
        }
        Student[] result = new Student[count];
        int index = 0;
        for (int i = 0; i < userCount; i++) {
            if (users[i] instanceof Student) {
                result[index] = (Student) users[i];
                index++;
            }
        }
        return result;
    }

    public String nextUserId(String prefix) {
        int max = 0;
        for (int i = 0; i < userCount; i++) {
            if (users[i].getId().startsWith(prefix)) {
                max = Math.max(max, numberPart(users[i].getId()));
            }
        }
        return prefix + String.format("%03d", max + 1);
    }

    public int getUserCount() { return userCount; }
    public User getUser(int index) { return users[index]; }

    // =========================== FOOD ITEMS ===========================

    public void addItem(FoodItem item) throws InvalidInputException {
        if (itemCount >= items.length) {
            throw new InvalidInputException("Food storage is full (" + MAX_ITEMS + ").");
        }
        items[itemCount] = item;
        itemCount++;
    }

    public FoodItem findItem(String id) throws NotFoundException {
        FoodItem item = findItemOrNull(id);
        if (item == null) {
            throw new NotFoundException("food item", id);
        }
        return item;
    }

    public FoodItem findItemOrNull(String id) {
        for (int i = 0; i < itemCount; i++) {
            if (items[i].getId().equalsIgnoreCase(id)) {
                return items[i];
            }
        }
        return null;
    }

    /** Deletes by shifting every later element one place to the left. */
    public void deleteItem(String id) throws NotFoundException {
        int found = -1;
        for (int i = 0; i < itemCount; i++) {
            if (items[i].getId().equalsIgnoreCase(id)) {
                found = i;
                break;
            }
        }
        if (found == -1) {
            throw new NotFoundException("food item", id);
        }
        for (int i = found; i < itemCount - 1; i++) {
            items[i] = items[i + 1];
        }
        items[itemCount - 1] = null;
        itemCount--;
    }

    public FoodItem[] getItemsByVendor(String vendorId) {
        int count = 0;
        for (int i = 0; i < itemCount; i++) {
            if (items[i].getVendorId().equals(vendorId)) {
                count++;
            }
        }
        FoodItem[] result = new FoodItem[count];
        int index = 0;
        for (int i = 0; i < itemCount; i++) {
            if (items[i].getVendorId().equals(vendorId)) {
                result[index] = items[i];
                index++;
            }
        }
        return result;
    }

    public FoodItem[] getAllItems() {
        FoodItem[] result = new FoodItem[itemCount];
        for (int i = 0; i < itemCount; i++) {
            result[i] = items[i];
        }
        return result;
    }

    /** Available items, cheapest first. */
    public FoodItem[] getAvailableItems(LocalDateTime now) {
        return search("", Double.MAX_VALUE, now);
    }

    /**
     * Available items whose name, sharer or place contains the keyword
     * (empty keyword = all) and whose current price is within the budget
     * (maxPrice 0 = free food only). Sorted cheapest first.
     */
    public FoodItem[] search(String keyword, double maxPrice, LocalDateTime now) {
        return search(keyword, maxPrice, "", now);
    }

    /** The same, only at one place (e.g. "KK12"; empty = everywhere). */
    public FoodItem[] search(String keyword, double maxPrice, String place, LocalDateTime now) {
        String key = keyword.toLowerCase();
        String at = place.toLowerCase();
        int count = 0;
        for (int i = 0; i < itemCount; i++) {
            if (matches(items[i], key, maxPrice, at, now)) {
                count++;
            }
        }
        FoodItem[] result = new FoodItem[count];
        int index = 0;
        for (int i = 0; i < itemCount; i++) {
            if (matches(items[i], key, maxPrice, at, now)) {
                result[index] = items[i];
                index++;
            }
        }
        sortByPrice(result, now);
        return result;
    }

    private boolean matches(FoodItem item, String key, double maxPrice, String place, LocalDateTime now) {
        if (!item.isAvailable(now) || item.getCurrentPrice(now) > maxPrice) {
            return false;
        }
        if (!place.isEmpty() && !CampusEvent.samePlace(place, item.getPlace().toLowerCase())) {
            return false;
        }
        return key.isEmpty() || item.getName().toLowerCase().indexOf(key) >= 0
                || item.getSharedBy().toLowerCase().indexOf(key) >= 0
                || item.getPlace().toLowerCase().indexOf(key) >= 0;
    }

    /** Bubble sort by current price, cheapest first; at the same price, the one closing soonest first. */
    private void sortByPrice(FoodItem[] list, LocalDateTime now) {
        for (int i = 0; i < list.length - 1; i++) {
            for (int j = 0; j < list.length - 1 - i; j++) {
                double a = list[j].getCurrentPrice(now);
                double b = list[j + 1].getCurrentPrice(now);
                if (a > b || (a == b && list[j].getExpiresAt().isAfter(list[j + 1].getExpiresAt()))) {
                    FoodItem temp = list[j];
                    list[j] = list[j + 1];
                    list[j + 1] = temp;
                }
            }
        }
    }

    public String nextItemId() {
        int max = 0;
        for (int i = 0; i < itemCount; i++) {
            max = Math.max(max, numberPart(items[i].getId()));
        }
        return "F" + String.format("%03d", max + 1);
    }

    public int getItemCount() { return itemCount; }
    public FoodItem getItem(int index) { return items[index]; }

    // =========================== RESERVATIONS ===========================

    public void addReservation(Reservation reservation) throws InvalidInputException {
        if (reservationCount >= reservations.length) {
            throw new InvalidInputException("Reservation storage is full (" + MAX_RESERVATIONS + ").");
        }
        reservations[reservationCount] = reservation;
        reservationCount++;
    }

    public Reservation findReservation(String id) throws NotFoundException {
        for (int i = 0; i < reservationCount; i++) {
            if (reservations[i].getId().equalsIgnoreCase(id)) {
                return reservations[i];
            }
        }
        throw new NotFoundException("reservation", id);
    }

    public Reservation[] getReservationsByStudent(String studentId) {
        int count = 0;
        for (int i = 0; i < reservationCount; i++) {
            if (reservations[i].getStudentId().equals(studentId)) {
                count++;
            }
        }
        Reservation[] result = new Reservation[count];
        int index = 0;
        for (int i = 0; i < reservationCount; i++) {
            if (reservations[i].getStudentId().equals(studentId)) {
                result[index] = reservations[i];
                index++;
            }
        }
        return result;
    }

    public Reservation[] getReservationsByVendor(String vendorId) {
        int count = 0;
        for (int i = 0; i < reservationCount; i++) {
            if (reservations[i].getVendorId().equals(vendorId)) {
                count++;
            }
        }
        Reservation[] result = new Reservation[count];
        int index = 0;
        for (int i = 0; i < reservationCount; i++) {
            if (reservations[i].getVendorId().equals(vendorId)) {
                result[index] = reservations[i];
                index++;
            }
        }
        return result;
    }

    public int countReservationsForItem(String itemId, boolean pendingOnly) {
        int count = 0;
        for (int i = 0; i < reservationCount; i++) {
            if (reservations[i].getItemId().equals(itemId) && (!pendingOnly || reservations[i].isPending())) {
                count++;
            }
        }
        return count;
    }

    public int countPendingForStudent(String studentId) {
        int count = 0;
        for (int i = 0; i < reservationCount; i++) {
            if (reservations[i].getStudentId().equals(studentId) && reservations[i].isPending()) {
                count++;
            }
        }
        return count;
    }

    public String nextReservationId() {
        int max = 0;
        for (int i = 0; i < reservationCount; i++) {
            max = Math.max(max, numberPart(reservations[i].getId()));
        }
        return "R" + String.format("%03d", max + 1);
    }

    /** Total portions of one item's reservations with the given status (e.g. NO_SHOW). */
    public int sumPortionsForItem(String itemId, String status) {
        int total = 0;
        for (int i = 0; i < reservationCount; i++) {
            if (reservations[i].getItemId().equals(itemId) && reservations[i].getStatus().equals(status)) {
                total += reservations[i].getQuantity();
            }
        }
        return total;
    }

    public int getReservationCount() { return reservationCount; }
    public Reservation getReservation(int index) { return reservations[index]; }

    // =========================== CAMPUS CALENDAR ===========================

    /** Adds an entry and keeps the array sorted by start date (insertion sort step). */
    public void addCalendarEntry(CalendarEntry entry) throws InvalidInputException {
        if (calendarCount >= calendar.length) {
            throw new InvalidInputException("Calendar storage is full (" + MAX_CALENDAR + ").");
        }
        int pos = calendarCount;
        while (pos > 0 && calendar[pos - 1].getStart().isAfter(entry.getStart())) {
            calendar[pos] = calendar[pos - 1]; // shift later entries one place to the right
            pos--;
        }
        calendar[pos] = entry;
        calendarCount++;
    }

    /** Deletes by shifting every later entry one place to the left. */
    public CalendarEntry deleteCalendarEntry(String id) throws NotFoundException {
        int found = -1;
        for (int i = 0; i < calendarCount; i++) {
            if (calendar[i].getId().equalsIgnoreCase(id)) {
                found = i;
                break;
            }
        }
        if (found == -1) {
            throw new NotFoundException("calendar entry", id);
        }
        CalendarEntry removed = calendar[found];
        for (int i = found; i < calendarCount - 1; i++) {
            calendar[i] = calendar[i + 1];
        }
        calendar[calendarCount - 1] = null;
        calendarCount--;
        return removed;
    }

    /** Entries on that day that affect this stall (polymorphic appliesTo). */
    public CalendarEntry[] getCalendarFor(Vendor vendor, LocalDate day) {
        return getCalendarBetween(vendor, day, day);
    }

    /** Entries that overlap [from, to] and affect this stall; vendor null = every entry. */
    public CalendarEntry[] getCalendarBetween(Vendor vendor, LocalDate from, LocalDate to) {
        int count = 0;
        for (int i = 0; i < calendarCount; i++) {
            if (overlaps(calendar[i], vendor, from, to)) {
                count++;
            }
        }
        CalendarEntry[] result = new CalendarEntry[count];
        int index = 0;
        for (int i = 0; i < calendarCount; i++) {
            if (overlaps(calendar[i], vendor, from, to)) {
                result[index] = calendar[i];
                index++;
            }
        }
        return result;
    }

    private static boolean overlaps(CalendarEntry e, Vendor vendor, LocalDate from, LocalDate to) {
        boolean inRange = !e.getEnd().isBefore(from) && !e.getStart().isAfter(to);
        return inRange && (vendor == null || e.appliesTo(vendor));
    }

    public String nextCalendarId() {
        int max = 0;
        for (int i = 0; i < calendarCount; i++) {
            max = Math.max(max, numberPart(calendar[i].getId()));
        }
        return "C" + String.format("%03d", max + 1);
    }

    public int getCalendarCount() { return calendarCount; }
    public CalendarEntry getCalendarEntry(int index) { return calendar[index]; }

    // =========================== DISHES ===========================

    public void addDish(Dish dish) throws InvalidInputException {
        if (dishCount >= dishes.length) {
            throw new InvalidInputException("Dish storage is full (" + MAX_DISHES + ").");
        }
        Dish[] mine = getDishesByVendor(dish.getVendorId());
        for (int i = 0; i < mine.length; i++) {
            if (mine[i].getName().equalsIgnoreCase(dish.getName())) {
                throw new InvalidInputException("You already have a dish called " + mine[i].getName() + ".");
            }
        }
        dishes[dishCount] = dish;
        dishCount++;
    }

    public Dish findDish(String id) throws NotFoundException {
        for (int i = 0; i < dishCount; i++) {
            if (dishes[i].getId().equalsIgnoreCase(id)) {
                return dishes[i];
            }
        }
        throw new NotFoundException("dish", id);
    }

    public void deleteDish(String id) throws NotFoundException {
        int found = -1;
        for (int i = 0; i < dishCount; i++) {
            if (dishes[i].getId().equalsIgnoreCase(id)) {
                found = i;
                break;
            }
        }
        if (found == -1) {
            throw new NotFoundException("dish", id);
        }
        for (int i = found; i < dishCount - 1; i++) {
            dishes[i] = dishes[i + 1];
        }
        dishes[dishCount - 1] = null;
        dishCount--;
    }

    public Dish[] getDishesByVendor(String vendorId) {
        int count = 0;
        for (int i = 0; i < dishCount; i++) {
            if (dishes[i].getVendorId().equals(vendorId)) {
                count++;
            }
        }
        Dish[] result = new Dish[count];
        int index = 0;
        for (int i = 0; i < dishCount; i++) {
            if (dishes[i].getVendorId().equals(vendorId)) {
                result[index] = dishes[i];
                index++;
            }
        }
        return result;
    }

    public String nextDishId() {
        int max = 0;
        for (int i = 0; i < dishCount; i++) {
            max = Math.max(max, numberPart(dishes[i].getId()));
        }
        return "D" + String.format("%03d", max + 1);
    }

    public int getDishCount() { return dishCount; }
    public Dish getDish(int index) { return dishes[index]; }

    // =========================== HELPERS ===========================

    /** "F012" -> 12. Returns 0 if the id has no number. */
    private static int numberPart(String id) {
        String digits = "";
        for (int i = 0; i < id.length(); i++) {
            if (Character.isDigit(id.charAt(i))) {
                digits += id.charAt(i);
            }
        }
        if (digits.isEmpty()) {
            return 0;
        }
        try {
            return Integer.parseInt(digits);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
