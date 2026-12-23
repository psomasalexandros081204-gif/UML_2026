package gr.tuc.tuclines.dao;

/** Πηγή ντετερμινιστικών αναγνωριστικών, π.χ. "BK" → "BK-000042". */
public interface IdGenerator {
    String nextId(String prefix);
}
