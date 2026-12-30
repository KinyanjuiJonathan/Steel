package app.steel;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The phone's apps, read once in the background and remembered, because reading them is slow. */
class Apps {
    /** {package, name}, sorted by name. Null until the first read ends. Main thread only. */
    static List<String[]> all;
    static Set<String> browsers = new HashSet<String>();
    private static long at;
    private static boolean loading;

    /** changed runs only if the list is new or different. */
    static void load(Context app, final Runnable changed) {
        if (loading || all != null && SystemClock.elapsedRealtime() - at < 60000) return;
        loading = true;
        final PackageManager pm = app.getApplicationContext().getPackageManager();
        new Thread(new Runnable() { @Override public void run() {
            final List<String[]> l = new ArrayList<String[]>();
            final Set<String> web = new HashSet<String>(), seen = new HashSet<String>();
            try {
                Intent w = new Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).addCategory(Intent.CATEGORY_BROWSABLE);
                for (ResolveInfo r : pm.queryIntentActivities(w, PackageManager.MATCH_ALL)) web.add(r.activityInfo.packageName);
                for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0))
                    if (seen.add(r.activityInfo.packageName)) l.add(new String[]{r.activityInfo.packageName, r.loadLabel(pm).toString()});
                Collections.sort(l, new Comparator<String[]>() {
                    @Override public int compare(String[] a, String[] b) { return a[1].compareToIgnoreCase(b[1]); }
                });
            } catch (RuntimeException x) { android.util.Log.e("Steel", "apps", x); }
            new Handler(Looper.getMainLooper()).post(new Runnable() { @Override public void run() {
                loading = false;
                boolean diff = all == null || !names(all).equals(names(l));
                if (l.isEmpty() && all != null) return;
                all = l; browsers = web; at = SystemClock.elapsedRealtime();
                if (diff) changed.run();
            } });
        } }, "steel-apps").start();
    }

    private static Set<String> names(List<String[]> l) {
        Set<String> s = new HashSet<String>();
        for (String[] a : l) s.add(a[0]);
        return s;
    }
}
