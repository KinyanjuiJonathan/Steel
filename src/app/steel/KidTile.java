package app.steel;

import android.content.Intent;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/** The Kid Mode button in the phone's quick settings menu. Turning it off still needs the fingerprint. */
public class KidTile extends TileService {
    @Override public void onStartListening() { paint(); }

    private void paint() {
        Tile t = getQsTile();
        if (t == null) return;
        boolean k = Store.get(this).kidOn();
        t.setLabel("Kid Mode");
        t.setState(k ? 2 : 1); // lit, or not
        if (android.os.Build.VERSION.SDK_INT >= 29) t.setSubtitle(k ? "On" : "Adult Mode");
        t.updateTile();
    }

    /** Repaints the button when the mode changes somewhere else. */
    static void refresh(android.content.Context c) {
        try { requestListeningState(c, new android.content.ComponentName(c, KidTile.class)); }
        catch (RuntimeException x) { /* the button has not been added */ }
    }

    @Override public void onClick() {
        if (isLocked()) return;
        Intent next = Kid.quick(this);
        paint();
        startActivityAndCollapse(next);
    }
}
