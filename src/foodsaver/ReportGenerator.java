package foodsaver;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Builds impact text, per-vendor tables, the offline (fallback) narrative,
 * and saves reports to the reports/ folder.
 */
public class ReportGenerator {

    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    private final File reportDir;

    public ReportGenerator(String reportDirName) {
        this.reportDir = new File(reportDirName);
    }

    public String buildImpactText(ImpactStats s) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("  Listings posted      : %d (%d portions)%n", s.getListings(), s.getPortionsListed()));
        sb.append(String.format("  Portions rescued     : %d%n", s.getPortionsSaved()));
        sb.append(String.format("  Awaiting pickup      : %d%n", s.getPortionsPending()));
        sb.append(String.format("  Portions wasted      : %d (incl. %d no-show)%n", s.getPortionsWasted(),
                s.getNoShowPortions()));
        sb.append(String.format("  Rescue rate          : %.1f%%%n", s.getRescueRate()));
        sb.append(String.format("  Food saved           : %.2f kg%n", s.getKgSaved()));
        sb.append(String.format("  CO2 avoided          : %.2f kg%n", s.getCo2Avoided()));
        sb.append(String.format("  Students saved       : %s%n", FoodSaverApp.money(s.getMoneySaved())));
        sb.append(String.format("  Vendor income earned : %s (instead of RM0 in the bin)%n",
                FoodSaverApp.money(s.getRevenue())));
        return sb.toString();
    }

    public String buildVendorTable(DataStore store, LocalDateTime since, LocalDateTime now) {
        Vendor[] vendors = store.getVendors();
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("  %-5s %-24s %7s %7s %7s %10s%n", "ID", "Stall", "Listed", "Rescued", "Wasted", "Income"));
        for (int i = 0; i < vendors.length; i++) {
            ImpactStats s = ImpactStats.calculate(store, since, now, vendors[i].getId(), null);
            sb.append(String.format("  %-5s %-24s %7d %7d %7d %10s%n", vendors[i].getId(),
                    FoodSaverApp.shorten(vendors[i].getStallName(), 24), s.getPortionsListed(),
                    s.getPortionsSaved(), s.getPortionsWasted(), FoodSaverApp.money(s.getRevenue())));
        }
        return sb.toString();
    }

    /** Offline replacement for the AI-written report. */
    public String buildFallbackNarrative(ImpactStats s, int days) {
        StringBuilder sb = new StringBuilder();
        sb.append("Headline: ").append(s.getPortionsSaved()).append(" meals rescued in the last ").append(days)
          .append(" day(s).\n");
        sb.append(String.format("- %.2f kg of food kept out of the bin, avoiding about %.2f kg of CO2.%n",
                s.getKgSaved(), s.getCo2Avoided()));
        sb.append("- Students saved ").append(FoodSaverApp.money(s.getMoneySaved())).append(" and vendors earned ")
          .append(FoodSaverApp.money(s.getRevenue())).append(" from food that would have been thrown away.\n");
        sb.append(String.format("- Rescue rate: %.1f%% of surplus portions were collected.%n", s.getRescueRate()));
        if (s.getNoShowPortions() > 0) {
            sb.append("Suggestion: remind students to cancel instead of not showing up (")
              .append(s.getNoShowPortions()).append(" no-show portions).\n");
        }
        sb.append("Suggestion: stalls with many wasted portions should list leftovers earlier, when more students are around.\n");
        sb.append("This supports UN SDG 12.3: halve food waste at the retail and consumer level.");
        return sb.toString();
    }

    public String buildFullReport(String title, String body, String narrative, String source, LocalDateTime now) {
        StringBuilder sb = new StringBuilder();
        sb.append(line(70)).append('\n');
        sb.append("FOODSAVER UM - ").append(title.toUpperCase()).append('\n');
        sb.append("Generated: ").append(FoodSaverApp.formatTime(now)).append('\n');
        sb.append(line(70)).append("\n\n");
        sb.append(body).append('\n');
        sb.append("Summary (").append(source).append("):\n");
        sb.append(narrative).append('\n');
        sb.append(line(70)).append('\n');
        return sb.toString();
    }

    /** Saves to reports/<kind>_<timestamp>.txt and returns the path, or null on failure. */
    public String saveReport(String kind, String content) {
        if (!reportDir.exists()) {
            reportDir.mkdirs();
        }
        File file = new File(reportDir, kind + "_" + LocalDateTime.now().format(FILE_TIME) + ".txt");
        try (PrintWriter out = new PrintWriter(new OutputStreamWriter(
                new FileOutputStream(file), StandardCharsets.UTF_8))) {
            out.print(content);
            return file.getPath();
        } catch (IOException e) {
            System.out.println("  ! Could not save report: " + e.getMessage());
            return null;
        }
    }

    /** Saved reports, newest first (bubble sort on the timestamped file names). */
    public File[] listReports() {
        File[] found = reportDir.listFiles();
        if (found == null) {
            return new File[0];
        }
        int count = 0;
        for (int i = 0; i < found.length; i++) {
            if (found[i].isFile() && found[i].getName().endsWith(".txt")) {
                count++;
            }
        }
        File[] result = new File[count];
        int index = 0;
        for (int i = 0; i < found.length; i++) {
            if (found[i].isFile() && found[i].getName().endsWith(".txt")) {
                result[index] = found[i];
                index++;
            }
        }
        for (int i = 0; i < result.length - 1; i++) {
            for (int j = 0; j < result.length - 1 - i; j++) {
                if (result[j].getName().compareTo(result[j + 1].getName()) < 0) {
                    File temp = result[j];
                    result[j] = result[j + 1];
                    result[j + 1] = temp;
                }
            }
        }
        return result;
    }

    private static String line(int length) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < length; i++) {
            sb.append('=');
        }
        return sb.toString();
    }
}
