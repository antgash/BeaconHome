package com.beacon.home;

import android.graphics.Bitmap;

import java.nio.charset.StandardCharsets;

/**
 * Minimal QR code encoder (byte mode, error correction L, versions 1-6, up to ~130 bytes), enough for a short
 * URL. After Project Nayuki's QR Code generator (MIT). No library needed.
 */
final class Qr {
    private static final int[] ECC_PER_BLOCK = {-1, 7, 10, 15, 20, 26, 18};
    private static final int[] NUM_BLOCKS = {-1, 1, 1, 1, 1, 1, 2};

    private final int size;
    private final boolean[][] mod, fn;

    private Qr(int ver) {
        size = ver * 4 + 17;
        mod = new boolean[size][size];
        fn = new boolean[size][size];
    }

    /** Encodes the text, or returns null if it is too long. */
    static boolean[][] encode(String text) {
        byte[] data = text.getBytes(StandardCharsets.UTF_8);
        int ver = 1;
        for (; ver <= 6; ver++) if (4 + 8 + data.length * 8 <= dataCodewords(ver) * 8) break;
        if (ver > 6) return null;
        int cap = dataCodewords(ver) * 8;
        BitBuf bb = new BitBuf(cap);
        bb.add(4, 4);
        bb.add(data.length, 8);
        for (byte b : data) bb.add(b & 0xff, 8);
        bb.add(0, Math.min(4, cap - bb.len));
        bb.add(0, (8 - bb.len % 8) % 8);
        for (int pad = 0xEC; bb.len < cap; pad ^= 0xEC ^ 0x11) bb.add(pad, 8);
        byte[] cw = new byte[bb.len / 8];
        for (int i = 0; i < bb.len; i++) if (bb.get(i)) cw[i >>> 3] |= 1 << (7 - (i & 7));

        Qr q = new Qr(ver);
        q.drawFunctions(ver);
        q.drawCodewords(q.interleave(ver, cw));
        int best = 0;
        long bestPen = Long.MAX_VALUE;
        for (int m = 0; m < 8; m++) {
            q.applyMask(m);
            q.drawFormat(m);
            long p = q.penalty();
            if (p < bestPen) { bestPen = p; best = m; }
            q.applyMask(m);   // undo (xor)
        }
        q.applyMask(best);
        q.drawFormat(best);
        return q.mod;
    }

    /** The code as a black-on-white bitmap with a 4-module quiet zone. */
    static Bitmap bitmap(String text, int px) {
        boolean[][] m = encode(text);
        if (m == null) return null;
        int n = m.length, total = n + 8, scale = Math.max(1, px / total);
        Bitmap b = Bitmap.createBitmap(total * scale, total * scale, Bitmap.Config.RGB_565);
        b.eraseColor(0xFFFFFFFF);
        int[] row = new int[scale];
        java.util.Arrays.fill(row, 0xFF000000);
        for (int y = 0; y < n; y++)
            for (int x = 0; x < n; x++)
                if (m[y][x]) for (int k = 0; k < scale; k++) b.setPixels(row, 0, scale, (x + 4) * scale, (y + 4) * scale + k, scale, 1);
        return b;
    }

    // ---------------------------------------------------------------- layout

    private static int rawModules(int ver) {
        int r = (16 * ver + 128) * ver + 64;
        if (ver >= 2) {
            int na = ver / 7 + 2;
            r -= (25 * na - 10) * na - 55;
        }
        return r;
    }

    private static int dataCodewords(int ver) { return rawModules(ver) / 8 - ECC_PER_BLOCK[ver] * NUM_BLOCKS[ver]; }

    private void set(int x, int y, boolean dark) { mod[y][x] = dark; fn[y][x] = true; }

    private void drawFunctions(int ver) {
        for (int i = 0; i < size; i++) { set(6, i, i % 2 == 0); set(i, 6, i % 2 == 0); }
        finder(3, 3);
        finder(size - 4, 3);
        finder(3, size - 4);
        if (ver >= 2) {
            int p = ver * 4 + 10;          // versions 2-6 have one alignment pattern
            for (int dy = -2; dy <= 2; dy++)
                for (int dx = -2; dx <= 2; dx++) set(p + dx, p + dy, Math.max(Math.abs(dx), Math.abs(dy)) != 1);
        }
        drawFormat(0);
    }

    private void finder(int x, int y) {
        for (int dy = -4; dy <= 4; dy++)
            for (int dx = -4; dx <= 4; dx++) {
                int d = Math.max(Math.abs(dx), Math.abs(dy)), xx = x + dx, yy = y + dy;
                if (xx >= 0 && xx < size && yy >= 0 && yy < size) set(xx, yy, d != 2 && d != 4);
            }
    }

    private void drawFormat(int mask) {
        int data = 1 << 3 | mask;   // ECC level L = 01
        int rem = data;
        for (int i = 0; i < 10; i++) rem = (rem << 1) ^ ((rem >>> 9) * 0x537);
        int bits = (data << 10 | rem) ^ 0x5412;
        for (int i = 0; i <= 5; i++) set(8, i, bit(bits, i));
        set(8, 7, bit(bits, 6));
        set(8, 8, bit(bits, 7));
        set(7, 8, bit(bits, 8));
        for (int i = 9; i < 15; i++) set(14 - i, 8, bit(bits, i));
        for (int i = 0; i < 8; i++) set(size - 1 - i, 8, bit(bits, i));
        for (int i = 8; i < 15; i++) set(8, size - 15 + i, bit(bits, i));
        set(8, size - 8, true);
    }

