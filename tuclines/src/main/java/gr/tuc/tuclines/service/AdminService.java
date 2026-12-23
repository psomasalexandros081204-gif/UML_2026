package gr.tuc.tuclines.service;

import gr.tuc.tuclines.dao.PortDao;
import gr.tuc.tuclines.dao.SailingDao;
import gr.tuc.tuclines.dao.VesselDao;
import gr.tuc.tuclines.model.Port;
import gr.tuc.tuclines.model.Sailing;
import gr.tuc.tuclines.model.SailingStatus;
import gr.tuc.tuclines.model.Vessel;

import java.time.LocalDateTime;

/** Ενέργειες διαχειριστή που δεν καλύπτονται από ScheduleService και PolicyRegistry. */
public class AdminService {
    public static final int MAX_PORTS = 5;    // FR-03
    public static final int MAX_VESSELS = 4;

    private final PortDao ports;
    private final VesselDao vessels;
    private final SailingDao sailings;
    private final SailingLifecycleService lifecycle;
    private final RefundService refunds;

    public AdminService(PortDao ports, VesselDao vessels, SailingDao sailings, SailingLifecycleService lifecycle, RefundService refunds) {
        this.ports = ports; this.vessels = vessels; this.sailings = sailings; this.lifecycle = lifecycle; this.refunds = refunds;
    }

    public void addPort(Port p) {
        if (ports.findById(p.getId()).isEmpty() && ports.count() >= MAX_PORTS)
            throw new BusinessException("Το δίκτυο υποστηρίζει έως " + MAX_PORTS + " λιμάνια");
        ports.save(p);
    }

    public void addVessel(Vessel v) {
        if (vessels.findById(v.getId()).isEmpty() && vessels.count() >= MAX_VESSELS)
            throw new BusinessException("Ο στόλος υποστηρίζει έως " + MAX_VESSELS + " πλοία");
        vessels.save(v);
    }

    /** Χειροκίνητη ακύρωση: οι επιστροφές εκτελούνται αμέσως, όχι στο επόμενο βήμα. */
    public void cancelSailing(String sailingId, String reason, LocalDateTime now) {
        Sailing s = sailing(sailingId);
        if (s.getStatus() == SailingStatus.DEPARTED || s.getStatus().isFinal())
            throw new BusinessException("Το δρομολόγιο δεν μπορεί πλέον να ακυρωθεί");
        lifecycle.cancel(s, reason == null || reason.isBlank() ? "απόφαση εταιρείας" : reason, now);
        refunds.processPending(now);
    }

    public void delaySailing(String sailingId, int extraMinutes, String reason, LocalDateTime now) {
        if (extraMinutes <= 0 || extraMinutes % 60 != 0) throw new BusinessException("Η καθυστέρηση δίνεται σε ολόκληρες ώρες");
        Sailing s = sailing(sailingId);
        if (!s.getStatus().canTransitionTo(SailingStatus.DELAYED) && s.getStatus() != SailingStatus.DELAYED)
            throw new BusinessException("Το δρομολόγιο δεν μπορεί να τεθεί σε καθυστέρηση (" + s.getStatus().label() + ")");
        lifecycle.delay(s, s.getDelayMinutes() + extraMinutes, reason == null || reason.isBlank() ? "επιχειρησιακοί λόγοι" : reason, now);
    }

    private Sailing sailing(String id) {
        return sailings.findById(id).orElseThrow(() -> new BusinessException("Άγνωστο δρομολόγιο " + id));
    }
}
