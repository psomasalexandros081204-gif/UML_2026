package gr.tuc.tuclines.model;

import java.time.LocalDate;

/** Στοιχεία επιβάτη από αίτημα ISSUE: σε ποια γραμμή της δέσμευσης και σε ποια καμπίνα της γραμμής ανήκει. */
public record IssuedPassenger(int index, String firstName, String lastName, LocalDate birthDate, DiscountCategory discount,
                              Integer accommodationIndex, Integer cabinNo) {
    public String fullName() { return (firstName == null ? "" : firstName) + " " + (lastName == null ? "" : lastName); }
}
