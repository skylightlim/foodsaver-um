package foodsaver;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

/**
 * The web GUI's door into the backend. Every button in the browser sends one
 * request here; this class calls the same Java methods the console menu uses
 * (FoodBoard.share, Student.reserve, Admin.generateWasteReport, ...) and
 * answers with JSON. Business-rule problems are custom exceptions: they are
 * caught below and sent back with their class name, so the GUI can show
 * e.g. "InsufficientStockException: Only 2 portion(s) of ... left".
 *
 * Nobody logs in to share or reserve food: everyone sees the same board. Each browser
 * makes up a long random "device key" the first time it opens the app, keeps it, and
 * sends it in the X-Device header. Java saves that key with the food the browser shares
 * (so only that browser can change it or confirm its pickups) and with the Student it
 * creates when the browser first reserves something. Only the Campus Sustainability
 * Office logs in, with a PIN; its session token comes in the X-Session header.
 *
 * Requests: GET with a query string, POST with a form body (name=value&...).
 * POST /api/photos is the exception: its body is the photo itself (image/jpeg, png or webp).
 */
public class ApiHandler implements HttpHandler {

    private static final int MAX_BODY = 64 * 1024;
    private static final String PHOTO_ROUTE = "/api/photos";

    private final FoodSaverApp app;
    private final SessionStore sessions = new SessionStore();

    public ApiHandler(FoodSaverApp app) {
        this.app = app;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            WebServer.addCorsHeaders(exchange);
            String method = exchange.getRequestMethod();
            if (method.equals("OPTIONS")) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }
            String path = exchange.getRequestURI().getPath();
            Params query = Params.parse(exchange.getRequestURI().getRawQuery());
            boolean photo = method.equals("POST") && path.equals(PHOTO_ROUTE);
            byte[] raw = photo ? readRaw(exchange, PhotoStore.MAX_BYTES + 1) : null;
            Params form = method.equals("POST") && !photo ? Params.parse(readBody(exchange)) : new Params();
            Request request = new Request(exchange.getRequestHeaders().getFirst("X-Session"),
                    exchange.getRequestHeaders().getFirst("X-Device"), raw);

