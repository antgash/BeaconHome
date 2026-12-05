package com.beacon.home;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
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
 * The favourites' order (pref guide_fav_order: newest added at the end, or as you rearranged them) travels with
 * the list. An older copy of the other app that sends no order just keeps ours, with its new keys at the end.
 *
 * {@link #sync} does IPC (and may start the other app's process), so call it off the main thread.
 * This file is the same in beacon and the Live TV app apart from the package and {@link #PEER}.
 */
final class FavSync {
    private static final String TAG = "FavSync";

    static final String P_FAV = "guide_fav", P_TIME = "guide_fav_t", P_ID = "guide_fav_id", P_PEER = "guide_fav_peer",
            P_ORDER = "guide_fav_order";
    static final String PERMISSION = "com.beacon.permission.LIVE_TV_FAVOURITES";
    static final String AUTH_SUFFIX = ".favs";
    static final String PEER = "com.horizon.livetv";

    static final String M_GET = "get", M_PUT = "put";
    static final String K_KEYS = "keys", K_TIME = "time", K_ID = "id", K_ORDER = "order";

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

    /** True once an order has been saved (before that, the guide shows favourites in channel order and saves it). */
    static boolean hasOrder(Context c) { return prefs(c).contains(P_ORDER); }

    /** The favourites in their order: every key once, any without a place yet at the end. */
    static List<String> order(Context c) {
        return tidy(Arrays.asList(prefs(c).getString(P_ORDER, "").split("\n")), favs(c));
    }

    /** The order kept to the keys in the set, each once, with any the order doesn't have added at the end. */
    static List<String> tidy(List<String> order, Set<String> set) {
        List<String> out = new ArrayList<>();
        if (order != null) for (String k : order) if (set.contains(k) && !out.contains(k)) out.add(k);
        List<String> rest = new ArrayList<>();
        for (String k : set) if (!out.contains(k)) rest.add(k);
        Collections.sort(rest);
        out.addAll(rest);
        return out;
    }

    private static String join(List<String> l) {
        StringBuilder b = new StringBuilder();
        for (String k : l) { if (b.length() > 0) b.append('\n'); b.append(k); }
        return b.toString();
    }

    /** Saves a change made in this app's guide. Follow with {@link #sync} (off the main thread) to pass it on. */
    static synchronized void save(Context c, Set<String> favs, List<String> order) {
        prefs(c).edit().putStringSet(P_FAV, new HashSet<>(favs)).putString(P_ORDER, join(tidy(order, favs)))
                .putLong(P_TIME, System.currentTimeMillis()).apply();
    }

    // ------------------------------------------------------------------ provider side

    static synchronized Bundle get(Context c) {
        Bundle b = new Bundle();
        b.putStringArray(K_KEYS, favs(c).toArray(new String[0]));
        b.putStringArray(K_ORDER, order(c).toArray(new String[0]));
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
        if (keys != null && t >= p.getLong(P_TIME, 0)) {
            Set<String> set = new HashSet<>(Arrays.asList(keys));
            String[] o = in.getStringArray(K_ORDER);
            e.putStringSet(P_FAV, set).putString(P_ORDER, join(tidy(o != null ? Arrays.asList(o) : order(c), set))).putLong(P_TIME, t);
        }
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
            String[] to = r.getStringArray(K_ORDER);
            long theirT = r.getLong(K_TIME, 0);
            String theirId = r.getString(K_ID, "");
            Set<String> before, out;
            List<String> beforeOrder, outOrder, theirOrder;
            long outT;
            boolean met;
            synchronized (FavSync.class) {
                SharedPreferences p = prefs(app);
                before = favs(app);
                beforeOrder = order(app);
                // an older copy of the other app sends no order: go by ours
                theirOrder = tidy(to != null ? Arrays.asList(to) : beforeOrder, theirs);
                long myT = p.getLong(P_TIME, 0);
                met = theirId.equals(p.getString(P_PEER, ""));
                if (!met) {                         // first time (or a reinstall): keep everything from both
                    out = new HashSet<>(before); out.addAll(theirs);
                    List<String> both = new ArrayList<>(beforeOrder); both.addAll(theirOrder);
                    outOrder = tidy(both, out);
                    outT = Math.max(System.currentTimeMillis(), Math.max(myT, theirT));
                } else if (theirT > myT) {          // theirs is newer
                    out = theirs; outOrder = theirOrder; outT = theirT;
                } else {                            // ours is newer, or they're the same
                    out = before; outOrder = beforeOrder; outT = myT;
                }
                SharedPreferences.Editor e = p.edit().putString(P_PEER, theirId);
                if (!out.equals(before) || !outOrder.equals(beforeOrder) || outT != myT)
                    e.putStringSet(P_FAV, new HashSet<>(out)).putString(P_ORDER, join(outOrder)).putLong(P_TIME, outT);
                e.apply();
            }
            if (!met || !out.equals(theirs) || !outOrder.equals(theirOrder) || to == null || outT != theirT) {   // first meeting: tell them who we are too
                Bundle b = new Bundle();
                b.putStringArray(K_KEYS, out.toArray(new String[0]));
                b.putStringArray(K_ORDER, outOrder.toArray(new String[0]));
                b.putLong(K_TIME, outT);
                b.putString(K_ID, id(app));
                app.getContentResolver().call(uri, M_PUT, null, b);
            }
            return !out.equals(before) || !outOrder.equals(beforeOrder);
        } catch (Exception e) {
            Log.w(TAG, "sync", e);
            return false;
        }
    }

    private static String[] nonNull(String[] a) { return a == null ? new String[0] : a; }
}
