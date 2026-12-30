package app.steel;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** One steel block per good day, laid like bricks from the bottom. Blocks are never removed. */
class Wall extends View {
    static final int PER_ROW = 7;
    private final int n;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    Wall(Context c, int n) { super(c); this.n = n; setContentDescription(n + " good days"); }

    private int rows() { return Math.max(3, (n + PER_ROW - 1) / PER_ROW); }

    @Override protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), rows() * Ui.dp(getContext(), 26));
    }

    @Override protected void onDraw(Canvas c) {
        float rh = Ui.dp(getContext(), 26), gap = Ui.dp(getContext(), 3), bw = getWidth() / (PER_ROW + .5f);
        for (int i = 0; i < rows() * PER_ROW; i++) {
            int row = i / PER_ROW;
            float x = (i % PER_ROW) * bw + (row % 2 == 1 ? bw / 2 : 0), y = getHeight() - (row + 1) * rh;
            boolean on = i < n;
            p.setColor(!on ? 0xFF1D2125 : i == n - 1 ? Ui.EMBER : Ui.STEEL);
            c.drawRect(x, y + gap, x + bw - gap, y + rh, p);
        }
    }
}
