package ddlc.yuri.utils.bedwars;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Hypixel Bed Wars stats scraped from shmeado.club (Java port of fkdr.js). Lookups run on two
 * daemon threads spaced 150ms apart; results are cached in memory and in Yuri/bedwars-stats.json.
 */
public final class StatsService {
    private static final String URL_FORMAT = "https://shmeado.club/player/stats/%s/BedWars/Table/";
    // The page embeds its tables as JS objects: id:`tableBedWars`,head:[...],rows:[[...]],green...
    private static final Pattern TABLE = Pattern.compile("id:`tableBedWars`,head:\\[[^\\]]*\\],rows:(\\[\\[.*?\\]\\]),green", Pattern.DOTALL);
    private static final Pattern BEDS_TABLE = Pattern.compile("id:`tableBedsBedWars`,head:\\[[^\\]]*\\],rows:(\\[\\[.*?\\]\\])", Pattern.DOTALL);
    private static final Pattern STARS = Pattern.compile("id=playerPrestigeBedWars>.{0,160}?\\[(\\d+)", Pattern.DOTALL);
    private static final Pattern VALID_NAME = Pattern.compile("^[A-Za-z0-9_]{1,16}$");
    private static final long LOADED_TTL = 6L * 60L * 60L * 1000L;
    private static final long NOT_FOUND_TTL = 60L * 60L * 1000L;
    private static final long ERROR_RETRY = 30000L;
    private static final long REQUEST_SPACING = 150L;
    private static final File CACHE_FILE = new File("Yuri", "bedwars-stats.json");
    private static final Map<String, Entry> CACHE = new ConcurrentHashMap<String, Entry>();
    private static final ExecutorService POOL = Executors.newFixedThreadPool(3, runnable -> {
        Thread thread = new Thread(runnable, "bedwars-stats");
        thread.setDaemon(true);
        return thread;
    });
    private static final AtomicBoolean SAVE_PENDING = new AtomicBoolean();
    private static boolean diskLoaded;
    private static long nextSlot;

    private StatsService() {
    }

    public static boolean isValidName(String name) {
        return name != null && VALID_NAME.matcher(name).matches();
    }

    /** Cached entry or null; never starts a lookup. */
    public static Entry get(String name) {
        if (name == null) {
            return null;
        }
        StatsService.loadDisk();
        return CACHE.get(name.toLowerCase());
    }

    /** Loaded stats or null. */
    public static PlayerStats stats(String name) {
        Entry entry = StatsService.get(name);
        return entry != null && entry.status == Status.LOADED ? entry.stats : null;
    }

    public static void request(String name) {
        StatsService.request(name, false, null);
    }

    /**
     * Starts a lookup unless a fresh result (or a lookup in flight) exists. force skips the cache.
     * The callback, if any, runs on the lookup thread once the entry is settled.
     */
    public static void request(String name, boolean force, Consumer<Entry> callback) {
        if (!StatsService.isValidName(name)) {
            return;
        }
        StatsService.loadDisk();
        String key = name.toLowerCase();
        Entry entry = CACHE.get(key);
        if (entry != null && !force) {
            if (entry.status == Status.LOADING || entry.isFresh()) {
                if (callback != null && entry.status != Status.LOADING) {
                    callback.accept(entry);
                }
                if (callback != null && entry.status == Status.LOADING) {
                    entry.addCallback(callback);
                }
                return;
            }
        }
        Entry loading = new Entry(name, Status.LOADING, entry == null ? null : entry.stats, System.currentTimeMillis());
        if (callback != null) {
            loading.addCallback(callback);
        }
        CACHE.put(key, loading);
        POOL.execute(() -> {
            Entry result;
            try {
                result = StatsService.fetch(name);
            }
            catch (Throwable throwable) {
                // never leave an entry stuck at LOADING
                result = new Entry(name, Status.ERROR, null, System.currentTimeMillis());
            }
            CACHE.put(key, result);
            loading.complete(result);
            if (result.status != Status.ERROR) {
                StatsService.scheduleSave();
            }
        });
    }

    public static boolean isPending(String name) {
        Entry entry = StatsService.get(name);
        return entry != null && entry.status == Status.LOADING;
    }

    private static Entry fetch(String name) {
        try {
            StatsService.waitForSlot();
            HttpURLConnection connection = (HttpURLConnection)new URL(String.format(URL_FORMAT, URLEncoder.encode(name, "UTF-8"))).openConnection();
            connection.setRequestProperty("User-Agent", "Mozilla/5.0");
            // the site renders on demand: 3-15s before the first byte is normal
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(25000);
            if (connection.getResponseCode() != 200) {
                return new Entry(name, Status.ERROR, null, System.currentTimeMillis());
            }
            String html;
            try (InputStream in = connection.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[16384];
                int read;
                while ((read = in.read(buffer)) != -1) {
                    out.write(buffer, 0, read);
                }
                html = new String(out.toByteArray(), StandardCharsets.UTF_8);
            }
            PlayerStats stats = StatsService.parse(html);
            if (stats != null) {
                return new Entry(name, Status.LOADED, stats, System.currentTimeMillis());
            }
            // an unknown name still returns 200 ("Invalid Name/UUID"); a real profile without a
            // Bed Wars table never played it. Anything else is a bad page: retry later.
            boolean notFound = html.contains("Invalid Name/UUID") || html.contains("'s Stats | Shmeado");
            return new Entry(name, notFound ? Status.NOT_FOUND : Status.ERROR, null, System.currentTimeMillis());
        }
        catch (Exception exception) {
            return new Entry(name, Status.ERROR, null, System.currentTimeMillis());
        }
    }

