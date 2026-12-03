package foodsaver;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Scanner;

/**
 * Wraps the Scanner so every prompt re-asks on bad input instead of crashing.
 * It also removes the '|' character, because '|' separates fields in our .txt files.
 */
public class InputHelper {

    private final Scanner scanner;

    public InputHelper(Scanner scanner) {
        this.scanner = scanner;
    }

    /** Reads one line (may be empty). Exits cleanly if the input stream is closed. */
    public String readLine(String prompt) {
        System.out.print(prompt);
        if (!scanner.hasNextLine()) {
            System.out.println();
            System.out.println("Input closed. All data was already saved. Goodbye!");
            System.exit(0);
        }
        return clean(scanner.nextLine());
    }

    public String readNonEmpty(String prompt) {
        while (true) {
            String text = readLine(prompt);
            if (!text.isEmpty()) {
                return text;
            }
            System.out.println("  Input cannot be empty. Please try again.");
        }
    }

    public int readInt(String prompt, int min, int max) {
        while (true) {
            String text = readLine(prompt);
            try {
                int value = Integer.parseInt(text);
                if (value >= min && value <= max) {
                    return value;
                }
                System.out.println("  Please enter a number from " + min + " to " + max + ".");
            } catch (NumberFormatException e) {
                System.out.println("  '" + text + "' is not a whole number. Please try again.");
            }
        }
    }

    public double readDouble(String prompt, double min, double max) {
        while (true) {
            String text = readLine(prompt);
            try {
                double value = Double.parseDouble(text);
                if (value >= min && value <= max) {
                    return value;
                }
                System.out.println("  Please enter a value from " + min + " to " + max + ".");
            } catch (NumberFormatException e) {
                System.out.println("  '" + text + "' is not a number. Please try again.");
            }
        }
    }

    public LocalDate readDate(String prompt) {
        while (true) {
            String text = readLine(prompt);
            try {
                return LocalDate.parse(text);
            } catch (DateTimeParseException e) {
                System.out.println("  Please use the format yyyy-mm-dd, e.g. 2026-12-05.");
            }
        }
    }

    public boolean readYesNo(String prompt) {
        while (true) {
            String text = readLine(prompt).toLowerCase();
            if (text.equals("y") || text.equals("yes")) {
                return true;
            }
            if (text.equals("n") || text.equals("no")) {
                return false;
            }
            System.out.println("  Please type y or n.");
        }
    }

    /** Trims and replaces '|' and line breaks, so user text can never break the file format. */
    public static String clean(String text) {
        return text.replace('|', '/').replace('\r', ' ').replace('\n', ' ').trim();
    }
}
