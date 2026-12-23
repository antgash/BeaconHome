package com.beacon.home;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.view.View;

/**
 * The still blue dot that says an update is waiting: on the beacon button's edge, and on the icon of each menu row that
 * leads to the update. Set as a view's foreground; it reaches past the view's bounds, so the view's parent must not clip.
 */
final class UpdateDot extends Drawable {
    static final int COLOUR = 0xFF7FE3FF;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    /** The menu row whose icon carries the dot; null for the beacon button. */
    private final View row;

    private UpdateDot(View row) { this.row = row; }

    /** Half on, half off the rounded end of a pill, at its top right. */
    static UpdateDot onPill() { return new UpdateDot(null); }

    /** On the top right corner of a menu row's icon, with a gap in the row's own colour around it. */
    static UpdateDot onIcon(View row) { return new UpdateDot(row); }

    @Override public void draw(Canvas c) {
        android.graphics.Rect b = getBounds();
        if (row == null) {
            float r = b.height() / 2f, in = r * (1f - (float) Math.sqrt(0.5));   // where the round end is at 45 degrees
            p.setColor(COLOUR);
            c.drawCircle(b.right - in, b.top + in, V.dpf(4.5f), p);
            return;
        }
        boolean filled = row.hasFocus() && !V.glowFocus;
        int gap = filled ? V.TEXT : row.hasFocus() && V.surface != 1 ? U.mix(V.MENU_ROW, V.accent() | 0xFF000000, 0.14f) : V.MENU_ROW;
        float x = b.right - V.dpf(2.5f), y = b.top + V.dpf(2.5f);
        p.setColor(gap);
        c.drawCircle(x, y, V.dpf(5.5f), p);
        p.setColor(filled ? 0xFF1597C4 : COLOUR);   // deeper on a white row
        c.drawCircle(x, y, V.dpf(3.5f), p);
    }

    @Override public void setAlpha(int a) { }
    @Override public void setColorFilter(android.graphics.ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
