package com.beacon.home;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.Log;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Menu > Profiles > LumiTube account: a LumiTube (YouTube) account tied to each Nuvio profile. When the active profile
 * changes, LumiTube is asked once to switch to that profile's account (content://&lt;LumiTube&gt;.accounts, which only
 * answers apps signed with our key). An account picked by hand in LumiTube afterwards stays until the next profile
 * change. The choices are per TV, like LumiTube's sign-ins, so they are not shared between profiles (ProfilePrefs).
 */
final class TubeAccounts {
    private static final String TAG = "BeaconTube";
    static final String GUEST = "guest";
    private static final String P_KEY = "tube_acct_", P_NAME = "tube_acct_name_";   // + profile id
    private static final String P_DONE = "tube_acct_done";   // "profile id:account" LumiTube was last switched for
    private static final long RETRY_MS = 10 * 60_000L;

    static final class Account {
        String key, name, sub;
    }

    /** One at a time, so quick profile changes are asked for in order and the newest wins. */
    private static final ExecutorService ONE = Executors.newSingleThreadExecutor();
    private static volatile int active = -1;
    /** The last ask LumiTube couldn't follow (account signed out there), not repeated for a while. */
    private static String missed;
    private static long missedAt;

    private TubeAccounts() {}

    private static Uri uri() { return Uri.parse("content://" + NuvioBeaconInstaller.SMARTTUBE.pkg + ".accounts"); }

    static boolean installed(Context c) {
        try { c.getPackageManager().getPackageInfo(NuvioBeaconInstaller.SMARTTUBE.pkg, 0); return true; } catch (Throwable t) { return false; }
    }

    /** The accounts signed in to LumiTube, or null when it doesn't answer (an older version). Call off the main thread. */
    static List<Account> load(Context c) {
        try {
            Bundle b = c.getContentResolver().call(uri(), "accounts", null, null);
            if (b == null) return null;
            ArrayList<String> keys = b.getStringArrayList("keys"), names = b.getStringArrayList("names"), subs = b.getStringArrayList("subs");
            List<Account> out = new ArrayList<>();
            for (int i = 0; keys != null && i < keys.size(); i++) {
                Account a = new Account();
                a.key = keys.get(i);
                a.name = names.get(i);
                a.sub = subs.get(i);
                out.add(a);
            }
            return out;
        } catch (Throwable t) {
            Log.d(TAG, "LumiTube doesn't offer its accounts");
            return null;
        }
    }

    /** The account key tied to a profile: "" = none (LumiTube is left alone), {@link #GUEST}, or an account. */
    static String key(Context c, int profile) { return U.prefs(c).getString(P_KEY + profile, ""); }

    /**
     * The number LumiTube puts on its Home screen titles for the account tied to a profile (BeaconAccountKey there),
     * or 0 when none is tied.
     */
    static int rowOwner(Context c, int profile) {
        String key = key(c, profile);
        if (key.isEmpty()) return 0;
        int h = key.hashCode();
        return h == 0 ? 1 : h;
    }

    /** LumiTube has already been changed to this profile's account, so there's nothing to wait for. */
    static boolean done(Context c, int profile) { return (profile + ":" + key(c, profile)).equals(U.prefs(c).getString(P_DONE, null)); }

    /** Whether this streaming row choice is one of LumiTube's rows. */
    static boolean isRow(String src) { return src != null && src.startsWith(HomeChannels.PREFIX + NuvioBeaconInstaller.SMARTTUBE.pkg + "/"); }

    /** The tied account's name as it was when picked ("" for none and guest). */
    static String name(Context c, int profile) { return U.prefs(c).getString(P_NAME + profile, ""); }

    /** Ties an account to a profile; for the active one LumiTube changes straight away. */
    static void set(Context c, int profile, String key, String name) {
        SharedPreferences.Editor e = U.prefs(c).edit();
        if (TextUtils.isEmpty(key)) e.remove(P_KEY + profile).remove(P_NAME + profile);
        else e.putString(P_KEY + profile, key).putString(P_NAME + profile, name == null ? "" : name);
        e.apply();
        if (profile == active) follow(c, profile);
    }

    /**
     * This profile is active: switches LumiTube to its account, once per change of profile or choice. Costs nothing
     * when nothing changed, so it can be called whenever Home reads the profiles.
     */
    static void follow(Context c, final int profile) {
        active = profile;
        final Context app = c.getApplicationContext();
        ONE.execute(() -> {
            if (profile != active) return;   // changed again meanwhile
            String key = key(app, profile), want = profile + ":" + key;
            SharedPreferences p = U.prefs(app);
            if (want.equals(p.getString(P_DONE, null))) return;
            if (key.isEmpty()) { p.edit().putString(P_DONE, want).apply(); return; }
            if (!installed(app)) return;
            if (want.equals(missed) && SystemClock.elapsedRealtime() - missedAt < RETRY_MS) return;
            String r = null;
            try {
                Bundle x = new Bundle();
                x.putString("name", name(app, profile));
                Bundle b = app.getContentResolver().call(uri(), "select", key, x);
                r = b == null ? null : b.getString("result");
            } catch (Throwable t) {
                Log.d(TAG, "LumiTube doesn't take an account");
            }
            Log.d(TAG, "LumiTube account for profile " + profile + ": " + r);
            // "later": a video is still playing and LumiTube changes when it stops; ask again next time in case it was closed.
            if ("ok".equals(r) || "same".equals(r)) { missed = null; p.edit().putString(P_DONE, want).apply(); }
            else if ("later".equals(r)) p.edit().remove(P_DONE).apply();   // so going back to the profile before asks again, replacing this one
            else { missed = want; missedAt = SystemClock.elapsedRealtime(); }
        });
    }
}
