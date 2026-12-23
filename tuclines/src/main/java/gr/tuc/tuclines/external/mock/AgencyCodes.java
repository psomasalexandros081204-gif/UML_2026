package gr.tuc.tuclines.external.mock;

import gr.tuc.tuclines.model.DiscountCategory;
import gr.tuc.tuclines.model.SeatCategory;
import gr.tuc.tuclines.model.VehicleType;

import java.util.Locale;

/**
 * Αντιστοίχιση των κωδικών της Agency Service και του παλιού προγράμματος στις κατηγορίες του μοντέλου μας.
 * Οι καμπίνες CABIN_2 / CABIN_4 είναι η κατηγορία CABIN με 2 ή 4 κλίνες (ιδιότητα της μονάδας SeatUnit).
 */
public final class AgencyCodes {
    private AgencyCodes() { }

    /** Κατηγορία θέσης και κλίνες (0 = όχι καμπίνα). */
    public record Accommodation(SeatCategory category, int berths, String code) { }

    public static Accommodation accommodation(String code) {
        if (code == null) throw new IllegalArgumentException("χωρίς κατηγορία θέσης");
        return switch (code.trim().toUpperCase(Locale.ROOT)) {
            case "DECK", "ΚΑΤΑΣΤΡΩΜΑ" -> new Accommodation(SeatCategory.DECK, 0, "DECK");
            case "SEAT", "ΘΕΣΗ" -> new Accommodation(SeatCategory.NUMBERED_SEAT, 0, "SEAT");
            case "CABIN_2", "ΚΑΜΠΙΝΑ2" -> new Accommodation(SeatCategory.CABIN, 2, "CABIN_2");
            case "CABIN_4", "ΚΑΜΠΙΝΑ4" -> new Accommodation(SeatCategory.CABIN, 4, "CABIN_4");
            default -> throw new IllegalArgumentException("άγνωστη κατηγορία θέσης " + code);
        };
    }

    public static VehicleType vehicle(String code) {
        if (code == null) throw new IllegalArgumentException("χωρίς κατηγορία οχήματος");
        return switch (code.trim().toUpperCase(Locale.ROOT)) {
            case "CAR", "ΙΧ" -> VehicleType.CAR;
            case "MOTO", "ΜΟΤΟ" -> VehicleType.MOTORCYCLE;
            case "TRUCK", "ΦΟΡΤΗΓΟ" -> VehicleType.TRUCK;
            default -> throw new IllegalArgumentException("άγνωστη κατηγορία οχήματος " + code);
        };
    }

    /** Ο κωδικός της Agency Service για δήλωση πωλήσεων (postSalesEvents). */
    public static String code(SeatCategory category, int berths) {
        return switch (category) {
            case DECK -> "DECK";
            case NUMBERED_SEAT -> "SEAT";
            case CABIN -> berths <= 2 ? "CABIN_2" : "CABIN_4";
        };
    }

    public static String code(VehicleType t) {
        return switch (t) { case CAR -> "CAR"; case MOTORCYCLE -> "MOTO"; case TRUCK -> "TRUCK"; };
    }

    /** Κατηγορίες έκπτωσης του ISSUE (§3.2). */
    public static DiscountCategory discount(String code) {
        if (code == null || code.isBlank()) return DiscountCategory.NONE;
        return switch (code.trim().toUpperCase(Locale.ROOT)) {
            case "NONE" -> DiscountCategory.NONE;
            case "INFANT" -> DiscountCategory.INFANT;
            case "CHILD" -> DiscountCategory.CHILD;
            case "STUDENT" -> DiscountCategory.STUDENT;
            case "RESIDENT" -> DiscountCategory.ISLAND_RESIDENT;
            case "LARGE_FAMILY" -> DiscountCategory.LARGE_FAMILY;
            case "DISABLED" -> DiscountCategory.DISABLED;
            case "DISABLED_COMPANION" -> DiscountCategory.DISABLED_COMPANION;
            default -> throw new IllegalArgumentException("άγνωστη κατηγορία έκπτωσης " + code);
        };
    }
}
