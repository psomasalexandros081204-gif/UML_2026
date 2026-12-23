package gr.tuc.tuclines.external.weather;

import gr.tuc.plh302.mock.MockServerClient;
import gr.tuc.tuclines.external.mock.FetchWindow;
import gr.tuc.tuclines.external.mock.Resilient;
import gr.tuc.tuclines.model.WeatherBulletin;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Adapter για τον εναλλακτικό πάροχο, ΕΜΥ: XML με ελληνικές ετικέτες και χρόνους «dd/MM/yyyy HH:mm» (§4.2).
 * Δίνει τα ίδια δελτία με τον {@link MeteoWeatherAdapter}, ως τα ίδια αντικείμενα του μοντέλου.
 */
public class HnmsWeatherAdapter implements WeatherFeed {
    static final DateTimeFormatter GR = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final MockServerClient client;
    private final FetchWindow window;
    private final int attempts;
    private final Supplier<Set<String>> knownPorts;

    public HnmsWeatherAdapter(MockServerClient client, FetchWindow window, int attempts, Supplier<Set<String>> knownPorts) {
        this.client = client; this.window = window; this.attempts = attempts; this.knownPorts = knownPorts;
    }

    @Override public String provider() { return "ΕΜΥ"; }

    @Override public Fetch fetch(LocalDateTime t) {
        LocalDateTime from = window.from(t);
        Fetch f = Resilient.call("Weather Service (ΕΜΥ)", attempts, () -> parse(client.getHnmsDeltia(GR.format(from), GR.format(t))));
        window.succeeded(t);
        return f;
    }

    Fetch parse(String xml) {
        Document doc;
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            f.setExpandEntityReferences(false);
            doc = f.newDocumentBuilder().parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalArgumentException("άκυρο XML: " + e.getMessage());
        }
        Element root = doc.getDocumentElement();
        if (!"deltia".equals(root.getTagName())) throw new IllegalArgumentException("λείπει το <deltia>");
        List<WeatherBulletin> ok = new ArrayList<>();
        List<String> bad = new ArrayList<>();
        Set<String> ports = knownPorts.get();
        NodeList list = root.getElementsByTagName("deltio");
        for (int i = 0; i < list.getLength(); i++) {
            Element d = (Element) list.item(i);
            String id = d.getAttribute("kodikos");
            try {
                String eidos = d.getAttribute("eidos");
                String bft = d.getAttribute("mpofor");
                ok.add(BulletinRules.build(id, d.getAttribute("limani"), time(d, "ekdosi"), time(d, "isxys_apo"), time(d, "isxys_eos"),
                        switch (eidos) {
                            case "APAGOREYSI_APOPLOY" -> true;
                            case "PROGNOSI_ANEMOY" -> false;
                            default -> throw new IllegalArgumentException("άγνωστο είδος " + eidos);
                        }, bft.isBlank() ? null : Integer.valueOf(bft.trim()),
                        d.getAttribute("antikathista").isBlank() ? null : d.getAttribute("antikathista"), ports, provider()));
            } catch (RuntimeException ex) {
                bad.add("δελτίο " + (id.isBlank() ? "?" : id) + ": " + (ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage()));
            }
        }
        return new Fetch(ok, bad);
    }

    private static LocalDateTime time(Element e, String attr) {
        String v = e.getAttribute(attr);
        if (v.isBlank()) throw new IllegalArgumentException("λείπει το " + attr);
        return LocalDateTime.parse(v.trim(), GR);
    }
}
