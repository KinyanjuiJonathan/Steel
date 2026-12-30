package app.steel;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Turns "this app opened, that one closed" into a picture of the week. No Android code here. */
class Insights {
    static final int OPEN = 1, CLOSE = 2, OFF = 16, LOCK = 17, UNLOCK = 18, SHUTDOWN = 26;
    static final String[] DAY = {"", "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"};
    final long[] hour = new long[24];
    final Map<String, Long> app = new HashMap<String, Long>();
    final TreeMap<String, Long> byDate = new TreeMap<String, Long>();
    final Set<String> skip = new HashSet<String>();
    final List<long[]> kid = new ArrayList<long[]>();
    long total, first, last;
    int unlocks;
    private String cur; private long since;

    void event(int type, String pkg, long t) {
        if (first == 0) first = t;
        last = Math.max(last, t);
        if (type == OPEN) { end(t); cur = pkg; since = t; }
        else if (type == CLOSE) { if (pkg != null && pkg.equals(cur)) end(t); }
        else if (type == OFF || type == LOCK || type == SHUTDOWN) end(t);
        else if (type == UNLOCK && !inKid(t)) unlocks++;
    }

    private boolean inKid(long t) { for (long[] k : kid) if (t >= k[0] && t < k[1]) return true; return false; }

    void end(long t) {
        if (cur != null && !skip.contains(cur) && t > since) add(cur, since, Math.min(t, since + 4 * 3600000L), 0);
        cur = null;
    }

    private void add(String p, long a, long b, int from) {
        for (int i = from; i < kid.size(); i++) {
            long[] k = kid.get(i);
            if (b <= k[0] || a >= k[1]) continue;
            if (a < k[0]) add(p, a, k[0], i + 1);
            if (b > k[1]) add(p, k[1], b, i + 1);
            return;
        }
        Calendar c = Calendar.getInstance();
        while (a < b) {
            c.setTimeInMillis(a);
            int h = c.get(Calendar.HOUR_OF_DAY);
            String d = String.format(java.util.Locale.US, "%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
            c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
            c.add(Calendar.HOUR_OF_DAY, 1);
            long e = Math.min(b, c.getTimeInMillis()), n = e - a;
            hour[h] += n; total += n;
            app.put(p, (app.containsKey(p) ? app.get(p) : 0) + n);
            byDate.put(d, (byDate.containsKey(d) ? byDate.get(d) : 0) + n);
            a = e;
        }
    }

    double days() { return Math.max(1, (last - first) / 86400000.0); }
    long perDay(long ms) { return Math.round(ms / days()); }

    /** First hour of the busiest three in a row. */
    int peak() {
        int best = 0; long max = -1;
        for (int i = 0; i < 24; i++) {
            long v = hour[i] + hour[(i + 1) % 24] + hour[(i + 2) % 24];
            if (v > max) { max = v; best = i; }
        }
        return best;
    }

    List<String> top(int n) {
        List<String> l = new ArrayList<String>(app.keySet());
        Collections.sort(l, new Comparator<String>() {
            @Override public int compare(String a, String b) { return Long.compare(app.get(b), app.get(a)); }
        });
        return l.subList(0, Math.min(n, l.size()));
    }

    static String clock(int h) { return (h % 24) + ":00"; }

    static String mins(long ms) {
        long m = Math.round(ms / 60000.0);
        return m < 60 ? m + " min" : (m / 60) + " h" + (m % 60 == 0 ? "" : " " + (m % 60) + " min");
    }

    /** Plain advice, most useful first. name and kind describe the top app. */
    List<String> advice(String name, int kind) {
        List<String> l = new ArrayList<String>();
        if (total < 30 * 60000L) return l;
        int p = peak();
        long pk = perDay(hour[p] + hour[(p + 1) % 24] + hour[(p + 2) % 24]);
        l.add("Your danger zone is " + clock(p) + " to " + clock(p + 3) + ", about " + mins(pk) + " a day. Plan a guitar session or a workout for " + clock(p) + ".");
        if (name != null) {
            long t = perDay(app.get(top(1).get(0)));
            int share = (int) Math.round(100.0 * app.get(top(1).get(0)) / total);
            if (kind == Engine.FREE && share >= 20) l.add(name + " takes " + share + "% of your time, and Steel does not limit it. If it is not work, set it to Distracting in Settings.");
            else if (kind == Engine.HOT && t >= 20 * 60000L) l.add(name + " takes " + mins(t) + " a day. Ten minutes less each day gives you back 5 hours a month.");
            else if (kind == Engine.QUICK && t >= 45 * 60000L) l.add(name + " takes " + mins(t) + " a day. Try answering messages at two or three set times.");
        }
        long night = 0;
        for (int h : new int[]{23, 0, 1, 2, 3, 4}) night += hour[h];
        if (perDay(night) >= 15 * 60000L) l.add("You use the phone about " + mins(perDay(night)) + " a night between 23:00 and 5:00. Charge it outside the bedroom.");
        long un = Math.round(unlocks / days());
        if (un >= 50) l.add("You unlock the phone about " + un + " times a day. Before each one, name what you need it for.");
        // Whole days only: the first and last dates are cut short.
        List<String> ds = new ArrayList<String>(byDate.keySet());
        if (ds.size() >= 5) {
            ds = ds.subList(1, ds.size() - 1);
            String lo = ds.get(0);
            for (String d : ds) if (byDate.get(d) < byDate.get(lo)) lo = d;
            Calendar c = Calendar.getInstance();
            c.set(Integer.parseInt(lo.substring(0, 4)), Integer.parseInt(lo.substring(5, 7)) - 1, Integer.parseInt(lo.substring(8)), 12, 0);
            l.add("Your best day was " + DAY[c.get(Calendar.DAY_OF_WEEK)] + ", with " + mins(byDate.get(lo)) + ". Do again what you did that day.");
        }
        return l;
    }
}
