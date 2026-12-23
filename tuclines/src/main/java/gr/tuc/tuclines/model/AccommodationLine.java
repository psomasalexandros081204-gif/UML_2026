package gr.tuc.tuclines.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Μία γραμμή «accommodations» ενός αιτήματος RESERVE: κατηγορία της Agency Service (DECK, SEAT, CABIN_2, CABIN_4)
 * και πλήθος. Στην κράτηση κρατά και τις μονάδες (θέσεις/καμπίνες) που ανατέθηκαν, με τη σειρά.
 */
public class AccommodationLine {
    private String category;          // κωδικός της Agency Service
    private int quantity;
    private Integer occupantsPerCabin; // μόνο για καμπίνες
    private List<String> unitIds = new ArrayList<>();

    public AccommodationLine() { }
    public AccommodationLine(String category, int quantity, Integer occupantsPerCabin) {
        this.category = category; this.quantity = quantity; this.occupantsPerCabin = occupantsPerCabin;
    }

    public String getCategory() { return category; }
    public int getQuantity() { return quantity; }
    public Integer getOccupantsPerCabin() { return occupantsPerCabin; }
    public List<String> getUnitIds() { return unitIds; }
    public void setUnitIds(List<String> ids) { unitIds = new ArrayList<>(ids); }
}
