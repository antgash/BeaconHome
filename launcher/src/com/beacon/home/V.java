package com.beacon.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.HashMap;
import java.util.Map;

/**
 * Design tokens and building blocks in the style of Veil (github.com/trbrnt/Veil): calm dark base,
 * artwork-led accent, Manrope type, glass pills that glow in the accent, or fill with it, when focused.
 * Sizes are in Veil's dp: the UI is drawn for 1920x1080 at 2 px per dp.
 */
final class V {
    private V() {}

    static int BG = 0xFF15171C;
    static final int TEXT = 0xFFF4F5F7;
    static final int INK = 0xFF111318;
    // Pill and button surfaces. They all have the soft raised edge (Edge). "Frosted glass" is a light veil; "Smoke" is a
    // see-through dark grey-blue and "Match theme" a solid grayed version of the accent (Match). The see-through ones blur Home's backdrop. loadTheme() picks one from the "surface" setting.
    static int surface;   // 0 frosted glass, 1 smoke, 2 match theme (was Slate before Dec 29 2026)
    static int GLASS = 0x14FFFFFF;
    static int GLASS_STRONG = 0x1FFFFFFF;
    /** Home row pills (Continue watching, Pill dock): in Frosted glass and Smoke a little more than the stronger surface
     *  (17% white, 57% smoke) so they stay readable over bright art; Match theme is solid everywhere. */
    static int ROW = 0x2BFFFFFF;
    /** Buttons and rows on a menu panel. Frosted glass and Smoke: no fill, so they are the panel's own glass and only the raised
     *  edge sets them apart. Match theme: solid, a step lighter than the panel. */
    static int MENU_ROW = 0;
    /** A menu panel where there's no backdrop to blur (other screens, or no picture yet); see panel(). */
    static int MENU_PANEL = 0xFA2A2C31;
    /** The part of the screen (left, top, right, bottom as fractions) the next panel looks at to shade itself over a bright picture. */
    private static float[] panelArea = {0.04f, 0.03f, 0.38f, 0.74f};

    /** Theme colors: id, name, background, accent, then the grayed pair for the Match theme surface: menu panel, button. White has to stay first (see Match). */
    static final String[][] THEMES = {
            {"white", "White", "#121212", "#F4F5F7", "#505153", "#5F6063"},
            {"red", "Red", "#1C1212", "#FF5E63", "#6C3736", "#7F4544"},
            {"orange", "Orange", "#1B1411", "#FF8A35", "#744A2F", "#86583C"},
            {"gold", "Gold", "#17140E", "#F0BC12", "#675830", "#78673D"},
            {"green", "Green", "#101812", "#4BD76D", "#36543A", "#436448"},
            {"teal", "Teal", "#0E1819", "#2AD7D7", "#275454", "#346464"},
            {"blue", "Blue", "#0F1720", "#70A6F5", "#374861", "#445773"},
            {"purple", "Purple", "#17131F", "#B27DFF", "#4E3E69", "#5D4C7B"},
            {"pink", "Pink", "#1D1217", "#F85AB0", "#6D3C54", "#7F4A64"},
    };
    /** The themes before Dec 29 2026 and the color each became (settings keep the old name until a new one is picked). */
    private static final String[][] OLD_THEMES = {{"ember", "orange"}, {"veil", "green"}, {"aurora", "teal"}, {"haze", "purple"},
            {"glacier", "blue"}, {"bloom", "pink"}, {"mono", "white"}, {"gilded", "gold"}};

    /** The chosen theme color's id. */
    static String themeId(Context c) {
        String id = U.prefs(c).getString("theme", "orange");
        for (String[] o : OLD_THEMES) if (o[0].equals(id)) return o[1];
        for (String[] t : THEMES) if (t[0].equals(id)) return id;
        return "orange";
    }

    static int themeAccent = 0xFFFF8A35;
    /** Accent picked from the current artwork (null = theme accent). */
    static Integer artAccent;

    static int accent() { return artAccent != null ? artAccent : themeAccent; }

