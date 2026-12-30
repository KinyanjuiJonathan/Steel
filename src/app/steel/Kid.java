package app.steel;

import android.app.NotificationManager;
import android.content.Context;
import android.os.Build;

/** Turns Kid Mode on and off. */
class Kid {
    static boolean canSilence(Context c) {
        return ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).isNotificationPolicyAccessGranted();
    }

    static void start(Context c, long ms) {
        Store s = Store.get(c);
        long now = System.currentTimeMillis();
        s.p.edit().putBoolean("kid", true).putLong("kidFrom", now).putLong("kidUntil", ms == 0 ? 0 : now + ms).commit();
        silence(c, true);
        AdBlockService.on(c);
        changed(c);
    }

    /** The app, the quick settings button and the notice all show the same mode. */
    private static void changed(Context c) {
        GuardService.start(c); // redraws its notice
        KidTile.refresh(c);
        MainActivity.modeChanged();
    }

    /** Opens Steel to switch: "adult" asks for the fingerprint at once, "kid" finishes what Kid Mode still needs. */
    static android.content.Intent steel(Context c, String to) {
        return new android.content.Intent(c, MainActivity.class).putExtra("to", to).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    /** For the one-tap buttons. Starts Kid Mode and gives the home screen, or gives Steel if something is needed first. */
    static android.content.Intent quick(Context c) {
        Store s = Store.get(c);
        if (s.kidOn()) return steel(c, "adult");
        if (!GuardService.ready(c) || !Finger.enrolled(c) || !AdBlockService.allowed(c)) return steel(c, "kid");
        start(c, s.kidLength());
        return new android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_HOME).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    static void end(Context c) {
        Store s = Store.get(c);
        String spans = s.p.getString("kidSpans", "");
        spans += (spans.length() > 0 ? ";" : "") + s.p.getLong("kidFrom", 0) + "-" + System.currentTimeMillis();
        while (spans.length() > 3000) spans = spans.substring(spans.indexOf(';') + 1);
        s.p.edit().putBoolean("kid", false).putString("kidSpans", spans).commit();
        long now = System.currentTimeMillis();
        if (s.kidDue(now) > 0) s.schedDone(now); // you ended it, so the schedule waits for the next day
        silence(c, false);
        AdBlockService.off(c);
        changed(c);
    }

    /** Do Not Disturb that lets calls ring and keeps video sound on. The old settings come back afterwards. */
    private static void silence(Context c, boolean on) {
        NotificationManager n = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        Store s = Store.get(c);
        if (!canSilence(c)) return;
        try {
            if (on) {
                NotificationManager.Policy o = n.getNotificationPolicy();
                s.p.edit().putBoolean("dnd", true).putInt("dndFilter", n.getCurrentInterruptionFilter()).putInt("dndCat", o.priorityCategories)
                    .putInt("dndCall", o.priorityCallSenders).putInt("dndMsg", o.priorityMessageSenders)
                    .putInt("dndFx", effects(o)).commit();
                int cat = NotificationManager.Policy.PRIORITY_CATEGORY_CALLS | NotificationManager.Policy.PRIORITY_CATEGORY_REPEAT_CALLERS;
                if (Build.VERSION.SDK_INT >= 28) cat |= 32 | 64; // alarms, media
                int fx = Build.VERSION.SDK_INT >= 28 ? 3 | 16 | 32 | 64 | 128 | 256 : 3; // no pop-ups, status icons, badges or list
                n.setNotificationPolicy(policy(cat, 0, 0, fx));
                n.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY);
            } else if (s.p.getBoolean("dnd", false)) {
                n.setNotificationPolicy(policy(s.p.getInt("dndCat", 0), s.p.getInt("dndCall", 0), s.p.getInt("dndMsg", 0), s.p.getInt("dndFx", 0)));
                int f = s.p.getInt("dndFilter", 0);
                n.setInterruptionFilter(f == 0 ? NotificationManager.INTERRUPTION_FILTER_ALL : f);
                s.p.edit().putBoolean("dnd", false).apply();
            }
        } catch (Exception x) { android.util.Log.e("Steel", "silence", x); }
    }

    // These parts arrived in Android 7, after the library this is compiled against.
    private static NotificationManager.Policy policy(int cat, int call, int msg, int fx) throws Exception {
        return NotificationManager.Policy.class.getConstructor(int.class, int.class, int.class, int.class).newInstance(cat, call, msg, fx);
    }
    private static int effects(NotificationManager.Policy p) throws Exception {
        return Math.max(0, NotificationManager.Policy.class.getField("suppressedVisualEffects").getInt(p));
    }
}
