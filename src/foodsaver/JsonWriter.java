package foodsaver;

import java.time.LocalDateTime;

/**
 * Builds JSON text by hand for the web GUI (no external libraries).
 * A plain boolean array remembers, for each nesting level, whether a comma
 * is needed before the next value.
 *
 *   JsonWriter j = new JsonWriter();
 *   j.beginObject().field("id", "F001").field("price", 4.8).endObject();
 *   j.toString()  ->  {"id":"F001","price":4.8}
 */
public class JsonWriter {

    private static final int MAX_DEPTH = 32;

    private final StringBuilder sb = new StringBuilder();
    private final boolean[] hasValue = new boolean[MAX_DEPTH];
    private int depth = 0;
    private boolean afterName = false;

    public JsonWriter beginObject() {
        beforeValue();
        sb.append('{');
        open();
        return this;
    }

    public JsonWriter endObject() {
        depth--;
        sb.append('}');
        return this;
    }

    public JsonWriter beginArray() {
        beforeValue();
        sb.append('[');
        open();
        return this;
    }

    public JsonWriter endArray() {
        depth--;
        sb.append(']');
        return this;
    }

    /** Starts a "name": inside an object; the next value call writes its value. */
    public JsonWriter name(String name) {
        if (hasValue[depth]) {
            sb.append(',');
        }
        hasValue[depth] = true;
        quote(name);
        sb.append(':');
        afterName = true;
        return this;
    }

    public JsonWriter value(String text) {
        beforeValue();
        if (text == null) {
            sb.append("null");
        } else {
            quote(text);
        }
        return this;
    }

    public JsonWriter value(long number) {
        beforeValue();
        sb.append(number);
        return this;
    }

    /** Money and kg: rounded to 2 decimal places. */
    public JsonWriter value(double number) {
        beforeValue();
        double rounded = Math.round(number * 100) / 100.0;
        if (rounded == Math.rint(rounded) && Math.abs(rounded) < 1e15) {
            sb.append((long) rounded);
        } else {
            sb.append(rounded);
        }
        return this;
    }

    public JsonWriter value(boolean flag) {
        beforeValue();
        sb.append(flag);
        return this;
    }

    public JsonWriter value(LocalDateTime time) {
        return value(time == null ? null : time.toString()); // ISO, e.g. 2026-12-02T18:30
    }

    public JsonWriter nullValue() {
        beforeValue();
        sb.append("null");
        return this;
    }

    // ----- shortcuts: name + value -----

    public JsonWriter field(String name, String text) { return name(name).value(text); }
    public JsonWriter field(String name, long number) { return name(name).value(number); }
    public JsonWriter field(String name, double number) { return name(name).value(number); }
    public JsonWriter field(String name, boolean flag) { return name(name).value(flag); }
    public JsonWriter field(String name, LocalDateTime time) { return name(name).value(time); }

    @Override
    public String toString() {
        return sb.toString();
    }

    private void open() {
        depth++;
        if (depth >= MAX_DEPTH) {
            throw new IllegalStateException("JSON nested too deeply");
        }
        hasValue[depth] = false;
    }

    private void beforeValue() {
        if (afterName) {
            afterName = false;
            return;
        }
        if (depth > 0) {
            if (hasValue[depth]) {
                sb.append(',');
            }
            hasValue[depth] = true;
        }
    }

    private void quote(String text) {
        sb.append('"').append(AIHelper.escapeJson(text)).append('"');
    }
}
