package gr.tuc.tuclines.event;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Observer: όποιος παράγει ένα γεγονός το δημοσιεύει εδώ χωρίς να ξέρει ποιοι ακούνε.
 * Οι ακροατές καλούνται συγχρονισμένα, με τη σειρά εγγραφής τους.
 */
public class EventBus {
    private record Subscription<E extends DomainEvent>(Class<E> type, Consumer<E> listener) {
        void deliver(DomainEvent e) { if (type.isInstance(e)) listener.accept(type.cast(e)); }
    }

    private final List<Subscription<?>> subscriptions = new CopyOnWriteArrayList<>();

    public <E extends DomainEvent> Runnable subscribe(Class<E> type, Consumer<E> listener) {
        Subscription<E> s = new Subscription<>(type, listener);
        subscriptions.add(s);
        return () -> subscriptions.remove(s);   // κλήση = διαγραφή συνδρομής (π.χ. όταν κλείνει μια οθόνη)
    }

    public void publish(DomainEvent event) {
        for (Subscription<?> s : subscriptions) s.deliver(event);
    }
}
