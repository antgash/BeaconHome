package com.beacon.home;

import android.graphics.Color;

/**
 * The "Match theme" surface: solid, in a grayed version of the accent. Buttons and everything on Home are one step
 * lighter than the menu panels. The nine theme colors have hand-picked pairs (V.THEMES); any other accent (a Nuvio
 * profile's, or one from artwork) gets a pair in between those of the theme colors on either side of its hue.
 *
 * V.GLASS, ROW, MENU_ROW and MENU_PANEL hold BUTTON and PANEL while this surface is on. They stand for the color and are
 * only turned into it when something is drawn, so every surface follows the accent and its fades without a rebuild.
 */
final class Match {
    private Match() {}

    static final int BUTTON = 0xFF010204, PANEL = 0xFF010205;

    private static int forAccent;   // 0: nothing worked out yet
    private static int panel, button;

    static boolean is(int c) { return c == BUTTON || c == PANEL; }

    /** The real color for one of the two stand-ins; any other color comes back as it is. */
    static int real(int c) {
        if (!is(c)) return c;
        int a = V.accent() | 0xFF000000;
        if (a != forAccent) { work(a); forAccent = a; }
        return c == BUTTON ? button : panel;
    }

    private static void work(int accent) {
        for (String[] t : V.THEMES) if (Color.parseColor(t[3]) == accent) { panel = Color.parseColor(t[4]); button = Color.parseColor(t[5]); return; }
        panel = between(accent, 4);
        button = between(accent, 5);
    }

    /** Column 4 (panel) or 5 (button) of the themes, for an accent that isn't one of them. */
    private static int between(int accent, int column) {
        double[] a = lch(accent);
        double[] gray = lch(Color.parseColor(V.THEMES[0][column]));   // White: neutral
        String[] lo = null, hi = null;
        double below = 360, above = 360;
        for (int i = 1; i < V.THEMES.length; i++) {
            double h = lch(Color.parseColor(V.THEMES[i][3]))[2];
            double down = turn(a[2] - h), up = turn(h - a[2]);
            if (down < below) { below = down; lo = V.THEMES[i]; }
            if (up < above) { above = up; hi = V.THEMES[i]; }
        }
        double t = below + above == 0 ? 0 : below / (below + above);
        double[] x = lab(lch(Color.parseColor(lo[column]))), y = lab(lch(Color.parseColor(hi[column])));
        double[] g = lab(gray), out = new double[3];
        double k = Math.min(1, a[1] / 0.09);   // a grayish accent gives a grayish surface
        for (int i = 0; i < 3; i++) out[i] = g[i] + (x[i] + (y[i] - x[i]) * t - g[i]) * k;
        return rgb(out);
    }

    private static double turn(double deg) { return ((deg % 360) + 360) % 360; }

    // OKLab: even steps in it look even

    private static double[] lch(int c) {
        double r = linear(Color.red(c)), g = linear(Color.green(c)), b = linear(Color.blue(c));
        double l = Math.cbrt(.4122214708 * r + .5363325363 * g + .0514459929 * b);
        double m = Math.cbrt(.2119034982 * r + .6806995451 * g + .1073969566 * b);
        double s = Math.cbrt(.0883024619 * r + .2817188376 * g + .6299787005 * b);
        double x = 1.9779984951 * l - 2.428592205 * m + .4505937099 * s, y = .0259040371 * l + .7827717662 * m - .808675766 * s;
        return new double[] {.2104542553 * l + .793617785 * m - .0040720468 * s, Math.hypot(x, y), turn(Math.toDegrees(Math.atan2(y, x)))};
    }

    private static double[] lab(double[] lch) {
        double h = Math.toRadians(lch[2]);
        return new double[] {lch[0], lch[1] * Math.cos(h), lch[1] * Math.sin(h)};
    }

    private static int rgb(double[] o) {
        double l = o[0] + .3963377774 * o[1] + .2158037573 * o[2], m = o[0] - .1055613458 * o[1] - .0638541728 * o[2];
        double s = o[0] - .0894841775 * o[1] - 1.291485548 * o[2];
        l = l * l * l; m = m * m * m; s = s * s * s;
        return Color.rgb(gamma(4.0767416621 * l - 3.3077115913 * m + .2309699292 * s),
                gamma(-1.2684380046 * l + 2.6097574011 * m - .3413193965 * s),
                gamma(-.0041960863 * l - .7034186147 * m + 1.707614701 * s));
    }

    static double linear(int v) { double c = v / 255.0; return c <= .04045 ? c / 12.92 : Math.pow((c + .055) / 1.055, 2.4); }

    private static int gamma(double c) {
        c = Math.min(1, Math.max(0, c));
        return (int) Math.round(255 * (c <= .0031308 ? 12.92 * c : 1.055 * Math.pow(c, 1 / 2.4) - .055));
    }
}
