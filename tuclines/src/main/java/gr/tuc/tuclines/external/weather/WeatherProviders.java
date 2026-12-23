package gr.tuc.tuclines.external.weather;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Ο ενεργός πάροχος καιρού, που τον επιλέγει ο διαχειριστής (MeteoSub Pro ή ΕΜΥ). Η υπόλοιπη εφαρμογή βλέπει
 * μόνο τη διεπαφή {@link WeatherFeed}· οι δύο πάροχοι μοιράζονται το ίδιο παράθυρο χρόνου, οπότε η αλλαγή
 * παρόχου δεν χάνει ούτε διπλασιάζει δελτία.
 */
public class WeatherProviders implements WeatherFeed {
    private final Map<String, WeatherFeed> feeds = new LinkedHashMap<>();
    private String active;
    private Consumer<String> onChange = k -> { };

    public WeatherProviders add(String key, WeatherFeed f) { feeds.put(key, f); if (active == null) active = key; return this; }
    public void onChange(Consumer<String> c) { onChange = c; }

    public void select(String key) {
        if (!feeds.containsKey(key)) throw new IllegalArgumentException("Άγνωστος πάροχος καιρού " + key);
        active = key;
        onChange.accept(key);
    }

    public String activeKey() { return active; }
    public Map<String, String> choices() {
        Map<String, String> m = new LinkedHashMap<>();
        feeds.forEach((k, f) -> m.put(k, f.provider()));
        return m;
    }

    @Override public Fetch fetch(LocalDateTime t) { return feeds.get(active).fetch(t); }
    @Override public String provider() { return feeds.get(active).provider(); }
}