            int status = 200;
            String body;
            try {
                JsonWriter json = new JsonWriter();
                route(method, path, query, form, request, json);
                body = json.toString();
            } catch (FoodSaverException e) {
                status = statusFor(e);
                body = errorJson(e.getClass().getSimpleName(), e.getMessage());
            } catch (RuntimeException e) {
                e.printStackTrace();
                status = 500;
                body = errorJson("ServerError", "The Java backend hit an unexpected problem: " + e);
            } finally {
                app.getAi().setCurrentUser("-");
            }
            send(exchange, status, body);
        } finally {
            exchange.close();
        }
    }

    // =========================== ROUTES ===========================

    /** Who is asking: the admin's session token (or null) and the browser's device key (or null). */
    private static class Request {
        final String token;
        final String deviceKey;
        final byte[] photo;

        Request(String token, String deviceKey, byte[] photo) {
            this.token = token;
            this.deviceKey = deviceKey;
            this.photo = photo;
        }
    }

    private void route(String method, String path, Params q, Params f, Request r, JsonWriter j)
            throws FoodSaverException {
        switch (method + " " + path) {
            // ----- everyone, no login -----
            case "GET /api/status": status(j); break;
            case "GET /api/items": browse(q, r, j); break;
            case "GET /api/places": places(j); break;
            case "GET /api/impact": campusImpact(j); break;
            case "POST /api/ai-meal": aiMeal(f, r, j); break;

            // ----- sharing food (the browser that shared it manages it) -----
            case "POST /api/photos": uploadPhoto(r, j); break;
            case "POST /api/share": share(device(r), f, j); break;
            case "GET /api/mine": mine(device(r), j); break;
            case "POST /api/shared/quantity": updateQuantity(device(r), f, j); break;
            case "POST /api/shared/remove": removeListing(device(r), f, j); break;
            case "POST /api/shared/pickup": pickup(device(r), f, j); break;
            case "POST /api/shared/no-show": noShow(device(r), f, j); break;
            case "POST /api/shared/ai-discount": aiDiscount(device(r), f, j); break;
            case "POST /api/shared/apply-discount": applyDiscount(device(r), f, j); break;

            // ----- reserving food -----
            case "POST /api/reserve": reserve(device(r), f, j); break;
            case "POST /api/cancel": cancel(device(r), f, j); break;

            // ----- stalls: plan how much to cook (any stall, no login) -----
            case "GET /api/stalls": stalls(j); break;
            case "GET /api/stalls/plan": plan(stall(q), q, j); break;
            case "POST /api/stalls/plan-ai": planAdvice(stall(f), f, j); break;
            case "GET /api/stalls/heads-up": headsUp(stall(q), j); break;
            case "POST /api/stalls/dishes": addDish(stall(f), f, j); break;
            case "POST /api/stalls/dishes/update": updateDish(stall(f), f, j); break;
            case "POST /api/stalls/dishes/remove": removeDish(stall(f), f, j); break;

            // ----- the campus office (the only login) -----
            case "POST /api/login": login(f, j); break;
            case "POST /api/logout": sessions.remove(r.token == null ? "" : r.token); ok(j); break;
            case "GET /api/me": writeUserResponse(j, admin(r.token)); break;
            case "GET /api/admin/vendors": adminVendors(admin(r.token), j); break;
            case "POST /api/admin/vendors": registerVendor(admin(r.token), f, j); break;
            case "GET /api/admin/items": adminItems(admin(r.token), j); break;
            case "GET /api/admin/students": adminStudents(admin(r.token), j); break;
            case "POST /api/admin/unblock": unblock(admin(r.token), f, j); break;
            case "GET /api/admin/impact": adminImpact(admin(r.token), q, j); break;
            case "POST /api/admin/report": wasteReport(admin(r.token), f, j); break;
            case "GET /api/admin/files": files(admin(r.token), j); break;
            case "GET /api/admin/calendar": adminCalendar(admin(r.token), j); break;
            case "POST /api/admin/calendar": addCalendarEntry(admin(r.token), f, j); break;
            case "POST /api/admin/calendar/remove": removeCalendarEntry(admin(r.token), f, j); break;
            case "POST /api/admin/reset": resetData(admin(r.token), j); break;

            default:
                throw new NotFoundException("There is no " + method + " " + path + " in the FoodSaver API.");
        }
    }

    // =========================== DEVICE KEY, STALLS AND THE ADMIN ===========================

    /** This browser's device key. Made up by the browser: long and random, so nobody can guess another's. */
    private static String device(Request r) throws AccessDeniedException {
        String key = r.deviceKey == null ? "" : r.deviceKey.trim();
        if (!key.matches("[A-Za-z0-9_-]{16,64}")) {
            throw new AccessDeniedException("This browser did not send its device key, so FoodSaver can't tell "
                    + "which food is yours. Reload the page and try again.", false);
        }
        return key;
    }

    /** The stall named by the 'stall' parameter (e.g. V001). */
    private Vendor stall(Params p) throws FoodSaverException {
        String id = p.require("stall", "Stall");
        Vendor vendor = app.getStore().findVendor(id);
        if (vendor == null) {
            throw new NotFoundException("stall", id);
        }
        return vendor;
    }

    private Admin admin(String token) throws AccessDeniedException {
        String userId = sessions.findUserId(token);
        User user = userId == null ? null : app.getStore().findUser(userId);
        if (user == null) {
            throw new AccessDeniedException("Please sign in as the campus office first (your session may have "
                    + "ended when the backend restarted).", true);
        }
        if (!(user instanceof Admin)) {
            throw new AccessDeniedException("Only the campus office can do that.", false);
        }
        return (Admin) user;
    }

    // =========================== EVERYONE ===========================

    private void status(JsonWriter j) {
        LocalDateTime now = app.now();
        DataStore store = app.getStore();
        String aiProblem = app.getAi().getConfigProblem();
        j.beginObject();
        j.field("app", "FoodSaver UM");
        j.field("mode", "java");
        j.field("backend", "Java " + System.getProperty("java.version"));
        j.field("serverTime", now);
        j.field("startedAt", app.getStartedAt());
        j.field("loadedFromFiles", app.isLoadedFromFiles());
        j.field("loadMessage", app.getLoadMessage());
        j.field("aiConfigured", aiProblem == null);
        j.field("aiProblem", aiProblem);
        j.name("counts").beginObject();
        j.field("users", store.getUserCount());
        j.field("items", store.getItemCount());
        j.field("reservations", store.getReservationCount());
        j.field("available", store.getAvailableItems(now).length);
        j.endObject();
        j.name("rules").beginObject();
        j.field("maxPending", Student.MAX_PENDING);
        j.field("maxPortions", Student.MAX_PORTIONS);
        j.field("noShowLimit", Student.NO_SHOW_LIMIT);
        j.field("maxDiscount", FoodItem.MAX_DISCOUNT);
        j.endObject();
        j.endObject();
    }

    /** Only the campus office logs in. Students and stalls just use the app. */
    private void login(Params f, JsonWriter j) throws FoodSaverException {
        User user = app.authenticate(f.require("id", "User ID"), f.require("pin", "PIN"));
        if (!(user instanceof Admin)) {
            throw new AccessDeniedException("Students and stalls don't need to log in any more: just use the app. "
                    + "Only the campus office signs in here.", false);
        }
        writeSession(j, user, sessions.create(user));
    }

    private void writeSession(JsonWriter j, User user, String token) {
        j.beginObject();
        j.field("token", token);
        j.name("user");
        user.writeJson(j, app);
        j.endObject();
    }

    private void writeUserResponse(JsonWriter j, User user) {
        j.beginObject();
        j.name("user");
        user.writeJson(j, app);
        j.endObject();
    }

    /**
     * The food board, the same for everyone: available food matching a keyword, a max price
     * (0 = free only) and a place, cheapest first. 'mine' marks food this browser shared.
     */
    private void browse(Params q, Request r, JsonWriter j) throws InvalidInputException {
        LocalDateTime now = app.now();
        double max = Double.MAX_VALUE;
        if (q.has("max")) {
            max = q.getDouble("max", "Max price");
            if (max < 0) {
                throw new InvalidInputException("Max price can't be below RM0.");
            }
        }
        FoodItem[] items = app.getStore().search(q.get("q"), max, q.get("place"), now);
        j.beginObject();
        j.field("serverTime", now);
        j.field("count", items.length);
        j.name("items").beginArray();
        for (int i = 0; i < items.length; i++) {
            writeItem(j, items[i], now, r.deviceKey);
        }
        j.endArray();
        j.endObject();
    }

    /** Where food can be collected, and the stalls someone can share as. */
    private void places(JsonWriter j) {
        Vendor[] stalls = app.getStore().getVendors();
        j.beginObject();
        j.name("places").beginArray();
        for (int i = 0; i < FoodBoard.PLACES.length; i++) {
            j.value(FoodBoard.PLACES[i]);
        }
        j.endArray();
        j.name("stalls");
        writeStalls(j, stalls);
        j.field("maxName", FoodBoard.MAX_NAME);
        j.field("maxNote", FoodBoard.MAX_NOTE);
        j.field("maxPhotoBytes", PhotoStore.MAX_BYTES);
        j.endObject();
    }

    private void stalls(JsonWriter j) {
        j.beginObject();
        j.name("stalls");
        writeStalls(j, app.getStore().getVendors());
        j.endObject();
    }

    private static void writeStalls(JsonWriter j, Vendor[] stalls) {
        j.beginArray();
        for (int i = 0; i < stalls.length; i++) {
            j.beginObject();
            j.field("id", stalls[i].getId());
            j.field("stallName", stalls[i].getStallName());
            j.field("location", stalls[i].getLocation());
            j.endObject();
        }
        j.endArray();
    }

    /** Campus-wide totals since the start, for everyone to see. */
    private void campusImpact(JsonWriter j) {
        j.beginObject();
        j.name("stats");
        writeStats(j, ImpactStats.calculate(app.getStore(), ImpactStats.ALL_TIME, app.now(), null, null));
        j.endObject();
    }

    // =========================== SHARING FOOD ===========================

    /** Saves a photo (the request body) and answers with its path, to send with /api/share. */
    private void uploadPhoto(Request r, JsonWriter j) throws FoodSaverException {
        device(r); // only the app uploads photos
        String path = app.getPhotos().save(r.photo);
        j.beginObject().field("photo", path).endObject();
    }

    /** Anyone shares food: as a stall (pick it from the list) or as a student or club. */
    private void share(String key, Params f, JsonWriter j) throws FoodSaverException {
        String type = f.require("type", "Food type");
        boolean cooked;
        if (type.equalsIgnoreCase("COOKED")) {
            cooked = true;
        } else if (type.equalsIgnoreCase("PACKAGED")) {
            cooked = false;
        } else {
            throw new InvalidInputException("Food type must be COOKED or PACKAGED.");
        }
        double hours = cooked ? f.getDouble("hours", "Hours until pickup closes") : 0;
        LocalDate bestBefore = cooked ? null : f.getDate("bestBefore", "Best-before date");
        double price = f.has("free") ? 0 : f.getDouble("price", "Normal price");
        String vendorId = FoodItem.NONE;
        String sharedBy = f.get("sharedBy");
        String place = f.get("place");
        if (f.has("stall")) { // sharing for a stall: its name and place come from the stall
            Vendor vendor = stall(f);
            vendorId = vendor.getId();
            sharedBy = vendor.getStallName();
            place = vendor.getLocation();
        }
        FoodItem item = FoodBoard.share(app, cooked, f.get("name"), price, f.getInt("quantity", "Portions"),
                f.has("weight") ? f.getDouble("weight", "Weight per portion") : (cooked ? 0.4 : 0.25), hours,
                bestBefore, vendorId, sharedBy, place, f.get("photo"), f.get("note"), key);
        writeItemResponse(j, item, key);
    }

    /** Everything that belongs to this browser: its pickups, the food it shared, and its impact. */
    private void mine(String key, JsonWriter j) {
        LocalDateTime now = app.now();
        DataStore store = app.getStore();
        Student student = store.findStudentByDevice(key);
        FoodItem[] shared = FoodBoard.itemsOwnedBy(store, key);
        j.beginObject();
        j.field("serverTime", now);
        j.name("student");
        if (student == null) {
            j.nullValue();
        } else {
            student.writeJson(j, app);
        }
        j.name("pickups").beginArray();
        if (student != null) {
            Reservation[] list = store.getReservationsByStudent(student.getId());
            for (int i = list.length - 1; i >= 0; i--) { // newest first
                writeReservation(j, list[i], now);
            }
        }
        j.endArray();
        j.name("shared").beginArray();
        for (int i = shared.length - 1; i >= 0; i--) { // newest first
            writeItemWithPickups(j, shared[i], now, key);
        }
        j.endArray();
        j.name("stats");
        if (student == null) {
            j.nullValue();
        } else {
            writeStats(j, student.getImpact(app));
        }
        j.endObject();
    }

    /** A listing plus everyone who reserved it: what the person who shared it needs at pickup time. */
    private void writeItemWithPickups(JsonWriter j, FoodItem item, LocalDateTime now, String key) {
        j.beginObject();
        j.name("item");
        writeItem(j, item, now, key);
        j.name("pickups").beginArray();
        DataStore store = app.getStore();
        for (int i = store.getReservationCount() - 1; i >= 0; i--) {
            Reservation r = store.getReservation(i);
            if (r.getItemId().equals(item.getId())) {
                writeReservation(j, r, now);
            }
        }
        j.endArray();
        j.endObject();
    }


    // =========================== RESERVING ===========================

    /** Reserves food. The first time, this browser becomes a Student with the name typed in. */
    private void reserve(String key, Params f, JsonWriter j) throws FoodSaverException {
        Reservation r = app.reserveForDevice(key, f.get("name"), f.require("itemId", "Food ID"),
                f.getInt("portions", "Portions"));
        Student s = app.getStore().findStudentByDevice(key);
        j.beginObject();
        j.name("reservation");
        writeReservation(j, r, app.now());
        j.name("student");
        s.writeJson(j, app);
        j.endObject();
    }

    private void cancel(String key, Params f, JsonWriter j) throws FoodSaverException {
        Student s = app.getStore().findStudentByDevice(key);
        if (s == null) {
            throw new AccessDeniedException("This browser has not reserved anything yet.", false);
        }
        Reservation r = s.cancel(app, f.require("code", "Pickup code"));
        j.beginObject();
        j.name("reservation");
        writeReservation(j, r, app.now());
        j.endObject();
    }

    /** [AI] Best meal for a budget. Anyone can ask. */
    private void aiMeal(Params f, Request r, JsonWriter j) throws FoodSaverException {
        Student s = r.deviceKey == null ? null : app.getStore().findStudentByDevice(r.deviceKey);
        app.getAi().setCurrentUser(s == null ? "guest" : s.getId());
        MealPlan plan = Student.suggestMeal(app, f.getDouble("budget", "Budget"));
        LocalDateTime now = app.now();
        j.beginObject();
        writeAIResult(j, plan);
        j.field("budget", plan.getBudget());
        j.field("total", plan.getTotal());
        j.field("left", plan.getBudget() - plan.getTotal());
        j.field("aiText", plan.getAiText());
        j.name("picks").beginArray();
        FoodItem[] picks = plan.getPicks();
        for (int i = 0; i < picks.length; i++) {
            writeItem(j, picks[i], now, r.deviceKey);
        }
        j.endArray();
        j.endObject();
    }

    // =========================== MANAGING FOOD THIS BROWSER SHARED ===========================

    private void updateQuantity(String key, Params f, JsonWriter j) throws FoodSaverException {
        FoodItem item = FoodBoard.findOwned(app, f.require("itemId", "Food ID"), key);
        FoodBoard.updateQuantity(app, item, f.getInt("quantity", "Portions left"));
        writeItemResponse(j, item, key);
    }

    private void removeListing(String key, Params f, JsonWriter j) throws FoodSaverException {
        FoodItem item = FoodBoard.findOwned(app, f.require("itemId", "Food ID"), key);
        boolean deleted = FoodBoard.remove(app, item);
        j.beginObject();
        j.field("itemId", item.getId());
        j.field("deleted", deleted);
        j.field("message", deleted ? "Deleted: nobody had reserved it."
                : "Taken off the board. It stays in the history so the reports remain correct.");
        j.endObject();
    }

    private void pickup(String key, Params f, JsonWriter j) throws FoodSaverException {
        Reservation r = FoodBoard.findOwnedReservation(app, f.require("code", "Pickup code"), key);
        FoodBoard.confirmPickup(app, r);
        j.beginObject();
        j.name("reservation");
        writeReservation(j, r, app.now());
        j.endObject();
    }

    private void noShow(String key, Params f, JsonWriter j) throws FoodSaverException {
        Reservation r = FoodBoard.findOwnedReservation(app, f.require("code", "Pickup code"), key);
        Student student = FoodBoard.markNoShow(app, r);
        j.beginObject();
        j.name("reservation");
        writeReservation(j, r, app.now());
        j.name("student");
        if (student == null) {
            j.nullValue();
        } else {
            student.writeJson(j, app);
        }
        j.endObject();
    }

    private void aiDiscount(String key, Params f, JsonWriter j) throws FoodSaverException {
        FoodItem item = FoodBoard.findOwned(app, f.require("itemId", "Food ID"), key);
        app.getAi().setCurrentUser(item.isFromStall() ? item.getVendorId() : "guest");
        DiscountAdvice advice = FoodBoard.suggestDiscount(app, item);
        j.beginObject();
        writeAIResult(j, advice);
        j.field("itemId", advice.getItem().getId());
        j.field("suggested", advice.getSuggested());
        j.field("reason", advice.getReason());
        j.field("ruleDiscount", advice.getRuleDiscount());
        j.field("currentDiscount", advice.getCurrentDiscount());
        j.field("currentPrice", advice.getItem().getCurrentPrice(app.now()));
        j.field("newPrice", advice.getNewPrice());
        j.field("deeper", advice.isDeeper());
        j.endObject();
    }

    private void applyDiscount(String key, Params f, JsonWriter j) throws FoodSaverException {
        FoodItem item = FoodBoard.findOwned(app, f.require("itemId", "Food ID"), key);
        FoodBoard.applyDiscount(app, item, f.getInt("percent", "Discount"));
        writeItemResponse(j, item, key);
    }

    // =========================== STALLS: PLAN AHEAD (waste prevention) ===========================

    private LocalDate planDate(Params p) throws InvalidInputException {
        return p.has("date") ? p.getDate("date", "Day") : app.now().toLocalDate();
    }

    private void plan(Vendor v, Params q, JsonWriter j) throws InvalidInputException {
        writePlan(j, v.planDay(app, planDate(q)), v);
    }

    private void planAdvice(Vendor v, Params f, JsonWriter j) throws InvalidInputException {
        app.getAi().setCurrentUser(v.getId());
        PrepAdvice advice = v.askPrepAdvice(app, planDate(f));
        j.beginObject();
        writeAIResult(j, advice);
        j.field("text", advice.getText());
        j.name("plan");
        writePlan(j, advice.getPlan(), v);
        j.endObject();
    }

    /** Holidays and events in the next 3 days that change this stall's crowd. */
    private void headsUp(Vendor v, JsonWriter j) {
        LocalDate today = app.now().toLocalDate();
        CalendarEntry[] soon = app.getStore().getCalendarBetween(v, today, today.plusDays(3));
        j.beginObject();
        j.field("today", today.toString());
        j.name("entries").beginArray();
        for (int i = 0; i < soon.length; i++) {
            writeCalendarEntry(j, soon[i], today, null);
        }
        j.endArray();
        j.endObject();
    }

    private void addDish(Vendor v, Params f, JsonWriter j) throws FoodSaverException {
        Dish dish = v.addDish(app, f.get("name"), f.require("type", "Dish type"),
                f.getInt("usual", "Usual portions"));
        j.beginObject().field("id", dish.getId()).field("name", dish.getName()).endObject();
    }

    private void updateDish(Vendor v, Params f, JsonWriter j) throws FoodSaverException {
        Dish dish = v.updateDish(app, f.require("dishId", "Dish ID"), f.getInt("usual", "Usual portions"));
        j.beginObject().field("id", dish.getId()).field("usual", dish.getUsualPortions()).endObject();
    }

    private void removeDish(Vendor v, Params f, JsonWriter j) throws FoodSaverException {
        v.removeDish(app, f.require("dishId", "Dish ID"));
        ok(j);
    }

    private void writePlan(JsonWriter j, PrepPlan plan, Vendor v) {
        DataStore store = app.getStore();
        LocalDate today = app.now().toLocalDate();
        j.beginObject();
        j.field("today", today.toString());
        j.field("date", plan.getDay().toString());
        j.field("dayLabel", PrepPlanner.dayLabel(plan.getDay()));
        j.field("maxDate", today.plusDays(PrepPlanner.PLAN_AHEAD_DAYS - 1).toString());
        j.field("effect", plan.getEffect());
        j.field("effectText", CalendarEntry.describeEffect(plan.getEffect()));
        j.field("historyDays", PrepPlanner.HISTORY_DAYS);
        j.field("usualTotal", plan.getUsualTotal());
        j.field("suggestedTotal", plan.getSuggestedTotal());
        j.field("adviceText", plan.toAdviceText());
        j.name("entries").beginArray();
        CalendarEntry[] entries = plan.getEntries();
        for (int i = 0; i < entries.length; i++) {
            writeCalendarEntry(j, entries[i], today, null);
        }
        j.endArray();
        j.name("upcoming").beginArray(); // everything coming up for this stall, for the "Coming up" list
        CalendarEntry[] upcoming = store.getCalendarBetween(v, today, today.plusDays(PrepPlanner.LOOK_AHEAD_DAYS));
        for (int i = 0; i < upcoming.length; i++) {
            writeCalendarEntry(j, upcoming[i], today, null);
        }
        j.endArray();
        j.name("days").beginArray();   // the week ahead, for the day picker
        for (int d = 0; d < 7; d++) {
            LocalDate day = today.plusDays(d);
            CalendarEntry[] on = store.getCalendarFor(v, day);
            j.beginObject();
            j.field("date", day.toString());
            j.field("effect", PrepPlanner.combinedEffect(on));
            j.name("names").beginArray();
            for (int i = 0; i < on.length; i++) {
                j.value(on[i].getName());
            }
            j.endArray();
            j.endObject();
        }
        j.endArray();
        j.name("dishes").beginArray();
        Dish[] dishes = plan.getDishes();
        for (int i = 0; i < dishes.length; i++) {
            j.beginObject();
            j.field("id", dishes[i].getId());
            j.field("name", dishes[i].getName());
            j.field("type", dishes[i].getType());
            j.field("usual", dishes[i].getUsualPortions());
            j.field("typicalWaste", plan.getTypicalWaste()[i]);
            j.field("wasteDays", plan.getWasteSamples()[i]);
            j.field("suggested", plan.getSuggested()[i]);
            j.field("change", plan.getSuggested()[i] - dishes[i].getUsualPortions());
            j.endObject();
        }
        j.endArray();
        j.endObject();
    }

    /** One calendar entry; stalls != null also lists which stalls it affects (admin view). */
    private void writeCalendarEntry(JsonWriter j, CalendarEntry e, LocalDate today, Vendor[] stalls) {
        j.beginObject();
        j.field("id", e.getId());
        j.field("type", e.getType());
        j.field("typeLabel", e.getTypeLabel());
        j.field("name", e.getName());
        j.field("start", e.getStart().toString());
        j.field("end", e.getEnd().toString());
        j.field("place", e.getPlace());
        j.field("effect", e.getEffect());
        j.field("effectText", e.describeEffect());
        j.field("reason", e.getReason());
        j.field("source", e.getSource());
        j.field("past", !e.isCurrentOrUpcoming(today));
        j.field("daysAway", ChronoUnit.DAYS.between(today, e.getStart()));
        if (stalls != null) {
            j.name("stalls").beginArray();
            for (int i = 0; i < stalls.length; i++) {
                if (e.appliesTo(stalls[i])) { // polymorphism: holidays affect all, events only nearby stalls
                    j.value(stalls[i].getStallName());
                }
            }
            j.endArray();
        }
        j.endObject();
    }

    // =========================== ADMIN ===========================

    private void adminCalendar(Admin a, JsonWriter j) {
        DataStore store = app.getStore();
        LocalDate today = app.now().toLocalDate();
        Vendor[] stalls = store.getVendors();
        j.beginObject();
        j.field("today", today.toString());
        j.field("stallCount", stalls.length);
        j.name("entries").beginArray();
        for (int i = 0; i < store.getCalendarCount(); i++) {
            writeCalendarEntry(j, store.getCalendarEntry(i), today, stalls);
        }
        j.endArray();
        j.endObject();
    }

    private void addCalendarEntry(Admin a, Params f, JsonWriter j) throws InvalidInputException {
        LocalDate start = f.getDate("start", "Start date");
        LocalDate end = f.has("end") ? f.getDate("end", "End date") : start;
        Integer effect = f.has("effect") ? Integer.valueOf(f.getInt("effect", "Crowd effect")) : null;
        CalendarEntry e = a.addCalendarEntry(app, f.require("type", "Type"), f.get("name"), start, end,
                f.get("place"), effect);
        j.beginObject();
        j.name("entry");
        writeCalendarEntry(j, e, app.now().toLocalDate(), app.getStore().getVendors());
        j.endObject();
    }

    private void removeCalendarEntry(Admin a, Params f, JsonWriter j) throws NotFoundException,
            InvalidInputException {
        CalendarEntry removed = a.removeCalendarEntry(app, f.require("entryId", "Calendar entry ID"));
        j.beginObject().field("removed", removed.getName()).endObject();
    }

    private void resetData(Admin a, JsonWriter j) {
        String message = a.resetToSampleData(app);
        j.beginObject().field("message", message).endObject();
    }

    private void adminVendors(Admin a, JsonWriter j) {
        LocalDateTime now = app.now();
        Vendor[] vendors = app.getStore().getVendors();
        j.beginObject();
        j.name("vendors").beginArray();
        for (int i = 0; i < vendors.length; i++) {
            FoodItem[] items = app.getStore().getItemsByVendor(vendors[i].getId());
            int live = 0;
            for (int k = 0; k < items.length; k++) {
                if (items[k].isAvailable(now)) {
                    live++;
                }
            }
            j.beginObject();
            j.field("id", vendors[i].getId());
            j.field("owner", vendors[i].getName());
            j.field("stallName", vendors[i].getStallName());
            j.field("location", vendors[i].getLocation());
            j.field("listings", items.length);
            j.field("live", live);
            j.name("stats");
            writeStats(j, vendors[i].getImpact(app));
            j.endObject();
        }
        j.endArray();
        j.endObject();
    }

    private void registerVendor(Admin a, Params f, JsonWriter j) throws InvalidInputException {
        Vendor vendor = a.registerVendor(app, f.get("name"), f.get("stall"), f.get("location"), f.get("pin"));
        writeUserResponse(j, vendor);
    }

    private void adminItems(Admin a, JsonWriter j) {
        LocalDateTime now = app.now();
        j.beginObject();
        j.field("serverTime", now);
        j.name("items");
        FoodItem[] all = app.getStore().getAllItems();
        j.beginArray();
        for (int i = all.length - 1; i >= 0; i--) {
            writeItem(j, all[i], now, null);
        }
        j.endArray();
        j.endObject();
    }

    private void adminStudents(Admin a, JsonWriter j) {
        Student[] students = app.getStore().getStudents();
        j.beginObject();
        j.name("students").beginArray();
        for (int i = 0; i < students.length; i++) {
            students[i].writeJson(j, app);
        }
        j.endArray();
        j.endObject();
    }

    private void unblock(Admin a, Params f, JsonWriter j) throws FoodSaverException {
        writeUserResponse(j, a.unblockStudent(app, f.require("studentId", "Student ID")));
    }

    private void adminImpact(Admin a, Params q, JsonWriter j) throws InvalidInputException {
        int days = q.has("days") ? q.getInt("days", "Days") : 7;
        if (days < 1 || days > 365) {
            throw new InvalidInputException("Report period must be 1 to 365 days.");
        }
        LocalDateTime now = app.now();
        LocalDateTime since = now.minusDays(days);
        DataStore store = app.getStore();
        Vendor[] vendors = store.getVendors();
        j.beginObject();
        j.field("days", days);
        j.field("since", since);
        j.field("serverTime", now);
        j.name("stats");
        writeStats(j, ImpactStats.calculate(store, since, now, null, null));
        j.name("vendors").beginArray();
        for (int i = 0; i < vendors.length; i++) {
            j.beginObject();
            j.field("id", vendors[i].getId());
            j.field("stallName", vendors[i].getStallName());
            j.field("location", vendors[i].getLocation());
            j.name("stats");
            writeStats(j, ImpactStats.calculate(store, since, now, vendors[i].getId(), null));
            j.endObject();
        }
        j.endArray();
        j.endObject();
    }

    private void wasteReport(Admin a, Params f, JsonWriter j) throws FoodSaverException {
        app.getAi().setCurrentUser(a.getId());
        WasteReport report = a.generateWasteReport(app, f.getInt("days", "Days"));
        j.beginObject();
        writeAIResult(j, report);
        j.field("days", report.getDays());
        j.field("narrative", report.getNarrative());
        j.field("fullText", report.getFullText());
        j.field("savedPath", report.getSavedPath());
        j.name("stats");
        writeStats(j, report.getStats());
        j.endObject();
    }

    /** What is in the .txt files right now - proof that everything is saved and reloaded. */
    private void files(Admin a, JsonWriter j) {
        j.beginObject();
        j.field("workingDir", new File("").getAbsolutePath());
        j.field("loadedFromFiles", app.isLoadedFromFiles());
        j.field("loadMessage", app.getLoadMessage());
        j.field("startedAt", app.getStartedAt());
        j.field("configExists", new File("config.txt").exists());
        j.name("dataFiles").beginArray();
        File[] data = app.getFiles().getDataFiles();
        for (int i = 0; i < data.length; i++) {
            writeFile(j, data[i], 60000);
        }
        j.endArray();
        j.name("aiLog");
        writeFile(j, new File(app.getAi().getLogPath()), 8000);
        j.name("reports").beginArray();
        File[] reports = app.getReports().listReports();
        for (int i = 0; i < reports.length && i < 20; i++) {
            writeFile(j, reports[i], 12000);
        }
        j.endArray();
        j.endObject();
    }

    // =========================== JSON PIECES ===========================

    private void writeItemResponse(JsonWriter j, FoodItem item, String key) {
        j.beginObject();
        j.name("item");
        writeItem(j, item, app.now(), key);
        j.endObject();
    }

    /** One listing. 'key' = the browser asking, so 'mine' can say whether it shared this food. */
    private void writeItem(JsonWriter j, FoodItem f, LocalDateTime now, String key) {
        DataStore store = app.getStore();
        int[] percents = f.getStepPercents();     // polymorphism: each food type has its own schedule
        LocalDateTime[] starts = f.getStepStarts();
        int current = f.getCurrentStep(now);
        int next = f.getNextStep(now);

        j.beginObject();
        j.field("id", f.getId());
        j.field("type", f.getType());
        j.field("typeLabel", f.getTypeLabel());
        j.field("name", f.getName());
        j.field("vendorId", f.getVendorId());
        j.field("fromStall", f.isFromStall());
        j.field("sharedBy", f.getSharedBy());
        j.field("place", f.getPlace());
        j.field("stallName", f.getSharedBy()); // older name for the same thing (admin tables)
        j.field("location", f.getPlace());
        j.field("photo", f.getPhoto().equals(FoodItem.NONE) ? null : f.getPhoto());
        j.field("note", f.getNote().equals(FoodItem.NONE) ? null : f.getNote());
        j.field("mine", f.isOwnedBy(key));
        j.field("free", f.isFree());
        j.field("originalPrice", f.getOriginalPrice());
        j.field("price", f.getCurrentPrice(now));
        j.field("discount", f.getDiscountPercent(now));
        j.field("ruleDiscount", f.getRuleDiscount(now));
        j.field("customDiscount", f.getCustomDiscount());
        j.field("quantity", f.getQuantity());
        j.field("quantityListed", f.getQuantityListed());
        j.field("weightKg", f.getWeightKg());
        j.field("listedAt", f.getListedAt());
        j.field("expiresAt", f.getExpiresAt());
        j.field("minutesLeft", f.minutesLeft(now));
        j.field("status", f.getDisplayStatus(now));
        j.field("available", f.isAvailable(now));
        j.field("carbonFactor", f.getCarbonFactor());
        j.field("handlingTip", f.getHandlingTip());
        j.field("pendingPickups", store.countReservationsForItem(f.getId(), true));
        j.field("reservations", store.countReservationsForItem(f.getId(), false));
        j.field("currentStep", current);
        j.field("nextStep", next);
        j.field("minutesToNextStep", next < 0 ? -1 : ChronoUnit.MINUTES.between(now, starts[next]));
        j.name("steps").beginArray();
        for (int i = 0; i < percents.length; i++) {
            j.beginObject();
            j.field("percent", percents[i]);
            j.field("startsAt", starts[i]);
            j.field("price", f.priceAtPercent(percents[i]));
            j.field("reached", i <= current);
            j.endObject();
        }
        j.endArray();
        j.endObject();
    }

    private void writeReservationList(JsonWriter j, Reservation[] list) {
        LocalDateTime now = app.now();
        j.beginObject();
        j.field("serverTime", now);
        j.name("reservations").beginArray();
        for (int i = list.length - 1; i >= 0; i--) { // newest first
            writeReservation(j, list[i], now);
        }
        j.endArray();
        j.endObject();
    }

    private void writeReservation(JsonWriter j, Reservation r, LocalDateTime now) {
        DataStore store = app.getStore();
        FoodItem item = store.findItemOrNull(r.getItemId());
        j.beginObject();
        j.field("code", r.getId());
        j.field("itemId", r.getItemId());
        j.field("itemName", item == null ? r.getItemId() : item.getName());
        j.field("typeLabel", item == null ? "" : item.getTypeLabel());
        j.field("studentId", r.getStudentId());
        j.field("studentName", store.getUserName(r.getStudentId()));
        j.field("vendorId", r.getVendorId());
        j.field("stallName", item == null ? r.getVendorId() : item.getSharedBy());
        j.field("location", item == null ? "" : item.getPlace());
        j.field("photo", item == null || item.getPhoto().equals(FoodItem.NONE) ? null : item.getPhoto());
        j.field("free", r.getOriginalUnitPrice() == 0);
        j.field("quantity", r.getQuantity());
        j.field("unitPrice", r.getUnitPrice());
        j.field("originalUnitPrice", r.getOriginalUnitPrice());
        j.field("total", r.getTotal());
        j.field("savings", r.getSavings());
        j.field("reservedAt", r.getReservedAt());
        j.field("status", r.getStatus());
        j.field("collectBy", item == null ? null : item.getExpiresAt());
        j.field("minutesLeft", item == null ? 0 : item.minutesLeft(now));
        j.field("handlingTip", item == null ? "" : item.getHandlingTip());
        j.endObject();
    }

    private static void writeStats(JsonWriter j, ImpactStats s) {
        j.beginObject();
        j.field("listings", s.getListings());
        j.field("portionsListed", s.getPortionsListed());
        j.field("portionsSaved", s.getPortionsSaved());
        j.field("portionsPending", s.getPortionsPending());
        j.field("portionsWasted", s.getPortionsWasted());
        j.field("noShowPortions", s.getNoShowPortions());
        j.field("kgSaved", s.getKgSaved());
        j.field("co2Avoided", s.getCo2Avoided());
        j.field("moneySaved", s.getMoneySaved());
        j.field("revenue", s.getRevenue());
        j.field("rescueRate", s.getRescueRate());
        j.endObject();
    }

    /** The fields every AI result shares (polymorphic getFeature / getSummary). */
    private static void writeAIResult(JsonWriter j, AIResult result) {
        j.field("feature", result.getFeature());
        j.field("summary", result.getSummary());
        j.field("source", result.getSourceLabel());
        j.field("fromAI", result.isFromAI());
        j.field("fallbackReason", result.getFallbackReason());
    }

    private static void writeFile(JsonWriter j, File file, int maxChars) {
        String content = FileManager.readText(file, maxChars);
        int lines = 0;
        for (int i = 0; i < content.length(); i++) {
            if (content.charAt(i) == '\n') {
                lines++;
            }
        }
        j.beginObject();
        j.field("name", file.getName());
        j.field("path", file.getPath().replace('\\', '/'));
        j.field("exists", file.exists());
        j.field("bytes", file.exists() ? file.length() : 0);
        j.field("lines", lines);
        j.field("modified", file.exists()
                ? LocalDateTime.ofInstant(Instant.ofEpochMilli(file.lastModified()), ZoneId.systemDefault())
                        .truncatedTo(ChronoUnit.SECONDS)
                : null);
        j.field("content", content);
        j.endObject();
    }

    private static void ok(JsonWriter j) {
        j.beginObject().field("ok", true).endObject();
    }

    // =========================== HTTP ===========================

    private static int statusFor(FoodSaverException e) {
        if (e instanceof AccessDeniedException) {
            return ((AccessDeniedException) e).isLoginNeeded() ? 401 : 403;
        }
        if (e instanceof NotFoundException) {
            return 404;
        }
        if (e instanceof InsufficientStockException) {
            return 409;
        }
        return 400; // InvalidInputException and any other rule broken
    }

    private static String errorJson(String exception, String message) {
        JsonWriter j = new JsonWriter();
        j.beginObject().field("error", message).field("exception", exception).endObject();
        return j.toString();
    }

    /** The request body as bytes, reading at most 'limit' (a bigger photo is refused by PhotoStore). */
    private static byte[] readRaw(HttpExchange exchange, int limit) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (InputStream in = exchange.getRequestBody()) {
            byte[] chunk = new byte[16384];
            int read;
            while ((read = in.read(chunk)) != -1 && buffer.size() < limit) {
                buffer.write(chunk, 0, Math.min(read, limit - buffer.size()));
            }
        }
        return buffer.toByteArray();
    }

    private static String readBody(HttpExchange exchange) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (InputStream in = exchange.getRequestBody()) {
            byte[] chunk = new byte[4096];
            int read;
            while ((read = in.read(chunk)) != -1 && buffer.size() < MAX_BODY) {
                buffer.write(chunk, 0, read);
            }
        }
        return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
    }

    private static void send(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
