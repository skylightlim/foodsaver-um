package foodsaver;

import java.time.LocalDate;

/**
 * An event on campus (a festival, career fair, sports day, convocation...).
 * Unlike holidays, it only affects stalls near where it is held - unless its
 * place is "Whole campus".
 */
public class CampusEvent extends CalendarEntry {

    public CampusEvent(String id, String name, LocalDate start, LocalDate end, String place, int effect,
                       String source) {
        super(id, name, start, end, place, effect, source);
    }

    @Override
    public String getType() {
        return "EVENT";
    }

    @Override
    public String getTypeLabel() {
        return "Campus event";
    }

    /**
     * Applies when the event is campus-wide, or when the event's place and the stall's
     * location name the same building, e.g. "KK12" and "KK12 Cafeteria".
     */
    @Override
    public boolean appliesTo(Vendor vendor) {
        String place = getPlace().toLowerCase();
        if (place.equals(WHOLE_CAMPUS.toLowerCase())) {
            return true;
        }
        return samePlace(place, vendor.getLocation().toLowerCase());
    }

    /**
     * True if two lower-case place names share a whole word of 3+ characters other than
     * "cafe", "the" etc. Whole words only, so "kk1" does not match "kk12 cafeteria".
     */
    public static boolean samePlace(String a, String b) {
        String[] wordsA = a.split("[^a-z0-9]+");
        String[] wordsB = b.split("[^a-z0-9]+");
        for (int i = 0; i < wordsA.length; i++) {
            String w = wordsA[i];
            if (w.length() < 3 || isCommonWord(w)) {
                continue;
            }
            for (int k = 0; k < wordsB.length; k++) {
                if (w.equals(wordsB[k])) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isCommonWord(String w) {
        String[] common = {"cafe", "cafeteria", "court", "food", "hall", "the", "and", "dewan", "block", "um",
                "main", "lobby", "pantry", "room", "level", "kolej", "kediaman"};
        for (int i = 0; i < common.length; i++) {
            if (common[i].equals(w)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public String getReason() {
        String where = getPlace().equals(WHOLE_CAMPUS) ? "on campus" : "at " + getPlace();
        return getName() + " " + where + (getEffect() >= 0 ? " brings extra people nearby." : " keeps people away.");
    }

    @Override
    public int getDefaultEffect() {
        return 25;
    }
}
