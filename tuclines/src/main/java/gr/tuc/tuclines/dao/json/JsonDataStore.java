package gr.tuc.tuclines.dao.json;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializer;
import gr.tuc.tuclines.model.CardMethod;
import gr.tuc.tuclines.model.Identifiable;
import gr.tuc.tuclines.model.IrisMethod;
import gr.tuc.tuclines.model.PaymentMethod;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Singleton: η μία και μοναδική εικόνα των δεδομένων στη μνήμη, κοινή για GUI και
 * νήμα προσομοίωσης (Προδιαγραφή 7). Κάθε συλλογή αποθηκεύεται σε data/&lt;όνομα&gt;.json.
 * Τα DAO δεν μιλούν ποτέ απευθείας με αρχεία — μόνο μέσω αυτής της κλάσης.
 */
public final class JsonDataStore implements gr.tuc.tuclines.dao.IdGenerator {

    private static final class Holder { private static final JsonDataStore INSTANCE = new JsonDataStore(); }
    public static JsonDataStore getInstance() { return Holder.INSTANCE; }

    /** Μετατροπή PaymentMethod ↔ JSON με πεδίο "kind". Νέα μέθοδος πληρωμής = νέα γραμμή εδώ. */
    private static final Map<String, Class<? extends PaymentMethod>> PAYMENT_KINDS = new LinkedHashMap<>();
    static {
        PAYMENT_KINDS.put("CARD", CardMethod.class);
        PAYMENT_KINDS.put("IRIS", IrisMethod.class);
    }

    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();
    private final Map<String, Collection<?>> collections = new LinkedHashMap<>();
    private final Map<String, Long> counters = new TreeMap<>();
    private final Map<String, String> meta = new TreeMap<>();
    private final Gson gson;
    private Path dataDir;

    private JsonDataStore() {
        Gson plain = new GsonBuilder()
                .registerTypeAdapter(LocalDateTime.class, iso(LocalDateTime::parse))
                .registerTypeAdapter(LocalDate.class, iso(LocalDate::parse))
                .registerTypeAdapter(LocalTime.class, iso(LocalTime::parse))
                .create();
        this.gson = new GsonBuilder()
                .setPrettyPrinting()
                .disableHtmlEscaping()
                .registerTypeAdapter(LocalDateTime.class, iso(LocalDateTime::parse))
                .registerTypeAdapter(LocalDate.class, iso(LocalDate::parse))
                .registerTypeAdapter(LocalTime.class, iso(LocalTime::parse))
                .registerTypeAdapter(PaymentMethod.class, (JsonSerializer<PaymentMethod>) (src, t, ctx) -> {
                    JsonObject o = plain.toJsonTree(src).getAsJsonObject();
                    o.addProperty("kind", kindOf(src.getClass()));
                    return o;
                })
                .registerTypeAdapter(PaymentMethod.class, (JsonDeserializer<PaymentMethod>) (json, t, ctx) -> {
                    JsonObject o = json.getAsJsonObject();
                    if (!o.has("kind")) throw new JsonParseException("PaymentMethod χωρίς πεδίο kind");
                    Class<? extends PaymentMethod> c = PAYMENT_KINDS.get(o.get("kind").getAsString());
                    if (c == null) throw new JsonParseException("Άγνωστη μέθοδος πληρωμής: " + o.get("kind"));
                    return plain.fromJson(o, c);
                })
                .create();
    }

    private static String kindOf(Class<?> c) {
        return PAYMENT_KINDS.entrySet().stream().filter(e -> e.getValue() == c).map(Map.Entry::getKey)
                .findFirst().orElseThrow(() -> new IllegalStateException("Μη καταχωρισμένη μέθοδος: " + c));
    }

    private interface Parser<T> { T parse(String s); }
    private static <T> Object iso(Parser<T> parser) {
        return new com.google.gson.TypeAdapter<T>() {
            @Override public void write(com.google.gson.stream.JsonWriter out, T value) throws IOException {
                if (value == null) out.nullValue(); else out.value(value.toString());
            }
            @Override public T read(com.google.gson.stream.JsonReader in) throws IOException {
                if (in.peek() == com.google.gson.stream.JsonToken.NULL) { in.nextNull(); return null; }
                return parser.parse(in.nextString());
            }
        };
    }

    // ------------------------------------------------------------------ συλλογές

    /** Μία συλλογή = ένα αρχείο JSON με πίνακα αντικειμένων, σε σταθερή σειρά εισαγωγής. */
    static final class Collection<T extends Identifiable> {
        final String name;
        final Class<T> type;
        final Map<String, T> items = new LinkedHashMap<>();
        /** Άλλαξε από την τελευταία αποθήκευση; Μόνο αυτές οι συλλογές γράφονται (π.χ. όχι τα 1.888 δρομολόγια σε κάθε βήμα). */
        volatile boolean dirty = true;
        Collection(String name, Class<T> type) { this.name = name; this.type = type; }
    }

