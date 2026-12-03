package foodsaver;

import java.awt.Desktop;
import java.io.File;
import java.net.URI;

/**
 * Entry point. Run this class in NetBeans (or: java -cp out foodsaver.Main).
 * The working directory must be the project folder so data/, web/, config.txt,
 * ai_log.txt and reports/ are found.
 *
 *   (no arguments)   start the web GUI on http://localhost:8080 and open the browser
 *   --console        the original text menu instead of the GUI
 *   --port 9000      use another port
 *   --lan            also accept phones/laptops on the same Wi-Fi
 *   --no-browser     do not open the browser automatically
 *   --reset          replace data/ with fresh sample data first (sample food closes a few hours
 *                    after it is created, so use this before a demo on another day)
 *   --reset-only     write fresh sample data to data/ and stop (used by make-zip.sh)
 */
public class Main {

    public static void main(String[] args) {
        boolean console = false;
        boolean openBrowser = true;
        boolean lan = false;
        boolean reset = false;
        int port = 8080;
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("--console")) {
                console = true;
            } else if (args[i].equals("--no-browser")) {
                openBrowser = false;
            } else if (args[i].equals("--lan")) {
                lan = true;
            } else if (args[i].equals("--reset")) {
                reset = true;
            } else if (args[i].equals("--reset-only")) {
                System.out.println(new FoodSaverApp().resetToSampleData());
                return;
            } else if (args[i].equals("--port") && i + 1 < args.length) {
                try {
                    port = Integer.parseInt(args[i + 1]);
                } catch (NumberFormatException e) {
                    System.out.println("  ! '" + args[i + 1] + "' is not a port number, using 8080.");
                }
                i++;
            }
        }

        final FoodSaverApp app = new FoodSaverApp();
        if (console) {
            if (reset) {
                System.out.println(app.resetToSampleData());
            }
            app.run();
            return;
        }

        System.out.println("==============================================================");
        System.out.println("  FOODSAVER UM - rescue cafeteria leftovers, eat for less");
        System.out.println("==============================================================");
        System.out.println(reset ? app.resetToSampleData() : app.loadData());
        if (app.getStore().getAvailableItems(app.now()).length == 0) {
            System.out.println("Nothing is on sale right now: the saved listings have all closed.");
            System.out.println("  For a demo, start again with --reset (or click Reset sample data on the admin's");
            System.out.println("  Files page) to load fresh sample data with food on sale.");
        }
        String aiProblem = app.getAi().getConfigProblem();
        System.out.println(aiProblem == null ? "AI: config.txt found - AI features are on."
                : "AI: off (" + aiProblem + ") - AI features will show offline fallbacks.");

        WebServer server = new WebServer(app, new File("web"));
        int actualPort;
        try {
            actualPort = server.start(port, lan);
        } catch (Exception e) {
            System.out.println("  ! Could not start the web server: " + e.getMessage());
            System.out.println("  Starting the console menu instead.");
            app.run();
            return;
        }
        Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() {
            public void run() {
                app.save();
                System.out.println("All data saved. Goodbye!");
            }
        }));

        String url = "http://localhost:" + actualPort + "/";
        System.out.println();
        System.out.println("GUI running at " + url + (lan ? "  (also on this computer's Wi-Fi address)" : ""));
        System.out.println("No login needed to share or reserve food. Campus office (admin): A001 / PIN 9999.");
        System.out.println("Press Ctrl+C to stop. Every change is saved to data/ straight away.");
        if (openBrowser) {
            openInBrowser(url);
        }
    }

    private static void openInBrowser(String url) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(new URI(url));
                return;
            }
        } catch (Throwable e) {
            // fall through to the message below
        }
        System.out.println("Open " + url + " in your browser.");
    }
}
