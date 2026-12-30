package app.steel;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.File;
import java.util.HashMap;
import java.util.Map;

/** Saves everything on the phone only. Used from the main thread by the app and the guard service. */
class Store implements Engine.DayLog {
    private static Store one;
    final SharedPreferences p;
    final Engine e = new Engine();
    final File photo;
    private final Map<String, Integer> kinds = new HashMap<String, Integer>();

    static final String[] HOT = {"com.zhiliaoapp.musically", "com.zhiliaoapp.musically.go", "com.ss.android.ugc.trill",
        "com.instagram.android", "com.instagram.lite", "com.instagram.barcelona", "com.google.android.youtube", "com.facebook.katana",
        "com.facebook.lite", "com.twitter.android", "com.snapchat.android", "com.reddit.frontpage"};
    static final String[] QUICK = {"com.whatsapp", "com.whatsapp.w4b"};

    static Store get(Context c) {
        if (one == null) one = new Store(c.getApplicationContext());
        one.e.roll(System.currentTimeMillis());
        return one;
    }

    private Store(Context c) {
        p = c.getSharedPreferences("steel", Context.MODE_PRIVATE);
        photo = new File(c.getFilesDir(), "why.jpg");
        for (String s : HOT) kinds.put(s, Engine.HOT);
        for (String s : QUICK) kinds.put(s, Engine.QUICK);
        for (Map.Entry<String, ?> k : p.getAll().entrySet())
            if (k.getKey().startsWith("app:") && k.getValue() instanceof Integer)
                kinds.put(k.getKey().substring(4), (Integer) k.getValue());
        e.limit = p.getLong("limit", e.limit);
        e.pendingLimit = p.getLong("pendingLimit", 0);
        e.used = p.getLong("used", 0);
        e.workUntil = p.getLong("workUntil", 0);
        e.workFrom = p.getLong("workFrom", 0);
        e.keptGoing = p.getInt("keptGoing", 0);
        e.breakEvery = p.getLong("breakEvery", e.breakEvery);
        if (e.workFrom == 0) e.workFrom = System.currentTimeMillis(); // Work Mode started in an older version
        e.resetHour = p.getInt("resetHour", 5);
        e.day = p.getString("day", "");
        e.tracked = p.getBoolean("tracked", false);
        e.wentCold = p.getBoolean("wentCold", false);
        e.log = this;
        checkAwards();
    }

    void save() {
        p.edit().putLong("limit", e.limit).putLong("pendingLimit", e.pendingLimit).putLong("used", e.used)
            .putLong("workUntil", e.workUntil).putLong("workFrom", e.workFrom).putInt("keptGoing", e.keptGoing).putLong("breakEvery", e.breakEvery).putInt("resetHour", e.resetHour).putString("day", e.day)
            .putBoolean("tracked", e.tracked).putBoolean("wentCold", e.wentCold).apply();
    }

    @Override public void closed(String day, long used, long limit, boolean good) {
        if (good) { p.edit().putInt("good", goodDays() + 1).apply(); checkAwards(); }
    }

    boolean kidOn() { return p.getBoolean("kid", false); }
    /** How long Kid Mode ran last time it was started by hand. */
    long kidLength() { return p.getLong("kidLength", 60 * Engine.MIN); }
    long kidDue(long now) {
        return Sched.due(now, p.getInt("schedDays", Sched.OFF), p.getInt("schedFrom", 17 * 60), p.getInt("schedTo", 18 * 60), p.getString("schedDone", ""));
    }
    void schedDone(long now) { put("schedDone", Sched.date(now)); }
    boolean kidOver(long now) { long u = p.getLong("kidUntil", 0); return u > 0 && now >= u; }
    java.util.Set<String> kidApps() {
        java.util.Set<String> d = new java.util.HashSet<String>();
        d.add("com.google.android.youtube"); d.add("com.google.android.apps.youtube.kids");
        return new java.util.HashSet<String>(p.getStringSet("kidApps", d));
    }

    static final String[] ONLINE = {"com.google.android.youtube", "com.google.android.apps.youtube.kids", "com.netflix.mediaclient", "com.disney.disneyplus", "com.showmax.app", "com.spotify.music"};

