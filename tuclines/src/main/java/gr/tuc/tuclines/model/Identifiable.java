package gr.tuc.tuclines.model;

/** Κάθε οντότητα που αποθηκεύεται μέσω DAO έχει μοναδικό αναγνωριστικό. */
public interface Identifiable {
    String getId();
}
