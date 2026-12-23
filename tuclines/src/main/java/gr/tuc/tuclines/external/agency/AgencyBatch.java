package gr.tuc.tuclines.external.agency;

import gr.tuc.tuclines.model.AgencyRequest;

import java.util.List;
import java.util.Map;

/**
 * Τα αιτήματα μιας ανάκτησης:
 * <ul>
 *   <li>requests — έγκυρα, προς επεξεργασία·</li>
 *   <li>invalid — έχουν requestId αλλά είναι ελλιπή/άκυρα: παίρνουν αποτέλεσμα REJECTED με την αιτία·</li>
 *   <li>malformed — χωρίς requestId: μόνο καταγράφονται (δεν υποβάλλεται αποτέλεσμα, §3.3).</li>
 * </ul>
 */
public record AgencyBatch(List<AgencyRequest> requests, Map<String, String> invalid, List<String> malformed) {
    public static AgencyBatch empty() { return new AgencyBatch(List.of(), Map.of(), List.of()); }
}
