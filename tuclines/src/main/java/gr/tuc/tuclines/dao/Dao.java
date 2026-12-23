package gr.tuc.tuclines.dao;

import java.util.List;
import java.util.Optional;

/**
 * Γενικό DAO. Οι services βλέπουν μόνο αυτό και τα εξειδικευμένα interfaces,
 * ποτέ τη μορφή αποθήκευσης (NFR-02).
 */
public interface Dao<T, ID> {
    Optional<T> findById(ID id);
    List<T> findAll();
    void save(T entity);
    boolean delete(ID id);
    int count();
}
