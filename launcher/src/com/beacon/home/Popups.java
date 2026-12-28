package com.beacon.home;

import android.app.Dialog;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

/** The small pop-up lists open over beacon's screens, so pressing Home can close them along with the menu. */
final class Popups {
    private static final List<WeakReference<Dialog>> open = new ArrayList<>();

    private Popups() {}

    /** Remembers a pop-up that is about to show (main thread). */
    static void track(Dialog d) {
        for (int i = open.size() - 1; i >= 0; i--) {
            Dialog o = open.get(i).get();
            if (o == null || !o.isShowing()) open.remove(i);
        }
        open.add(new WeakReference<>(d));
    }

    static void closeAll() {
        List<WeakReference<Dialog>> all = new ArrayList<>(open);
        open.clear();
        for (WeakReference<Dialog> r : all) {
            Dialog d = r.get();
            try { if (d != null && d.isShowing()) d.dismiss(); } catch (Throwable screenAlreadyGone) {}
        }
    }
}