    private static boolean bit(int x, int i) { return ((x >>> i) & 1) != 0; }

    private byte[] interleave(int ver, byte[] data) {
        int nb = NUM_BLOCKS[ver], ecl = ECC_PER_BLOCK[ver], raw = rawModules(ver) / 8;
        int nShort = nb - raw % nb, shortLen = raw / nb;
        byte[][] blocks = new byte[nb][];
        byte[] div = rsDivisor(ecl);
        for (int i = 0, k = 0; i < nb; i++) {
            int len = shortLen - ecl + (i < nShort ? 0 : 1);
            byte[] dat = java.util.Arrays.copyOfRange(data, k, k + len);
            k += len;
            byte[] ecc = rsRemainder(dat, div);
            byte[] b = new byte[shortLen + 1];
            System.arraycopy(dat, 0, b, 0, len);
            System.arraycopy(ecc, 0, b, shortLen + 1 - ecl, ecl);
            blocks[i] = b;
        }
        byte[] out = new byte[raw];
        int o = 0;
        for (int i = 0; i < blocks[0].length; i++)
            for (int j = 0; j < nb; j++)
                if (i != shortLen - ecl || j >= nShort) out[o++] = blocks[j][i];
        return out;
    }

    private void drawCodewords(byte[] data) {
        int i = 0;
        for (int right = size - 1; right >= 1; right -= 2) {
            if (right == 6) right = 5;
            for (int v = 0; v < size; v++)
                for (int j = 0; j < 2; j++) {
                    int x = right - j;
                    boolean up = ((right + 1) & 2) == 0;
                    int y = up ? size - 1 - v : v;
                    if (!fn[y][x] && i < data.length * 8) {
                        mod[y][x] = bit(data[i >>> 3], 7 - (i & 7));
                        i++;
                    }
                }
        }
    }

    private void applyMask(int m) {
        for (int y = 0; y < size; y++)
            for (int x = 0; x < size; x++) {
                boolean inv;
                switch (m) {
                    case 0: inv = (x + y) % 2 == 0; break;
                    case 1: inv = y % 2 == 0; break;
                    case 2: inv = x % 3 == 0; break;
                    case 3: inv = (x + y) % 3 == 0; break;
                    case 4: inv = (x / 3 + y / 2) % 2 == 0; break;
                    case 5: inv = x * y % 2 + x * y % 3 == 0; break;
                    case 6: inv = (x * y % 2 + x * y % 3) % 2 == 0; break;
                    default: inv = ((x + y) % 2 + x * y % 3) % 2 == 0; break;
                }
                if (!fn[y][x] && inv) mod[y][x] = !mod[y][x];
            }
    }

    /** Runs, 2x2 boxes and dark balance (the finder-lookalike rule is left out; any mask is still valid). */
    private long penalty() {
        long p = 0;
        int dark = 0;
        for (int a = 0; a < size; a++) {
            int runH = 1, runV = 1;
            for (int b = 0; b < size; b++) {
                if (mod[a][b]) dark++;
                if (b > 0) {
                    if (mod[a][b] == mod[a][b - 1]) { if (++runH == 5) p += 3; else if (runH > 5) p++; } else runH = 1;
                    if (mod[b][a] == mod[b - 1][a]) { if (++runV == 5) p += 3; else if (runV > 5) p++; } else runV = 1;
                }
                if (a > 0 && b > 0) {
                    boolean c = mod[a][b];
                    if (c == mod[a - 1][b] && c == mod[a][b - 1] && c == mod[a - 1][b - 1]) p += 3;
                }
            }
        }
        int total = size * size;
        int k = (Math.abs(dark * 20 - total * 10) + total - 1) / total - 1;
        return p + Math.max(0, k) * 10L;
    }

    // ---------------------------------------------------------------- Reed-Solomon

    private static byte[] rsDivisor(int deg) {
        byte[] r = new byte[deg];
        r[deg - 1] = 1;
        int root = 1;
        for (int i = 0; i < deg; i++) {
            for (int j = 0; j < deg; j++) {
                r[j] = (byte) mul(r[j] & 0xff, root);
                if (j + 1 < deg) r[j] ^= r[j + 1];
            }
            root = mul(root, 0x02);
        }
        return r;
    }

    private static byte[] rsRemainder(byte[] data, byte[] div) {
        byte[] r = new byte[div.length];
        for (byte b : data) {
            int f = (b ^ r[0]) & 0xff;
            System.arraycopy(r, 1, r, 0, r.length - 1);
            r[r.length - 1] = 0;
            for (int i = 0; i < r.length; i++) r[i] ^= mul(div[i] & 0xff, f);
        }
        return r;
    }

    private static int mul(int x, int y) {
        int z = 0;
        for (int i = 7; i >= 0; i--) {
            z = (z << 1) ^ ((z >>> 7) * 0x11D);
            z ^= ((y >>> i) & 1) * x;
        }
        return z & 0xff;
    }

    private static final class BitBuf {
        final boolean[] b;
        int len;
        BitBuf(int cap) { b = new boolean[cap]; }
        void add(int val, int n) { for (int i = n - 1; i >= 0; i--) b[len++] = ((val >>> i) & 1) != 0; }
        boolean get(int i) { return b[i]; }
    }
}
