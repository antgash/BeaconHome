package com.beacon.home;

import android.graphics.Bitmap;

/**
 * Keeps white title logos readable. Painting a logo one flat white leaves only its outline, which is fine for plain
 * lettering but turns letters sitting on a solid block (X-Men '97) into a white blob. For those, the logo's own light
 * and dark is moved into its transparency: the letters stay solid and what's behind them turns see-through, so one flat
 * colour over the top, white or dark, still shows the letters.
 *
 * A logo that reads well as a whole can still have one block in it (the 90 in 90 Day Fiancé). Then only that piece is
 * shaded and the rest stays flat.
 */
final class LogoShade {
    private LogoShade() {}

    /** Logos are measured at about the size they're shown, so fine texture that can't be seen doesn't count. */
    private static final int BOX_W = 440, BOX_H = 68;
    /** Brightness step between neighbouring pixels that counts as an edge. */
    private static final int STEP = 60;
    /** Edges hidden by flat white, compared with the length of the outline, from which a logo counts as a blob. */
    private static final float HIDDEN = 0.8f;
    /** The same for one separate piece of a logo, and how much of the logo's height it must have to be looked at. */
    private static final float PIECE_HIDDEN = 1f, PIECE_H = 0.35f;
    /** How much lighter the rim must be than the rest for the letters to count as the dark part. */
    private static final int RIM = 12;
    /** Share of a light-rimmed logo that must be light and away from the rim for that to be the letters instead. */
    private static final float INSIDE = 0.12f;
    /** How solid the parts behind the letters stay. */
    private static final float FLOOR = 0.18f;

