package foodsaver;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * The shared food board. Nobody logs in to use it: a cafeteria stall with leftovers, or a
 * student or club with food left over from an event, takes a photo and puts it on the board,
 * for a price or for free. Everyone sees the same board.
 *
 * These are the rules for sharing food, changing it and handing it over. The web GUI
 * (ApiHandler) and the console's stall menu (Vendor) both call them, after checking that the
 * caller is the one who shared the food:
 *   - in the GUI, the browser that shared it sends the same private device key (see ApiHandler);
 *   - in the console, the stall that is logged in owns its own listings.
 */
public class FoodBoard {

    /** The places on campus people pick food up from (the residential colleges, KK = Kolej Kediaman). */
    public static final String[] PLACES = {"KK2", "KK3", "KK4", "KK5", "KK8", "KK10", "KK11", "KK12"};

    public static final int MAX_NAME = 60;
    public static final int MAX_PLACE = 40;
    public static final int MAX_NOTE = 140;

    /**
     * Puts food on the board.
     *
     * @param cooked     true = cooked meal (closes after 'hours'), false = packaged (closes at 23:59 on 'bestBefore')
     * @param price      normal price per portion; 0 = free
     * @param vendorId   the stall's ID, or "-" for a student or club
     * @param sharedBy   who is giving it away, shown on the board
     * @param place      where to collect it
     * @param photo      a photo saved by PhotoStore ("photos/P0001.jpg"), a sample photo, or "-" for none
     * @param note       an optional short note ("-" or empty = none)
     * @param ownerKey   the device key (GUI) or stall ID (console) that may change it later
     */
    public static FoodItem share(FoodSaverApp app, boolean cooked, String name, double price, int quantity,
                                 double weight, double hours, LocalDate bestBefore, String vendorId,
                                 String sharedBy, String place, String photo, String note, String ownerKey)
            throws InvalidInputException {
        LocalDateTime now = app.now();
        name = clean(name);
        sharedBy = clean(sharedBy);
        place = clean(place);
        note = clean(note);
        photo = photo == null || photo.trim().isEmpty() ? FoodItem.NONE : photo.trim();
        if (name.isEmpty()) {
            throw new InvalidInputException("Please enter the food's name.");
        }
        if (name.length() > MAX_NAME) {
            throw new InvalidInputException("The food's name can be at most " + MAX_NAME + " characters.");
        }
        if (price != 0 && (price < 0.5 || price > 100)) {
            throw new InvalidInputException("Normal price must be RM0 (free) or between RM0.50 and RM100.");
        }
        if (quantity < 1 || quantity > 500) {
            throw new InvalidInputException("Portions must be between 1 and 500.");
        }
        if (weight < 0.05 || weight > 3) {
            throw new InvalidInputException("Weight per portion must be between 0.05 and 3 kg.");
        }
        if (sharedBy.isEmpty() || sharedBy.equals(FoodItem.NONE)) {
            throw new InvalidInputException("Please say who is sharing it: your name, your club or your stall.");
        }
        if (sharedBy.length() > MAX_NAME) {
            throw new InvalidInputException("Who is sharing can be at most " + MAX_NAME + " characters.");
        }
        if (place.isEmpty() || place.equals(FoodItem.NONE)) {
            throw new InvalidInputException("Please say where people can collect it, e.g. KK12 Cafeteria.");
        }
        if (place.length() > MAX_PLACE) {
            throw new InvalidInputException("The place can be at most " + MAX_PLACE + " characters.");
        }
        if (note.length() > MAX_NOTE) {
            throw new InvalidInputException("The note can be at most " + MAX_NOTE + " characters.");
        }
        if (!photo.equals(FoodItem.NONE) && !app.getPhotos().exists(photo)) {
            throw new InvalidInputException("The photo " + photo + " was not found. Please add the photo again.");
        }
        LocalDateTime expires;
        if (cooked) {
            if (hours < 0.5 || hours > 12) {
                throw new InvalidInputException("Pickup must close in 0.5 to 12 hours.");
            }
            expires = now.plusMinutes(Math.round(hours * 60));
        } else {
            if (bestBefore == null) {
                throw new InvalidInputException("Please give a best-before date.");
            }
            if (bestBefore.isBefore(now.toLocalDate())) {
                throw new InvalidInputException("That food is already past its best-before date and cannot be listed.");
            }
            expires = bestBefore.atTime(23, 59);
        }
        DataStore store = app.getStore();
        FoodItem item = FoodItem.create(cooked ? "COOKED" : "PACKAGED", store.nextItemId(), vendorId, name,
                price, quantity, quantity, weight, now, expires, -1, FoodItem.ACTIVE);
        item.setSharing(sharedBy, place, photo, note, ownerKey);
        store.addItem(item);
        app.save();
        return item;
    }

