package com.beacon.home;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.view.View;

/**
 * The still blue dot that says an update is waiting: on the icon of each menu row that leads to the update. Set as a view's foreground; it reaches past the view's bounds, so the view's parent must not clip.
 */
final class UpdateDot extends Drawable {
    static final int COLOUR = 0xFF7FE3FF;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final View row;

    /** For the icon of this menu row: on its top right corner, with a gap in the row's own colour around it (none on a row without a fill). */
    UpdateDot(View row) { this.row = row; }

    @Override public void draw(Canvas c) {
        android.graphics.Rect b = getBounds();
        boolean filled = row.hasFocus() && !V.glowFocus;
        int own = Match.real(V.MENU_ROW);
        int gap = filled ? V.fill() : own == 0 ? 0 : row.hasFocus() && V.surface != 1 ? U.mix(own, V.accent() | 0xFF000000, 0.14f) : own;
        float x = b.right - V.dpf(2.5f), y = b.top + V.dpf(2.5f);
        p.setColor(gap);
        c.drawCircle(x, y, V.dpf(5.5f), p);
        p.setColor(filled ? V.INK : COLOUR);   // dark on a filled row, like its text
        c.drawCircle(x, y, V.dpf(3.5f), p);
    }

    @Override public void setAlpha(int a) { }
    @Override public void setColorFilter(android.graphics.ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
