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
        t.setLabel("Kid Mode");
        t.setState(Store.get(this).kidOn() ? 2 : 1); // on, off
        t.updateTile();
    }

    @Override public void onClick() {
        if (isLocked()) return;
        Store s = Store.get(this);
        if (s.kidOn() || !GuardService.ready(this) || !Finger.enrolled(this) || !AdBlockService.allowed(this)) {
            startActivityAndCollapse(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return;
        }
        Kid.start(this, s.kidLength());
        paint();
        startActivityAndCollapse(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }
}
