package app.steel;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Calendar;
import java.util.Random;

/** Breathe, wait ten minutes, do something else, then an optional check-in. */
public class UrgeActivity extends Activity {
    static final String IDEAS = "Sketch something you can see\nWrite down one project idea\nFix one small thing\nRead two pages";
    private CountDownTimer timer;
    private Store s;
    private boolean checkin;
    private final String[] picked = {"", "", ""};

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        s = Store.get(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        final LinearLayout l = Ui.col(this);
        int m = Ui.dp(this, 24);
        l.setPadding(m, m, m, m);
        Ui.add(l, Ui.text(this, "Cravings rise, peak and fade. Stay with your breath.", 16, Ui.MUTED), 6);
        l.addView(new Breath(this), Ui.lp(this, ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 240), 12));
        final TextView clock = Ui.head(this, "10:00", 32);
        clock.setGravity(Gravity.CENTER);
        Ui.add(l, clock, 4);
        final TextView tip = Ui.text(this, "", 17, Ui.TEXT);
        tip.setGravity(Gravity.CENTER);
        Ui.add(l, tip, 8);
        Ui.add(l, Ui.row(this, say("Push-ups", "Drop and do ten. Then ten more.", tip), say("Walk", "Leave the phone. Walk until the timer ends.", tip)), 12);
        Ui.add(l, Ui.row(this, say("Drink water", "One full glass, slowly.", tip),
            Ui.button(this, "Build something", false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    String[] a = s.text("ideas", IDEAS).trim().split("\\s*\\n\\s*");
                    tip.setText(a[new Random().nextInt(a.length)]);
                }
            })), 8);
        Ui.add(l, Ui.row(this, session("Play guitar", Train.GUITAR), session("Work out", Train.WORKOUT)), 8);
        final String phone = s.text("phone", "");
        Ui.add(l, Ui.button(this, phone.length() > 0 ? "Call " + s.text("contact", "someone") : "Call someone", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { startActivity(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", phone, null))); }
                catch (ActivityNotFoundException x) { Toast.makeText(UrgeActivity.this, "No phone app found", Toast.LENGTH_SHORT).show(); }
            }
        }), 8);
        Ui.add(l, Ui.button(this, "It passed", true, new View.OnClickListener() {
            @Override public void onClick(View v) { checkIn(); }
        }), 16);
        set(l);
        timer = new CountDownTimer(600000, 1000) {
            @Override public void onTick(long left) { clock.setText(String.format(java.util.Locale.US, "%d:%02d", left / 60000, left / 1000 % 60)); }
            @Override public void onFinish() { clock.setText("The wave has passed"); }
        }.start();
    }

    private View session(String name, final int what) {
        return Ui.button(this, name, false, new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(UrgeActivity.this, TrainActivity.class).putExtra("what", what)); }
        });
    }

    private void set(LinearLayout l) {
        ScrollView sc = new ScrollView(this);
        sc.addView(l);
        setContentView(sc);
    }

    private View say(String label, final String line, final TextView tip) {
        return Ui.button(this, label, false, new View.OnClickListener() { @Override public void onClick(View v) { tip.setText(line); } });
    }

    static String when(int hour) { return hour < 5 || hour >= 21 ? "at night" : hour < 12 ? "in the morning" : hour < 17 ? "in the afternoon" : "in the evening"; }

    private void checkIn() {
        if (checkin) return;
        checkin = true;
        if (timer != null) timer.cancel();
        s.p.edit().putInt("held", s.p.getInt("held", 0) + 1).apply();
        s.checkAwards();
        LinearLayout l = Ui.col(this);
        int m = Ui.dp(this, 24);
        l.setPadding(m, m, m, m);
        Ui.add(l, Ui.head(this, "Good. What set it off?", 32), 0);
        Ui.add(l, Ui.text(this, "Skip anything you like.", 16, Ui.MUTED), 6);
        group(l, 0, "Mood", new String[]{"Bored", "Stressed", "Tired", "Lonely"});
        group(l, 1, "Place", new String[]{"Home", "Work", "Travel", "Bed"});
        group(l, 2, "Company", new String[]{"Alone", "Friends", "Family"});
        Ui.add(l, Ui.button(this, "Done", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                s.addUrge(when(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)), picked[0], picked[1], picked[2]);
                startActivity(new Intent(UrgeActivity.this, MainActivity.class));
                finish();
            }
        }), 28);
        set(l);
    }

    private void group(LinearLayout l, final int g, String title, final String[] names) {
        Ui.add(l, Ui.text(this, title, 16, Ui.MUTED), 22);
        final TextView[] bs = new TextView[names.length];
        for (int i = 0; i < names.length; i++) {
            final int k = i;
            bs[i] = Ui.button(this, names[i], false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    picked[g] = names[k].equals(picked[g]) ? "" : names[k];
                    for (int j = 0; j < bs.length; j++) {
                        boolean on = names[j].equals(picked[g]);
                        Ui.paint(bs[j], on ? Ui.EMBER : Ui.PANEL);
                        bs[j].setTextColor(on ? Ui.BG : Ui.TEXT);
                    }
                }
            });
            bs[i].setTextSize(15);
            bs[i].setPadding(0, 0, 0, 0);
        }
        Ui.add(l, Ui.row(this, bs), 8);
    }

    @Override protected void onDestroy() { if (timer != null) timer.cancel(); super.onDestroy(); }
}