    // =========================== WHO MAY CHANGE IT ===========================

    /** A listing that this device shared. Anyone else gets AccessDeniedException. */
    public static FoodItem findOwned(FoodSaverApp app, String itemId, String key) throws FoodSaverException {
        FoodItem item = app.getStore().findItem(itemId);
        if (!item.isOwnedBy(key)) {
            throw new AccessDeniedException("Only the phone or browser that shared " + item.getName()
                    + " can change it.", false);
        }
        return item;
    }

    /** A reservation for food this device shared. Anyone else gets AccessDeniedException. */
    public static Reservation findOwnedReservation(FoodSaverApp app, String code, String key)
            throws FoodSaverException {
        Reservation reservation = app.getStore().findReservation(code);
        FoodItem item = app.getStore().findItemOrNull(reservation.getItemId());
        if (item == null || !item.isOwnedBy(key)) {
            throw new AccessDeniedException("Only the phone or browser that shared this food can confirm "
                    + "its pickups.", false);
        }
        return reservation;
    }

    /** Every listing this device shared, in the order they were shared. */
    public static FoodItem[] itemsOwnedBy(DataStore store, String key) {
        int count = 0;
        for (int i = 0; i < store.getItemCount(); i++) {
            if (store.getItem(i).isOwnedBy(key)) {
                count++;
            }
        }
        FoodItem[] result = new FoodItem[count];
        int index = 0;
        for (int i = 0; i < store.getItemCount(); i++) {
            if (store.getItem(i).isOwnedBy(key)) {
                result[index] = store.getItem(i);
                index++;
            }
        }
        return result;
    }

    // =========================== CHANGING A LISTING ===========================

    public static FoodItem updateQuantity(FoodSaverApp app, FoodItem item, int quantity) throws InvalidInputException {
        if (!item.getStatus().equals(FoodItem.ACTIVE) || item.isExpired(app.now())) {
            throw new InvalidInputException("Only active, unexpired listings can be changed.");
        }
        if (quantity < 0 || quantity > 500) {
            throw new InvalidInputException("Portions left must be between 0 and 500.");
        }
        item.setQuantity(quantity);
        app.save();
        return item;
    }

    /** Throws if someone is still coming to collect this item. */
    public static void checkCanRemove(FoodSaverApp app, FoodItem item) throws InvalidInputException {
        if (app.getStore().countReservationsForItem(item.getId(), true) > 0) {
            throw new InvalidInputException("People are still coming to collect this food. "
                    + "Mark their pickups as collected or no-show first.");
        }
    }

    /**
     * Takes a listing off the board. Returns true if it was deleted from the array (never reserved),
     * false if it was kept as REMOVED so the reports stay correct.
     */
    public static boolean remove(FoodSaverApp app, FoodItem item) throws FoodSaverException {
        DataStore store = app.getStore();
        checkCanRemove(app, item);
        boolean deleted;
        if (store.countReservationsForItem(item.getId(), false) == 0) {
            store.deleteItem(item.getId()); // never reserved: delete completely
            deleted = true;
        } else {
            item.remove(); // keep it for reservation history and reports
            deleted = false;
        }
        app.save();
        return deleted;
    }

    // =========================== HANDING IT OVER ===========================

    public static Reservation confirmPickup(FoodSaverApp app, Reservation reservation) throws InvalidInputException {
        reservation.markCollected();
        app.save();
        return reservation;
    }

