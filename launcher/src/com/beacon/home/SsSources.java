package com.beacon.home;

import android.content.Context;
import android.text.TextUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Menu > Screensaver > Shows: which sources fill the screensaver. Three switches (Continue watching, Nuvio's Home
 * rows, streaming services), and for the last two, which rows / services. Device-wide like the other screensaver
 * settings. Rows and services are stored as the ones switched OFF, so new ones join on their own.
 *
 * If the choices leave nothing to show (everything off, or only an empty Continue watching), the screensaver
 * falls back to Nuvio's rows and then the streaming services, so it never sits on a blank screen.
 */
final class SsSources {
    static final String P_CW = "ss_cw", P_ROWS = "ss_rows", P_SVC = "ss_svc";
    static final String P_ROWS_OFF = "ss_rows_off", P_SVC_OFF = "ss_svc_off";
    private static final String SEP = "\u001f";

    private SsSources() {}

    static boolean on(Context c, String key) { return U.prefs(c).getBoolean(key, true); }

    static Set<String> off(Context c, String key) {
        String raw = U.prefs(c).getString(key, "");
        Set<String> s = new HashSet<>();
        if (!TextUtils.isEmpty(raw)) s.addAll(Arrays.asList(raw.split(SEP)));
        return s;
    }

    static void setOff(Context c, String key, Set<String> off) {
        U.prefs(c).edit().putString(key, TextUtils.join(SEP, off)).apply();
    }

    /** Every source switched off: treated as all on (the screensaver needs something). */
    private static boolean allOff(Context c) { return !on(c, P_CW) && !on(c, P_ROWS) && !on(c, P_SVC); }

    /** Names of Nuvio's Home rows that the screensaver can draw from, in Nuvio's order. */
    static List<String> rowNames(Nuvio.Result r) {
        Set<String> s = new LinkedHashSet<>();
        if (r != null) for (Nuvio.Item it : r.picks) if (!TextUtils.isEmpty(it.channel)) s.add(it.channel);
        return new ArrayList<>(s);
    }

    /** Streaming services the screensaver can draw from (those on the streaming row we can list titles for). */
    static List<Streaming.Service> services(Context c) {
        List<Streaming.Service> out = new ArrayList<>();
        for (Streaming.Service s : Streaming.visible(c)) if (Streaming.canBrowse(c, s)) out.add(s);
        return out;
    }

    /**
     * The titles beacon already has: Continue watching ([cw] plus Nuvio's, if switched on) and Nuvio's Home rows
     * (the chosen ones, if switched on). When the streaming services are off too and this comes out empty, it's
     * every Nuvio title instead.
     */
    static List<Nuvio.Item> own(Context c, Nuvio.Result r, List<Nuvio.Item> cw) {
        boolean all = allOff(c);
        List<Nuvio.Item> out = new ArrayList<>();
        if (all || on(c, P_CW)) {
            if (cw != null) out.addAll(cw);
            if (r != null) out.addAll(r.continueWatching);
        }
        if (r != null && (all || on(c, P_ROWS))) {
            Set<String> hide = all ? new HashSet<>() : off(c, P_ROWS_OFF);
            for (Nuvio.Item it : r.picks) if (it.channel == null || !hide.contains(it.channel)) out.add(it);
        }
        if (!hasArt(out) && !all && !on(c, P_SVC) && r != null) {
            out.addAll(r.continueWatching);
            out.addAll(r.picks);
        }
        return out;
    }

    /** Streaming-service titles to add (run off the main thread). Empty when switched off, unless nothing else shows. */
    static List<Nuvio.Item> extras(Context c, List<Nuvio.Item> own) {
        boolean all = allOff(c);
        if (!all && !on(c, P_SVC)) return hasArt(own) ? new ArrayList<>() : Streaming.ambientExtras(c, own, null);
        Set<String> hide = all ? null : off(c, P_SVC_OFF);
        List<Nuvio.Item> out = Streaming.ambientExtras(c, own, hide);
        if (out.isEmpty() && hide != null && !hide.isEmpty() && !hasArt(own)) out = Streaming.ambientExtras(c, own, null);
        return out;
    }

    private static boolean hasArt(List<Nuvio.Item> l) {
        for (Nuvio.Item it : l) if (!TextUtils.isEmpty(it.art())) return true;
        return false;
    }

    /** Menu value for a row/service source: Off, All, or "2 of 5". */
    static String summary(Context c, String onKey, String offKey, List<String> keys) {
        if (!on(c, onKey)) return L.s(c, R.string.off_caps);
        Set<String> hide = off(c, offKey);
        int n = 0;
        for (String k : keys) if (!hide.contains(k)) n++;
        if (keys.isEmpty() || n == keys.size()) return L.s(c, R.string.ss_src_all);
        return L.s(c, R.string.x_of_y, n, keys.size());
    }
}
