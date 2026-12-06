package com.beacon.home;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.content.pm.ShortcutInfo;
import android.graphics.drawable.Drawable;
import android.os.Process;
import android.os.UserHandle;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Shortcuts other apps pin to the launcher ("Add to home screen", e.g. a Steam shortcut in Artemis / Moonlight).
 * Android only lets the default Home app take and open them, so they show up when beacon is the TV's Home.
 * Each one is an {@link Apps.App} whose pkg is a key ("shortcut:" + app + "/" + id), so pins, hiding and
 * Rearrange all work as they do for apps.
 */
final class Shortcuts {
    static final String PREFIX = "shortcut:";
    /** Bumped whenever a shortcut is added or removed: "pins" in the key makes Home reload its apps. */
    static final String P_REV = "pins_shortcuts_rev";

    private Shortcuts() {}

    static boolean isKey(String pkg) { return pkg != null && pkg.startsWith(PREFIX); }

    static String key(String pkg, String id) { return PREFIX + pkg + "/" + id; }

    private static LauncherApps la(Context c) {
        return (LauncherApps) c.getSystemService(Context.LAUNCHER_APPS_SERVICE);
    }

    /** True when Android lets beacon read and open pinned shortcuts (only the default Home app may). */
    static boolean available(Context c) {
        try { return la(c).hasShortcutHostPermission(); } catch (Throwable t) { return false; }
    }

    private static UserHandle me() { return Process.myUserHandle(); }

    /** Adds every pinned shortcut to {@code map} as an app tile. Quietly adds nothing when beacon isn't Home. */
    static void addTo(Context c, PackageManager pm, Map<String, Apps.App> map) {
        if (!available(c)) return;
        List<ShortcutInfo> list;
        try {
            LauncherApps.ShortcutQuery q = new LauncherApps.ShortcutQuery();
            q.setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED);
            list = la(c).getShortcuts(q, me());
        } catch (Throwable t) { return; }
        if (list == null) return;
        int dpi = c.getResources().getDisplayMetrics().densityDpi;
        for (ShortcutInfo si : list) {
            if (!si.isEnabled()) continue;
            String k = key(si.getPackage(), si.getId());
            if (map.containsKey(k) || U.prefs(c).getBoolean("hide_" + k, false)) continue;
            Apps.App a = new Apps.App();
            a.pkg = k;
            a.shortcut = si;
            CharSequence l = si.getShortLabel();
            if (l == null || l.length() == 0) l = si.getLongLabel();
            a.label = l == null ? si.getId() : l.toString();
            try { a.icon = la(c).getShortcutIconDrawable(si, dpi); } catch (Throwable ignored) {}
            ApplicationInfo ai = null;
            try {
                ai = pm.getApplicationInfo(si.getPackage(), 0);
                a.sourceIcon = pm.getApplicationIcon(ai);
            } catch (Throwable ignored) {}
            if (a.icon == null) a.icon = a.sourceIcon;
            dressUp(c, a);
            a.category = Apps.guess(ai, si.getPackage());
            a.color = Apps.dominant(a.icon);
            map.put(k, a);
        }
    }

    /**
     * Well-known things people stream from a PC (Artemis / Moonlight shortcuts to Steam and so on) get proper
     * app art: a real icon and TV banner instead of the shortcut's small picture. Matched on the shortcut's name.
     */
    private static final Object[][] ART = {
            // name pattern, label, icon, banner
            {java.util.regex.Pattern.compile("(?i)\\bsteam\\b"), "Steam", R.drawable.shortcut_steam_icon, R.drawable.shortcut_steam_banner},
            {java.util.regex.Pattern.compile("(?i)big\\s*box|launchbox"), "Big Box", R.drawable.shortcut_bigbox_icon2, R.drawable.shortcut_bigbox_banner},
    };

    private static void dressUp(Context c, Apps.App a) {
        for (Object[] r : ART) {
            if (!((java.util.regex.Pattern) r[0]).matcher(a.label).find()) continue;
            try {
                a.label = (String) r[1];
                a.icon = c.getDrawable((Integer) r[2]);
                a.banner = c.getDrawable((Integer) r[3]);
                a.sourceIcon = null; // looks like the app itself, so no little source-app badge
                a.color = Apps.dominant(a.icon);
            } catch (Throwable ignored) {}
            return;
        }
    }

    static boolean launch(Context c, Apps.App a) {
        try {
            la(c).startShortcut(a.shortcut.getPackage(), a.shortcut.getId(), null, null, me());
            Apps.noteLaunch(c, a.pkg);
            return true;
        } catch (Throwable t) {
            Toast.makeText(c, L.s(c, R.string.open_failed, a.label), Toast.LENGTH_SHORT).show();
            return false;
        }
    }

    /** Removes the shortcut for good (the app that made it can add it again), and from the Home row. */
    static void remove(Context c, List<Apps.App> all, Apps.App a) {
        Apps.unpin(c, all, a.pkg);
        try {
            String pkg = a.shortcut.getPackage();
            LauncherApps.ShortcutQuery q = new LauncherApps.ShortcutQuery();
            q.setPackage(pkg);
            q.setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED);
            List<String> keep = new ArrayList<>();
            List<ShortcutInfo> pinned = la(c).getShortcuts(q, me());
            if (pinned != null) for (ShortcutInfo si : pinned) if (!si.getId().equals(a.shortcut.getId())) keep.add(si.getId());
            la(c).pinShortcuts(pkg, keep, me());
        } catch (Throwable ignored) {}
        bump(c);
    }

    static void bump(Context c) {
        U.prefs(c).edit().putLong(P_REV, System.currentTimeMillis()).apply();
    }

    /** The small round icon of the app a shortcut came from, for the corner of its tile. */
    static android.view.View badge(Context c, Drawable icon, int sizeDp) {
        android.widget.FrameLayout f = new android.widget.FrameLayout(c);
        f.setBackground(V.shape(0xE6101218, sizeDp / 2f, 0));
        android.widget.ImageView iv = V.image(c, android.widget.ImageView.ScaleType.FIT_CENTER);
        iv.setImageDrawable(icon);
        int pad = Math.max(2, sizeDp / 7);
        f.addView(iv, U.flp(V.dp(sizeDp - pad * 2), V.dp(sizeDp - pad * 2), android.view.Gravity.CENTER));
        return f;
    }
}
