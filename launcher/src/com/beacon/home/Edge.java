package com.beacon.home;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.util.LruCache;

/**
 * The soft raised edge on beacon's surfaces (pills, docks, menu panels and rows): a thin light line along the top, a
 * thin dark one along the bottom and a soft shadow underneath. Icon tiles inside a surface stay flat.
 * Each corner size is painted once into a small picture, which is then stretched around every surface of that size,
 * so drawing it costs a few small pictures and no blur. The shadow falls outside the surface and never shows through it.
 */
final class Edge {
    private Edge() {}

    /** Room around the surface for its shadow, in dp. */
    private static final float ROOM = 9f;

    private static final LruCache<Integer, Bitmap> cache = new LruCache<Integer, Bitmap>(1536 * 1024) {
        @Override protected int sizeOf(Integer k, Bitmap b) { return b.getByteCount(); }
    };
    private static final Paint copy = new Paint(Paint.FILTER_BITMAP_FLAG);
    private static final Rect src = new Rect();
    private static final RectF dst = new RectF();

    /** Draws the edge around a surface with these bounds. UI thread only. */
    static void draw(Canvas c, Rect b, float radius) {
        if (b.width() < 4 || b.height() < 4) return;
        int r = (int) Math.min(radius, Math.min(b.width(), b.height()) / 2f);
        Bitmap m = cache.get(r);
        if (m == null) cache.put(r, m = paint(r));
        int room = V.dp(ROOM), n = (m.getWidth() - 1) / 2; // a corner is n wide; one pixel between them stretches
        int inX = Math.min(n - room, b.width() / 2), inY = Math.min(n - room, b.height() / 2);
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                if (row == 1 && col == 1) continue; // the middle is empty
                src.left = col == 0 ? 0 : col == 1 ? n : n + 1 + (n - room - inX);
                src.right = col == 0 ? room + inX : col == 1 ? n + 1 : m.getWidth();
                src.top = row == 0 ? 0 : row == 1 ? n : n + 1 + (n - room - inY);
                src.bottom = row == 0 ? room + inY : row == 1 ? n + 1 : m.getHeight();
                dst.left = col == 0 ? b.left - room : col == 1 ? b.left + inX : b.right - inX;
                dst.right = col == 0 ? b.left + inX : col == 1 ? b.right - inX : b.right + room;
                dst.top = row == 0 ? b.top - room : row == 1 ? b.top + inY : b.bottom - inY;
                dst.bottom = row == 0 ? b.top + inY : row == 1 ? b.bottom - inY : b.bottom + room;
                if (dst.width() > 0 && dst.height() > 0) c.drawBitmap(m, src, dst, copy);
            }
        }
    }

    /** The edge of the smallest surface with this corner radius (px). */
    private static Bitmap paint(int r) {
        int room = V.dp(ROOM), n = room + Math.max(r, V.dp(3)), size = 2 * n + 1;
        RectF body = new RectF(room, room, size - room, size - room);
        Paint cut = new Paint(Paint.ANTI_ALIAS_FLAG);

        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        RectF low = new RectF(body);
        low.offset(0, V.dpf(2));
        c.drawRoundRect(low, r, r, blurred(0x52000000, 2.5f));
        cut.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
        c.drawRoundRect(body, r, r, cut);

        Bitmap in = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas ic = new Canvas(in);
        ic.drawPath(around(body, r, size, V.dpf(0.75f)), blurred(0x3DFFFFFF, 0.25f));
        ic.drawPath(around(body, r, size, -V.dpf(1)), blurred(0x3D000000, 0.5f));
        cut.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        Bitmap mask = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        new Canvas(mask).drawRoundRect(body, r, r, new Paint(Paint.ANTI_ALIAS_FLAG));
        ic.drawBitmap(mask, 0, 0, cut);
        c.drawBitmap(in, 0, 0, null);
        in.recycle();
        mask.recycle();
        return out;
    }

    /** Everything outside the surface once it has moved by dy: what's left of it inside the surface is a crescent. */
    private static Path around(RectF body, float r, int size, float dy) {
        Path p = new Path();
        p.setFillType(Path.FillType.EVEN_ODD);
        p.addRect(-size, -size, 2 * size, 2 * size, Path.Direction.CW);
        RectF moved = new RectF(body);
        moved.offset(0, dy);
        p.addRoundRect(moved, r, r, Path.Direction.CW);
        return p;
    }

    private static Paint blurred(int color, float sigmaDp) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        float radius = (V.dpf(sigmaDp) - 0.5f) / 0.57735f; // Android's blur radius for this softness
        if (radius > 0.1f) p.setMaskFilter(new BlurMaskFilter(radius, BlurMaskFilter.Blur.NORMAL));
        return p;
    }

    /** A solid surface with the raised edge. */
    static final class Raised extends GradientDrawable {
        private final float radius;

        Raised(int fill, float radius) {
            this.radius = radius;
            setColor(fill);
            setCornerRadius(radius);
        }

        @Override public void draw(Canvas c) {
            super.draw(c);
            Edge.draw(c, getBounds(), radius);
        }
    }
}
