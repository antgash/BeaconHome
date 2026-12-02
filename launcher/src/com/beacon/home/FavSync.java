package com.beacon.home;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Keeps Live TV favourites the same in beacon's guide and the Live TV app when both are installed.
 *
 * Each app keeps its own list (pref guide_fav, "cc:id" keys) and serves it to the other through {@link FavProvider},
 * guarded by a signature permission both apps declare (they're signed with the same key). Each list carries the
 * time it last changed; on sync the newer list wins and is copied to the older side. The first time the two apps
 * meet (or after either is reinstalled, which gives it a new id), the lists are merged instead so nothing is lost.
 * Without the other app, nothing happens and each app just keeps its own list.
 *
 * {@link #sync} does IPC (and may start the other app's process), so call it off the main thread.
 * This file is the same in beacon and the Live TV app apart from the package and {@link #PEER}.
 */
final class FavSync {
    private static final String TAG = "FavSync";

    static final String P_FAV = "guide_fav", P_TIME = "guide_fav_t", P_ID = "guide_fav_id", P_PEER = "guide_fav_peer";
    static final String PERMISSION = "com.beacon.permission.LIVE_TV_FAVOURITES";
    static final String AUTH_SUFFIX = ".favs";
    static final String PEER = "com.horizon.livetv";

    static final String M_GET = "get", M_PUT = "put";
    static final String K_KEYS = "keys", K_TIME = "time", K_ID = "id";

    private FavSync() {}

    private static SharedPreferences prefs(Context c) { return U.prefs(c); }

    /** This install's id, made on first use. A reinstall gets a new one, which makes the other app merge again. */
    static synchronized String id(Context c) {
        SharedPreferences p = prefs(c);
        String id = p.getString(P_ID, null);
        if (id == null) { id = UUID.randomUUID().toString(); p.edit().putString(P_ID, id).apply(); }
        return id;
    }

    static Set<String> favs(Context c) { return new HashSet<>(prefs(c).getStringSet(P_FAV, new HashSet<>())); }

    /** Saves a change made in this app's guide. Follow with {@link #sync} (off the main thread) to pass it on. */
    static synchronized void save(Context c, Set<String> favs) {
        prefs(c).edit().putStringSet(P_FAV, new HashSet<>(favs)).putLong(P_TIME, System.currentTimeMillis()).apply();
    }

    // ------------------------------------------------------------------ provider side

    static synchronized Bundle get(Context c) {
        Bundle b = new Bundle();
        b.putStringArray(K_KEYS, favs(c).toArray(new String[0]));
        b.putLong(K_TIME, prefs(c).getLong(P_TIME, 0));
        b.putString(K_ID, id(c));
        return b;
    }

    /** The other app sends its list: take it if it's at least as new as ours, and remember who sent it. */
    static synchronized Bundle put(Context c, Bundle in) {
        SharedPreferences p = prefs(c);
        String[] keys = in.getStringArray(K_KEYS);
        long t = in.getLong(K_TIME, 0);
        SharedPreferences.Editor e = p.edit();
        String from = in.getString(K_ID);
        if (from != null) e.putString(P_PEER, from);
        if (keys != null && t >= p.getLong(P_TIME, 0)) e.putStringSet(P_FAV, new HashSet<>(Arrays.asList(keys))).putLong(P_TIME, t);
        e.apply();
        return get(c);
    }

    // ------------------------------------------------------------------ caller side

    /**
     * Brings this app's list and the other app's list together. Returns true when this app's list changed
     * (so the guide should reload it). Does nothing, and returns false, when the other app isn't installed.
     */
    static boolean sync(Context c) {
        Context app = c.getApplicationContext() != null ? c.getApplicationContext() : c;
        try {
            if (app.getPackageManager().resolveContentProvider(PEER + AUTH_SUFFIX, 0) == null) return false;
            Uri uri = Uri.parse("content://" + PEER + AUTH_SUFFIX);
            Bundle r = app.getContentResolver().call(uri, M_GET, null, null);
            if (r == null) return false;
            Set<String> theirs = new HashSet<>(Arrays.asList(nonNull(r.getStringArray(K_KEYS))));
            long theirT = r.getLong(K_TIME, 0);
            String theirId = r.getString(K_ID, "");
            Set<String> before, out;
            long outT;
            boolean met;
            synchronized (FavSync.class) {
                SharedPreferences p = prefs(app);
                before = favs(app);
                long myT = p.getLong(P_TIME, 0);
                met = theirId.equals(p.getString(P_PEER, ""));
                if (!met) {                         // first time (or a reinstall): keep everything from both
                    out = new HashSet<>(before); out.addAll(theirs);
                    outT = Math.max(System.currentTimeMillis(), Math.max(myT, theirT));
                } else if (theirT > myT) {          // theirs is newer
                    out = theirs; outT = theirT;
                } else {                            // ours is newer, or they're the same
                    out = before; outT = myT;
                }
                SharedPreferences.Editor e = p.edit().putString(P_PEER, theirId);
                if (!out.equals(before) || outT != myT) e.putStringSet(P_FAV, new HashSet<>(out)).putLong(P_TIME, outT);
                e.apply();
            }
            if (!met || !out.equals(theirs) || outT != theirT) {   // first meeting: tell them who we are too
                Bundle b = new Bundle();
                b.putStringArray(K_KEYS, out.toArray(new String[0]));
                b.putLong(K_TIME, outT);
                b.putString(K_ID, id(app));
                app.getContentResolver().call(uri, M_PUT, null, b);
            }
            return !out.equals(before);
        } catch (Exception e) {
            Log.w(TAG, "sync", e);
            return false;
        }
    }

    private static String[] nonNull(String[] a) { return a == null ? new String[0] : a; }
}
