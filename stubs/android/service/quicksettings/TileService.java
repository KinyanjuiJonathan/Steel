package android.service.quicksettings;
/** Shape of the Android 7+ class, only so the app compiles. Never packed into the app. */
public class TileService extends android.app.Service {
    public android.os.IBinder onBind(android.content.Intent i) { return null; }
    public void onStartListening() {}
    public void onClick() {}
    public static final void requestListeningState(android.content.Context c, android.content.ComponentName n) {}
    public final boolean isLocked() { return false; }
    public final Tile getQsTile() { return null; }
    public final void startActivityAndCollapse(android.content.Intent i) {}
}
