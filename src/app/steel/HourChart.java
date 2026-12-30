package app.steel;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Average minutes in each hour of the day. The busiest three hours glow. */
class HourChart extends View {
    private final long[] v; private final int peak;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    HourChart(Context c, long[] v, int peak) {
        super(c); this.v = v; this.peak = peak;
        setContentDescription("Phone use by hour. Busiest from " + Insights.clock(peak) + " to " + Insights.clock(peak + 3));
    }

    @Override protected void onDraw(Canvas c) {
        float foot = Ui.dp(getContext(), 24), h = getHeight() - foot, w = getWidth() / 24f, gap = Ui.dp(getContext(), 2), rad = gap;
        long max = 1;
        for (long x : v) max = Math.max(max, x);
        p.setColor(0xFF343B42);
        c.drawRect(0, h, getWidth(), h + 1, p);
        for (int i = 0; i < 24; i++) {
            if (v[i] == 0) continue;
            float top = h - Math.max(gap, (h - gap) * v[i] / max);
            p.setColor((i - peak + 24) % 24 < 3 ? Ui.EMBER : Ui.STEEL);
            r.set(i * w + gap / 2, top, (i + 1) * w - gap / 2, h);
            c.drawRoundRect(r, rad, rad, p);
            if (r.height() > rad) c.drawRect(r.left, h - rad, r.right, h, p);
        }
        p.setColor(Ui.MUTED);
        p.setTextSize(13 * getResources().getDisplayMetrics().scaledDensity);
        for (int i = 0; i < 24; i += 6) c.drawText(Insights.clock(i), i * w, getHeight() - Ui.dp(getContext(), 4), p);
    }
}
