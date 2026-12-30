package android.content.pm;
/** Shape of the Android 8+ class, only so the app compiles. Never packed into the app. */
public final class ShortcutInfo {
    public static class Builder {
        public Builder(android.content.Context c, String id) {}
        public Builder setShortLabel(CharSequence l) { return this; }
        public Builder setIcon(android.graphics.drawable.Icon i) { return this; }
        public Builder setIntent(android.content.Intent i) { return this; }
        public ShortcutInfo build() { return null; }
    }
}
