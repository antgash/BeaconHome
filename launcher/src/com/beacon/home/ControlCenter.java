package com.beacon.home;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.graphics.Rect;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.HashMap;
import java.util.Map;

/**
 * The control center: the panel the beacon pill opens into on OK. The active profile, network and ad blocker, the
 * beacon menu right under the profile, the device check-up and Android's settings, then TV inputs, Bluetooth,
 * screensaver and power. Profiles, the ad blocker and TV inputs open their lists in the panel's place; Back returns.
 */
final class ControlCenter {
    static final String PROFILE = "profile", NET = "net", ADS = "ads", MENU = "menu", CHECK = "check", SETTINGS = "settings",
            INPUTS = "inputs", BLUETOOTH = "bluetooth", SCREENSAVER = "screensaver", POWER = "power";

    /** Sizes in dp: two columns of W with a gap between, and the padding round them. */
    private static final float PAD = 12, W = 117, H = 54, GAP = 9, MENU_H = 46;
    static final float WIDTH = PAD * 2 + W * 2 + GAP, RADIUS = 29;
    private static final long OPEN_MS = 300, CLOSE_MS = 170;

    private final HomeActivity h;
    private FrameLayout panel;
    private View chip;
    private final Map<String, Tile> tiles = new HashMap<>();
    private boolean open;

    ControlCenter(HomeActivity h) { this.h = h; }

    boolean isOpen() { return open; }

    /** Where the panel's corner sits: its tiles line up with the pill it grows out of. */
    static int left() { return V.dp(HomeActivity.EDGE - PAD); }

    static int top() { return V.dp(HomeActivity.barTop() - PAD); }

    private String t(int id, Object... a) { return L.s(h, id, a); }

    // ------------------------------------------------------------------ opening and closing

    /** Opens with this tile selected (null: the profile). instant: coming back from the beacon menu, no unfolding. */
    void show(String focus, boolean instant) {
        if (open) return;
        open = true;
        build();
        FrameLayout.LayoutParams lp = U.flp(V.dp(WIDTH), U.WRAP, Gravity.TOP | Gravity.START);
        lp.leftMargin = left();
        lp.topMargin = top();
        h.ui.addView(panel, lp);
        h.coverHome(panel, instant);
        refresh();
        Tile first = focus == null ? null : tiles.get(focus);
        if (first == null) first = tiles.get(PROFILE);
        if (first == null) first = tiles.get(NET);
        first.requestFocus();
        if (!instant) Morph.run(panel, pillBounds(), 17, RADIUS, true, OPEN_MS, null);
    }

    /** The pill, in the panel's coordinates. */
    private Rect pillBounds() {
        int p = V.dp(PAD), w = h.pillWidth();
        return new Rect(p, p, p + w, p + V.dp(34));
    }

    /** Folds back into the pill and selects it. */
    void close() {
        final View p = take();
        if (p == null) return;
        h.uncoverHome();
        Morph.run(p, pillBounds(), 17, RADIUS, false, CLOSE_MS, () -> h.ui.removeView(p));
    }

    /** Takes the panel away at once: the beacon menu opens in its place. */
    void leave() {
        View p = take();
        if (p != null) h.ui.removeView(p);
    }

    /** Home was rebuilt and took every view with it. */
    void forget() { take(); }

    private View take() {
        View p = panel;
        open = false;
        panel = null;
        hideChip();
        tiles.clear();
        return p;
    }

    // ------------------------------------------------------------------ a list in the panel's place

    /** Puts a pop-up list exactly where the panel is; the panel steps aside while it's up. */
    void host(final android.app.Dialog d, View content) {
        android.view.Window w = d.getWindow();
        if (w != null) {
            w.setGravity(Gravity.TOP | Gravity.START);
            w.clearFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setWindowAnimations(0);
            android.view.WindowManager.LayoutParams a = w.getAttributes();
            int[] at = new int[2];
            if (panel != null) panel.getLocationOnScreen(at); else { at[0] = left(); at[1] = top(); }
            a.x = at[0];
            a.y = at[1];
            w.setAttributes(a);
        }
        content.setBackground(V.shape(V.MENU_PANEL, RADIUS, V.MENU_PANEL_LINE));
        if (content instanceof ViewGroup) ((ViewGroup) content).setClipToPadding(false);   // room for the selected row's glow
        final View p = panel;
        if (p == null) return;
        content.setMinimumHeight(p.getHeight());
        hideChip();
        d.setOnShowListener(x -> p.setAlpha(0f));
        d.setOnDismissListener(x -> { p.setAlpha(1f); if (panel == p) refresh(); });
    }

