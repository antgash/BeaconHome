package com.beacon.home;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Small helpers shared by the whole launcher. Sizes are written in "design units" on a 1280x720 board. */
final class U {
    static float k = 1.5f;
    static int W = 1920, H = 1080;

    static final Handler MAIN = new Handler(Looper.getMainLooper());
    static final ExecutorService IO = Executors.newFixedThreadPool(3);
    /** Reads the installed apps for Home, one read at a time, so the dock never queues behind downloads in IO. */
    static final ExecutorService APPS = Executors.newSingleThreadExecutor();
    /** Reads another app's Home screen row, so it doesn't queue behind downloads in IO either. */
    static final ExecutorService ROWS = Executors.newSingleThreadExecutor();
    /** The small pictures on that row's tiles: tiny downloads, so several at once. */
    static final ExecutorService TILES = pool(5);
    /** Home's backdrop, so it never queues behind downloads in IO: two, so one slow picture doesn't hold up the next. */
    static final ExecutorService WALLS = pool(2);

    private static ExecutorService pool(int threads) {
        java.util.concurrent.ThreadPoolExecutor e = new java.util.concurrent.ThreadPoolExecutor(threads, threads, 10,
                java.util.concurrent.TimeUnit.SECONDS, new java.util.concurrent.LinkedBlockingQueue<>());
        e.allowCoreThreadTimeOut(true);   // no threads kept around when idle
        return e;
    }

    static final Typeface THIN = Typeface.create("sans-serif-thin", Typeface.NORMAL);
    static final Typeface LIGHT = Typeface.create("sans-serif-light", Typeface.NORMAL);
    static final Typeface REG = Typeface.create("sans-serif", Typeface.NORMAL);
    static final Typeface MED = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    static final Typeface BOLD = Typeface.create("sans-serif", Typeface.BOLD);
    static final Typeface COND = Typeface.create("sans-serif-condensed", Typeface.BOLD);

    // Preference keys
    static final String P_MODE = "mode";               // "scenes" | "nuvio"
    static final String P_SCENE_SECS = "scene_secs";
    static final String P_SCENES_OFF = "scenes_off";   // comma separated ids that are switched off
    static final String P_START_MARS = "start_mars";
    static final String P_LIFT = "lift_astronaut";
    static final String P_AMBIENT_MIN = "ambient_min";
    static final String P_HERO_SECS = "hero_secs";
    static final String P_NAME = "name";
    static final String P_GREET = "greet";
    static final String P_GLASS = "glass";
    static final String P_SOUND = "scene_sound";
    /** Reduced memory mode (System menu, off by default): lighter on pictures, motion and background checks. */
    static final String P_LOW_MEM = "low_mem";
    /** Weather in Celsius instead of Fahrenheit (per TV, like the rest of the weather settings). */
    static final String P_WX_CELSIUS = "wx_celsius";

    static boolean celsius(SharedPreferences p) { return p.getBoolean(P_WX_CELSIUS, false); }

    static final String MODE_SCENES = "scenes";
    static final String MODE_NUVIO = "nuvio";

    /** The official Nuvio app: the default for "Nuvio app" in the beacon menu's System page. */
    static final String NUVIO = "com.nuvio.tv";
    /** antgash/NuvioTVbeacon: official Nuvio plus the launcher profile provider, installed next to it. */
    static final String NUVIO_BEACON = "com.nuvio.tv.beacon";
    /** antgash/NuvioBeacon-IPTV: Nuvio + IPTV with the same launcher integration, installed next to both. */
    static final String NUVIO_BEACON_IPTV = "com.nuvio.tv.beacon.iptv";

    /** True for the Nuvio builds made for beacon (profiles, Continue watching actions, collections, badges). */
    static boolean beaconBuild(String pkg) { return NUVIO_BEACON.equals(pkg) || NUVIO_BEACON_IPTV.equals(pkg); }

