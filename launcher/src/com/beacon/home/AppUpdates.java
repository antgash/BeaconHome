package com.beacon.home;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/**
 * Which of the apps beacon installs have an update waiting. The newest release seen for each app is remembered between
 * checks, so "Update ready" and the menu's dots are there as soon as Home shows, and go once the installed app has caught up.
 * Nuvio Beacon also updates itself, but is here too: its own updater only looks while it is open and never offers test builds.
 */
final class AppUpdates {
    private AppUpdates() {}

    private static final String P_LAST = "app_update_last";
    private static final String P_TAG = "app_update_tag_";   // + package name: tag of the newest release seen
    private static final long EVERY = 6L * 3600 * 1000;

    static final NuvioBeaconInstaller.Target[] APPS = {
            NuvioBeaconInstaller.NUVIO, NuvioBeaconInstaller.NUVIO_IPTV, NuvioBeaconInstaller.LIVE_TV, NuvioBeaconInstaller.SMARTTUBE,
            NuvioBeaconInstaller.PRISM};

    /** True when the app is installed and a newer release than the installed one has been seen. */
    static boolean ready(Context c, NuvioBeaconInstaller.Target t) {
        String tag = U.prefs(c).getString(P_TAG + t.pkg, null);
        if (tag == null) return false;
        String have = NuvioBeaconInstaller.installed(c, t);
        return have != null && NuvioBeaconInstaller.newer(NuvioBeaconInstaller.tagVersion(t, tag), have);
    }

    /** Names of the apps with an update waiting. */
    static List<String> names(Context c) {
        List<String> out = new ArrayList<>();
        for (NuvioBeaconInstaller.Target t : APPS) if (ready(c, t)) out.add(t.name);
        return out;
    }

    static void found(Context c, NuvioBeaconInstaller.Target t, NuvioBeaconInstaller.Release r) {
        U.prefs(c).edit().putString(P_TAG + t.pkg, r.tag).apply();
    }

    /** Forgets what was seen, so the next look starts afresh (test builds switched on or off). */
    static void forget(Context c) {
        SharedPreferences.Editor e = U.prefs(c).edit().remove(P_LAST);
        for (NuvioBeaconInstaller.Target t : APPS) e.remove(P_TAG + t.pkg);
        e.apply();
    }

    /** True when "Check for updates" is on and the last look was at least six hours ago. */
    static boolean due(Context c) {
        SharedPreferences p = U.prefs(c);
        return p.getBoolean(Updater.P_AUTO, true) && System.currentTimeMillis() - p.getLong(P_LAST, 0) > EVERY;
    }

    /** Looks up the newest release of every installed app in the background; done runs on the main thread after each answer. */
    static void check(Context c, Runnable done) {
        final Context app = c.getApplicationContext();
        for (NuvioBeaconInstaller.Target t : APPS) {
            if (NuvioBeaconInstaller.installed(app, t) == null) continue;
            NuvioBeaconInstaller.latest(app, t, (r, ok) -> {
                if (!ok) return;   // couldn't reach GitHub: the next round tries again
                U.prefs(app).edit().putLong(P_LAST, System.currentTimeMillis()).apply();
                if (r != null) found(app, t, r);
                done.run();
            });
        }
    }
}