    static int listWidth() { return V.dp(WIDTH); }

    // ------------------------------------------------------------------ the tiles

    private void build() {
        tiles.clear();
        panel = new FrameLayout(h);
        panel.setBackground(V.shape(V.MENU_PANEL, RADIUS, V.MENU_PANEL_LINE));
        panel.setClipToOutline(true);
        if (V.surface != 0) panel.setElevation(V.dpf(10));
        boolean who = h.hasProfileButton();
        float x2 = PAD + W + GAP, y = PAD;
        if (who) {
            add(new Tile(PROFILE, h.profileFace(56), null), PAD, y, W, W);
            add(new Tile(NET, Icon.WIFI, t(R.string.tb_network)), x2, y, W, H);
            add(new Tile(ADS, Icon.SHIELD, t(R.string.ad_blocker_btn)), x2, y + H + GAP, W, H);
            y += W + GAP;
        } else {   // no Nuvio app that offers profiles
            add(new Tile(NET, Icon.WIFI, t(R.string.tb_network)), PAD, y, W, H);
            add(new Tile(ADS, Icon.SHIELD, t(R.string.ad_blocker_btn)), x2, y, W, H);
            y += H + GAP;
        }
        Tile menu = new Tile(MENU, Icon.SLIDERS, t(R.string.cc_menu));
        Icon arrow = new Icon(h, Icon.RIGHT);
        arrow.setColor(V.TEXT);
        menu.addView(arrow, h.lp(V.dp(13), V.dp(13), 6, 0, 0, 0));
        add(menu, PAD, y, W * 2 + GAP, MENU_H);
        y += MENU_H + GAP;
        add(new Tile(CHECK, Icon.PULSE, t(R.string.cc_checkup)), PAD, y, W, H);
        add(new Tile(SETTINGS, Icon.GEAR, t(R.string.cc_settings)), x2, y, W, H);
        y += H + GAP;
        String[] keys = {INPUTS, BLUETOOTH, SCREENSAVER, POWER};
        int[] icons = {Icon.INPUT, Icon.BLUETOOTH, Icon.MOON, Icon.POWER};
        String[] names = {t(R.string.inputs), t(R.string.cc_bluetooth), t(R.string.page_screensaver), t(R.string.cc_power)};
        for (int i = 0; i < 4; i++) add(new Tile(keys[i], icons[i], names[i], true), PAD + i * (H + GAP), y, H, H);
        View end = new View(h);   // the padding under the last row
        FrameLayout.LayoutParams ep = U.flp(1, V.dp(PAD), Gravity.TOP);
        ep.topMargin = V.dp(y + H);
        panel.addView(end, ep);

        // where the arrows go when two tiles are as close as each other
        String top = who ? PROFILE : NET;
        if (who) { next(PROFILE, View.FOCUS_RIGHT, NET); next(PROFILE, View.FOCUS_DOWN, MENU); }
        next(MENU, View.FOCUS_UP, top);
        next(MENU, View.FOCUS_DOWN, CHECK);
        next(CHECK, View.FOCUS_DOWN, INPUTS);
        next(SETTINGS, View.FOCUS_DOWN, SCREENSAVER);
    }

    private void next(String from, int dir, String to) {
        View f = tiles.get(from);
        int id = tiles.get(to).getId();
        if (dir == View.FOCUS_RIGHT) f.setNextFocusRightId(id);
        else if (dir == View.FOCUS_DOWN) f.setNextFocusDownId(id);
        else f.setNextFocusUpId(id);
    }

    private void add(Tile tile, float x, float y, float w, float ht) {
        tile.radius = ht > H + 1 ? 20 : ht / 2f;
        tile.paint(false);
        tiles.put(tile.key, tile);
        // edges are rounded, not sizes, so columns line up at every screen size
        int l = V.dp(x), tp = V.dp(y);
        FrameLayout.LayoutParams lp = U.flp(V.dp(x + w) - l, V.dp(y + ht) - tp, Gravity.TOP | Gravity.START);
        lp.leftMargin = l;
        lp.topMargin = tp;
        panel.addView(tile, lp);
    }