    /** The logo itself when it reads well in flat white, or a copy with its blobs shaded. */
    static Bitmap apply(Bitmap b) {
        int w = b.getWidth(), h = b.getHeight();
        float k = Math.min(1f, Math.min(BOX_W / (float) w, BOX_H / (float) h));
        int sw = Math.max(1, Math.round(w * k)), sh = Math.max(1, Math.round(h * k));
        Bitmap s = Bitmap.createScaledBitmap(b, sw, sh, true);
        int[] small = new int[sw * sh];
        s.getPixels(small, 0, sw, 0, 0, sw, sh);
        if (s != b) s.recycle();
        int[] px = new int[w * h];
        b.getPixels(px, 0, w, 0, 0, w, h);
        return shadeBlobs(px, w, h, small, sw, sh) ? Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888) : b;
    }

    /** Shades px where flat white would hide the letters, judged on the small copy. False if nothing needed it. */
    static boolean shadeBlobs(int[] px, int w, int h, int[] small, int sw, int sh) {
        if (hidden(small, sw, sh) >= HIDDEN) {
            shade(px, null, darkLetters(small, sw, sh));
            return true;
        }
        int[] piece = new int[sw * sh];   // 0 = not looked at yet, else the number of the separate piece it's part of
        int[] queue = new int[sw * sh];
        boolean any = false;
        for (int i = 0, id = 0; i < small.length; i++) {
            if (piece[i] != 0 || !solid(small[i])) continue;
            int n = fill(small, piece, queue, i, ++id, sw, sh, 0, 255);
            int top = sh, bottom = -1;
            for (int q = 0; q < n; q++) {
                top = Math.min(top, queue[q] / sw);
                bottom = Math.max(bottom, queue[q] / sw);
            }
            if (bottom - top + 1 < sh * PIECE_H) continue;
            int[] only = new int[small.length];
            for (int q = 0; q < n; q++) only[queue[q]] = small[queue[q]];
            if (hidden(only, sw, sh) < PIECE_HIDDEN) continue;
            shade(px, near(only, w, h, sw, sh), darkLetters(only, sw, sh));
            any = true;
        }
        return any;
    }

    /** Which full size pixels belong to the piece, with its soft edge. */
    private static boolean[] near(int[] only, int w, int h, int sw, int sh) {
        boolean[] in = new boolean[w * h];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int cx = x * sw / w, cy = y * sh / h;
            for (int ny = Math.max(0, cy - 1); ny <= Math.min(sh - 1, cy + 1); ny++)
                for (int nx = Math.max(0, cx - 1); nx <= Math.min(sw - 1, cx + 1); nx++)
                    if (only[ny * sw + nx] != 0) in[y * w + x] = true;
        }
        return in;
    }

    /** Marks the solid pixels joined to start whose brightness is from..to; returns how many, listed in queue. */
    private static int fill(int[] px, int[] mark, int[] queue, int start, int id, int w, int h, int from, int to) {
        int n = 0;
        queue[n++] = start;
        mark[start] = id;
        for (int q = 0; q < n; q++) {
            int x = queue[q] % w, y = queue[q] / w;
            for (int d = 0; d < 4; d++) {
                int nx = x + (d == 0 ? 1 : d == 1 ? -1 : 0), ny = y + (d == 2 ? 1 : d == 3 ? -1 : 0);
                if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue;
                int at = ny * w + nx;
                if (mark[at] != 0 || !solid(px[at]) || luma(px[at]) < from || luma(px[at]) > to) continue;
                mark[at] = id;
                queue[n++] = at;
            }
        }
        return n;
    }

    /** Brightness edges inside the logo, as a share of its outline. */
    static float hidden(int[] px, int w, int h) {
        int inner = 0, outline = 0;
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int p = px[y * w + x];
            for (int d = 0; d < 2; d++) {
                if (d == 0 ? x + 1 >= w : y + 1 >= h) continue;
                int q = px[d == 0 ? y * w + x + 1 : (y + 1) * w + x];
                boolean a = solid(p), b = solid(q);
                if (a != b) outline++;
                else if (a && Math.abs(luma(p) - luma(q)) > STEP) inner++;
            }
        }
        return inner / (float) Math.max(1, outline);
    }

    /**
     * Whether the letters are darker than what's around them: the logo's rim, which belongs to the block, is lighter.
     * Not when the light rim is only a frame, with light letters on a darker block inside it.
     */
    static boolean darkLetters(int[] px, int w, int h) {
        long rim = 0, rest = 0;
        int rims = 0, rests = 0;
        boolean[] edge = new boolean[px.length];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int i = y * w + x, p = px[i];
            if (!solid(p)) continue;
            edge[i] = x < 2 || y < 2 || x >= w - 2 || y >= h - 2 || !solid(px[i - 2]) || !solid(px[i + 2])
                    || !solid(px[i - 2 * w]) || !solid(px[i + 2 * w]);
            if (edge[i]) { rim += luma(p); rims++; } else { rest += luma(p); rests++; }
        }
        if (rims == 0 || rests == 0 || rim / rims <= rest / rests + RIM) return false;
        // Light parts joined to the rim are the frame; light parts that aren't are letters.
        int light = (int) ((rim / rims + darkest(px)) / 2);
        int[] mark = new int[px.length], queue = new int[px.length];
        for (int i = 0; i < px.length; i++)
            if (edge[i] && mark[i] == 0 && luma(px[i]) >= light) fill(px, mark, queue, i, 1, w, h, light, 255);
        int inside = 0;
        for (int i = 0; i < px.length; i++) if (solid(px[i]) && mark[i] == 0 && luma(px[i]) >= light) inside++;
        return inside < INSIDE * (rims + rests);
    }

    /** The brightness of the logo's dark parts. */
    private static int darkest(int[] px) {
        int[] count = new int[256];
        int n = 0;
        for (int p : px) if (solid(p)) { count[luma(p)]++; n++; }
        return level(count, n / 10);
    }

    /** Moves the brightness of the pixels in the piece (null = all) into their transparency, letters fully solid. */
    static void shade(int[] px, boolean[] in, boolean darkLetters) {
        int[] count = new int[256];
        int n = 0;
        for (int i = 0; i < px.length; i++) if ((in == null || in[i]) && solid(px[i])) { count[luma(px[i])]++; n++; }
        if (n == 0) return;
        int lo = level(count, n / 10), hi = level(count, n - 1 - n / 10);
        if (hi <= lo) return;
        for (int i = 0; i < px.length; i++) {
            if (in != null && !in[i]) continue;
            float t = Math.max(0f, Math.min(1f, (luma(px[i]) - lo) / (float) (hi - lo)));
            if (darkLetters) t = 1 - t;
            t = t * t * (3 - 2 * t);
            px[i] = (Math.round((px[i] >>> 24) * (FLOOR + (1 - FLOOR) * t)) << 24) | 0xFFFFFF;
        }
    }

    /** The brightness of the nth darkest pixel. */
    private static int level(int[] count, int nth) {
        int seen = 0;
        for (int v = 0; v < 256; v++) { seen += count[v]; if (seen > nth) return v; }
        return 255;
    }

    private static boolean solid(int p) { return (p >>> 24) > 204; }

    private static int luma(int p) { return (299 * ((p >> 16) & 255) + 587 * ((p >> 8) & 255) + 114 * (p & 255)) / 1000; }
}
