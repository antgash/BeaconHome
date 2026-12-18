package com.beacon.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

/**
 * Now playing on Home, beside the beacon menu: the round cover, then a row of dot columns that rise with the
 * music (cyan to purple, 1 to 5 dots each), with the song and artist under it. The row is as wide as the
 * longer of those two lines.
 */
final class NowPlayingViews {
    private NowPlayingViews() {}

    static boolean noAnimations(Context c) {
        try { return android.provider.Settings.Global.getFloat(c.getContentResolver(), android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f; }
        catch (Throwable t) { return false; }
    }

    /** The song's cover as a circle. Selected: a white ring and a pause (or play) symbol over a dark veil. */
    static final class Cover extends View {
        private final Paint cover = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG),
                ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path tri = new Path();
        private Bitmap art;
        private boolean playing, selected;

        Cover(Context c) {
            super(c);
            ring.setStyle(Paint.Style.STROKE);
            ring.setStrokeCap(Paint.Cap.ROUND);
        }

        void bind(NowPlaying.Track t) {
            playing = t != null && t.playing;
            Bitmap b = t == null ? null : t.art;
            if (b != art) {
                art = b;
                cover.setShader(b == null ? null : new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
            }
            invalidate();
        }

        void setSelectedLook(boolean s) { selected = s; invalidate(); }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), cx = w / 2f, cy = h / 2f, r = Math.min(w, h) / 2f;
            if (art != null) {
                Matrix m = new Matrix();
                float sc = 2 * r / Math.min(art.getWidth(), art.getHeight());
                m.setScale(sc, sc);
                m.postTranslate(cx - art.getWidth() * sc / 2f, cy - art.getHeight() * sc / 2f);
                cover.getShader().setLocalMatrix(m);
                c.drawCircle(cx, cy, r, cover);
            } else {
                fill.setColor(0xFF2A2D3A);
                c.drawCircle(cx, cy, r, fill);
                if (!selected) { // a simple note
                    fill.setColor(0xCCFFFFFF);
                    c.drawCircle(cx - r * 0.18f, cy + r * 0.28f, r * 0.16f, fill);
                    ring.setColor(0xCCFFFFFF);
                    ring.setStrokeWidth(r * 0.08f);
                    c.drawLine(cx - r * 0.04f, cy + r * 0.28f, cx - r * 0.04f, cy - r * 0.38f, ring);
                    c.drawLine(cx - r * 0.04f, cy - r * 0.38f, cx + r * 0.26f, cy - r * 0.26f, ring);
                }
            }
            if (!selected) return;
            fill.setColor(0x73000000);
            c.drawCircle(cx, cy, r, fill);
            ring.setColor(0xFFFFFFFF);
            ring.setStrokeWidth(V.dpf(1.5f));
            c.drawCircle(cx, cy, r - V.dpf(0.75f), ring);
            fill.setColor(0xFFFFFFFF);
            float s = r * 0.36f;
            if (playing) { // pause: two rounded bars
                float bw = s * 0.42f, gap = s * 0.38f, rr = bw * 0.35f;
                c.drawRoundRect(cx - gap / 2f - bw, cy - s, cx - gap / 2f, cy + s, rr, rr, fill);
                c.drawRoundRect(cx + gap / 2f, cy - s, cx + gap / 2f + bw, cy + s, rr, rr, fill);
            } else { // play
                tri.reset();
                tri.moveTo(cx - s * 0.7f, cy - s);
                tri.lineTo(cx + s, cy);
                tri.lineTo(cx - s * 0.7f, cy + s);
                tri.close();
                c.drawPath(tri, fill);
            }
        }
    }

    /** The dots: columns that rise from a baseline, left = bass, right = treble. Paused, one dot each. */
    static final class Dots extends View {
        static final int HEIGHT_DP = 15;
        private static final int MAX = 5;
        private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final boolean still;
        private final long t0 = SystemClock.uptimeMillis();
        private NowPlaying source;
        private boolean playing;
        private float[] shown = new float[0];
        private long lastFrame;
        /** 1 on Home; bigger in the screensaver. */
        private final float sc;

        Dots(Context c) { this(c, 1f); }

        Dots(Context c, float scale) {
            super(c);
            sc = scale;
            still = noAnimations(c);
        }

        void bind(NowPlaying src, NowPlaying.Track t) {
            source = src;
            playing = t != null && t.playing;
            invalidate();
        }

        @Override protected void onMeasure(int wSpec, int hSpec) {
            // takes the width its column gives it (the longer of the two text lines), never asks for more
            setMeasuredDimension(MeasureSpec.getMode(wSpec) == MeasureSpec.EXACTLY ? MeasureSpec.getSize(wSpec) : 0, V.dp(HEIGHT_DP * sc));
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), step = V.dpf(4.5f * sc), rad = V.dpf(1.15f * sc), gap = V.dpf(3.1f * sc);
            int n = Math.max(2, (int) ((w - 2 * rad) / step) + 1);
            if (shown.length != n) shown = new float[n];
            long now = SystemClock.uptimeMillis();
            float[] real = source != null ? source.levels : null;
            float t = (now - t0) / 1000f;
            boolean moving = false;
            for (int i = 0; i < n; i++) {
                float p = i / (float) (n - 1);
                float target;
                if (!playing) target = 0f;
                else if (real != null) target = real[Math.min(NowPlaying.BANDS - 1, Math.round(p * (NowPlaying.BANDS - 1)))];
                else target = still ? 0.35f : fake(p, t);
                float s = shown[i];
                s += (target - s) * (target > s ? 0.7f : 0.45f);
                if (Math.abs(target - s) > 0.01f) moving = true;
                shown[i] = s;
                int col = mix(0xFF7FD6F5, 0xFFA472FF, p);
                int k = 1 + Math.round((MAX - 1) * s);
                float x = rad + i * step;
                for (int j = 0; j < k; j++) {
                    dot.setColor(col);
                    dot.setAlpha(Math.round(255 * (1f - j * 0.15f)));
                    c.drawCircle(x, h - rad - V.dpf(0.5f * sc) - j * gap, rad, dot);
                }
            }
            if ((playing && !still) || moving) {
                long wait = Math.max(0, 33 - (now - lastFrame)); // about 30 frames a second, only while it moves
                lastFrame = now + wait;
                postInvalidateDelayed(wait);
            }
        }

        /** Made-up music when the real levels aren't available: a beat on the left, ripples across. */
        static float fake(float x, float t) {
            float bass = (float) Math.pow(Math.max(0, Math.sin(t * 9.1)), 2) * (1 - x) * (1 - x);
            float v = 0.25f + 0.55f * bass + 0.18f * (float) Math.sin(x * 11 + t * 13)
                    + 0.14f * (float) Math.sin(x * 23 - t * 17) + 0.1f * (float) Math.sin(x * 5 + t * 7);
            return Math.max(0.06f, Math.min(1f, v));
        }
    }

    /**
     * The screensaver's background while music plays: the cover's colours, blurred, with four soft lights in
     * those colours that swell and brighten with the music (bass, low mids, mids, treble) and drift slowly.
     * Cheap on purpose: a 12x7 copy of the cover stretched by the GPU, four gradient circles whose shaders are
     * made once per song, about 30 frames a second only while it plays. With animations off it stays still.
     */
    static final class Glow extends View {
        private static final int N = 4;
        private static final float[][] SPOT = {{0.20f, 0.30f}, {0.78f, 0.26f}, {0.58f, 0.82f}, {0.92f, 0.70f}};
        private static final int[][] BAND = {{0, 3}, {4, 8}, {9, 14}, {15, 20}};
        private final Paint bgPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final Paint[] light = new Paint[N];
        private final float[] shown = new float[N];
        private final android.graphics.Rect src = new android.graphics.Rect();
        private final android.graphics.RectF dst = new android.graphics.RectF();
        private final boolean still;
        private final long t0 = SystemClock.uptimeMillis();
        private Bitmap tiny, art;
        private int[] colours;
        private float base;
        private NowPlaying source;
        private boolean playing;
        private long lastFrame;

        Glow(Context c) {
            super(c);
            still = noAnimations(c);
            for (int i = 0; i < N; i++) light[i] = new Paint(Paint.ANTI_ALIAS_FLAG);
        }

        void bind(NowPlaying src, NowPlaying.Track t) {
            source = src;
            playing = t != null && t.playing;
            Bitmap a = t != null ? t.art : null;
            if (a != art) {
                art = a;
                tiny = null;
                colours = null;
                if (a != null) try { tiny = Bitmap.createScaledBitmap(a, 12, 7, true); } catch (Throwable ignored) {}
                if (tiny != null) colours = pickColours(tiny);
                base = 0; // shaders are made for the view's size in onDraw
            }
            invalidate();
        }

        /** The average colour of each quarter of the cover, made brighter and richer so it glows. */
        private static int[] pickColours(Bitmap b) {
            int[] out = new int[N];
            int w = b.getWidth(), h = b.getHeight();
            int[][] q = {{0, 0}, {1, 0}, {0, 1}, {1, 1}};
            for (int i = 0; i < N; i++) {
                long r = 0, g = 0, bl = 0;
                int n = 0;
                for (int y = q[i][1] * h / 2; y < (q[i][1] + 1) * h / 2; y++)
                    for (int x = q[i][0] * w / 2; x < (q[i][0] + 1) * w / 2; x++) {
                        int p = b.getPixel(x, y);
                        r += (p >> 16) & 255; g += (p >> 8) & 255; bl += p & 255; n++;
                    }
                int col = n == 0 ? 0xFF7FD6F5 : 0xFF000000 | ((int) (r / n) << 16) | ((int) (g / n) << 8) | (int) (bl / n);
                float[] hsv = new float[3];
                android.graphics.Color.colorToHSV(col, hsv);
                hsv[1] = Math.min(1f, hsv[1] * 1.35f + 0.08f);
                hsv[2] = Math.max(0.65f, Math.min(1f, hsv[2] * 1.4f));
                out[i] = android.graphics.Color.HSVToColor(hsv);
            }
            return out;
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            if (tiny != null) {
                src.set(0, 0, tiny.getWidth(), tiny.getHeight());
                // a little bigger than the screen so the stretched edges never show
                dst.set(-w * 0.06f, -h * 0.06f, w * 1.06f, h * 1.06f);
                c.drawBitmap(tiny, src, dst, bgPaint);
            }
            if (colours == null) return;
            float r0 = Math.max(w, h) * 0.42f;
            if (base != r0) {
                base = r0;
                for (int i = 0; i < N; i++)
                    light[i].setShader(new android.graphics.RadialGradient(0, 0, r0,
                            new int[] {colours[i], colours[i] & 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
            }
            long now = SystemClock.uptimeMillis();
            float t = (now - t0) / 1000f;
            float[] real = source != null ? source.levels : null;
            boolean moving = false;
            for (int i = 0; i < N; i++) {
                float target;
                if (!playing) target = 0f;
                else if (still) target = 0.4f;
                else if (real != null) {
                    float sum = 0;
                    for (int b = BAND[i][0]; b <= BAND[i][1]; b++) sum += real[Math.min(NowPlaying.BANDS - 1, b)];
                    target = sum / (BAND[i][1] - BAND[i][0] + 1);
                } else target = Dots.fake(i / (float) (N - 1), t);
                float s = shown[i];
                s += (target - s) * (target > s ? 0.45f : 0.12f); // swells fast, fades slowly: breathes, never flickers
                if (Math.abs(target - s) > 0.005f) moving = true;
                shown[i] = s;
                float dx = still ? 0 : (float) Math.sin(t * 0.11f + i * 1.7f) * 0.05f;
                float dy = still ? 0 : (float) Math.cos(t * 0.09f + i * 2.3f) * 0.05f;
                float scale = 0.7f + 0.55f * s;
                light[i].setAlpha(Math.round(255 * Math.min(1f, 0.28f + 0.62f * s)));
                c.save();
                c.translate((SPOT[i][0] + dx) * w, (SPOT[i][1] + dy) * h);
                c.scale(scale, scale);
                c.drawCircle(0, 0, r0, light[i]);
                c.restore();
            }
            if ((playing && !still) || moving) {
                long wait = Math.max(0, 33 - (now - lastFrame));
                lastFrame = now + wait;
                postInvalidateDelayed(wait);
            }
        }
    }

    static int mix(int a, int b, float p) {
        int r = Math.round(((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * p);
        int g = Math.round(((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * p);
        int bl = Math.round((a & 255) + ((b & 255) - (a & 255)) * p);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }
}
