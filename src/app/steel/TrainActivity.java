package app.steel;

import android.app.Activity;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.List;

/** Walks through one guitar or workout session, a step at a time. */
public class TrainActivity extends Activity {
    private Store s;
    private int what, at;
    private List<Train.Step> steps;
    private boolean clickOn, timeUp;
    private AudioTrack click;
    private CountDownTimer timer;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        s = Store.get(this);
        what = getIntent().getIntExtra("what", Train.GUITAR);
        steps = Train.steps(what, s.level(what));
        if (b != null) at = Math.min(b.getInt("at"), steps.size() - 1);
        clickOn = what == Train.GUITAR;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        show();
    }

    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putInt("at", at); }
    @Override protected void onStop() { super.onStop(); hush(); }
    @Override protected void onRestart() { super.onRestart(); play(); }
    @Override protected void onDestroy() { if (timer != null) timer.cancel(); hush(); super.onDestroy(); }

    private void show() {
        if (timer != null) timer.cancel();
        timeUp = false;
        final Train.Step st = steps.get(at);
        final boolean last = at == steps.size() - 1;
        LinearLayout l = Ui.col(this);
        int m = Ui.dp(this, 24);
        l.setPadding(m, m, m, m);
        Ui.add(l, Ui.text(this, "Step " + (at + 1) + " of " + steps.size(), 16, Ui.MUTED), 0);
        Ui.add(l, Ui.head(this, st.title, 40), 8);
        TextView d = Ui.text(this, st.detail, 20, Ui.TEXT);
        d.setMinLines(3);
        Ui.add(l, d, 10);
        if (st.secs > 0) {
            final TextView clock = Ui.head(this, "", 64);
            Ui.add(l, clock, 20);
            timer = new CountDownTimer(st.secs * 1000L, 250) {
                @Override public void onTick(long left) {
                    long x = (left + 999) / 1000;
                    clock.setText(String.format(java.util.Locale.US, "%d:%02d", x / 60, x % 60));
                }
                @Override public void onFinish() { timeUp = true; clock.setText("Done"); hush(); }
            }.start();
        }
        if (st.bpm > 0) {
            final TextView c = Ui.button(this, "", false, null);
            c.setText(clickName(st.bpm));
            c.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { clickOn = !clickOn; c.setText(clickName(st.bpm)); play(); }
            });
            Ui.add(l, c, 20);
        }
        Ui.add(l, Ui.button(this, last ? "Finish" : "Next", true, new View.OnClickListener() {
            @Override public void onClick(View v) { if (last) done(); else { at++; show(); } }
        }), 20);
        Ui.add(l, Ui.button(this, "Stop", false, new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        }), 8);
        ScrollView sc = new ScrollView(this);
        sc.addView(l);
        setContentView(sc);
        play();
    }

    private String clickName(int bpm) { return clickOn ? "Click on, " + bpm + " a minute" : "Click off"; }

    private void done() {
        Store.get(this);
        if (s.finished(what)) Toast.makeText(this, "Level " + s.level(what) + ". Stronger.", Toast.LENGTH_LONG).show();
        finish();
    }

    private void hush() {
        if (click == null) return;
        try { click.stop(); } catch (IllegalStateException x) { /* not playing */ }
        click.release();
        click = null;
    }

    /** One beat of sound, looped by the phone's audio system so the timing stays steady. */
    private void play() {
        hush();
        int bpm = steps.get(at).bpm;
        if (!clickOn || bpm == 0 || timeUp) return;
        int rate = 44100, n = rate * 60 / bpm;
        short[] beat = new short[n];
        for (int i = 0; i < rate / 25; i++)
            beat[i] = (short) (18000 * Math.sin(i * 2 * Math.PI * 1200 / rate) * Math.exp(-i / (rate * .008)));
        try {
            click = new AudioTrack(AudioManager.STREAM_MUSIC, rate, AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, n * 2, AudioTrack.MODE_STATIC);
            click.write(beat, 0, n);
            click.setLoopPoints(0, n, -1);
            click.play();
        } catch (RuntimeException x) { hush(); }
    }
}
