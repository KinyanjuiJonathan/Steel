package app.steel;

import android.app.Activity;
import android.content.Context;
import android.content.DialogInterface;
import android.hardware.biometrics.BiometricPrompt;
import android.hardware.fingerprint.FingerprintManager;
import android.os.Build;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import java.util.concurrent.Executor;

/** Asks for the phone's strong biometric. A PIN is never accepted in its place. */
class Finger {
    interface Done { void ok(); void no(String why); }

    static boolean enrolled(Context c) {
        try {
            FingerprintManager f = (FingerprintManager) c.getSystemService(Context.FINGERPRINT_SERVICE);
            return f != null && f.isHardwareDetected() && f.hasEnrolledFingerprints();
        } catch (RuntimeException x) { return false; }
    }

    static void ask(Activity a, String title, final Done d) {
        try { if (Build.VERSION.SDK_INT >= 28) Modern.ask(a, title, d); else old(a, d); }
        catch (RuntimeException x) { d.no("Fingerprint is not available right now"); }
    }

    private static void old(Activity a, final Done d) {
        FingerprintManager f = (FingerprintManager) a.getSystemService(Context.FINGERPRINT_SERVICE);
        d.no("Touch the fingerprint sensor");
        f.authenticate(null, new CancellationSignal(), 0, new FingerprintManager.AuthenticationCallback() {
            @Override public void onAuthenticationSucceeded(FingerprintManager.AuthenticationResult r) { d.ok(); }
            @Override public void onAuthenticationError(int code, CharSequence s) { d.no(String.valueOf(s)); }
        }, null);
    }

    private static class Modern {
        static void ask(Activity a, String title, final Done d) {
            final Handler h = new Handler(Looper.getMainLooper());
            Executor e = new Executor() { @Override public void execute(Runnable r) { h.post(r); } };
            BiometricPrompt.Builder b = new BiometricPrompt.Builder(a).setTitle(title)
                .setNegativeButton("Cancel", e, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface x, int w) { d.no(""); }
                });
            if (Build.VERSION.SDK_INT >= 30) b.setAllowedAuthenticators(15); // BIOMETRIC_STRONG, no PIN
            b.build().authenticate(new CancellationSignal(), e, new BiometricPrompt.AuthenticationCallback() {
                @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult r) { d.ok(); }
                @Override public void onAuthenticationError(int code, CharSequence s) { d.no(code == 5 || code == 10 ? "" : String.valueOf(s)); }
            });
        }
    }
}