    /** Καλείται από τα DAO. Αν η συλλογή έχει ήδη φορτωθεί, επιστρέφεται η υπάρχουσα. */
    @SuppressWarnings("unchecked")
    <T extends Identifiable> Collection<T> register(String name, Class<T> type) {
        lock.writeLock().lock();
        try {
            Collection<?> existing = collections.get(name);
            if (existing != null) {
                if (existing.type != type) throw new IllegalStateException("Η συλλογή " + name + " έχει άλλο τύπο");
                return (Collection<T>) existing;
            }
            Collection<T> c = new Collection<>(name, type);
            if (dataDir != null) readCollection(c);
            collections.put(name, c);
            return c;
        } finally {
            lock.writeLock().unlock();
        }
    }

    ReentrantReadWriteLock lock() { return lock; }

    // ------------------------------------------------------------------ φόρτωση / αποθήκευση

    /** Φορτώνει (ή ξαναφορτώνει) όλα τα δεδομένα από τον φάκελο. */
    public void open(Path dir) {
        lock.writeLock().lock();
        try {
            this.dataDir = dir;
            Files.createDirectories(dir);
            counters.clear();
            meta.clear();
            Path metaFile = dir.resolve("meta.json");
            if (Files.exists(metaFile)) {
                try (Reader r = Files.newBufferedReader(metaFile, StandardCharsets.UTF_8)) {
                    JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
                    if (o.has("counters")) o.getAsJsonObject("counters").entrySet()
                            .forEach(e -> counters.put(e.getKey(), e.getValue().getAsLong()));
                    if (o.has("meta")) o.getAsJsonObject("meta").entrySet()
                            .forEach(e -> meta.put(e.getKey(), e.getValue().getAsString()));
                }
            }
            for (Collection<?> c : collections.values()) readCollection(c);
        } catch (IOException e) {
            throw new DataAccessException("Αποτυχία φόρτωσης δεδομένων από " + dir, e);
        } finally {
            lock.writeLock().unlock();
        }
    }

    private <T extends Identifiable> void readCollection(Collection<T> c) {
        c.items.clear();
        Path file = dataDir.resolve(c.name + ".json");
        if (!Files.exists(file)) return;
        try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonElement root = JsonParser.parseReader(r);
            if (root == null || root.isJsonNull()) return;
            for (JsonElement e : root.getAsJsonArray()) {
                T item = gson.fromJson(e, c.type);
                c.items.put(item.getId(), item);
            }
        } catch (IOException | RuntimeException e) {
            throw new DataAccessException("Αποτυχία ανάγνωσης " + file + ": " + e.getMessage(), e);
        }
    }

    /** Γράφει όλες τις συλλογές. Κάθε αρχείο γράφεται σε προσωρινό και μετά αντικαθίσταται. */
    /** Γράφει όλες τις συλλογές, όχι μόνο όσες άλλαξαν (π.χ. στον τερματισμό της εφαρμογής). */
    public void flushAll() {
        lock.writeLock().lock();
        try { collections.values().forEach(c -> c.dirty = true); } finally { lock.writeLock().unlock(); }
        flush();
    }

    /** Γράφει τις συλλογές που άλλαξαν (σημειώνονται από τα save/delete των DAO) και το meta. */
    public void flush() {
        if (dataDir == null) throw new IllegalStateException("Δεν έχει ανοίξει φάκελος δεδομένων");
        lock.readLock().lock();
        try {
            for (Collection<?> c : collections.values()) {
                if (!c.dirty) continue;
                c.dirty = false;
                JsonArray arr = new JsonArray();
                for (Object item : c.items.values()) arr.add(gson.toJsonTree(item, c.type));
                writeAtomically(dataDir.resolve(c.name + ".json"), arr);
            }
            JsonObject m = new JsonObject();
            JsonObject cs = new JsonObject();
            counters.forEach((k, v) -> cs.add(k, new JsonPrimitive(v)));
            JsonObject ms = new JsonObject();
            meta.forEach(ms::addProperty);
            m.add("counters", cs);
            m.add("meta", ms);
            writeAtomically(dataDir.resolve("meta.json"), m);
        } catch (IOException e) {
            throw new DataAccessException("Αποτυχία αποθήκευσης δεδομένων", e);
        } finally {
            lock.readLock().unlock();
        }
    }

    private void writeAtomically(Path target, JsonElement content) throws IOException {
        Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
        try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
            gson.toJson(content, w);
        }
        try {
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException atomicNotSupported) {
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    // ------------------------------------------------------------------ αναγνωριστικά & meta

    /** Επόμενο αναγνωριστικό με πρόθεμα, π.χ. "BK" → "BK-000042". Ντετερμινιστικό (NFR-06). */
    @Override public String nextId(String prefix) {
        lock.writeLock().lock();
        try {
            long n = counters.merge(prefix, 1L, Long::sum);
            return String.format("%s-%06d", prefix, n);
        } finally {
            lock.writeLock().unlock();
        }
    }

    public String getMeta(String key) {
        lock.readLock().lock();
        try { return meta.get(key); } finally { lock.readLock().unlock(); }
    }

    public void putMeta(String key, String value) {
        lock.writeLock().lock();
        try { meta.put(key, value); } finally { lock.writeLock().unlock(); }
    }

    public Path getDataDir() { return dataDir; }
    Gson gson() { return gson; }
}
