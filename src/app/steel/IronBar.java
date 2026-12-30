package app.steel;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/** An iron bar that is red-hot in the morning and cools from the right as time is used. */
class IronBar extends View {
    private float heat = 1;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    IronBar(Context c) { super(c); setLayerType(LAYER_TYPE_SOFTWARE, null); }

    void setHeat(float h) { heat = Math.max(0, Math.min(1, h)); invalidate(); }

    @Override protected void onDraw(Canvas c) {
        float pad = Ui.dp(getContext(), 14), w = getWidth(), h = getHeight(), rad = Ui.dp(getContext(), 3);
        r.set(0, pad, w, h - pad);
        p.clearShadowLayer();
        p.setShader(new LinearGradient(0, r.top, 0, r.bottom, 0xFF59626B, 0xFF363D44, Shader.TileMode.CLAMP));
        c.drawRoundRect(r, rad, rad, p);
        if (heat <= 0) return;
        float x = Math.max(rad * 2, w * heat);
        r.right = x;
        p.setShader(new LinearGradient(0, 0, x, 0, new int[]{0xFFFFC27A, 0xFFFF6A1A, 0xFF9C2F12},
                new float[]{0, .6f, 1}, Shader.TileMode.CLAMP));
        p.setShadowLayer(pad * .8f, 0, 0, 0x99FF6A1A);
        c.drawRoundRect(r, rad, rad, p);
        p.clearShadowLayer();
    }
}
