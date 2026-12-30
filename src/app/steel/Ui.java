package app.steel;

import android.content.Context;
import android.graphics.BitmapFactory;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

class Ui {
    static final int BG = 0xFF15171A, PANEL = 0xFF22272C, STEEL = 0xFF6B747D, TEXT = 0xFFE9EBED, MUTED = 0xFFA3ABB3, EMBER = 0xFFFF6A1A;
    static final Typeface HEAVY = Typeface.create("sans-serif-condensed", Typeface.BOLD);

    private static Bitmap photo;
    private static long photoAt;

    static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout.LayoutParams lp(Context c, int w, int h, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.topMargin = dp(c, top);
        return p;
    }

    static void add(LinearLayout l, View v, int top) {
        l.addView(v, lp(l.getContext(), ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, top));
    }

    static TextView text(Context c, String s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        t.setLineSpacing(0, 1.15f);
        return t;
    }

    static TextView head(Context c, String s, float sp) {
        TextView t = text(c, s, sp, TEXT);
        t.setTypeface(HEAVY); t.setLineSpacing(0, 1f);
        return t;
    }

    static TextView button(Context c, String s, boolean primary, View.OnClickListener l) {
        TextView t = text(c, s, 18, primary ? BG : TEXT);
        t.setTypeface(HEAVY);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(c, primary ? 64 : 52));
        t.setPadding(dp(c, 14), dp(c, 10), dp(c, 14), dp(c, 10));
        paint(t, primary ? EMBER : PANEL);
        t.setClickable(true); t.setFocusable(true);
        t.setOnClickListener(l);
        return t;
    }

    static void paint(View v, int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(v.getContext(), 4));
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), g, null));
    }

    /** A row of equal buttons. */
    static LinearLayout row(Context c, View... vs) {
        LinearLayout r = new LinearLayout(c);
        for (int i = 0; i < vs.length; i++) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
            if (i > 0) p.leftMargin = dp(c, 8);
            r.addView(vs[i], p);
        }
        return r;
    }

    /** The photo and sentence that say why. */
    static void why(LinearLayout l, int photoDp) {
        Context c = l.getContext();
        Store s = Store.get(c);
        if (s.photo.exists()) {
            if (photo == null || photoAt != s.photo.lastModified()) {
                photo = BitmapFactory.decodeFile(s.photo.getPath());
                photoAt = s.photo.lastModified();
            }
            Bitmap b = photo;
            if (b != null) {
                ImageView i = new ImageView(c);
                i.setImageBitmap(b);
                i.setScaleType(ImageView.ScaleType.CENTER_CROP);
                i.setContentDescription("Your why");
                l.addView(i, lp(c, ViewGroup.LayoutParams.MATCH_PARENT, dp(c, photoDp), 0));
            }
        }
        String w = s.text("why", "");
        if (w.length() > 0) add(l, text(c, w, 18, TEXT), 12);
    }
}