    /** Writes what each tile is set to now. */
    void refresh() {
        if (!open) return;
        if (tiles.containsKey(PROFILE)) {
            h.paintFace(tiles.get(PROFILE).face);
            tiles.get(PROFILE).say(h.profileName(), t(R.string.cc_switch), false);
        }
        net();
        boolean off = AdBlock.OFF.equals(AdBlock.mode(h));
        tiles.get(ADS).icon.setType(off ? Icon.SHIELD_OFF : Icon.SHIELD);
        tiles.get(ADS).say(null, off ? t(R.string.off) : h.adBlockLabel(), false);
        boolean upd = h.anyUpdate();
        tiles.get(MENU).say(null, upd ? t(R.string.update_ready) : t(R.string.page_look) + " \u00b7 " + t(R.string.page_rows), false);
        tiles.get(MENU).subColour = upd ? UpdateDot.COLOUR : 0;
        String alert = h.checkAlert();
        tiles.get(CHECK).say(null, alert != null ? alert : t(R.string.chk_ok), alert != null);
        tiles.get(SETTINGS).say(null, "Android TV", false);
        for (Tile x : tiles.values()) x.paint(x.hasFocus());
    }

    private void net() {
        int icon = Icon.WIFI_OFF, say = R.string.chk_offline;
        try {
            ConnectivityManager cm = (ConnectivityManager) h.getSystemService(Context.CONNECTIVITY_SERVICE);
            Network n = cm.getActiveNetwork();
            NetworkCapabilities c = n == null ? null : cm.getNetworkCapabilities(n);
            if (c != null && c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) { icon = Icon.ETHERNET; say = R.string.chk_ethernet; }
            else if (c != null) { icon = Icon.WIFI; say = R.string.chk_wifi; }
        } catch (Throwable ignored) {}
        tiles.get(NET).icon.setType(icon);
        tiles.get(NET).say(null, t(say), false);
    }

    private void press(String key) {
        switch (key) {
            case PROFILE: h.showProfileMenu(); break;
            case NET: h.openNetworkSettings(); break;
            case ADS: h.showAdStats(); break;
            case MENU: h.openMenuFromPanel(); break;
            case CHECK: h.openCheckUp(); break;
            case SETTINGS: h.openProjectorSettings(); break;
            case INPUTS: h.showInputMenu(); break;
            case BLUETOOTH: openBluetooth(); break;
            case SCREENSAVER: close(); U.MAIN.postDelayed(h::enterAmbient, CLOSE_MS + 60); break;
            case POWER: power(); break;
        }
    }

    /** Remotes and headphones: Android's Bluetooth settings where a TV has them, else its pairing screen, else Settings. */
    private void openBluetooth() {
        for (String a : new String[] {android.provider.Settings.ACTION_BLUETOOTH_SETTINGS, "com.google.android.intent.action.CONNECT_INPUT"}) {
            Intent i = new Intent(a);
            ResolveInfo r = h.getPackageManager().resolveActivity(i, 0);
            // Android TV answers settings it doesn't have with a stand-in that only says so
            if (r == null || r.activityInfo == null || r.activityInfo.packageName.contains("frameworkpackagestubs")) continue;
            i.setComponent(new ComponentName(r.activityInfo.packageName, r.activityInfo.name));
            if (Apps.start(h, i)) return;
        }
        h.openProjectorSettings();
    }

    /** Android's power menu, through beacon's accessibility service or network debugging, whichever is on. */
    private void power() {
        if (HomeButtonService.powerMenu()) return;
        final Context app = h.getApplicationContext();
        U.IO.execute(() -> {
            boolean ok = false;
            try { ok = AdbLocal.authorized(app) && AdbLocal.exec(app, "input keyevent --longpress KEYCODE_POWER") != null; } catch (Throwable ignored) {}
            if (!ok) U.MAIN.post(() -> Toast.makeText(h, t(R.string.cc_power_hold), Toast.LENGTH_LONG).show());
        });
    }

    // ------------------------------------------------------------------ the round buttons' names

