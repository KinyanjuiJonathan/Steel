package app.steel;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

/** A slow ember glow: 4 seconds in, 6 seconds out. */
class Breath extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final long t0 = SystemClock.uptimeMillis();

    Breath(Context c) { super(c); }

    @Override protected void onDraw(Canvas c) {
        float t = ((SystemClock.uptimeMillis() - t0) % 10000) / 1000f;
        boolean in = t < 4;
        double k = in ? t / 4 : 1 - (t - 4) / 6;
        float s = (float) (.5 - .5 * Math.cos(Math.PI * k));
        float cx = getWidth() / 2f, cy = getHeight() / 2f, max = Math.min(cx, cy), r = max * (.5f + .5f * s);
        p.setShader(new RadialGradient(cx, cy, r, new int[]{0xFFFF8A3D, 0xFFD9480F, 0x00D9480F},
                new float[]{0, .55f, 1}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r, p);
        p.setShader(null);
        p.setColor(Ui.BG); p.setTypeface(Ui.HEAVY); p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(24 * getResources().getDisplayMetrics().density);
        c.drawText(in ? "IN" : "OUT", cx, cy + p.getTextSize() * .35f, p);
        postInvalidateDelayed(33);
    }
}
