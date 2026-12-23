package gr.tuc.tuclines.policy;

import gr.tuc.tuclines.model.AgencyRequest;

import java.util.Comparator;

/**
 * Strategy: με ποια σειρά εξυπηρετούνται τα αιτήματα πρακτορείων της ίδιας ώρας (FR-14, §2.12).
 * Κάθε υλοποίηση καταλήγει σε σταθερό tie-break με το id, ώστε η σειρά να είναι ντετερμινιστική.
 */
public interface AgencyPriorityPolicy extends Comparator<AgencyRequest> {
    String name();

    /** Κατά χρονοσήμανση, μετά κατά id. */
    class Fifo implements AgencyPriorityPolicy {
        private static final Comparator<AgencyRequest> ORDER =
                Comparator.comparing(AgencyRequest::getTimestamp).thenComparing(AgencyRequest::getId);
        @Override public int compare(AgencyRequest a, AgencyRequest b) { return ORDER.compare(a, b); }
        @Override public String name() { return "Χρονική σειρά (FIFO)"; }
    }

    /**
     * Πρώτα οι εξοφλήσεις (αυξάνουν το διαθέσιμο όριο), μετά εκδόσεις, ακυρώσεις (ελευθερώνουν θέσεις)
     * και τελευταίες οι νέες κρατήσεις· εντός τύπου FIFO.
     */
    class IssueFirst implements AgencyPriorityPolicy {
        private static final Comparator<AgencyRequest> ORDER = Comparator
                .comparingInt((AgencyRequest r) -> switch (r.getType()) {
                    case SETTLEMENT -> 0; case ISSUE -> 1; case CANCEL -> 2; case RESERVE -> 3; })
                .thenComparing(AgencyRequest::getTimestamp).thenComparing(AgencyRequest::getId);
        @Override public int compare(AgencyRequest a, AgencyRequest b) { return ORDER.compare(a, b); }
        @Override public String name() { return "Εξοφλήσεις και εκδόσεις πρώτα"; }
    }
}
