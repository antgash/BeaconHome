package com.beacon.home;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.util.LruCache;

/**
 * The soft raised edge on beacon's surfaces (pills, docks, menu panels and rows): a thin light line along the top, a
 * thin dark one along the bottom and a soft shadow underneath. Icon tiles inside a surface stay flat.
 * Each corner size is painted once into a small picture, which is then stretched around every surface of that size,
 * so drawing it costs a few small pictures and no blur. The shadow falls outside the surface and never shows through it.
 * The apps on the dock have a stronger one of their own (Tile), so they stand out from the dock they sit on.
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
    static void draw(Canvas c, Rect b, float radius) { draw(c, b, radius, false); }

    /** tile: the stronger edge, for the apps on the dock and for a bright fill (V.Fill), where the usual one hardly shows. */
    static void draw(Canvas c, Rect b, float radius, boolean tile) {
        if (b.width() < 4 || b.height() < 4) return;
        int r = (int) Math.min(radius, Math.min(b.width(), b.height()) / 2f);
        int key = tile ? -r : r;
        Bitmap m = cache.get(key);
        if (m == null) cache.put(key, m = paint(r, tile));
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
    private static Bitmap paint(int r, boolean tile) {
        int room = V.dp(ROOM), n = room + Math.max(r, V.dp(3)), size = 2 * n + 1;
        RectF body = new RectF(room, room, size - room, size - room);
        Paint cut = new Paint(Paint.ANTI_ALIAS_FLAG);

        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        if (tile) {
            shadow(c, body, r, 2.5f, blurred(0x80000000, 2.25f));
            shadow(c, body, r, 1f, blurred(0x73000000, 0.5f));
        } else {
            shadow(c, body, r, 2f, blurred(0x52000000, 2.5f));
        }
        cut.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
        c.drawRoundRect(body, r, r, cut);

        Bitmap in = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas ic = new Canvas(in);
        ic.drawPath(around(body, r, size, V.dpf(tile ? 1f : 0.75f)), tile ? blurred(0x66FFFFFF, 0.375f) : blurred(0x3DFFFFFF, 0.25f));
        ic.drawPath(around(body, r, size, -V.dpf(tile ? 1.5f : 1f)), tile ? blurred(0x80000000, 0.75f) : blurred(0x3D000000, 0.5f));
        cut.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        Bitmap mask = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        new Canvas(mask).drawRoundRect(body, r, r, new Paint(Paint.ANTI_ALIAS_FLAG));
        ic.drawBitmap(mask, 0, 0, cut);
        c.drawBitmap(in, 0, 0, null);
        in.recycle();
        mask.recycle();
        return out;
    }

    private static void shadow(Canvas c, RectF body, float r, float downDp, Paint p) {
        RectF low = new RectF(body);
        low.offset(0, V.dpf(downDp));
        c.drawRoundRect(low, r, r, p);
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

    /**
     * The raised edge of an app on the dock, as the foreground of the view that holds its picture. That view must not clip
     * itself, or the shadow around it is lost: round the picture inside it instead.
     */
    static final class Tile extends Drawable {
        private final float radius;
        private final int inset;
        private final Rect at = new Rect();

        /** The picture's corner radius, and how far inside the view it sits. */
        Tile(float radiusDp, float insetDp) {
            radius = V.dpf(radiusDp);
            inset = V.dp(insetDp);
        }

        @Override public void draw(Canvas c) {
            at.set(getBounds());
            at.inset(inset, inset);
            Edge.draw(c, at, radius, true);
        }
        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter cf) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** A solid surface with the raised edge, or the edge alone (fill 0). */
    static final class Raised extends GradientDrawable {
        private final float radius;
        private final int fill;
        private Paint live;
        private RectF box;

        private final boolean edge;

        Raised(int fill, float radius) { this(fill, radius, true); }

        /** edge false: the flat surface alone. */
        Raised(int fill, float radius, boolean edge) {
            this.edge = edge;
            this.radius = radius;
            this.fill = fill;
            setColor(Match.real(fill));
            setCornerRadius(radius);
        }

        @Override public void draw(Canvas c) {
            if (Match.is(fill)) {   // the Match theme surface: in the accent's color as it is now
                if (live == null) { live = new Paint(Paint.ANTI_ALIAS_FLAG); box = new RectF(); }
                live.setColor(Match.real(fill));
                box.set(getBounds());
                float k = Math.min(radius, Math.min(box.width(), box.height()) / 2f);
                c.drawRoundRect(box, k, k, live);
            } else super.draw(c);
            if (edge) Edge.draw(c, getBounds(), radius);
        }
    }
}
