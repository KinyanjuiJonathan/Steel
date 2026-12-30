package app.steel;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.widget.Toast;
import java.io.OutputStream;
import org.json.JSONObject;

/** Finds, checks and installs new versions. Android itself refuses any file not signed with Steel's own key. */
public class Updater extends BroadcastReceiver {
    static final String HOME = "https://raw.githubusercontent.com/KinyanjuiJonathan/Steel/main/docs/";
    static final long EVERY = 12 * 60 * Engine.MIN;
    interface Done { void say(String message); }
    private static volatile boolean busy;

    static int mine(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode; }
        catch (PackageManager.NameNotFoundException x) { return Integer.MAX_VALUE; }
    }

    /** The newer version we know about, or null. */
    static String waiting(Context c) {
        Store s = Store.get(c);
        return s.p.getInt("newCode", 0) > mine(c) ? s.p.getString("newName", "") : null;
    }

    static boolean mayInstall(Context c) {
        try { return (Boolean) PackageManager.class.getMethod("canRequestPackageInstalls").invoke(c.getPackageManager()); }
        catch (Exception x) { return false; }
    }

    static boolean due(Context c, long now) {
        Store s = Store.get(c);
        long last = s.p.getLong("checked", 0);
        return s.p.getBoolean("autoUpdate", true) && !s.kidOn() && (now - last > EVERY || now < last);
    }

    /** asked: the person tapped, so Android's own question may be shown. Otherwise it stays silent. */
    static void run(final Context app, final boolean asked, final Done d) {
        if (busy) { if (d != null) d.say("Already updating"); return; }
        busy = true;
        final Context c = app.getApplicationContext();
        final Store s = Store.get(c);
        final PowerManager.WakeLock w = ((PowerManager) c.getSystemService(Context.POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "steel:update");
        w.acquire(120000);
        new Thread(new Runnable() { @Override public void run() {
            String msg;
            try {
                JSONObject j = new JSONObject(new String(Fetch.get(HOME + "version.json", 20000), "UTF-8"));
                int code = j.getInt("code");
                s.p.edit().putLong("checked", System.currentTimeMillis()).putInt("newCode", code).putString("newName", j.getString("version")).apply();
                if (code <= mine(c)) msg = "You have the latest version";
                else if (!mayInstall(c)) msg = "Version " + j.getString("version") + " is ready";
                else {
                    byte[] apk = Fetch.get(HOME + "Steel.apk", 30000000);
                    if (!Fetch.sha256(apk).equals(j.getString("sha256"))) msg = "The new version is still arriving. Try again in five minutes.";
                    else { install(c, apk, asked); msg = "Installing version " + j.getString("version"); }
                }
            } catch (Exception x) { android.util.Log.e("Steel", "update", x); msg = "Could not update. Check your internet and try again."; }
            final String m = msg;
            busy = false;
            if (w.isHeld()) w.release();
            new Handler(Looper.getMainLooper()).post(new Runnable() { @Override public void run() { if (d != null) d.say(m); } });
        } }, "steel-update").start();
    }

    private static void install(Context c, byte[] apk, boolean asked) throws Exception {
        PackageInstaller pi = c.getPackageManager().getPackageInstaller();
        for (PackageInstaller.SessionInfo old : pi.getMySessions()) try { pi.abandonSession(old.getSessionId()); } catch (RuntimeException x) { /* already finished */ }
        PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        p.setAppPackageName(c.getPackageName());
        p.setSize(apk.length);
        if (Build.VERSION.SDK_INT >= 31) PackageInstaller.SessionParams.class.getMethod("setRequireUserAction", int.class).invoke(p, 2); // not required
        int id = pi.createSession(p);
        PackageInstaller.Session ses = pi.openSession(id);
        try {
            OutputStream o = ses.openWrite("steel", 0, apk.length);
            o.write(apk);
            ses.fsync(o);
            o.close();
            Intent i = new Intent(c, Updater.class).putExtra("asked", asked);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? 1 << 25 : 0); // Android adds its answer to it
            ses.commit(PendingIntent.getBroadcast(c, 0, i, flags).getIntentSender());
        } finally { ses.close(); }
    }

    /** Android's answer about the installation. */
    @Override public void onReceive(Context c, Intent i) {
        int st = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        boolean asked = i.getBooleanExtra("asked", false);
        if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent q = i.getParcelableExtra(Intent.EXTRA_INTENT);
            if (asked && q != null) c.startActivity(q.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            else try { c.getPackageManager().getPackageInstaller().abandonSession(i.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, 0)); } catch (RuntimeException x) { /* gone */ }
        } else if (st != PackageInstaller.STATUS_SUCCESS && asked && st != PackageInstaller.STATUS_FAILURE_ABORTED)
            Toast.makeText(c, "Android did not install the update: " + i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE), Toast.LENGTH_LONG).show();
    }
}
