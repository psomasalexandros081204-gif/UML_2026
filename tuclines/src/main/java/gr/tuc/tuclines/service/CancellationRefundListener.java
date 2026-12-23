package gr.tuc.tuclines.service;

import gr.tuc.tuclines.event.SailingStatusChanged;
import gr.tuc.tuclines.model.SailingStatus;

import java.util.function.Consumer;

/** Observer: όταν ακυρώνεται δρομολόγιο, κλείνουν οι κρατήσεις του και μπαίνουν στην ουρά οι επιστροφές (FR-12). */
public class CancellationRefundListener implements Consumer<SailingStatusChanged> {
    private final CancellationService cancellations;

    public CancellationRefundListener(CancellationService cancellations) { this.cancellations = cancellations; }

    @Override public void accept(SailingStatusChanged e) {
        if (e.to() == SailingStatus.CANCELLED) cancellations.cancelAllForSailing(e.sailing(), e.occurredAt());
    }
}