    private void showChip(Tile under) {
        hideChip();
        if (panel == null) return;
        TextView c = V.text(h, under.name, 11, 600, V.TEXT);
        c.setPadding(V.dp(11), V.dp(4), V.dp(11), V.dp(5));
        c.setBackground(V.shape(V.MENU_ROW, 11, 0));
        c.setElevation(V.dpf(11));
        c.measure(0, 0);
        FrameLayout.LayoutParams lp = U.flp(U.WRAP, U.WRAP, Gravity.TOP | Gravity.START);
        lp.leftMargin = Math.max(V.dp(8), left() + under.getLeft() + (under.getWidth() - c.getMeasuredWidth()) / 2);
        lp.topMargin = top() + panel.getHeight() + V.dp(6);
        c.setAlpha(0f);
        h.ui.addView(c, lp);
        c.animate().alpha(1f).setDuration(140).start();
        chip = c;
    }

    private void hideChip() {
        if (chip != null) h.ui.removeView(chip);
        chip = null;
    }

    /** One tile: an icon with its name and state, a round button, or the profile's picture over its name. */
    private final class Tile extends LinearLayout {
        final String key, name;
        final Icon icon;
        final View face;
        private final TextView title, sub;
        private final boolean round;
        private boolean warn;
        int subColour;
        float radius;

        Tile(String key, int icon, String name) { this(key, icon, name, false); }

        Tile(String key, int glyph, String name, boolean round) {
            super(h);
            this.key = key;
            this.name = name;
            this.round = round;
            face = null;
            icon = new Icon(h, glyph);
            setGravity(round ? Gravity.CENTER : Gravity.CENTER_VERTICAL);
            if (round) {
                addView(icon, new LayoutParams(V.dp(19), V.dp(19)));
                title = sub = null;
                setContentDescription(name);
            } else {
                setPadding(V.dp(13), 0, V.dp(12), 0);
                addView(icon, new LayoutParams(V.dp(17), V.dp(17)));
                LinearLayout col = U.col(h);
                title = V.text(h, name, 10.5f, 700, V.TEXT);
                sub = V.dim(V.text(h, "", 8.5f, 500, V.TEXT), 0.7f);
                V.ellipsize(title);
                V.ellipsize(sub);
                col.addView(title);
                col.addView(sub, h.lp(U.WRAP, U.WRAP, 0, 1, 0, 0));
                LayoutParams p = new LayoutParams(0, U.WRAP, 1f);
                p.leftMargin = V.dp(9);
                addView(col, p);
            }
            wire();
        }

        Tile(String key, View face, String name) {
            super(h);
            this.key = key;
            this.name = name;
            this.face = face;
            round = false;
            icon = null;
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER);
            setPadding(V.dp(8), 0, V.dp(8), 0);
            addView(face, new LayoutParams(V.dp(56), V.dp(56)));
            title = V.text(h, "", 13, 800, V.TEXT);
            sub = V.dim(V.text(h, "", 8.5f, 500, V.TEXT), 0.7f);
            V.ellipsize(title);
            V.ellipsize(sub);
            addView(title, h.lp(U.WRAP, U.WRAP, 0, 7, 0, 0));
            addView(sub, h.lp(U.WRAP, U.WRAP, 0, 1, 0, 0));
            wire();
        }

        private void wire() {
            setId(View.generateViewId());
            setFocusable(true);
            setFocusableInTouchMode(true);
            setDefaultFocusHighlightEnabled(false);
            setOnFocusChangeListener((v, has) -> {
                paint(has);
                if (!round) return;
                if (has) showChip(this); else hideChip();
            });
            setOnClickListener(v -> press(key));
        }

        void say(String head, String line, boolean warn) {
            if (head != null) title.setText(head);
            sub.setText(line);
            this.warn = warn;
            setContentDescription(TextUtils.isEmpty(line) ? title.getText() : title.getText() + ", " + line);
        }

        void paint(boolean on) {
            // same focus look as the menu: accent glow, or the solid fill when "Focus style" is set to Fill
            V.stylePill(this, on, radius, null, V.MENU_ROW);
            boolean filled = on && !V.glowFocus;
            int orange = filled ? 0xFF9A5200 : 0xFFFFB454;
            if (warn && icon != null) icon.setColor(orange);
            if (sub != null && (warn || subColour != 0)) sub.setTextColor(warn ? orange : filled ? 0xFF0E7096 : subColour);
        }
    }
}
