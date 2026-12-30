package app.steel;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.provider.Settings;
import android.telecom.TelecomManager;
import android.text.InputType;
import android.net.VpnService;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;

public class MainActivity extends Activity {
    private static final int PHOTO = 1, CONTACT = 2, VPN = 3;
    private static long unlockedAt;
    private boolean asked, internal;
    private static MainActivity shown;
    private LinearLayout modes;
    private int drawing;
    private LinearLayout nav;
    private Insights week;
    private static final String[] TABS = {"Today", "Train", "Patterns", "Settings"};
    private Store s;
    private int tab;
    private LinearLayout body;
    private ScrollView scroll;
    private final TextView[] tabs = new TextView[4];
    private final Handler h = new Handler();
    private final Runnable refresh = new Runnable() {
        @Override public void run() { if (tab == 0) draw(); h.postDelayed(this, 30000); }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        s = Store.get(this);
        if (b != null) tab = b.getInt("tab");
        if (b != null || (getIntent().getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) getIntent().removeExtra("to"); // already done
        LinearLayout root = Ui.col(this);
        modes = new LinearLayout(this);
        int e = Ui.dp(this, 24);
        modes.setPadding(e, Ui.dp(this, 12), e, Ui.dp(this, 4));
        root.addView(modes);
        scroll = new ScrollView(this);
        body = Ui.col(this);
        int m = Ui.dp(this, 24);
        body.setPadding(m, m, m, m);
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        nav = new LinearLayout(this);
        for (int i = 0; i < 4; i++) {
            final int k = i;
            TextView t = Ui.head(this, TABS[i], 16);
            t.setGravity(Gravity.CENTER);
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { tab = k; draw(); scroll.scrollTo(0, 0); }
            });
            tabs[i] = t;
            nav.addView(t, new LinearLayout.LayoutParams(0, Ui.dp(this, 56), 1));
        }
        root.addView(nav);
        setContentView(root);
    }

    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putInt("tab", tab); }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); if (i.hasExtra("to")) asked = false; }

    @Override protected void onResume() {
        super.onResume();
        shown = this;
        GuardService.start(this);
        internal = false;
        week = null;
        if (unlockedAt > System.currentTimeMillis()) unlockedAt = Long.MAX_VALUE;
        draw();
        Apps.load(this, new Runnable() { @Override public void run() { if (tab == 3 && !isDestroyed()) draw(); } });
        h.postDelayed(refresh, 30000);
        String to = getIntent().getStringExtra("to");
        getIntent().removeExtra("to");
        if ("kid".equals(to) && !s.kidOn()) startKid(s.kidLength());
        else if (locked() && !asked && (!s.kidOn() || "adult".equals(to))) { asked = true; unlock(); }
    }

    /** Kid Mode was switched from outside this screen. */
    static void modeChanged() { if (shown != null) shown.draw(); }

    @Override protected void onPause() { super.onPause(); shown = null; h.removeCallbacks(refresh); s.save(); }

    @Override protected void onStop() {
        super.onStop();
        // Leaving for one of Steel's own pages keeps it open for ten minutes; anything else locks it soon.
        if (unlockedAt > 0) unlockedAt = System.currentTimeMillis() + (internal ? 10 * Engine.MIN : 20000);
        asked = false;
    }
    @Override public void startActivityForResult(Intent i, int code, Bundle o) { internal = true; super.startActivityForResult(i, code, o); }

    private boolean lockOn() { return s.p.getBoolean("lock", true) && Finger.enrolled(this); }
    private boolean locked() { return s.kidOn() || lockOn() && unlockedAt < System.currentTimeMillis(); }

    private void unlock() {
        if (!Finger.enrolled(this)) { open(); return; } // the prints were removed from the phone
        Finger.ask(this, s.kidOn() ? "Switch to Adult Mode" : "Open Steel", new Finger.Done() {
            @Override public void ok() { open(); }
            @Override public void no(String why) { if (why.length() > 0) toast(why); }
        });
    }

    /** The fingerprint is the adult's, so it always leads to Adult Mode. */
    private void open() {
        unlockedAt = Long.MAX_VALUE;
        if (s.kidOn()) { Kid.end(this); toast("Adult Mode"); }
        draw();
    }

    /** Always on top: which mode the phone is in, and the way to the other one. */
    private void modeSwitch() {
        final boolean k = s.kidOn();
        modes.removeAllViews();
        TextView a = Ui.button(this, "Adult Mode", !k, new View.OnClickListener() {
            @Override public void onClick(View v) { if (locked()) unlock(); }
        });
        TextView b = Ui.button(this, "Kid Mode", k, new View.OnClickListener() {
            @Override public void onClick(View v) { if (!s.kidOn()) startKid(s.kidLength()); }
        });
        a.setContentDescription(k ? "Switch to Adult Mode" : "Adult Mode is on");
        b.setContentDescription(k ? "Kid Mode is on" : "Switch to Kid Mode");
        for (TextView t : new TextView[]{a, b}) t.setMinHeight(Ui.dp(this, 48));
        modes.addView(Ui.row(this, a, b), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private long kidAsked = -1;
    private void startKid(long ms) {
        if (!GuardService.ready(this)) { toast("Turn Steel on first"); draw(); return; }
        if (!Finger.enrolled(this)) { toast("Add your fingerprint in the phone's settings first. It is what ends Kid Mode."); draw(); return; }
        Intent ask = AdBlockService.allowed(this) ? null : VpnService.prepare(this);
        if (ask != null && kidAsked < 0) { // adverts cannot be blocked without this, so ask before handing the phone over
            kidAsked = ms;
            try { startActivityForResult(ask, VPN); return; } catch (ActivityNotFoundException x) { /* carry on without it */ }
        }
        kidAsked = -1;
        s.p.edit().putLong("kidLength", ms).apply();
        Kid.start(this, ms);
        unlockedAt = 0;
        draw();
        startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME));
    }

    private void schedule() {
        choose("Start Kid Mode by itself", Sched.NAMES, new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, final int days) {
                if (days == Sched.OFF) { s.p.edit().putInt("schedDays", days).apply(); draw(); return; }
                if (!Finger.enrolled(MainActivity.this)) { toast("Add your fingerprint in the phone's settings first"); return; }
                pick("Starts at", s.p.getInt("schedFrom", 17 * 60), new Picked() { @Override public void at(final int from) {
                    pick("Ends at", s.p.getInt("schedTo", 18 * 60), new Picked() { @Override public void at(int to) {
                        if (to <= from) { toast("The end must be later than the start"); return; }
                        s.p.edit().putInt("schedDays", days).putInt("schedFrom", from).putInt("schedTo", to).putString("schedDone", "").apply();
                        long now = System.currentTimeMillis();
                        if (s.kidDue(now) > 0) { s.schedDone(now); toast("Saved. It starts by itself from the next day."); }
                        draw();
                    } });
                } });
            }
        });
    }

    private interface Picked { void at(int minutes); }
    private void pick(String title, int m, final Picked p) {
        android.app.TimePickerDialog t = new android.app.TimePickerDialog(this, new android.app.TimePickerDialog.OnTimeSetListener() {
            @Override public void onTimeSet(android.widget.TimePicker v, int h, int min) { p.at(h * 60 + min); }
        }, m / 60, m % 60, android.text.format.DateFormat.is24HourFormat(this));
        t.setTitle(title);
        t.show();
    }

    private void lockPage() {
        boolean k = s.kidOn();
        Ui.add(body, Ui.head(this, k ? "Kid Mode is on" : "Steel is locked", 40), 90);
        long until = s.p.getLong("kidUntil", 0), now = System.currentTimeMillis();
        String line = !k ? "Your fingerprint opens Adult Mode. Kid Mode needs no fingerprint to start." : until == 0 ? "Your fingerprint goes back to Adult Mode." : until <= now ? "Time is up. Your fingerprint goes back to Adult Mode."
            : Store.mins(until - now) + " left. Your fingerprint goes back to Adult Mode.";
        Ui.add(body, Ui.text(this, line, 18, Ui.MUTED), 8);
        Ui.add(body, Ui.button(this, k ? "Switch to Adult Mode" : "Unlock", true, new View.OnClickListener() {
            @Override public void onClick(View v) { unlock(); }
        }), 28);
    }

    private void draw() {
        Store.get(this);
        drawing++;
        modeSwitch();
        body.removeAllViews();
        nav.setVisibility(locked() ? View.GONE : View.VISIBLE);
        if (locked()) { lockPage(); return; }
        for (int i = 0; i < 4; i++) tabs[i].setTextColor(i == tab ? Ui.EMBER : Ui.MUTED);
        if (tab == 0) today(); else if (tab == 1) train(); else if (tab == 2) patterns(); else settings();
    }

    private void go(Intent i) {
        try { startActivity(i); } catch (ActivityNotFoundException x) { toast("Your phone does not have this page"); }
    }
    private void toast(String t) { Toast.makeText(this, t, Toast.LENGTH_LONG).show(); }

    private void allowInstall() {
        toast("Turn on the switch for Steel, then come back");
        go(new Intent("android.settings.MANAGE_UNKNOWN_APP_SOURCES", Uri.fromParts("package", getPackageName(), null)));
    }

    private void update() {
        if (Updater.waiting(this) != null && !Updater.mayInstall(this)) { allowInstall(); return; }
        toast("Checking");
        Updater.run(this, true, new Updater.Done() {
            @Override public void say(String m) {
                toast(m);
                if (!isDestroyed()) draw();
            }
        });
    }

    private void today() {
        String fresh = Updater.waiting(this);
        if (fresh != null) {
            Ui.add(body, Ui.button(this, "Update Steel to " + fresh, true, new View.OnClickListener() {
                @Override public void onClick(View v) { update(); }
            }), 0);
            Ui.add(body, new View(this), 28);
        }
        if (!GuardService.ready(this)) {
            boolean u = GuardService.hasUsage(this), o = Settings.canDrawOverlays(this);
            final Uri me = Uri.fromParts("package", getPackageName(), null);
            Ui.add(body, Ui.head(this, "Steel is off", 32), 0);
            Ui.add(body, Ui.text(this, "Turn on two permissions. The first lets Steel see which app is open. The second lets it show its screen on top. It cannot read your messages. It goes online only to update itself and to block adverts in Kid Mode.", 16, Ui.MUTED), 8);
            Ui.add(body, Ui.button(this, u ? "Usage access is on" : "Turn on usage access", !u, new View.OnClickListener() {
                @Override public void onClick(View v) { go(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)); }
            }), 16);
            Ui.add(body, Ui.button(this, o ? "Display over other apps is on" : "Turn on display over other apps", !o, new View.OnClickListener() {
                @Override public void onClick(View v) { go(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, me)); }
            }), 8);
            Ui.add(body, Ui.text(this, "If the switch is grey: open App info below, tap the three dots at the top, then Allow restricted settings.", 15, Ui.MUTED), 14);
            Ui.add(body, Ui.button(this, "App info", false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    go(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, me));
                }
            }), 8);
            Ui.add(body, new View(this), 28);
        }
        kidButtons();
        Ui.add(body, new View(this), 28);
        Ui.why(body, 200);
        if (s.text("why", "").length() == 0 && !s.photo.exists())
            Ui.add(body, Ui.button(this, "Add your why", false, new View.OnClickListener() {
                @Override public void onClick(View v) { editWhy(); }
            }), 0);
        long left = s.e.remaining();
        Ui.add(body, Ui.head(this, left > 0 ? Store.mins(left) + " left" : "The iron is cold", 40), 28);
        IronBar bar = new IronBar(this);
        bar.setHeat(left / (float) s.e.limit);
        body.addView(bar, Ui.lp(this, ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 72), 8));
        Ui.add(body, Ui.button(this, "Need a breather", true, new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, UrgeActivity.class)); }
        }), 24);
        final long now = System.currentTimeMillis();
        if (s.e.working(now)) {
            Ui.add(body, Ui.head(this, "Work Mode: " + Store.mins(s.e.workUntil - now) + " to go", 22), 28);
            if (s.e.mayEndWork(now)) {
                Ui.add(body, Ui.text(this, "You can end it now. This choice closes within 5 minutes.", 16, Ui.MUTED), 6);
                TextView end = Ui.button(this, "End it", false, new View.OnClickListener() {
                    @Override public void onClick(View v) { if (!s.e.endWork(System.currentTimeMillis())) toast("The 5 minutes have passed"); s.save(); draw(); }
                });
                TextView keep = Ui.button(this, "Keep working", false, new View.OnClickListener() {
                    @Override public void onClick(View v) { s.e.keepWorking(System.currentTimeMillis()); s.save(); draw(); }
                });
                Ui.add(body, Ui.row(this, keep, end), 8);
            } else {
                long w = s.e.nextWindow(now);
                Ui.add(body, Ui.text(this, "Distracting apps are locked. " + (w > 0 ? "You can next end it at " + time(w) + ", for 5 minutes." : "It ends by itself at " + time(s.e.workUntil) + "."), 16, Ui.MUTED), 6);
            }
        } else {
            Ui.add(body, Ui.text(this, "Work Mode", 16, Ui.MUTED), 28);
            Ui.add(body, Ui.row(this, work(1), work(2), work(4), work(8)), 8);
        }
    }

    private void kidButtons() {
        Ui.add(body, Ui.head(this, "Start Kid Mode for", 22), 0);
        Ui.add(body, Ui.row(this, kid("30 min", 30), kid("1 h", 60), kid("2 h", 120), kid("No limit", 0)), 8);
    }

    private View kid(String name, final int min) {
        TextView t = Ui.button(this, name, false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                startKid(min * Engine.MIN);
            }
        });
        t.setTextSize(16);
        t.setPadding(0, 0, 0, 0);
        return t;
    }

    private void kidSettings() {
        Ui.add(body, Ui.head(this, "Kid Mode", 28), 32);
        Ui.add(body, new View(this), 4);
        item("Add a button to quick settings", "Start Kid Mode from the panel with Wi-Fi and Bluetooth", new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!Buttons.quickSettings(MainActivity.this)) toast("This phone can't add it from here. Use the home screen button below.");
            }
        });
        item("Add a button to the home screen", "Start Kid Mode with one tap", new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!Buttons.homeScreen(MainActivity.this)) toast("Your home screen does not allow this");
            }
        });
        final java.util.Set<String> on = s.kidApps();
        final List<String[]> list = kidList();
        StringBuilder names = new StringBuilder();
        for (String[] a : list) if (on.contains(a[0])) names.append(names.length() > 0 ? ", " : "").append(a[1]);
        item("Apps your child can open", Apps.all == null ? "Loading" : names.length() > 0 ? names.toString() : "None yet", new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (Apps.all == null) return;
                String[] n = new String[list.size()];
                boolean[] c = new boolean[n.length];
                for (int i = 0; i < n.length; i++) { n[i] = list.get(i)[1]; c[i] = on.contains(list.get(i)[0]); }
                new AlertDialog.Builder(MainActivity.this).setTitle("Apps your child can open").setMultiChoiceItems(n, c, new DialogInterface.OnMultiChoiceClickListener() {
                    @Override public void onClick(DialogInterface d, int i, boolean yes) { if (yes) on.add(list.get(i)[0]); else on.remove(list.get(i)[0]); }
                }).setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { s.p.edit().putStringSet("kidApps", on).apply(); draw(); }
                }).setNegativeButton("Cancel", null).show();
            }
        });
        final java.util.Set<String> net = s.kidNet();
        final List<String[]> mine = new ArrayList<String[]>();
        StringBuilder online = new StringBuilder();
        for (String[] a : list) if (on.contains(a[0])) {
            mine.add(a);
            if (net.contains(a[0])) online.append(online.length() > 0 ? ", " : "").append(a[1]);
        }
        item("Apps that keep the internet", (Apps.all == null ? "Loading" : online.length() > 0 ? online.toString() : "None") + ". The others play offline, so adverts cannot load.", new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (Apps.all == null) return;
                String[] n = new String[mine.size()];
                boolean[] c = new boolean[n.length];
                for (int i = 0; i < n.length; i++) { n[i] = mine.get(i)[1]; c[i] = net.contains(mine.get(i)[0]); }
                new AlertDialog.Builder(MainActivity.this).setTitle("Apps that keep the internet").setMultiChoiceItems(n, c, new DialogInterface.OnMultiChoiceClickListener() {
                    @Override public void onClick(DialogInterface d, int i, boolean yes) { if (yes) net.add(mine.get(i)[0]); else net.remove(mine.get(i)[0]); }
                }).setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { s.p.edit().putStringSet("kidNet", net).apply(); draw(); }
                }).setNegativeButton("Cancel", null).show();
            }
        });
        int sd = s.p.getInt("schedDays", Sched.OFF);
        item("Start by itself", sd == Sched.OFF ? "Off. Choose the days and times." : Sched.NAMES[sd] + ", " + Sched.clock(s.p.getInt("schedFrom", 0)) + " to " + Sched.clock(s.p.getInt("schedTo", 0)), new View.OnClickListener() {
            @Override public void onClick(View v) { schedule(); }
        });
        item("Silence notifications", Kid.canSilence(this) ? "On. Calls still ring." : "Off. Tap, then allow Steel.", new View.OnClickListener() {
            @Override public void onClick(View v) { go(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)); }
        });
        item("Block adverts", AdBlockService.allowed(this) ? "On. Apps that keep the internet, such as YouTube, can still show some." : "Off. Tap, then accept the VPN request. It stays on this phone.", new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = VpnService.prepare(MainActivity.this);
                if (i != null) try { startActivityForResult(i, VPN); } catch (ActivityNotFoundException x) { toast("This phone cannot do that"); }
            }
        });
    }

    /** Everything a child could be given: no browsers, social media, app stores or phone settings. */
    private List<String[]> kidList() {
        Set<String> no = new HashSet<String>(java.util.Arrays.asList(Store.HOT));
        no.remove("com.google.android.youtube");
        no.addAll(java.util.Arrays.asList(Store.QUICK));
        no.addAll(java.util.Arrays.asList(getPackageName(), "com.android.settings", "com.android.vending", "com.sec.android.app.samsungapps", "com.google.android.googlequicksearchbox"));
        no.addAll(Apps.browsers);
        List<String[]> l = new ArrayList<String[]>();
        if (Apps.all != null) for (String[] a : Apps.all) if (!no.contains(a[0])) l.add(a);
        return l;
    }

    private View work(final int hours) {
        return Ui.button(this, hours + " h", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                String out = hours * 60 * Engine.MIN > s.e.breakEvery ? "You get 5 minutes to end it every " + Store.mins(s.e.breakEvery) + ". At any other time, you cannot." : "You cannot end it early.";
                new AlertDialog.Builder(MainActivity.this).setTitle("Work for " + Store.mins(hours * 60 * Engine.MIN) + "?")
                    .setMessage(out + " Calls and WhatsApp stay open.").setNegativeButton("Cancel", null)
                    .setPositiveButton("Start", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int i) { s.e.startWork(hours * 60 * Engine.MIN, System.currentTimeMillis()); s.save(); draw(); }
                    }).show();
            }
        });
    }

    private String time(long t) { return android.text.format.DateFormat.getTimeFormat(this).format(new java.util.Date(t)); }

    private void train() {
        Ui.add(body, Ui.head(this, "Train", 40), 0);
        track(Train.GUITAR, "Electric guitar", "15 minutes at " + Train.bpm(s.level(Train.GUITAR)) + " beats a minute. Any day.");
        int r = Train.rounds(s.level(Train.WORKOUT));
        track(Train.WORKOUT, "Workout", r + " rounds, no equipment. Three days a week, with a rest day between.");
        Ui.add(body, Ui.text(this, "Stop if you feel sharp pain or dizziness. If you have an injury or a health condition, ask a doctor first.", 15, Ui.MUTED), 28);
    }

    private void track(final int what, String title, String line) {
        final int level = s.level(what), n = s.sessions(what);
        Ui.add(body, Ui.head(this, title, 28), 28);
        Ui.add(body, Ui.text(this, "Level " + level + " of " + Train.LEVELS + ". " + line, 16, Ui.MUTED), 4);
        LinearLayout blocks = new LinearLayout(this);
        for (int i = 0; i < Train.PER_LEVEL; i++) {
            View v = new View(this);
            v.setBackgroundColor(i < s.atLevel(what) ? Ui.EMBER : 0xFF2C3238);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(this, 16), 1);
            if (i > 0) p.leftMargin = Ui.dp(this, 4);
            blocks.addView(v, p);
        }
        Ui.add(body, blocks, 12);
        int left = Train.PER_LEVEL - s.atLevel(what);
        Ui.add(body, Ui.text(this, n + (n == 1 ? " session" : " sessions") + " done." + (level < Train.LEVELS ? " " + left + " more to level " + (level + 1) + "." : "")
            + (s.doneToday(what) ? " Today is done." : ""), 16, Ui.MUTED), 8);
        Ui.add(body, Ui.button(this, "Start", true, new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, TrainActivity.class).putExtra("what", what)); }
        }), 12);
        Ui.add(body, Ui.row(this, shift(what, "Easier", level - 1), shift(what, "Harder", level + 1)), 8);
    }

    private View shift(final int what, String name, final int to) {
        View b = Ui.button(this, name, false, new View.OnClickListener() {
            @Override public void onClick(View v) { s.setLevel(what, to); draw(); }
        });
        if (to < 1 || to > Train.LEVELS) { b.setEnabled(false); b.setAlpha(.4f); }
        return b;
    }

    private String label(String pkg) {
        try { return getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg, 0)).toString(); }
        catch (android.content.pm.PackageManager.NameNotFoundException x) { return pkg; }
    }

    /** Reads what Android itself has kept, usually the last week. */
    private void loadWeek() {
        final Insights w = new Insights();
        final UsageStatsManager u = (UsageStatsManager) getSystemService(USAGE_STATS_SERVICE);
        w.skip.add(getPackageName()); w.skip.add("android"); w.skip.add("com.android.systemui");
        for (ResolveInfo r : getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)) w.skip.add(r.activityInfo.packageName);
        for (String x : s.p.getString("kidSpans", "").split(";")) {
            int i = x.indexOf('-');
            if (i > 0) w.kid.add(new long[]{Long.parseLong(x.substring(0, i)), Long.parseLong(x.substring(i + 1))});
        }
        new Thread(new Runnable() { @Override public void run() {
            long now = System.currentTimeMillis();
            UsageEvents es = u.queryEvents(now - 7 * 86400000L, now);
            UsageEvents.Event ev = new UsageEvents.Event();
            while (es != null && es.hasNextEvent()) { es.getNextEvent(ev); w.event(ev.getEventType(), ev.getPackageName(), ev.getTimeStamp()); }
            w.end(now);
            h.post(new Runnable() { @Override public void run() { week = w; if (tab == 2 && !isDestroyed()) draw(); } });
        } }).start();
    }

    private void analysis() {
        Ui.add(body, Ui.head(this, "Your habits", 28), 36);
        if (!GuardService.hasUsage(this)) { Ui.add(body, Ui.text(this, "Turn on usage access to see this.", 16, Ui.MUTED), 6); return; }
        if (week == null) { Ui.add(body, Ui.text(this, "Reading the last week.", 16, Ui.MUTED), 6); loadWeek(); return; }
        if (week.total < 30 * Engine.MIN) { Ui.add(body, Ui.text(this, "Not enough use yet. Look again tomorrow.", 16, Ui.MUTED), 6); return; }
        int d = (int) Math.round(week.days()), p = week.peak();
        Ui.add(body, Ui.text(this, "Last " + (d == 1 ? "day" : d + " days") + ", without Kid Mode: " + Insights.mins(week.perDay(week.total)) + " a day. Most active "
            + Insights.clock(p) + " to " + Insights.clock(p + 3) + ".", 18, Ui.TEXT), 6);
        body.addView(new HourChart(this, week.hour, p), Ui.lp(this, ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 150), 14));
        Ui.add(body, Ui.head(this, "Where the time goes", 20), 24);
        List<String> top = week.top(5);
        long max = top.isEmpty() ? 1 : week.app.get(top.get(0));
        for (String a : top) {
            long v = week.app.get(a);
            LinearLayout r = new LinearLayout(this);
            r.addView(Ui.text(this, label(a), 16, Ui.TEXT), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            r.addView(Ui.text(this, Insights.mins(week.perDay(v)) + " a day", 16, Ui.MUTED));
            Ui.add(body, r, 12);
            LinearLayout b = new LinearLayout(this);
            View f = new View(this);
            Ui.paint(f, Ui.STEEL);
            b.addView(f, new LinearLayout.LayoutParams(0, Ui.dp(this, 10), Math.max(1, 100f * v / max)));
            b.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 100 - Math.max(1, 100f * v / max)));
            Ui.add(body, b, 4);
        }
        List<String> tips = week.advice(top.isEmpty() ? null : label(top.get(0)), top.isEmpty() ? 0 : s.kind(top.get(0)));
        Ui.add(body, Ui.head(this, "Do better", 20), 28);
        for (String t : tips) Ui.add(body, Ui.text(this, t, 17, Ui.TEXT), 10);
    }

    private void awards() {
        int n = 0;
        LinearLayout l = Ui.col(this);
        for (String k : Awards.KEYS) {
            int next = 0;
            for (int m : Awards.marks(k)) {
                String w = s.p.getString("award:" + k + m, null);
                if (w == null) { if (next == 0) next = m; continue; }
                n++;
                TextView t = Ui.head(this, w, 20);
                t.setTextColor(Ui.EMBER);
                Ui.add(l, t, 12);
                Ui.add(l, Ui.text(this, Awards.title(k, m), 15, Ui.MUTED), 0);
            }
            if (next > 0) Ui.add(l, Ui.text(this, "Next: " + Awards.title(k, next), 16, 0xFF7D868F), 12);
        }
        Ui.add(body, Ui.head(this, "Achievements, " + n + " of " + Awards.total(), 28), 40);
        Ui.add(body, l, 0);
    }

    private void patterns() {
        good();
        analysis();
        urges();
        awards();
    }

    private void good() {
        int g = s.goodDays();
        Ui.add(body, Ui.head(this, g + (g == 1 ? " good day" : " good days"), 40), 0);
        Ui.add(body, Ui.text(this, "A good day ends with time left. A bad day never takes a block away.", 16, Ui.MUTED), 6);
        Ui.add(body, new Wall(this, g), 20);
    }

    private void urges() {
        int held = s.p.getInt("held", 0);
        Ui.add(body, Ui.head(this, held + (held == 1 ? " urge passed" : " urges passed"), 28), 36);
        JSONArray a = s.urges();
        if (a.length() < 3) {
            Ui.add(body, Ui.text(this, "Your most common triggers show here after three check-ins.", 16, Ui.MUTED), 6);
            return;
        }
        StringBuilder t = new StringBuilder("Mostly " + top(a, "when"));
        String m = top(a, "mood"), p = top(a, "place"), c = top(a, "company");
        if (p.length() > 0) t.append(p.equals("Bed") ? ", in bed" : p.equals("Travel") ? ", while travelling" : ", at " + p.toLowerCase());
        if (c.length() > 0) t.append(c.equals("Alone") ? ", alone" : ", with " + c.toLowerCase());
        if (m.length() > 0) t.append(", when ").append(m.toLowerCase());
        Ui.add(body, Ui.text(this, t.append(".").toString(), 20, Ui.TEXT), 8);
    }

    static String top(JSONArray a, String key) {
        Map<String, Integer> n = new HashMap<String, Integer>();
        String best = "";
        int max = 0;
        for (int i = 0; i < a.length(); i++) {
            String v = a.optJSONObject(i) == null ? "" : a.optJSONObject(i).optString(key);
            if (v.length() == 0) continue;
            int k = (n.containsKey(v) ? n.get(v) : 0) + 1;
            n.put(v, k);
            if (k > max) { max = k; best = v; }
        }
        return best;
    }

    private void item(String title, String value, View.OnClickListener l) {
        LinearLayout r = Ui.col(this);
        int m = Ui.dp(this, 14);
        r.setPadding(m, m, m, m);
        Ui.paint(r, Ui.PANEL);
        Ui.add(r, Ui.head(this, title, 18), 0);
        Ui.add(r, Ui.text(this, value, 15, Ui.MUTED), 3);
        r.setOnClickListener(l);
        Ui.add(body, r, 8);
    }

    private void settings() {
        Ui.add(body, Ui.head(this, "Settings", 36), 0);
        Ui.add(body, new View(this), 8);
        String why = s.text("why", "");
        item("Your why", why.length() > 0 ? why : "One sentence that matters to you", new View.OnClickListener() {
            @Override public void onClick(View v) { editWhy(); }
        });
        item("Your photo", s.photo.exists() ? "Tap to change it, hold to remove it" : "Add one photo", new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
                try { startActivityForResult(i, PHOTO); } catch (ActivityNotFoundException x) { toast("No file picker found"); }
            }
        });
        body.getChildAt(body.getChildCount() - 1).setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) { s.photo.delete(); draw(); return true; }
        });
        item("Daily limit", Store.mins(s.e.limit) + (s.e.pendingLimit > 0 ? ", then " + Store.mins(s.e.pendingLimit) + " from tomorrow" : ""), new View.OnClickListener() {
            @Override public void onClick(View v) {
                final int[] m = {15, 30, 45, 60, 90, 120, 180};
                String[] n = new String[m.length];
                for (int i = 0; i < m.length; i++) n[i] = Store.mins(m[i] * Engine.MIN);
                choose("Daily limit", n, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int i) {
                        s.e.setLimit(m[i] * Engine.MIN); s.save(); draw();
                        if (s.e.pendingLimit > 0) toast("A higher limit starts tomorrow");
                    }
                });
            }
        });
        item("Chance to end Work Mode", "Every " + Store.mins(s.e.breakEvery) + ", for 5 minutes", new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (s.e.working(System.currentTimeMillis())) { toast("Not during Work Mode"); return; }
                choose("Chance to end Work Mode", new String[]{"Every hour", "Every 2 h", "Every 3 h", "Every 4 h"}, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int i) {
                        if (!s.e.working(System.currentTimeMillis())) s.e.breakEvery = (i + 1) * 60 * Engine.MIN;
                        s.save(); draw();
                    }
                });
            }
        });
        item("New day starts", s.e.resetHour + ":00", new View.OnClickListener() {
            @Override public void onClick(View v) {
                choose("New day starts", new String[]{"4:00", "5:00", "6:00", "7:00", "8:00"}, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int i) { s.e.resetHour = 4 + i; s.save(); draw(); }
                });
            }
        });
        item("Person to call", s.text("phone", "").length() > 0 ? s.text("contact", "") : "Choose someone you trust", new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { startActivityForResult(new Intent(Intent.ACTION_PICK, Phone.CONTENT_URI), CONTACT); }
                catch (ActivityNotFoundException x) { toast("No contacts app found"); }
            }
        });
        item("Things to build", "Your list, one per line", new View.OnClickListener() {
            @Override public void onClick(View v) { edit("Things to build", "ideas", s.text("ideas", UrgeActivity.IDEAS), true); }
        });
        item("Keep Steel running", "If it stops by itself, set Steel to unrestricted battery use", new View.OnClickListener() {
            @Override public void onClick(View v) { go(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); }
        });
        item("Fingerprint lock", !Finger.enrolled(this) ? "Add a fingerprint in the phone's settings first" : lockOn() ? "On. Steel opens only with your fingerprint." : "Off", new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!Finger.enrolled(MainActivity.this)) { go(new Intent(Settings.ACTION_SECURITY_SETTINGS)); return; }
                s.p.edit().putBoolean("lock", !lockOn()).apply();
                unlockedAt = Long.MAX_VALUE;
                draw();
            }
        });
        String v = "";
        try { v = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (android.content.pm.PackageManager.NameNotFoundException x) { /* always there */ }
        String fresh = Updater.waiting(this);
        item(fresh == null ? "Check for a new version" : "Update to version " + fresh, "You have " + v, new View.OnClickListener() {
            @Override public void onClick(View w) { update(); }
        });
        final boolean auto = s.p.getBoolean("autoUpdate", true);
        item("Update by itself", !auto ? "Off" : Updater.mayInstall(this) ? "On. Steel looks twice a day, while your screen is off." : "Almost. Tap to let Steel install its own updates.", new View.OnClickListener() {
            @Override public void onClick(View w) {
                if (auto && !Updater.mayInstall(MainActivity.this)) { allowInstall(); return; }
                s.p.edit().putBoolean("autoUpdate", !auto).apply(); draw();
            }
        });
        kidSettings();
        Ui.add(body, Ui.head(this, "Your apps", 28), 32);
        Ui.add(body, Ui.text(this, "Tap to change. Free is never touched. Quick opens at once, with one reminder after 10 minutes. Distracting uses your daily time.", 15, Ui.MUTED), 6);
        apps();
    }

    private void choose(String title, String[] names, DialogInterface.OnClickListener l) {
        new AlertDialog.Builder(this).setTitle(title).setItems(names, l).show();
    }

    private void editWhy() { edit("Your why", "why", s.text("why", ""), false); }

    private void edit(String title, final String key, String old, boolean lines) {
        final EditText t = new EditText(this);
        t.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        if (lines) t.setMinLines(4);
        t.setText(old);
        t.setSelection(t.length());
        new AlertDialog.Builder(this).setTitle(title).setView(t).setNegativeButton("Cancel", null)
            .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    String v = t.getText().toString().trim();
                    if (key.equals("ideas") && v.length() == 0) v = UrgeActivity.IDEAS;
                    s.put(key, v); draw();
                }
            }).show();
    }

    private void apps() {
        Set<String> skip = new HashSet<String>();
        skip.add(getPackageName());
        skip.add("com.android.settings");
        String dialer = ((TelecomManager) getSystemService(TELECOM_SERVICE)).getDefaultDialerPackage();
        if (dialer != null) skip.add(dialer);
        final List<String[]> list = new ArrayList<String[]>();
        if (Apps.all == null) { Ui.add(body, Ui.text(this, "Loading your apps", 16, Ui.MUTED), 12); return; }
        for (String[] a : Apps.all) if (!skip.contains(a[0])) list.add(a);
        Collections.sort(list, new Comparator<String[]>() {
            @Override public int compare(String[] a, String[] b) {
                int k = s.kind(b[0]) - s.kind(a[0]);
                return k != 0 ? k : a[1].compareToIgnoreCase(b[1]);
            }
        });
        rows(list, 0, drawing);
    }

    /** A few rows at a time, so the page opens at once. */
    private void rows(final List<String[]> list, final int from, final int id) {
        if (id != drawing || isDestroyed()) return;
        final int to = Math.min(list.size(), from + 12);
        if (to < list.size()) h.post(new Runnable() { @Override public void run() { rows(list, to, id); } });
        for (final String[] a : list.subList(from, to)) {
            LinearLayout r = new LinearLayout(this);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setMinimumHeight(Ui.dp(this, 52));
            r.addView(Ui.text(this, a[1], 17, Ui.TEXT), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            final TextView k = Ui.head(this, "", 16);
            level(k, s.kind(a[0]));
            r.addView(k);
            r.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    int old = s.kind(a[0]);
                    if (old == Engine.HOT && (s.e.cold() || s.e.working(System.currentTimeMillis()))) {
                        toast(s.e.cold() ? "Not while the iron is cold. Try again tomorrow." : "Not during Work Mode.");
                        return;
                    }
                    s.setKind(a[0], (old + 1) % 3);
                    level(k, s.kind(a[0]));
                }
            });
            Ui.add(body, r, 0);
        }
    }

    private void level(TextView t, int k) {
        t.setText(k == Engine.HOT ? "Distracting" : k == Engine.QUICK ? "Quick" : "Free");
        t.setTextColor(k == Engine.HOT ? Ui.EMBER : k == Engine.QUICK ? Ui.TEXT : Ui.MUTED);
    }

    @Override protected void onActivityResult(int req, int res, Intent d) {
        if (req == VPN && kidAsked >= 0) {
            if (res == RESULT_OK) startKid(kidAsked);
            else { kidAsked = -1; toast("Kid Mode did not start. Accept the VPN request so adverts can be blocked."); draw(); }
            return;
        }
        if (res != RESULT_OK || d == null || d.getData() == null) return;
        try {
            if (req == PHOTO) savePhoto(d.getData());
            else if (req == CONTACT) {
                Cursor c = getContentResolver().query(d.getData(), new String[]{Phone.DISPLAY_NAME, Phone.NUMBER}, null, null, null);
                if (c != null) {
                    if (c.moveToFirst()) { s.put("contact", String.valueOf(c.getString(0))); s.put("phone", String.valueOf(c.getString(1))); }
                    c.close();
                }
            }
        } catch (Exception x) { toast("That did not work. Try another one."); }
        draw();
    }

    private void savePhoto(Uri u) throws Exception {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        InputStream in = getContentResolver().openInputStream(u);
        BitmapFactory.decodeStream(in, null, o); in.close();
        o.inSampleSize = Math.max(1, Integer.highestOneBit(Math.max(1, Math.max(o.outWidth, o.outHeight) / 1200)));
        o.inJustDecodeBounds = false;
        in = getContentResolver().openInputStream(u);
        Bitmap b = BitmapFactory.decodeStream(in, null, o); in.close();
        if (b == null) throw new Exception("not an image");
        FileOutputStream out = new FileOutputStream(s.photo);
        b.compress(Bitmap.CompressFormat.JPEG, 85, out); out.close();
    }
}