    /** Where the accent colour comes from: "nuvio" (the active Nuvio profile), "artwork" or "choose" (a theme). */
    static String themeMode(Context c) {
        android.content.SharedPreferences p = U.prefs(c);
        String m = p.getString("theme_mode", null);
        if (m != null) return m;
        return p.getBoolean("art_colours", true) ? "artwork" : "choose"; // from before this setting existed
    }

    static boolean artTint(Context c) { return "artwork".equals(themeMode(c)); }

    /** Focus style: true = accent ring + glow, false = filled (with the accent, or white: whiteFill), dark text on it. */
    static boolean glowFocus = true;

    private static boolean whiteFill;

    /** The "Focus style" setting: 0 glow, 1 theme fill, 2 white fill. */
    static int focusStyle(Context c) {
        int old = U.prefs(c).getBoolean("focus_glow", true) ? 0 : 1;   // from when it was only Glow or Fill
        return Math.max(0, Math.min(2, U.prefs(c).getInt("focus_style", old)));
    }

    static void loadTheme(Context c) {
        int focus = focusStyle(c);
        glowFocus = focus == 0;
        whiteFill = focus == 2;
        surface = U.prefs(c).getInt("surface", 0);
        if (surface == 1) { GLASS = 0x8129303D; GLASS_STRONG = 0x8B313847; }          // smoke
        else if (surface == 2) { GLASS = GLASS_STRONG = Match.BUTTON; }     // match theme: solid
        else { GLASS = 0x14FFFFFF; GLASS_STRONG = 0x1FFFFFFF; }
        MENU_ROW = surface == 2 ? Match.BUTTON : 0;      // one step lighter than its panel
        ROW = surface == 1 ? 0x92313947 : surface == 2 ? GLASS : 0x2BFFFFFF;
        String id = themeId(c);
        for (String[] t : THEMES) if (t[0].equals(id)) { BG = Color.parseColor(t[2]); themeAccent = Color.parseColor(t[3]); break; }
        if ("nuvio".equals(themeMode(c))) { // follow the active Nuvio profile's colour (remembered from the last time it was read)
            int n = U.prefs(c).getInt("last_nuvio_accent", 0);
            if (n != 0) themeAccent = n | 0xFF000000; // exactly the colour Nuvio highlights with
        }
        // Menu panels are the surface itself (see panel()); these are their solid stand-ins.
        if (surface == 1) MENU_PANEL = 0xFF23272F;
        else if (surface == 2) MENU_PANEL = Match.PANEL;
        else MENU_PANEL = U.mix(BG, 0xFFFFFFFF, 0.10f);
        Ui.accent = accent(); // the shared UI helpers (bars, outlines, cards) start from the same colour
    }

    static float scale = 1f;

    static void init(Context c) {
        int w = Math.max(c.getResources().getDisplayMetrics().widthPixels, c.getResources().getDisplayMetrics().heightPixels);
        scale = w / 960f; // 960 dp across the screen, like Veil
        loadTheme(c);
    }

    static int dp(float v) { return Math.round(v * scale); }
    static float dpf(float v) { return v * scale; }

    // ------------------------------------------------------------------ Manrope

    private static final Map<Integer, Typeface> fonts = new HashMap<>();

    static Typeface font(Context c, int weight) {
        Typeface t = fonts.get(weight);
        if (t != null) return t;
        try {
            t = new Typeface.Builder(c.getAssets(), "manrope.ttf")
                    .setFontVariationSettings("'wght' " + weight)
                    .setWeight(weight)
                    .build();
        } catch (Throwable e) {
            t = Typeface.create("sans-serif", weight >= 600 ? Typeface.BOLD : Typeface.NORMAL);
        }
        fonts.put(weight, t);
        return t;
    }

