package android.content.pm;
/** Shape of the Android 8+ class, only so the app compiles. Never packed into the app. */
public class ShortcutManager {
    public boolean isRequestPinShortcutSupported() { return false; }
    public boolean requestPinShortcut(ShortcutInfo s, android.content.IntentSender r) { return false; }
}
