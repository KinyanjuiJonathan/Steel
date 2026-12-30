package app.steel;

import android.app.Activity;
import android.os.Bundle;

/** What the Kid Mode button on the home screen opens. It shows nothing itself. */
public class KidStart extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        startActivity(Kid.quick(this));
        finish();
    }
}
