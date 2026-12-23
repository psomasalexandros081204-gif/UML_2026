package gr.tuc.tuclines.service;

import gr.tuc.tuclines.dao.SailingDao;
import gr.tuc.tuclines.dao.SailingTemplateDao;
import gr.tuc.tuclines.model.Sailing;
import gr.tuc.tuclines.model.SailingTemplate;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Δημιουργία προγράμματος δρομολογίων από πρότυπα (FR-18, ΛΑ-Ν1).
 * Κάθε αναχώρηση είναι αντίγραφο του πρωτοτύπου του προτύπου (Prototype).
 */
public class ScheduleService {
    private final SailingTemplateDao templates;
    private final SailingDao sailings;

    public ScheduleService(SailingTemplateDao templates, SailingDao sailings) {
        this.templates = templates;
        this.sailings = sailings;
    }

    /**
     * Δημιουργεί τις αναχωρήσεις του προτύπου στο [from, to], τομή με την περίοδο ισχύος του.
     * Είναι επαναλήψιμη: ημέρες που έχουν ήδη αναχώρηση παραλείπονται.
     * @return οι αναχωρήσεις που δημιουργήθηκαν τώρα
     */
    public List<Sailing> generate(SailingTemplate template, LocalDate from, LocalDate to) {
        if (to.isBefore(from)) throw new IllegalArgumentException("Λάθος διάστημα ημερομηνιών");
        LocalDate start = from.isBefore(template.getValidFrom()) ? template.getValidFrom() : from;
        LocalDate end = to.isAfter(template.getValidTo()) ? template.getValidTo() : to;
        List<Sailing> created = new ArrayList<>();
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            if (!template.runsOn(d)) continue;
            if (sailings.findById(template.sailingIdFor(d)).isPresent()) continue;
            Sailing s = template.createSailingFor(d);
            sailings.save(s);
            created.add(s);
        }
        return created;
    }

    /** Ολόκληρη η περίοδος ισχύος του προτύπου. */
    public List<Sailing> generateAll(SailingTemplate template) {
        return generate(template, template.getValidFrom(), template.getValidTo());
    }

    /** Αποθηκεύει νέο πρότυπο και δημιουργεί όλες τις αναχωρήσεις του. */
    public List<Sailing> createTemplate(SailingTemplate template) {
        if (templates.findById(template.getId()).isPresent()) {
            throw new IllegalArgumentException("Υπάρχει ήδη πρότυπο με κωδικό " + template.getId());
        }
        templates.save(template);
        return generateAll(template);
    }
}