    /** Marks a no-show and returns the student (who may now be blocked), or null if unknown. */
    public static Student markNoShow(FoodSaverApp app, Reservation reservation) throws InvalidInputException {
        reservation.markNoShow();
        Student student = app.getStore().findStudent(reservation.getStudentId());
        if (student != null) {
            student.addNoShow();
        }
        app.save();
        return student;
    }

    // =========================== DISCOUNTS ===========================

    /** [AI] Suggest a discount. Falls back to the time-based rule if the AI is unavailable. */
    public static DiscountAdvice suggestDiscount(FoodSaverApp app, FoodItem item) throws InvalidInputException {
        LocalDateTime now = app.now();
        if (!item.isAvailable(now)) {
            throw new InvalidInputException("That listing is not available any more.");
        }
        if (item.isFree()) {
            throw new InvalidInputException(item.getName() + " is already free.");
        }
        int ruleDiscount = item.getRuleDiscount(now);
        long minutes = item.minutesLeft(now);
        String prompt = "You advise a university cafeteria stall in Malaysia on pricing leftover food so it sells "
                + "before it is thrown away, while the stall still earns something. Item: " + item.getName()
                + " (" + item.getType() + "). Normal price: " + FoodSaverApp.money(item.getOriginalPrice())
                + ". Portions left: " + item.getQuantity() + ". Time until it must be gone: "
                + FoodSaverApp.formatDuration(minutes) + ". Current automatic discount: " + ruleDiscount + "%. "
                + "Reply in EXACTLY this format and nothing else:\nDISCOUNT: <whole number from 0 to "
                + FoodItem.MAX_DISCOUNT + ">\nREASON: <one short sentence>";
        try {
            String reply = app.getAi().ask(prompt);
            int suggested = parseDiscount(reply);
            int reasonAt = reply.toUpperCase().indexOf("REASON:");
            String reason = reasonAt >= 0 ? reply.substring(reasonAt + 7).trim() : reply;
            return new DiscountAdvice(item, suggested, reason, ruleDiscount, item.getDiscountPercent(now), true, null);
        } catch (AIServiceException e) {
            app.getAi().logFallback(e.getMessage());
            int suggested = ruleDiscount;
            if (item.getQuantity() > 10 && minutes < 120) {
                suggested = Math.min(FoodItem.MAX_DISCOUNT, ruleDiscount + 10); // lots left, little time
            }
            String reason = "Rule-based: based on time left" + (suggested > ruleDiscount ? " plus a large surplus." : ".");
            return new DiscountAdvice(item, suggested, reason, ruleDiscount, item.getDiscountPercent(now), false,
                    e.getMessage());
        }
    }

    /** Accepts a deeper discount (max 80%). The price never goes back up. */
    public static FoodItem applyDiscount(FoodSaverApp app, FoodItem item, int percent) throws InvalidInputException {
        LocalDateTime now = app.now();
        if (!item.isAvailable(now)) {
            throw new InvalidInputException("That listing is not available any more.");
        }
        int current = item.getDiscountPercent(now);
        if (!item.isFree() && percent <= current) {
            throw new InvalidInputException(percent + "% is not deeper than the current " + current
                    + "%, so the price stays as it is.");
        }
        item.setCustomDiscount(percent); // throws above 80% and for free food
        app.save();
        return item;
    }

    /** Reads the number after "DISCOUNT:" by hand. Throws if the AI did not follow the format. */
    private static int parseDiscount(String reply) throws AIServiceException {
        int at = reply.toUpperCase().indexOf("DISCOUNT:");
        if (at < 0) {
            throw new AIServiceException("AI reply did not contain a DISCOUNT line.");
        }
        int pos = at + 9;
        while (pos < reply.length() && !Character.isDigit(reply.charAt(pos))) {
            pos++;
        }
        String digits = "";
        while (pos < reply.length() && Character.isDigit(reply.charAt(pos)) && digits.length() < 3) {
            digits += reply.charAt(pos);
            pos++;
        }
        if (digits.isEmpty()) {
            throw new AIServiceException("AI reply did not contain a discount number.");
        }
        return Math.max(0, Math.min(FoodItem.MAX_DISCOUNT, Integer.parseInt(digits)));
    }

    private static String clean(String text) {
        return InputHelper.clean(text == null ? "" : text);
    }
}