    /** The beacon-made Nuvio to talk to: the chosen Nuvio app when it is one, else Nuvio Beacon. */
    static String beaconApp() { String p = nuvioPkg; return beaconBuild(p) ? p : NUVIO_BEACON; }
    static final String P_NUVIO_PKG = "nuvio_pkg";
    private static volatile String nuvioPkg = NUVIO;

    /** The Nuvio app beacon is set to use (the last value read from settings). */
    static String nuvio() { return nuvioPkg; }

    /** Re-reads the chosen Nuvio app from settings. */
    static String nuvio(Context c) {
        String p = prefs(c).getString(P_NUVIO_PKG, NUVIO);
        nuvioPkg = (p == null || p.isEmpty()) ? NUVIO : p;
        return nuvioPkg;
    }

    static void setNuvio(Context c, String pkg) {
        prefs(c).edit().putString(P_NUVIO_PKG, pkg).apply();
        nuvioPkg = pkg;
    }

    private U() {}

    static void init(Activity a) {
        DisplayMetrics dm = new DisplayMetrics();
        a.getWindowManager().getDefaultDisplay().getRealMetrics(dm);
        W = Math.max(dm.widthPixels, dm.heightPixels);
        H = Math.min(dm.widthPixels, dm.heightPixels);
        k = W / 1280f;
        nuvio(a);
    }

    static int s(float v) { return Math.round(v * k); }
    static float f(float v) { return v * k; }

    /** beacon's settings. Personal ones follow the active Nuvio profile (see {@link ProfilePrefs}). */
    static SharedPreferences prefs(Context c) {
        return ProfilePrefs.get(c);
    }

    static String mode(Context c) { return MODE_NUVIO; }

    static boolean lowMem(Context c) { return prefs(c).getBoolean(P_LOW_MEM, false); }

    static TextView text(Context c, String s, float size, int color, Typeface tf) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, f(size));
        t.setTextColor(color);
        int w = tf == THIN || tf == LIGHT ? 300 : tf == MED ? 600 : tf == BOLD ? 800 : tf == COND ? 700 : 450;
        t.setTypeface(V.font(c, w));
        t.setIncludeFontPadding(false);
        return t;
    }

    static int alpha(int color, float a) {
        return Color.argb(Math.round(Math.max(0, Math.min(1, a)) * 255), Color.red(color), Color.green(color), Color.blue(color));
    }

    static int mix(int a, int b, float t) {
        return Color.argb(
                Math.round(Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * t),
                Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }

    static GradientDrawable round(int color, float radiusUnits) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(f(radiusUnits));
        return g;
    }

    static GradientDrawable ring(int fill, int stroke, float strokeUnits, float radiusUnits) {
        GradientDrawable g = round(fill, radiusUnits);
        g.setStroke(Math.max(1, s(strokeUnits)), stroke);
        return g;
    }

    static FrameLayout.LayoutParams flp(int w, int h, int gravity) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(w, h);
        p.gravity = gravity;
        return p;
    }

    static FrameLayout.LayoutParams flp(int w, int h, int gravity, float l, float t, float r, float b) {
        FrameLayout.LayoutParams p = flp(w, h, gravity);
        p.setMargins(s(l), s(t), s(r), s(b));
        return p;
    }

    static LinearLayout.LayoutParams llp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    static LinearLayout.LayoutParams llp(int w, int h, float l, float t, float r, float b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(s(l), s(t), s(r), s(b));
        return p;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static final int WRAP = FrameLayout.LayoutParams.WRAP_CONTENT;
    static final int MATCH = FrameLayout.LayoutParams.MATCH_PARENT;

    static void gone(View v, boolean gone) { if (v != null) v.setVisibility(gone ? View.GONE : View.VISIBLE); }

    static String greeting(Context c, int hour) {
        if (hour < 5) return L.s(c, R.string.greet_night);
        if (hour < 12) return L.s(c, R.string.greet_morning);
        if (hour < 17) return L.s(c, R.string.greet_afternoon);
        return L.s(c, R.string.greet_evening);
    }
}
