package foodsaver;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * The name=value pairs a browser sends, from a query string (?q=nasi&max=6)
 * or a form body. Stored in two plain arrays with a counter - no HashMap.
 * Every text value is cleaned with InputHelper.clean, so '|' can never break the .txt files.
 */
public class Params {

    private static final int MAX = 40;

    private final String[] names = new String[MAX];
    private final String[] values = new String[MAX];
    private int count = 0;

    public static Params parse(String encoded) {
        Params params = new Params();
        if (encoded == null || encoded.isEmpty()) {
            return params;
        }
        String[] pairs = encoded.split("&");
        for (int i = 0; i < pairs.length && params.count < MAX; i++) {
            if (pairs[i].isEmpty()) {
                continue;
            }
            int eq = pairs[i].indexOf('=');
            String name = decode(eq < 0 ? pairs[i] : pairs[i].substring(0, eq));
            String value = eq < 0 ? "" : decode(pairs[i].substring(eq + 1));
            params.names[params.count] = name;
            params.values[params.count] = InputHelper.clean(value);
            params.count++;
        }
        return params;
    }

    private static String decode(String text) {
        try {
            return URLDecoder.decode(text, "UTF-8");
        } catch (UnsupportedEncodingException | IllegalArgumentException e) {
            return text;
        }
    }

    /** The value, or "" if it was not sent. */
    public String get(String name) {
        for (int i = 0; i < count; i++) {
            if (names[i].equals(name)) {
                return values[i];
            }
        }
        return "";
    }

    public boolean has(String name) {
        return !get(name).isEmpty();
    }

    /** A value that must be filled in. 'label' is used in the error message. */
    public String require(String name, String label) throws InvalidInputException {
        String value = get(name);
        if (value.isEmpty()) {
            throw new InvalidInputException(label + " is missing.");
        }
        return value;
    }

    public int getInt(String name, String label) throws InvalidInputException {
        String text = require(name, label);
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            throw new InvalidInputException(label + " must be a whole number, not '" + text + "'.");
        }
    }

    public double getDouble(String name, String label) throws InvalidInputException {
        String text = require(name, label);
        try {
            double value = Double.parseDouble(text);
            if (Double.isNaN(value) || Double.isInfinite(value)) {
                throw new NumberFormatException();
            }
            return value;
        } catch (NumberFormatException e) {
            throw new InvalidInputException(label + " must be a number, not '" + text + "'.");
        }
    }

    public LocalDate getDate(String name, String label) throws InvalidInputException {
        String text = require(name, label);
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidInputException(label + " must be a date like 2026-12-05.");
        }
    }
}
