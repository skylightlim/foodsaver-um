package foodsaver;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/**
 * Keeps the photos people take of the food they share, in data/photos/ next to the .txt files.
 * Each photo gets the next free name: P0001.jpg, P0002.png, ...
 *
 * A listing stores the photo as a path the web page can load:
 *   "photos/P0001.jpg"   a photo someone uploaded (served by WebServer from data/photos/)
 *   "food/pizza.jpg"     one of the sample photos that ship with the GUI (in web/food/)
 *
 * The browser shrinks a photo before sending it, so a few hundred KB is normal; anything over
 * MAX_BYTES is refused. The first bytes of the file must really be a JPEG, PNG or WebP image.
 */
public class PhotoStore {

    public static final int MAX_BYTES = 3 * 1024 * 1024;
    public static final String UPLOAD_PREFIX = "photos/";
    public static final String SAMPLE_PREFIX = "food/";

    private final File dir;
    private final File sampleDir;

    /**
     * @param dirName       where uploaded photos are saved, e.g. "data/photos"
     * @param sampleDirName where the GUI's sample photos are, e.g. "web/food"
     */
    public PhotoStore(String dirName, String sampleDirName) {
        this.dir = new File(dirName);
        this.sampleDir = new File(sampleDirName);
    }

    /** Saves an uploaded photo and returns the path to store in the listing, e.g. "photos/P0003.jpg". */
    public String save(byte[] bytes) throws InvalidInputException {
        if (bytes == null || bytes.length == 0) {
            throw new InvalidInputException("No photo was sent.");
        }
        if (bytes.length > MAX_BYTES) {
            throw new InvalidInputException("That photo is too big (" + (bytes.length / 1024) + " KB). The limit is "
                    + (MAX_BYTES / 1024 / 1024) + " MB.");
        }
        String extension = imageType(bytes);
        if (extension == null) {
            throw new InvalidInputException("That file is not a photo. Please choose a JPEG, PNG or WebP image.");
        }
        if (!dir.exists() && !dir.mkdirs()) {
            throw new InvalidInputException("Could not create the folder " + dir.getPath() + " for photos.");
        }
        String name = nextName(extension);
        try (FileOutputStream out = new FileOutputStream(new File(dir, name))) {
            out.write(bytes);
        } catch (IOException e) {
            throw new InvalidInputException("Could not save the photo: " + e.getMessage());
        }
        return UPLOAD_PREFIX + name;
    }

    /** True if a listing may use this photo path: an uploaded photo or a sample photo that exists. */
    public boolean exists(String path) {
        if (path.startsWith(UPLOAD_PREFIX)) {
            return findUpload(path.substring(UPLOAD_PREFIX.length())) != null;
        }
        if (path.startsWith(SAMPLE_PREFIX)) {
            String name = path.substring(SAMPLE_PREFIX.length());
            return name.matches("[a-z0-9-]+\\.jpg") && new File(sampleDir, name).isFile();
        }
        return false;
    }

    /** The uploaded file for a name like "P0003.jpg", or null. Only names this class creates are accepted. */
    public File findUpload(String name) {
        if (name == null || !name.matches("P\\d{4}\\.(jpg|png|webp)")) {
            return null; // also stops paths like ../config.txt
        }
        File file = new File(dir, name);
        return file.isFile() ? file : null;
    }

    /** Deletes every uploaded photo (used by "reset to sample data"). Returns how many were deleted. */
    public int deleteAll() {
        File[] files = dir.listFiles();
        int deleted = 0;
        if (files == null) {
            return 0;
        }
        for (int i = 0; i < files.length; i++) {
            if (files[i].getName().matches("P\\d{4}\\.(jpg|png|webp)") && files[i].delete()) {
                deleted++;
            }
        }
        return deleted;
    }

    /** How many uploaded photos there are. */
    public int count() {
        File[] files = dir.listFiles();
        int count = 0;
        if (files != null) {
            for (int i = 0; i < files.length; i++) {
                if (files[i].getName().matches("P\\d{4}\\.(jpg|png|webp)")) {
                    count++;
                }
            }
        }
        return count;
    }

    public String getFolder() {
        return dir.getPath().replace('\\', '/');
    }

    /** "jpg", "png" or "webp" from the file's first bytes (its "magic number"), or null. */
    private static String imageType(byte[] b) {
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "jpg";
        }
        if (b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return "png";
        }
        if (b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "webp";
        }
        return null;
    }

    /** The next free number: one more than the highest P-number in the folder. */
    private String nextName(String extension) {
        int max = 0;
        File[] files = dir.listFiles();
        if (files != null) {
            for (int i = 0; i < files.length; i++) {
                String n = files[i].getName();
                if (n.matches("P\\d{4}\\..+")) {
                    max = Math.max(max, Integer.parseInt(n.substring(1, 5)));
                }
            }
        }
        return "P" + String.format("%04d", max + 1) + "." + extension;
    }
}
