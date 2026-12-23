package gr.tuc.tuclines.dao.json;

import gr.tuc.tuclines.dao.Dao;
import gr.tuc.tuclines.model.Identifiable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/** Κοινή υλοποίηση DAO πάνω στο JsonDataStore. Οι υποκλάσεις προσθέτουν μόνο ερωτήματα πεδίου. */
public abstract class AbstractJsonDao<T extends Identifiable> implements Dao<T, String> {
    protected final JsonDataStore store;
    private final JsonDataStore.Collection<T> collection;

    protected AbstractJsonDao(JsonDataStore store, String name, Class<T> type) {
        this.store = store;
        this.collection = store.register(name, type);
    }

    @Override public Optional<T> findById(String id) {
        store.lock().readLock().lock();
        try { return Optional.ofNullable(collection.items.get(id)); }
        finally { store.lock().readLock().unlock(); }
    }

    @Override public List<T> findAll() { return find(x -> true); }

    @Override public void save(T entity) {
        if (entity.getId() == null) throw new IllegalArgumentException("Οντότητα χωρίς id");
        store.lock().writeLock().lock();
        try { collection.items.put(entity.getId(), entity); collection.dirty = true; }
        finally { store.lock().writeLock().unlock(); }
    }

    @Override public boolean delete(String id) {
        store.lock().writeLock().lock();
        try { collection.dirty = true; return collection.items.remove(id) != null; }
        finally { store.lock().writeLock().unlock(); }
    }

    @Override public int count() {
        store.lock().readLock().lock();
        try { return collection.items.size(); }
        finally { store.lock().readLock().unlock(); }
    }

    /** Φιλτράρισμα σε σταθερή σειρά (σειρά εισαγωγής). */
    protected List<T> find(Predicate<T> filter) {
        store.lock().readLock().lock();
        try {
            List<T> out = new ArrayList<>();
            for (T t : collection.items.values()) if (filter.test(t)) out.add(t);
            return out;
        } finally {
            store.lock().readLock().unlock();
        }
    }

    protected List<T> find(Predicate<T> filter, Comparator<T> order) {
        List<T> out = find(filter);
        out.sort(order);
        return out;
    }

    protected Optional<T> findFirst(Predicate<T> filter) {
        return find(filter).stream().findFirst();
    }
}
