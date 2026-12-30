package app.steel;

import android.app.AppOpsManager;
import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.PixelFormat;
import android.media.AudioManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.Process;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/** Sees which app is open, counts time, and shows Steel's screens on top. Rests while the screen is off. */
public class GuardService extends Service {
    private static final int OVERLAY = 2038; // TYPE_APPLICATION_OVERLAY, Android 8+
    private final Handler h = new Handler(Looper.getMainLooper());
    private Store s;
    private WindowManager wm;
    private AudioManager am;
    private PowerManager pm;
    private KeyguardManager km;
    private UsageStatsManager usage;
    private String fg = "";        // app on screen
    private View panel;            // our screen on top, if any
    private boolean panelOverHome; // the app is already closed behind it
    private boolean banner, workAsk;
    private long lastTick, seen, saveIn, kidPause, kidBack;
    private String kidApp = ""; // what the child was last using

    private final Runnable tick = new Runnable() { @Override public void run() { onTick(); } };
    private final BroadcastReceiver screenOn = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { wake(); }
    };

    static boolean hasUsage(Context c) {
        AppOpsManager ops = (AppOpsManager) c.getSystemService(APP_OPS_SERVICE);
        return ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName()) == AppOpsManager.MODE_ALLOWED;
    }

    static boolean ready(Context c) { return hasUsage(c) && Settings.canDrawOverlays(c); }

    static void start(Context c) {
        if (!ready(c)) return;
        Intent i = new Intent(c, GuardService.class);
        // startForegroundService is Android 8+, newer than the library this is compiled against.
        try { Context.class.getMethod("startForegroundService", Intent.class).invoke(c, i); }
        catch (Exception x) { android.util.Log.e("Steel", "start", x); }
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        s = Store.get(this);
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        am = (AudioManager) getSystemService(AUDIO_SERVICE);
        pm = (PowerManager) getSystemService(POWER_SERVICE);
        km = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
        usage = (UsageStatsManager) getSystemService(USAGE_STATS_SERVICE);
        s.e.tracked = true;
        s.save();
        seen = System.currentTimeMillis() - 10 * Engine.MIN;
        startForeground(1, note());
        registerReceiver(screenOn, new IntentFilter(Intent.ACTION_SCREEN_ON));
        if (s.kidOn()) AdBlockService.on(this);
        wake();
    }

    @Override public int onStartCommand(Intent i, int flags, int id) { startForeground(1, note()); return START_STICKY; }

    @Override public void onDestroy() {
        close(); h.removeCallbacksAndMessages(null); unregisterReceiver(screenOn); s.save();
        super.onDestroy();
    }

    /** Android requires a quiet notice for an app that keeps running. */
    private Notification note() {
        Notification.Builder b;
        try {
            Class<?> ch = Class.forName("android.app.NotificationChannel");
            Object c = ch.getConstructor(String.class, CharSequence.class, int.class).newInstance("run", "Steel is running", 1);
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            NotificationManager.class.getMethod("createNotificationChannel", ch).invoke(nm, c);
            b = Notification.Builder.class.getConstructor(Context.class, String.class).newInstance(this, "run");
        } catch (Exception x) { b = new Notification.Builder(this); }
        return b.setSmallIcon(R.drawable.ic_note).setContentTitle("Steel is on").setOngoing(true)
            .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE)).build();
    }

    private boolean inCall() { return am.getMode() != AudioManager.MODE_NORMAL; }

    private void wake() {
        lastTick = SystemClock.elapsedRealtime();
        h.removeCallbacks(tick);
        h.post(tick);
    }

    /** The last app that came to the front since we looked, or null. */
    private String newest(long now) {
        UsageEvents es = usage.queryEvents(seen, now + 1000);
        if (es == null) return null;
        UsageEvents.Event ev = new UsageEvents.Event();
        String p = null;
        while (es.hasNextEvent()) {
            es.getNextEvent(ev);
            if (ev.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND && ev.getTimeStamp() >= seen) {
                p = ev.getPackageName();
                seen = ev.getTimeStamp() + 1;
            }
        }
        return p;
    }

    private void onTick() {
        if (!ready(this)) { stopSelf(); return; }
        long up = SystemClock.elapsedRealtime(), dt = Math.min(up - lastTick, 3000), now = System.currentTimeMillis();
        lastTick = up;
        if (!pm.isInteractive()) { // a good moment to update: nobody is using the phone
            s.e.leave(now); s.save();
            if (Updater.due(this, now)) Updater.run(this, false, null);
            return;
        } // SCREEN_ON starts us again
        if (km.isKeyguardLocked()) {
            s.e.leave(now);
        } else if (s.kidOn()) {
            kidTick(up, now);
        } else if (s.kidDue(now) > 0 && Finger.enrolled(this)) {
            long ms = s.kidDue(now);
            s.schedDone(now);
            close();
            if (fg.equals(getPackageName())) home();
            Kid.start(this, ms);
        } else {
            String p = newest(now);
            if (p != null && !p.equals(fg)) {
                fg = p;
                // A "time's up" screen may stay above the home screen, but never above anything else.
                if (panel != null && !(panelOverHome && isHome(p))) close();
            }
            if (inCall()) {
                if (panel != null) close(); // never stand between the user and a call
                if (!fg.equals(s.e.fg)) s.e.enter(fg, s.kind(fg), now);
            } else if (panel == null || banner) {
                if (!fg.equals(s.e.fg)) act(s.e.enter(fg, s.kind(fg), now));
                else act(s.e.tick(dt, now));
                if (workAsk && !s.e.mayEndWork(now)) close();
                else if (panel == null && s.e.mayEndWork(now)) askWork();
                if (panel == null && s.hasCheer() && (fg.equals(getPackageName()) || isHome(fg))) cheer();
            }
            saveIn += dt;
            if (saveIn > 5000) { saveIn = 0; s.save(); }
        }
        h.postDelayed(tick, 700);
    }

    private void kidTick(long up, long now) {
        s.e.leave(now);
        String p = newest(now);
        if (p != null) {
            fg = p;
            if (s.kidApps().contains(p)) kidApp = p; else if (isHome(p)) kidApp = "";
        }
        boolean parent = fg.equals(getPackageName());
        if (inCall() || parent) { if (panel != null) close(); return; }
        if (up < kidPause || panel != null) return;
        if (s.kidOver(now)) kidPanel("Time's up", "Give the phone back now.", false);
        else if (!kidMay(fg) && kidApp.length() > 0 && up - kidBack > 4000 && resume(kidApp)) { kidBack = up; kidPause = up + 1300; }
        else if (!kidMay(fg)) { home(); kidPanel("Not in Kid Mode", "Pick another app.", true); }
    }

    /** An advert opened a shop or browser: bring the game back as it was. If that fails, the next look goes home. */
    private boolean resume(String pkg) {
        Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) return false;
        startActivity(i);
        return true;
    }

    private boolean kidMay(String pkg) {
        String dialer = ((android.telecom.TelecomManager) getSystemService(TELECOM_SERVICE)).getDefaultDialerPackage();
        return pkg.length() == 0 || pkg.equals("android") || pkg.equals("com.android.systemui") || pkg.equals(dialer) || s.kidApps().contains(pkg) || isHome(pkg);
    }

    private void kidPanel(String title, String line, boolean back) {
        LinearLayout l = page();
        Ui.add(l, Ui.head(this, title, 40), 0);
        Ui.add(l, Ui.text(this, line, 20, Ui.MUTED), 8);
        if (back) Ui.add(l, Ui.button(this, "OK", true, new View.OnClickListener() {
            @Override public void onClick(View v) { close(); }
        }), 28);
        Ui.add(l, Ui.button(this, "Parent", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                kidPause = SystemClock.elapsedRealtime() + 3000;
                startActivity(new Intent(GuardService.this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                close();
            }
        }), back ? 12 : 28);
        show(l, true);
    }

    private void cheer() {
        String[] c = s.nextCheer();
        LinearLayout l = page();
        android.widget.TextView w = Ui.head(this, c[0], c[0].length() > 10 ? 40 : 52);
        w.setTextColor(Ui.EMBER);
        Ui.add(l, Ui.text(this, "Congratulations", 20, Ui.TEXT), 0);
        Ui.add(l, w, 10);
        IronBar b = new IronBar(this);
        l.addView(b, Ui.lp(this, ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 60), 12));
        Ui.add(l, Ui.head(this, c.length > 1 ? c[1] : "", 28), 12);
        Ui.add(l, Ui.button(this, "Keep going", true, new View.OnClickListener() {
            @Override public void onClick(View v) { close(); }
        }), 32);
        show(l, true);
    }

    private boolean isHome(String pkg) {
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        for (android.content.pm.ResolveInfo r : getPackageManager().queryIntentActivities(i, 0))
            if (r.activityInfo.packageName.equals(pkg)) return true;
        return false;
    }

    private void act(Engine.Act a) {
        if (a == Engine.Act.NONE || inCall()) return;
        switch (a) {
            case GATE: gate(); break;
            case REMIND: remind(); break;
            case LOCKED_WORK:
                stop("Work Mode is on", "This app opens again when Work Mode ends."); break;
            case LOCKED_COLD:
                stop("The iron is cold", "Today's time is used. It is hot again at " + s.e.resetHour + ":00."); break;
            case WENT_COLD:
                stop("The iron is cold", "That was today's time. It is hot again at " + s.e.resetHour + ":00."); break;
            case SESSION_OVER:
                stop("Time's up", Store.mins(s.e.remaining()) + " left today."); break;
            default: break;
        }
        s.save();
    }

    private void home() {
        s.e.leave(System.currentTimeMillis());
        fg = "";
        startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    private LinearLayout page() {
        LinearLayout l = Ui.col(this);
        int m = Ui.dp(this, 24);
        l.setPadding(m, m * 2, m, m * 2);
        return l;
    }

    private void gate() {
        LinearLayout l = page();
        Ui.why(l, 180);
        Ui.add(l, Ui.head(this, "How long?", 40), 28);
        Ui.add(l, Ui.text(this, Store.mins(s.e.remaining()) + " left today", 17, Ui.MUTED), 6);
        IronBar b = new IronBar(this);
        b.setHeat(s.e.remaining() / (float) s.e.limit);
        l.addView(b, Ui.lp(this, ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 52), 12));
        Ui.add(l, Ui.row(this, time(5), time(10), time(20)), 20);
        Ui.add(l, Ui.button(this, "Leave", true, new View.OnClickListener() {
            @Override public void onClick(View v) { close(); home(); }
        }), 12);
        show(l, false);
    }

    private View time(final int min) {
        return Ui.button(this, min + " min", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                s.e.startSession(min * Engine.MIN, System.currentTimeMillis());
                close(); s.save();
            }
        });
    }

    private void stop(String title, String line) {
        close();
        home();
        LinearLayout l = page();
        Ui.why(l, 180);
        Ui.add(l, Ui.head(this, title, 40), 28);
        Ui.add(l, Ui.text(this, line, 18, Ui.MUTED), 8);
        Ui.add(l, Ui.button(this, "Done", true, new View.OnClickListener() {
            @Override public void onClick(View v) { close(); }
        }), 28);
        show(l, true);
    }

    private void show(LinearLayout l, boolean overHome) {
        close();
        FrameLayout root = new FrameLayout(this) {
            @Override public boolean dispatchKeyEvent(KeyEvent k) {
                if (k.getKeyCode() == KeyEvent.KEYCODE_BACK) {
                    if (k.getAction() == KeyEvent.ACTION_UP) { boolean over = panelOverHome; close(); if (!over) home(); }
                    return true;
                }
                return super.dispatchKeyEvent(k);
            }
        };
        root.setBackgroundColor(Ui.BG);
        ScrollView sc = new ScrollView(this);
        sc.setFillViewport(true);
        l.setGravity(Gravity.CENTER_VERTICAL);
        sc.addView(l);
        root.addView(sc);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT, OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.OPAQUE);
        attach(root, p);
        panelOverHome = overHome;
        banner = false;
    }

    private void remind() {
        final View mine = strip("Got what you needed?", "Leave", new Runnable() { @Override public void run() { close(); home(); } },
            "Keep going", new Runnable() { @Override public void run() { close(); } });
        h.postDelayed(new Runnable() { @Override public void run() { if (panel == mine) close(); } }, 20000);
    }

    /** Stays for the whole five-minute window, unless answered. */
    private void askWork() {
        strip("You can end Work Mode now", "Keep working", new Runnable() { @Override public void run() {
            s.e.keepWorking(System.currentTimeMillis()); s.save(); close();
        } }, "End it", new Runnable() { @Override public void run() {
            s.e.endWork(System.currentTimeMillis()); s.save(); close();
        } });
        workAsk = panel != null;
    }

    /** A small bar at the top with two buttons. The app below stays usable. */
    private View strip(String title, String yes, final Runnable onYes, String no, final Runnable onNo) {
        close();
        LinearLayout l = Ui.col(this);
        int m = Ui.dp(this, 14);
        l.setPadding(m, m, m, m);
        Ui.paint(l, Ui.PANEL);
        Ui.add(l, Ui.head(this, title, 20), 0);
        android.widget.TextView leave = Ui.button(this, yes, true, new View.OnClickListener() {
            @Override public void onClick(View v) { onYes.run(); }
        });
        android.widget.TextView stay = Ui.button(this, no, false, new View.OnClickListener() {
            @Override public void onClick(View v) { onNo.run(); }
        });
        Ui.paint(stay, 0xFF343B42);
        Ui.add(l, Ui.row(this, leave, stay), 12);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP;
        attach(l, p);
        banner = true;
        panelOverHome = false;
        return l;
    }

    private void attach(View v, WindowManager.LayoutParams p) {
        try { wm.addView(v, p); panel = v; } catch (RuntimeException x) { panel = null; }
    }

    private void close() {
        if (panel == null) return;
        try { wm.removeView(panel); } catch (RuntimeException x) { /* already gone */ }
        panel = null; banner = false; workAsk = false; panelOverHome = false;
    }
}