    static PlayerStats parse(String html) {
        Matcher table = TABLE.matcher(html);
        if (!table.find()) {
            return null;
        }
        Map<String, double[]> modes = new HashMap<String, double[]>();
        // Row layout: [Mode, Wins, Losses, W/L, Final Kills, Final Deaths, Final K/D, Kills, Deaths, K/D, Beds Broken]
        for (JsonElement row : StatsService.rows(table.group(1))) {
            JsonArray cells = row.getAsJsonArray();
            double[] values = new double[Field.values().length];
            values[Field.WINS.ordinal()] = StatsService.number(cells, 1);
            values[Field.LOSSES.ordinal()] = StatsService.number(cells, 2);
            values[Field.FINAL_KILLS.ordinal()] = StatsService.number(cells, 4);
            values[Field.FINAL_DEATHS.ordinal()] = StatsService.number(cells, 5);
            values[Field.KILLS.ordinal()] = StatsService.number(cells, 7);
            values[Field.DEATHS.ordinal()] = StatsService.number(cells, 8);
            values[Field.BEDS_BROKEN.ordinal()] = StatsService.number(cells, 10);
            modes.put(cells.get(0).getAsString(), values);
        }
        // [Mode, Beds Broken, Beds Lost, ...]
        Matcher beds = BEDS_TABLE.matcher(html);
        if (beds.find()) {
            for (JsonElement row : StatsService.rows(beds.group(1))) {
                JsonArray cells = row.getAsJsonArray();
                double[] values = modes.get(cells.get(0).getAsString());
                if (values == null) continue;
                values[Field.BEDS_LOST.ordinal()] = StatsService.number(cells, 2);
            }
        }
        Matcher stars = STARS.matcher(html);
        int star = stars.find() ? Integer.parseInt(stars.group(1)) : -1;
        return modes.isEmpty() ? null : new PlayerStats(star, modes);
    }

    private static JsonArray rows(String raw) {
        // backtick strings and bare ".769" numbers -> valid JSON
        String json = raw.replace('`', '"').replaceAll("([\\[,])\\.", "$10.").replaceAll("([\\[,])-\\.", "$1-0.");
        return new JsonParser().parse(json).getAsJsonArray();
    }

    private static double number(JsonArray cells, int index) {
        try {
            return index < cells.size() ? cells.get(index).getAsDouble() : 0.0;
        }
        catch (Exception exception) {
            return 0.0;
        }
    }

    private static synchronized long reserveSlot() {
        long now = System.currentTimeMillis();
        long slot = Math.max(nextSlot, now);
        nextSlot = slot + REQUEST_SPACING;
        return slot;
    }

    private static void waitForSlot() throws InterruptedException {
        long wait = StatsService.reserveSlot() - System.currentTimeMillis();
        if (wait > 0L) {
            Thread.sleep(wait);
        }
    }

    private static synchronized void loadDisk() {
        if (diskLoaded) {
            return;
        }
        diskLoaded = true;
        if (!CACHE_FILE.isFile()) {
            return;
        }
        try {
            JsonObject root = new JsonParser().parse(new String(Files.readAllBytes(CACHE_FILE.toPath()), StandardCharsets.UTF_8)).getAsJsonObject();
            for (Map.Entry<String, JsonElement> item : root.entrySet()) {
                JsonObject object = item.getValue().getAsJsonObject();
                Status status = Status.valueOf(object.get("status").getAsString());
                String name = object.has("name") ? object.get("name").getAsString() : item.getKey();
                PlayerStats stats = null;
                if (object.has("modes")) {
                    Map<String, double[]> modes = new HashMap<String, double[]>();
                    for (Map.Entry<String, JsonElement> mode : object.getAsJsonObject("modes").entrySet()) {
                        JsonArray array = mode.getValue().getAsJsonArray();
                        double[] values = new double[Field.values().length];
                        for (int i = 0; i < values.length && i < array.size(); ++i) {
                            values[i] = array.get(i).getAsDouble();
                        }
                        modes.put(mode.getKey(), values);
                    }
                    stats = new PlayerStats(object.has("stars") ? object.get("stars").getAsInt() : -1, modes);
                }
                Entry entry = new Entry(name, status, stats, object.get("time").getAsLong());
                if (entry.isFresh()) {
                    CACHE.put(item.getKey(), entry);
                }
            }
        }
        catch (Exception exception) {
            // corrupt cache: start empty
        }
    }

