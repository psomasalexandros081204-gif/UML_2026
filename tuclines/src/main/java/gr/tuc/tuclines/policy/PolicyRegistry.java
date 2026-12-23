package gr.tuc.tuclines.policy;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Οι ενεργές πολιτικές της εταιρείας (FR-19). Ο διαχειριστής τις αλλάζει σε runtime
 * χωρίς αλλαγή κώδικα· το υπόλοιπο σύστημα ρωτά πάντα την τρέχουσα από εδώ.
 */
public class PolicyRegistry {
    public static final String REFUND = "policy.refund";
    public static final String WEATHER = "policy.weather";
    public static final String AGENCY = "policy.agencyPriority";

    private final Map<String, RefundPolicy> refundOptions = new LinkedHashMap<>();
    private final Map<String, WeatherDecisionPolicy> weatherOptions = new LinkedHashMap<>();
    private final Map<String, AgencyPriorityPolicy> agencyOptions = new LinkedHashMap<>();
    private final RefundPolicy companyCancellation = new FullRefundPolicy();

    private volatile String refundKey = "delay-aware";
    private volatile String weatherKey = "delay-3h";
    private volatile String agencyKey = "fifo";
    private BiConsumer<String, String> onChange = (k, v) -> { };

    public PolicyRegistry() {
        TimeBasedRefundPolicy timeBased = new TimeBasedRefundPolicy();
        refundOptions.put("delay-aware", new DelayAwareRefundPolicy(timeBased));
        refundOptions.put("time-based", timeBased);
        weatherOptions.put("delay-3h", new DelayWithinHoursPolicy(3));
        weatherOptions.put("delay-2h", new DelayWithinHoursPolicy(2));
        weatherOptions.put("cancel-any", new CancelOnAnyBanPolicy());
        agencyOptions.put("fifo", new AgencyPriorityPolicy.Fifo());
        agencyOptions.put("issue-first", new AgencyPriorityPolicy.IssueFirst());
    }

    public RefundPolicy customerRefund() { return refundOptions.get(refundKey); }
    public RefundPolicy companyCancellation() { return companyCancellation; }
    public WeatherDecisionPolicy weather() { return weatherOptions.get(weatherKey); }
    public AgencyPriorityPolicy agencyPriority() { return agencyOptions.get(agencyKey); }

    public Map<String, String> refundChoices() { return names(refundOptions); }
    public Map<String, String> weatherChoices() { return names(weatherOptions); }
    public Map<String, String> agencyChoices() { return names(agencyOptions); }
    public String refundKey() { return refundKey; }
    public String weatherKey() { return weatherKey; }
    public String agencyKey() { return agencyKey; }

    public void setRefund(String key) { require(refundOptions, key); refundKey = key; onChange.accept(REFUND, key); }
    public void setWeather(String key) { require(weatherOptions, key); weatherKey = key; onChange.accept(WEATHER, key); }
    public void setAgencyPriority(String key) { require(agencyOptions, key); agencyKey = key; onChange.accept(AGENCY, key); }

    /** Επαναφορά από αποθηκευμένες τιμές (άγνωστες τιμές αγνοούνται). */
    public void restore(String refund, String weather, String agency) {
        if (refund != null && refundOptions.containsKey(refund)) refundKey = refund;
        if (weather != null && weatherOptions.containsKey(weather)) weatherKey = weather;
        if (agency != null && agencyOptions.containsKey(agency)) agencyKey = agency;
    }

    /** Καλείται σε κάθε αλλαγή, ώστε το AppContext να την αποθηκεύσει. */
    public void onChange(BiConsumer<String, String> listener) { this.onChange = listener; }

    public List<String> describeActive() {
        return List.of("Επιστροφές: " + customerRefund().name(), "Καιρός: " + weather().name(),
                "Πρακτορεία: " + agencyPriority().name());
    }

    private static <T> void require(Map<String, T> m, String key) {
        if (!m.containsKey(key)) throw new IllegalArgumentException("Άγνωστη πολιτική: " + key);
    }

    private static Map<String, String> names(Map<String, ?> m) {
        Map<String, String> out = new LinkedHashMap<>();
        m.forEach((k, v) -> out.put(k, v instanceof RefundPolicy r ? r.name()
                : v instanceof WeatherDecisionPolicy w ? w.name() : ((AgencyPriorityPolicy) v).name()));
        return out;
    }
}
