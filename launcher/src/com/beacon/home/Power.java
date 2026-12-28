package com.beacon.home;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.provider.Settings;
import android.text.TextUtils;
import android.widget.Toast;

/**
 * Sleep, restart and power off, asked for through network debugging: Android lets no ordinary app do the last two. Its
 * own power menu is only a last resort, and not on a Shield, which accepts the request for it and shows nothing.
 * Whatever goes wrong is said on screen, because a button that does nothing looks broken.
 */
final class Power {
    static final int SLEEP = 0, RESTART = 1, OFF = 2;
    /** A device that took the request is long gone by then. */
    private static final long GONE_MS = 8000;

    private static final String LOG = "/data/local/tmp/beacon_power.txt", END = "beacon-end";

    private Power() {}

    /** Every way a debugging connection may restart or switch off a device, gentlest first, each saying how it went. */
    private static String script(int what) {
        boolean restart = what == RESTART;
        String[] ways = restart
                ? new String[] {"svc power reboot", "reboot", "setprop sys.powerctl reboot", "am start -a android.intent.action.REBOOT"}
                : new String[] {"svc power shutdown", "reboot -p", "setprop sys.powerctl shutdown", "am start -a com.android.internal.intent.action.REQUEST_SHUTDOWN"};
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < ways.length; i++) {
            // the first one closes apps properly, which can take a while
            s.append("timeout ").append(i == 0 ? 12 : 5).append(' ').append(ways[i]).append("; echo \"").append(ways[i]).append(": $?\"; sleep 1; ");
        }
        return s + "logcat -d -t 1500 | grep -iE \"ShutdownThread|powerctl|SecurityException|REBOOT permission\" | cut -c 32-190 | tail -n 4; echo " + END;
    }

    private static boolean rest(long ms) {
        try { Thread.sleep(ms); return true; } catch (InterruptedException e) { return false; }
    }

    static void run(final HomeActivity h, final int what) {
        final Context app = h.getApplicationContext();
        if (what != SLEEP) Toast.makeText(app, L.s(h, R.string.working), Toast.LENGTH_SHORT).show();
        U.IO.execute(() -> {
            // sleep also works through beacon's accessibility service, so it never needs to bring up Android's prompt
            if (what == SLEEP && !AdbLocal.authorized(app) && HomeButtonService.sleep()) return;
            // asked separately, because a device that is going down never answers the command itself
            if (AdbLocal.exec(app, "echo ok") == null) {
                final boolean asked = "waiting".equals(AdbLocal.state) || "denied".equals(AdbLocal.state);
                U.MAIN.post(() -> blocked(h, what, asked));
                return;
            }
            if (what == SLEEP) { AdbLocal.exec(app, "input keyevent KEYCODE_SLEEP"); return; }
            // Started on its own on the device, so it carries on if the connection to it is cut while things shut down
            AdbLocal.exec(app, "setsid nohup sh -c '" + script(what) + "' > " + LOG + " 2>&1 < /dev/null &");
            String said = "";
            for (int i = 0; i < 16 && !said.contains(END); i++) {
                if (!rest(3000)) return;
                String now = AdbLocal.exec(app, "cat " + LOG);
                if (now != null && !now.trim().isEmpty()) said = now;
            }
            if (what == RESTART) AdbLocal.reboot(app);
            if (!rest(GONE_MS)) return;
            said = said.replace(END, "").replace("\r", "").trim();
            final String why = said.length() > 900 ? said.substring(said.length() - 900) : said;
            U.MAIN.post(() -> explain(h, what, L.s(h, R.string.pw_refused) + (TextUtils.isEmpty(why) ? "" : "\n\n" + why), false));
        });
    }

    /** Network debugging is off, or hasn't let beacon in. */
    private static void blocked(HomeActivity h, int what, boolean asked) {
        if (asked) { Toast.makeText(h, L.s(h, R.string.adb_allow), Toast.LENGTH_LONG).show(); return; }
        if (!shield() && HomeButtonService.powerMenu()) return;
        explain(h, what, L.s(h, R.string.pw_need), true);
    }

    private static void explain(final HomeActivity h, int what, String text, boolean needsDebugging) {
        if (h.isFinishing() || h.isDestroyed()) return;
        AlertDialog.Builder b = new AlertDialog.Builder(h, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(L.s(h, what == SLEEP ? R.string.cc_sleep : what == RESTART ? R.string.chk_restart_btn : R.string.cc_power_off))
                .setMessage(shield() ? text : text + "\n\n" + L.s(h, R.string.cc_power_hold))
                .setNegativeButton(L.s(h, R.string.cancel), null);
        // Settings has a Restart of its own, on a page that differs between devices
        if (what == RESTART) b.setPositiveButton(L.s(h, R.string.pw_about), (d, w) -> h.openProjectorSettings());
        if (needsDebugging) b.setNeutralButton(L.s(h, R.string.pw_dev), (d, w) -> {
            if (!Apps.start(h, new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))) h.openProjectorSettings();
        });
        AlertDialog d = b.create();
        Popups.track(d);
        d.show();
    }

    /** Its remote has no power menu to hold the button for. */
    private static boolean shield() { return "NVIDIA".equalsIgnoreCase(Build.MANUFACTURER); }
}
