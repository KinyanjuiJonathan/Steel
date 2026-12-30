package app.steel;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Starts Steel again after the phone restarts. */
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) { GuardService.start(c); }
}