    static TextView text(Context c, String s, float sp, int weight, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, dpf(sp));
        t.setTypeface(font(c, weight));
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        return t;
    }

    static TextView caps(Context c, String s, float sp, int color) {
        TextView t = text(c, s, sp, 700, color);
        t.setLetterSpacing(0.14f);
        t.setAllCaps(true);
        return t;
    }

    static GradientDrawable shape(int fill, float radiusDp, int stroke) {
        if (Match.is(fill) && stroke == 0) return new Edge.Raised(fill, dpf(radiusDp), false);   // follows the accent
        fill = Match.real(fill);
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dpf(radiusDp));
        if (stroke != 0) g.setStroke(Math.max(1, dp(1)), stroke);
        return g;
    }

    /** What the selected item is filled with, under dark text: white, or the accent. */
    static int fill() { return whiteFill ? TEXT : lightAccent(); }

    /** Exactly the accent, unless that's a deep color dark text wouldn't show on. */
    private static int lightAccent() {
        int a = accent() | 0xFF000000;
        if (a != fillFor) {
            int f = a;
            for (int i = 1; i < 20 && light(f) < 0.29; i++) f = U.mix(a, 0xFFFFFFFF, i * 0.05f);
            fillFor = a;
            fill = f;
        }
        return fill;
    }
    private static int fillFor, fill;

    /** The accent for icons, rings and progress on a surface: a deep purple or blue is lightened on Match theme, where it would sink into its own gray. */
    static int mark() { return surface == 2 ? lightAccent() : accent(); }

    private static double light(int c) {
        return .2126 * Match.linear(Color.red(c)) + .7152 * Match.linear(Color.green(c)) + .0722 * Match.linear(Color.blue(c));
    }

    /** The selected item in the fill focus styles: solid, white or in the accent as it is at draw time. */
    static final class Fill extends GradientDrawable {
        private final float r;
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF rect = new android.graphics.RectF();
        Fill(float radiusDp) { r = dpf(radiusDp); setColor(TEXT); setCornerRadius(r); }   // for its outline
        @Override public void draw(android.graphics.Canvas c) {
            p.setColor(fill());
            rect.set(getBounds());
            float k = Math.min(r, Math.min(rect.width(), rect.height()) / 2f);
            c.drawRoundRect(rect, k, k, p);
            Edge.draw(c, getBounds(), r, true);   // as raised as the items around it
        }
    }

    /** What a selected button is filled with where there's no glow version: the same as other selected items with the fill focus styles, white with Glow. Dark text goes on both. */
    static GradientDrawable selected(float radiusDp) { return glowFocus ? shape(TEXT, radiusDp, 0) : new Fill(radiusDp); }

    /** A color to pick: the plain circle, with a ring around it (and a gap, so white shows too) when it's the chosen or the selected one. */
    static final class Dot extends android.graphics.drawable.Drawable {
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final int color;
        private final boolean on, focused;
        Dot(int color, boolean on, boolean focused) { this.color = color; this.on = on; this.focused = focused; }
        @Override public void draw(android.graphics.Canvas c) {
            android.graphics.Rect b = getBounds();
            float x = b.exactCenterX(), y = b.exactCenterY(), r = Math.min(b.width(), b.height()) / 2f;
            boolean ring = on || focused;
            p.setStyle(android.graphics.Paint.Style.FILL);
            p.setColor(color);
            c.drawCircle(x, y, ring ? r - dpf(4) : r, p);
            if (!ring) return;
            float w = dpf(focused ? 2f : 1.5f);
            p.setStyle(android.graphics.Paint.Style.STROKE);
            p.setStrokeWidth(w);
            p.setColor(focused ? TEXT : U.alpha(TEXT, 0.75f));
            c.drawCircle(x, y, r - w / 2f, p);
        }
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(android.graphics.ColorFilter f) { }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    /** How the row or pill a view sits in looks now: 0 as usual, 1 glowing, 2 filled with the accent. */
    static int look(View v) {
        for (int i = 0; i < 6 && v != null; i++) {
            android.graphics.drawable.Drawable b = v.getBackground();
            if (b instanceof Fill) return 2;
            if (b instanceof Glow) return 1;
            v = v.getParent() instanceof View ? (View) v.getParent() : null;
        }
        return 0;
    }

    /** A surface (V.GLASS, GLASS_STRONG, ROW) with the soft raised edge. See-through ones on Home blur the backdrop behind them. */
    static GradientDrawable glass(int fill, float radiusDp) {
        if (Color.alpha(fill) == 255 || fill == 0) return raised(fill, radiusDp); // solid, or no fill of its own: nothing to blur
        GradientDrawable g = new Glass.Surface(dpf(radiusDp));
        g.setColor(fill);
        return g;
    }

    /** A menu panel: the same surface as Home's pills, blurring Home's backdrop behind it, also from a pop-up over Home. */
    static GradientDrawable panel(float radiusDp) {
        return surface == 2 ? raised(MENU_PANEL, radiusDp) : new Glass.Panel(dpf(radiusDp), MENU_PANEL, ROW, panelArea);
    }

    /** Call before building the control center or the beacon menu: their panel suits itself to the picture on their side of Home. */
    static void matchMenu() { panelArea = new float[] {0.04f, 0.03f, 0.38f, 0.74f}; }

    /** Same for a pop-up in the middle of the screen. */
    static void matchPopup() { panelArea = new float[] {0.33f, 0.2f, 0.67f, 0.8f}; }

    /** The soft raised edge on a solid fill, or on none (MENU_ROW): the buttons and rows on menu panels. Icon tiles inside them use shape() and stay flat. */
    static GradientDrawable raised(int fill, float radiusDp) {
        return new Edge.Raised(fill, dpf(radiusDp));
    }

    static void round(View v, final float radiusDp) {
        v.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline o) {
                float r = radiusDp < 0 ? view.getHeight() / 2f : dpf(radiusDp);
                o.setRoundRect(0, 0, view.getWidth(), view.getHeight(), r);
            }
        });
        v.setClipToOutline(true);
    }

    static void circle(View v) {
        v.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline o) { o.setOval(0, 0, view.getWidth(), view.getHeight()); }
        });
        v.setClipToOutline(true);
    }

    // ------------------------------------------------------------------ pills

    /** A Veil pill: glass capsule with the soft raised edge, in the chosen focus style when focused. */
    static LinearLayout pill(Context c, float heightDp, float padStart, float padEnd) {
        return pill(c, heightDp, padStart, padEnd, GLASS);
    }

    /** Same, on a given surface fill (e.g. V.ROW). */
    static LinearLayout pill(Context c, float heightDp, float padStart, float padEnd, final int fill) {
        final LinearLayout p = new LinearLayout(c);
        p.setOrientation(LinearLayout.HORIZONTAL);
        p.setGravity(Gravity.CENTER_VERTICAL);
        p.setPadding(dp(padStart), 0, dp(padEnd), 0);
        p.setFocusable(true);
        p.setFocusableInTouchMode(true);
        p.setDefaultFocusHighlightEnabled(false); // Android's own highlight is a square box behind the round pill
        p.setBackground(glass(fill, heightDp / 2f));
        p.setElevation(0.01f);
        p.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(heightDp)));
        final float r = heightDp / 2f;
        p.setOnFocusChangeListener((v, has) -> stylePill(p, has, r, null, fill));
        return p;
    }

    static void stylePill(ViewGroup p, boolean focused, float radiusDp, Runnable extra) {
        stylePill(p, focused, radiusDp, extra, GLASS);
    }

    static void stylePill(ViewGroup p, boolean focused, float radiusDp, Runnable extra, int fillColor) {
        if (!glowFocus) {
            p.setBackground(focused ? new Fill(radiusDp) : glass(fillColor, radiusDp));
            tint(p, focused ? INK : TEXT);
        } else {
            p.setBackground(focused ? glowShape(radiusDp, fillColor) : glass(fillColor, radiusDp));
            tint(p, TEXT);
            if (focused) accentIcons(p);
            glow(p, focused);
        }
        p.animate().scaleX(focused ? 1.03f : 1f).scaleY(focused ? 1.03f : 1f)
                .setDuration(160).setInterpolator(new DecelerateInterpolator()).start();
        if (extra != null) extra.run();
    }

    /** A row in a pop-up list: like the menu's rows, with the same focus look. */
    static void styleRow(ViewGroup p, boolean focused, float radiusDp) {
        p.setBackground(!focused ? raised(MENU_ROW, radiusDp) : glowFocus ? glowShape(radiusDp, MENU_ROW) : new Fill(radiusDp));
        tint(p, focused && !glowFocus ? INK : TEXT);
        if (focused && glowFocus) accentIcons(p);
        if (glowFocus) glow(p, focused);
    }

    /** Focused look: the glass stays, with a ring in the theme colour and a soft glow drawn around it. */
    static android.graphics.drawable.Drawable glowShape(float radiusDp) {
        return glowShape(radiusDp, GLASS);
    }

    /** Same, keeping the item's own surface (frosted glass, smoke or match theme) underneath the ring. */
    static android.graphics.drawable.Drawable glowShape(float radiusDp, int surfaceFill) {
        // Smoke stays neutral: no theme-colour tint inside, so the focused item has the same fill as the rest.
        Glow g = new Glow(radiusDp, surface == 1 ? 0f : 0.14f);
        g.surface = surfaceFill;
        g.base.setColor(surfaceFill);
        return g;
    }

    /**
     * Watch progress fill (Continue watching bars, the hero bar): a rounded bar that paints in the accent as it is
     * at draw time, so every bar follows the theme colour (and its fades) without being rebuilt.
     */
    static final class AccentBar extends android.graphics.drawable.Drawable {
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF rect = new android.graphics.RectF();
        private final float r;
        private final boolean track, inRow;
        AccentBar(float radiusDp) { this(radiusDp, false, false); }
        /** inRow: it sits on a row that can be filled with the accent, and turns dark there. track: the empty bar under it. */
        AccentBar(float radiusDp, boolean track, boolean inRow) { r = dpf(radiusDp); this.track = track; this.inRow = inRow; }
        @Override public void draw(android.graphics.Canvas c) {
            boolean dark = inRow && getCallback() instanceof View && look((View) getCallback()) == 2;
            p.setColor(track ? dark ? U.alpha(INK, 0.3f) : 0x1AFFFFFF : dark ? INK : mark());
            rect.set(getBounds());
            c.drawRoundRect(rect, r, r, p);
        }
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(android.graphics.ColorFilter f) { }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    /** A rounded ring with a blurred halo in the theme colour. Draws outside its bounds (parents must not clip). */
    static class Glow extends android.graphics.drawable.Drawable {
        private final float r;
        private final float fillAlpha;
        /** What base was asked for: a Match theme stand-in is turned into its color at each draw. */
        private int surface;
        private final android.graphics.Paint halo = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        /** The surface under the focused item (transparent = none). */
        final android.graphics.Paint base = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint fill = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint ring = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF rect = new android.graphics.RectF();
        private final android.graphics.Path path = new android.graphics.Path();

        private final Glass.Backing back = new Glass.Backing(this);

        private final int mode; // 0 ring + halo, 1 ring only, 2 halo only

        Glow(float radiusDp, float fillAlpha) { this(radiusDp, fillAlpha, 0); }

        Glow(float radiusDp, float fillAlpha, int mode) {
            this.mode = mode;
            this.r = dpf(radiusDp);
            this.fillAlpha = fillAlpha;
            base.setColor(0);
            int a = accent();
            halo.setStyle(android.graphics.Paint.Style.STROKE);
            halo.setStrokeWidth(dpf(6));
            halo.setColor(U.alpha(a, 0.5f));
            halo.setMaskFilter(new android.graphics.BlurMaskFilter(dpf(7), android.graphics.BlurMaskFilter.Blur.NORMAL));
            fill.setColor(U.alpha(a, fillAlpha));
            ring.setStyle(android.graphics.Paint.Style.STROKE);
            ring.setStrokeWidth(Math.max(2, dp(2)));
            ring.setColor(a);
        }

        @Override public void draw(android.graphics.Canvas c) {
            // Read the accent every time: with "colours from artwork" it changes a moment after focus lands.
            int a = accent();
            halo.setColor(U.alpha(a, 0.5f));
            fill.setColor(U.alpha(a, fillAlpha));
            ring.setColor(glowFocus ? mark() : V.fill());
            if (Match.is(surface)) base.setColor(Match.real(surface));
            android.graphics.Rect b = getBounds();
            float s = ring.getStrokeWidth() / 2f;
            rect.set(b.left + s, b.top + s, b.right - s, b.bottom - s);
            if (mode != 1 && glowFocus) {
                // Only outward: cut the shape itself out of the halo so nothing spills inside the item.
                c.save();
                path.rewind();
                path.addRoundRect(new android.graphics.RectF(b), r, r, android.graphics.Path.Direction.CW);
                c.clipOutPath(path);
                c.drawRoundRect(rect, r, r, halo);
                c.restore();
            }
            if (mode == 2) return;
            if (base.getColor() != 0) {
                if (base.getAlpha() < 255) back.draw(c, rect, Math.min(r, Math.min(rect.width(), rect.height()) / 2f));
                c.drawRoundRect(rect, r, r, base);
            }
            if (fillAlpha > 0f) c.drawRoundRect(rect, r, r, fill);
            c.drawRoundRect(rect, r, r, ring);
        }
        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(android.graphics.ColorFilter cf) {}
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    private static final int R_HALO = 0x7f0f0102;

    /**
     * Glow for a tile that clips itself to rounded corners: the halo is drawn in the row's overlay instead,
     * sized to the tile's focused (scaled) bounds, and removed again on blur.
     */
    static void tileGlow(View t, boolean on, float radiusDp, float scale) {
        if (!glowFocus || !(t.getParent() instanceof ViewGroup)) return;
        ViewGroup row = (ViewGroup) t.getParent();
        row.setClipChildren(false);
        Object old = t.getTag(R_HALO);
        if (old instanceof android.graphics.drawable.Drawable) {
            row.getOverlay().remove((android.graphics.drawable.Drawable) old);
            t.setTag(R_HALO, null);
        }
        if (!on) return;
        android.graphics.drawable.Drawable d = new Glow(radiusDp * scale, 0f, 2);
        float cx = (t.getLeft() + t.getRight()) / 2f, cy = (t.getTop() + t.getBottom()) / 2f;
        float hw = t.getWidth() * scale / 2f, hh = t.getHeight() * scale / 2f;
        d.setBounds(Math.round(cx - hw), Math.round(cy - hh), Math.round(cx + hw), Math.round(cy + hh));
        row.getOverlay().add(d);
        t.setTag(R_HALO, d);
    }

    /** Lets a view's glow spill past its edges. */
    static void glow(View v, boolean on) {
        if (v instanceof ViewGroup) ((ViewGroup) v).setClipChildren(false);
        if (v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).setClipChildren(false);
    }

    /** Only the drawn icons (not text) inside a view take the theme colour, and follow it as it changes. */
    static void accentIcons(View v) {
        if (v instanceof ProfileFace) return;
        if (v instanceof Icon) ((Icon) v).followAccent();
        else if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) accentIcons(g.getChildAt(i));
        }
    }

    /** Recolour text and icons inside a pill (dim lines keep their dimness). */
    static void tint(View v, int color) {
        v.invalidate();   // progress marks look different on a selected pill
        if (v instanceof ProfileFace) {
            ((ProfileFace) v).tint(color);
        } else if (v instanceof TextView) {
            TextView t = (TextView) v;
            Object dim = t.getTag(R_DIM);
            t.setTextColor(dim != null ? U.alpha(color, (Float) dim) : color);
        } else if (v instanceof Icon) {
            ((Icon) v).setColor(color);
        } else if (v instanceof TitleLogo) {
            ((TitleLogo) v).onFill(color == INK);
        } else if (v instanceof android.widget.ImageView && v.getTag(R_TINT) != null) {
            // one-colour artwork, like the white title logos on Continue watching
            ((android.widget.ImageView) v).setColorFilter(color, android.graphics.PorterDuff.Mode.SRC_IN);
        } else if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) tint(g.getChildAt(i), color);
        }
    }

    /** A title's logo in its own colors. On a filled pill it turns dark like the text, or a red logo would vanish on red. */
    static final class TitleLogo extends ImageView {
        private Bitmap own, dark;
        private boolean filled;
        TitleLogo(Context c) { super(c); }
        void own(Bitmap b) { own = b; show(); }
        /** The one-color version (LogoShade). */
        void dark(Bitmap b) { dark = b; show(); }
        private void onFill(boolean on) { if (filled != on) { filled = on; show(); } }
        private void show() {
            boolean d = filled && dark != null;
            setImageBitmap(d ? dark : own);
            if (d) setColorFilter(INK, android.graphics.PorterDuff.Mode.SRC_IN); else clearColorFilter();
        }
    }

    static final int R_DIM = 0x7f0f0101;
    /** Tag on an ImageView that tint() should recolour as a whole. */
    static final int R_TINT = 0x7f0f01a1;

    static TextView dim(TextView t, float alpha) {
        t.setTag(R_DIM, alpha);
        t.setTextColor(U.alpha(TEXT, alpha));
        return t;
    }

    static void ellipsize(TextView t) {
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
    }

    /** Round glass icon button (30 dp), solid when focused. */
    /** Shrinks the whole page a little so edges and focus rings stay on the physical screen (projector overscan). */
    /**
     * Focused items grow a little and their outline sits on their edge, so no container may cut them off:
     * every container stops clipping at its padding, and non-scrolling containers stop clipping children.
     * Re-applied after each layout so rows filled in later are covered too (setters are no-ops when unchanged).
     */
    static void unclipAll(final View root) {
        unclip(root);
        root.getViewTreeObserver().addOnGlobalLayoutListener(() -> unclip(root));
    }

    private static void unclip(View v) {
        if (!(v instanceof android.view.ViewGroup)) return;
        android.view.ViewGroup g = (android.view.ViewGroup) v;
        g.setClipToPadding(false);
        boolean scrolls = g instanceof android.widget.ScrollView || g instanceof android.widget.HorizontalScrollView
                || g instanceof android.widget.AbsListView;
        if (!scrolls) g.setClipChildren(false);
        for (int i = 0; i < g.getChildCount(); i++) unclip(g.getChildAt(i));
    }

    static int edge(Context c) { return Math.min(80, U.prefs(c).getInt("edge", 48)); } // 96 (the old Extra large) is capped at Large

    /** Backgrounds (the first {@code bleed} children of root) stay full screen; the content moves in from the edges. */
    static void fit(android.app.Activity a, int bleed) {
        View content = a.findViewById(android.R.id.content);
        if (content != null) unclipAll(content);
        if (!(content instanceof android.view.ViewGroup)) return;
        android.view.ViewGroup holder = (android.view.ViewGroup) content;
        if (holder.getChildCount() == 0 || !(holder.getChildAt(0) instanceof android.view.ViewGroup)) return;
        android.view.ViewGroup root = (android.view.ViewGroup) holder.getChildAt(0);
        float s = 1f - 2f * (edge(a) - 48) / 960f;
        for (int i = bleed; i < root.getChildCount(); i++) {
            root.getChildAt(i).setScaleX(s);
            root.getChildAt(i).setScaleY(s);
        }
    }

    static View iconButton(Context c, Icon icon, String label) {
        final android.widget.FrameLayout b = new android.widget.FrameLayout(c);
        b.setFocusable(true);
        b.setFocusableInTouchMode(true);
        b.setContentDescription(label);
        b.setDefaultFocusHighlightEnabled(false);
        b.setBackground(glass(GLASS_STRONG, 15));
        b.addView(icon, U.flp(dp(17), dp(17), Gravity.CENTER)); // glyph fills more of the 30dp button
        icon.setColor(TEXT);
        b.setOnFocusChangeListener((v, has) -> {
            b.setBackground(has ? selected(15) : glass(GLASS_STRONG, 15));
            icon.setColor(has ? INK : TEXT);
            b.animate().scaleX(has ? 1.1f : 1f).scaleY(has ? 1.1f : 1f).setDuration(150).start();
        });
        return b;
    }

    static ImageView image(Context c, ImageView.ScaleType st) {
        ImageView iv = new ImageView(c);
        iv.setScaleType(st);
        return iv;
    }
}
