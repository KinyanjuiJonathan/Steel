package app.steel;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.drawable.Icon;
import android.os.Build;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.concurrent.Executor;

/** Asks Android to add Kid Mode buttons, so nobody has to find the editing screens. */
class Buttons {
    /** Android 13 and newer. False if this phone cannot do it. */
    static boolean quickSettings(Activity a) {
        if (Build.VERSION.SDK_INT < 33) return false;
        try {
            Class<?> consumer = Class.forName("java.util.function.Consumer");
            Object ignore = Proxy.newProxyInstance(Buttons.class.getClassLoader(), new Class<?>[]{consumer}, new InvocationHandler() {
                @Override public Object invoke(Object p, Method m, Object[] args) {
                    return m.getName().equals("equals") ? (Object) (p == args[0]) : m.getName().equals("hashCode") ? (Object) 1 : m.getName().equals("toString") ? "ignore" : null;
                }
            });
            Executor now = new Executor() { @Override public void execute(Runnable r) { r.run(); } };
            Object bar = a.getSystemService("statusbar");
            bar.getClass().getMethod("requestAddTileService", ComponentName.class, CharSequence.class, Icon.class, Executor.class, consumer)
                .invoke(bar, new ComponentName(a, KidTile.class), "Kid Mode", Icon.createWithResource(a, R.drawable.ic_note), now, ignore);
            return true;
        } catch (Exception x) { android.util.Log.e("Steel", "tile", x); return false; }
    }

    static boolean homeScreen(Context c) {
        try {
            ShortcutManager m = (ShortcutManager) c.getSystemService("shortcut");
            if (m == null || !m.isRequestPinShortcutSupported()) return false;
            Intent i = new Intent(Intent.ACTION_VIEW).setClass(c, KidStart.class);
            return m.requestPinShortcut(new ShortcutInfo.Builder(c, "kid").setShortLabel("Kid Mode")
                .setIcon(Icon.createWithResource(c, R.mipmap.ic_kid)).setIntent(i).build(), null);
        } catch (RuntimeException x) { android.util.Log.e("Steel", "shortcut", x); return false; }
    }
}