    private static void scheduleSave() {
        if (!SAVE_PENDING.compareAndSet(false, true)) {
            return;
        }
        POOL.submit(() -> {
            try {
                Thread.sleep(3000L);
            }
            catch (InterruptedException interruptedException) {
                // save anyway
            }
            SAVE_PENDING.set(false);
            StatsService.saveDisk();
        });
    }

    private static synchronized void saveDisk() {
        JsonObject root = new JsonObject();
        for (Map.Entry<String, Entry> item : CACHE.entrySet()) {
            Entry entry = item.getValue();
            if (!entry.isFresh() || entry.status == Status.LOADING || entry.status == Status.ERROR) continue;
            JsonObject object = new JsonObject();
            object.addProperty("name", entry.name);
            object.addProperty("status", entry.status.name());
            object.addProperty("time", entry.time);
            if (entry.stats != null) {
                object.addProperty("stars", entry.stats.stars);
                JsonObject modes = new JsonObject();
                for (Map.Entry<String, double[]> mode : entry.stats.modes.entrySet()) {
                    JsonArray array = new JsonArray();
                    for (double value : mode.getValue()) {
                        array.add(new com.google.gson.JsonPrimitive(value));
                    }
                    modes.add(mode.getKey(), array);
                }
                object.add("modes", modes);
            }
            root.add(item.getKey(), object);
        }
        try {
            CACHE_FILE.getParentFile().mkdirs();
            try (Writer writer = new OutputStreamWriter(Files.newOutputStream(CACHE_FILE.toPath()), StandardCharsets.UTF_8)) {
                writer.write(root.toString());
            }
        }
        catch (Exception exception) {
            // cache is only an optimisation
        }
    }

    public static enum Status {
        LOADING,
        LOADED,
        NOT_FOUND,
        ERROR;
    }

    static enum Field {
        WINS,
        LOSSES,
        FINAL_KILLS,
        FINAL_DEATHS,
        KILLS,
        DEATHS,
        BEDS_BROKEN,
        BEDS_LOST;
    }

    /** Which number a panel shows. */
    public static enum Stat {
        FKDR("FKDR"),
        WLR("WLR"),
        BBLR("BBLR");

        private final String name;

        private Stat(String name) {
            this.name = name;
        }

        public String toString() {
            return this.name;
        }
    }

    public static final class PlayerStats {
        /** Bed Wars star level, -1 when the page didn't show one. */
        public final int stars;
        private final Map<String, double[]> modes;

        PlayerStats(int stars, Map<String, double[]> modes) {
            this.stars = stars;
            this.modes = modes;
        }

        /** Row for mode (e.g. "Doubles"), falling back to Overall. */
        private double[] row(String mode) {
            double[] row = mode == null ? null : this.modes.get(mode);
            if (row == null) {
                row = this.modes.get("Overall");
            }
            return row == null ? new double[Field.values().length] : row;
        }

        public double fkdr(String mode) {
            return this.get(Stat.FKDR, mode);
        }

        public double get(Stat stat, String mode) {
            double[] row = this.row(mode);
            switch (stat) {
                case WLR: {
                    return StatsService.ratio(row[Field.WINS.ordinal()], row[Field.LOSSES.ordinal()]);
                }
                case BBLR: {
                    return StatsService.ratio(row[Field.BEDS_BROKEN.ordinal()], row[Field.BEDS_LOST.ordinal()]);
                }
            }
            return StatsService.ratio(row[Field.FINAL_KILLS.ordinal()], row[Field.FINAL_DEATHS.ordinal()]);
        }
    }

    private static double ratio(double a, double b) {
        return b <= 0.0 ? a : a / b;
    }

    public static final class Entry {
        public final String name;
        public final Status status;
        public final PlayerStats stats;
        public final long time;
        private final java.util.List<Consumer<Entry>> callbacks = new java.util.concurrent.CopyOnWriteArrayList<Consumer<Entry>>();

        Entry(String name, Status status, PlayerStats stats, long time) {
            this.name = name;
            this.status = status;
            this.stats = stats;
            this.time = time;
        }

        boolean isFresh() {
            long age = System.currentTimeMillis() - this.time;
            switch (this.status) {
                case LOADED: {
                    return age < LOADED_TTL;
                }
                case NOT_FOUND: {
                    return age < NOT_FOUND_TTL;
                }
                case ERROR: {
                    return age < ERROR_RETRY;
                }
            }
            return true;
        }

        void addCallback(Consumer<Entry> callback) {
            this.callbacks.add(callback);
        }

        void complete(Entry result) {
            for (Consumer<Entry> callback : this.callbacks) {
                try {
                    callback.accept(result);
                }
                catch (Exception exception) {
                    // a broken callback must not kill the lookup thread
                }
            }
            this.callbacks.clear();
        }
    }
}
