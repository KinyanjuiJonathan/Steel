package android.hardware.biometrics;
import android.content.Context;
import android.content.DialogInterface;
import android.os.CancellationSignal;
import java.util.concurrent.Executor;
/** Shape of the Android 9+ class, only so the app compiles. Never packed into the app. */
public class BiometricPrompt {
    public static class Builder {
        public Builder(Context c) {}
        public Builder setTitle(CharSequence t) { return this; }
        public Builder setNegativeButton(CharSequence t, Executor e, DialogInterface.OnClickListener l) { return this; }
        public Builder setAllowedAuthenticators(int a) { return this; }
        public BiometricPrompt build() { return null; }
    }
    public static class AuthenticationResult {}
    public abstract static class AuthenticationCallback {
        public void onAuthenticationError(int code, CharSequence s) {}
        public void onAuthenticationSucceeded(AuthenticationResult r) {}
    }
    public void authenticate(CancellationSignal c, Executor e, AuthenticationCallback k) {}
}