    /** Child apps that keep the internet. The others run without it, so they cannot load adverts. */
    java.util.Set<String> kidNet() {
        return new java.util.HashSet<String>(p.getStringSet("kidNet", new java.util.HashSet<String>(java.util.Arrays.asList(ONLINE))));
    }
    java.util.Set<String> kidOffline() { java.util.Set<String> k = kidApps(); k.removeAll(kidNet()); return k; }

    private int count(String key) {
        return key.equals("good") ? goodDays() : key.equals("breath") ? p.getInt("held", 0) : key.endsWith("Level") ? p.getInt(key.replace("Level", "Earned"), 1) : p.getInt(key + "Total", 0);
    }

    /** Saves each new achievement with a strong word, and queues it to be shown. */
    void checkAwards() {
        java.util.List<String> words = new java.util.ArrayList<String>();
        for (String k : Awards.KEYS) for (int n : Awards.marks(k)) {
            String id = "award:" + k + n;
            if (count(k) < n || p.contains(id)) continue;
            if (words.isEmpty()) { words.addAll(java.util.Arrays.asList(Awards.WORDS)); java.util.Collections.shuffle(words); }
            String w = words.remove(0), q = p.getString("cheer", "");
            p.edit().putString(id, w).putString("cheer", q + (q.length() > 0 ? "\n" : "") + w + "|" + Awards.title(k, n)).apply();
        }
    }
    boolean hasCheer() { return p.getString("cheer", "").length() > 0; }
    String[] nextCheer() {
        String q = p.getString("cheer", "");
        int i = q.indexOf('\n');
        put("cheer", i < 0 ? "" : q.substring(i + 1));
        return (i < 0 ? q : q.substring(0, i)).split("\\|");
    }

    int goodDays() { return p.getInt("good", 0); }
    int kind(String pkg) { Integer k = kinds.get(pkg); return k == null ? Engine.FREE : k; }
    void setKind(String pkg, int k) { kinds.put(pkg, k); p.edit().putInt("app:" + pkg, k).apply(); }
    String text(String k, String d) { return p.getString(k, d); }
    void put(String k, String v) { p.edit().putString(k, v).apply(); }

    static String key(int what) { return what == Train.GUITAR ? "guitar" : "workout"; }
    int level(int what) { return p.getInt(key(what) + "Level", 1); }
    int atLevel(int what) { return p.getInt(key(what) + "At", 0); }
    int sessions(int what) { return p.getInt(key(what) + "Total", 0); }
    void setLevel(int what, int l) {
        p.edit().putInt(key(what) + "Level", Math.max(1, Math.min(Train.LEVELS, l))).putInt(key(what) + "At", 0).apply();
    }
    boolean doneToday(int what) { return p.getString(key(what) + "Last", "").equals(e.day); }

    /** Counts a finished session, once a day. True if it moved up a level. */
    boolean finished(int what) {
        if (doneToday(what)) return false;
        int at = atLevel(what) + 1;
        boolean up = at >= Train.PER_LEVEL && level(what) < Train.LEVELS;
        p.edit().putString(key(what) + "Last", e.day).putInt(key(what) + "Total", sessions(what) + 1)
            .putInt(key(what) + "At", up ? 0 : Math.min(at, Train.PER_LEVEL)).putInt(key(what) + "Level", level(what) + (up ? 1 : 0)).apply();
        if (up) p.edit().putInt(key(what) + "Earned", level(what)).apply(); // tapping Harder earns nothing
        checkAwards();
        return up;
    }

    JSONArray urges() {
        try { return new JSONArray(p.getString("urges", "[]")); } catch (JSONException x) { return new JSONArray(); }
    }

    void addUrge(String when, String mood, String place, String company) {
        try {
            JSONArray a = urges();
            a.put(new JSONObject().put("when", when).put("mood", mood).put("place", place).put("company", company));
            while (a.length() > 200) a.remove(0);
            put("urges", a.toString());
        } catch (JSONException x) { /* plain strings cannot fail */ }
    }

    static String mins(long ms) {
        long m = (ms + 59999) / 60000;
        if (m < 60) return m + (m == 1 ? " minute" : " minutes");
        return (m / 60) + " h" + (m % 60 == 0 ? "" : " " + (m % 60) + " min");
    }
}
