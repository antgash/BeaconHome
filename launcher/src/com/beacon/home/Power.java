package com.beacon.home;

import android.content.Context;
import android.widget.Toast;

/**
 * Sleep, restart and power off. Android's own power menu is no use here: a Shield accepts the request for it and shows
 * nothing. So beacon asks for the action itself through network debugging, and only falls back to that menu.
 */
final class Power {
    static final int SLEEP = 0, RESTART = 1, OFF = 2;

    private Power() {}

    static void run(final HomeActivity h, final int what) {
        final Context app = h.getApplicationContext();
        U.IO.execute(() -> {
            // sleep also works through beacon's accessibility service, so it never needs to bring up Android's prompt
            if (what == SLEEP && !AdbLocal.authorized(app) && HomeButtonService.sleep()) return;
            // asked separately, because a device that is going down never answers the command itself
            if (AdbLocal.exec(app, "echo ok") != null) {
                AdbLocal.exec(app, what == SLEEP ? "input keyevent KEYCODE_SLEEP" : what == RESTART ? "svc power reboot" : "svc power shutdown");
                return;
            }
            final boolean asked = "waiting".equals(AdbLocal.state) || "denied".equals(AdbLocal.state);
            U.MAIN.post(() -> {
                if (!asked && HomeButtonService.powerMenu()) return;
                Toast.makeText(app, L.s(h, asked ? R.string.adb_allow : R.string.cc_power_hold), Toast.LENGTH_LONG).show();
            });
        });
    }
}
