package com.beacon.home;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The active Nuvio Beacon profile's collections (the rows of folders made in Nuvio's collection editor), so one can
 * fill beacon's streaming row. Only names and folder artwork come over: what's inside a folder stays in Nuvio, and
 * selecting a folder opens it there.
 *
 * The last list per profile is kept on disk (a few KB), so Home shows the row at once; it is refreshed in the
 * background when Home opens. Only Nuvio Beacon offers this (call "collections" on its launcher provider).
 */
final class NuvioCollections {
    private static final String TAG = "BeaconCollections";
    private static final String METHOD = "collections";
    private static final String STORE = "nuvio_collections";
    private static final long REFRESH_EVERY_MS = 3 * 60_000L;

    /** Pref (personal, per profile): "" = the streaming services, otherwise the id of the collection shown. */
    static final String P_SRC = "svc_src";
    /** Pref (personal): that collection's name, shown in the menu before Nuvio has answered. */
    static final String P_SRC_TITLE = "svc_src_title";

    static final class Folder {
        String id, title, cover, gif, emoji, shape, backdrop, logo;
        boolean hideTitle;
        boolean landscape() { return "landscape".equals(shape); }
    }

    static final class Collection {
        String id, title;
        final List<Folder> folders = new ArrayList<>();
    }

    private static long fetchedAt;
    private static int fetchedFor = Integer.MIN_VALUE;

    private NuvioCollections() {}

    private static SharedPreferences store(Context c) {
        return c.getApplicationContext().getSharedPreferences(STORE, Context.MODE_PRIVATE);
    }

    /** The last list Nuvio Beacon gave for this profile, or null when it never has. */
    static List<Collection> cached(Context c, int profileId) {
        if (profileId < 0) profileId = store(c).getInt("last", -1);   // the profile isn't known yet: the last one seen
        String raw = store(c).getString("p_" + profileId, null);
        return raw == null ? null : parse(raw);
    }

    static Collection find(List<Collection> list, String id) {
        if (list == null || TextUtils.isEmpty(id)) return null;
        for (Collection x : list) if (id.equals(x.id)) return x;
        return null;
    }

    /**
     * Asks Nuvio Beacon for the active profile's collections. [pull] lets it fetch them from the Nuvio account first
     * (so a change made on another device shows), [force] skips its few-minute limit on that. The answer is saved and
     * handed to [done] on the main thread: the profile id and the list, or null when Nuvio Beacon can't answer
     * (not installed, or a version without collections).
     */
    static void fetch(Context c, final boolean pull, final boolean force, final Consumer<Result> done) {
        final Context app = c.getApplicationContext();
        U.IO.execute(() -> {
            Result r = null;
            try {
                Bundle ex = new Bundle();
                ex.putBoolean("pull", pull);
                ex.putBoolean("force", force);
                Uri uri = NuvioProfiles.uri(U.NUVIO_BEACON);
                Bundle b = app.getContentResolver().call(uri, METHOD, null, ex);
                String json = b == null ? null : b.getString("json");
                if (json != null) {
                    JSONObject o = new JSONObject(json);
                    int profile = o.optInt("profile", -1);
                    String list = o.optJSONArray("collections") != null ? o.getJSONArray("collections").toString() : "[]";
                    SharedPreferences s = store(app);
                    boolean changed = !list.equals(s.getString("p_" + profile, null));
                    SharedPreferences.Editor e = s.edit().putInt("last", profile);
                    if (changed) e.putString("p_" + profile, list);
                    e.apply();
                    r = new Result(profile, parse(list), changed);
                    fetchedAt = android.os.SystemClock.elapsedRealtime();
                    fetchedFor = profile;
                }
            } catch (Throwable t) {
                Log.d(TAG, "collections not offered: " + t);
            }
            final Result fr = r;
            if (done != null) U.MAIN.post(() -> done.accept(fr));
        });
    }

    /** Like {@link #fetch} with a pull, but at most every few minutes for the same profile. */
    static void refresh(Context c, int profileId, Consumer<Result> done) {
        long now = android.os.SystemClock.elapsedRealtime();
        if (profileId == fetchedFor && fetchedAt != 0 && now - fetchedAt < REFRESH_EVERY_MS) return;
        fetchedAt = now;
        fetchedFor = profileId;
        fetch(c, true, false, done);
    }

    static final class Result {
        final int profile;
        final List<Collection> list;
        /** The list differs from the one saved before. */
        final boolean changed;
        Result(int profile, List<Collection> list, boolean changed) { this.profile = profile; this.list = list; this.changed = changed; }
    }

    /** Opens the folder in Nuvio Beacon (in the active profile, without asking who's watching). */
    static boolean open(Context c, String collectionId, String folderId) {
        Intent i = c.getPackageManager().getLeanbackLaunchIntentForPackage(U.NUVIO_BEACON);
        if (i == null) i = c.getPackageManager().getLaunchIntentForPackage(U.NUVIO_BEACON);
        if (i == null) return false;
        i.putExtra("launchMode", "folder");
        i.putExtra("collectionId", collectionId);
        i.putExtra("folderId", folderId);
        // CLEAR_TOP + SINGLE_TOP: a Nuvio Beacon that is already open still gets it (onNewIntent).
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        if (!Apps.start(c, i)) return false;
        Apps.noteLaunch(c, U.NUVIO_BEACON);
        return true;
    }

    private static List<Collection> parse(String raw) {
        List<Collection> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(raw);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Collection col = new Collection();
                col.id = o.optString("id", "");
                col.title = o.optString("title", "");
                JSONArray fs = o.optJSONArray("folders");
                if (fs != null) for (int j = 0; j < fs.length(); j++) {
                    JSONObject f = fs.getJSONObject(j);
                    Folder fo = new Folder();
                    fo.id = f.optString("id", "");
                    fo.title = f.optString("title", "");
                    fo.cover = str(f, "cover");
                    fo.gif = str(f, "gif");
                    fo.emoji = str(f, "emoji");
                    fo.shape = f.optString("shape", "square");
                    fo.backdrop = str(f, "backdrop");
                    fo.logo = str(f, "logo");
                    fo.hideTitle = f.optBoolean("hide_title");
                    if (!fo.id.isEmpty()) col.folders.add(fo);
                }
                if (!col.id.isEmpty()) out.add(col);
            }
        } catch (Throwable t) {
            Log.w(TAG, "parse", t);
        }
        return out;
    }

    private static String str(JSONObject o, String k) {
        String v = o.isNull(k) ? null : o.optString(k, null);
        return TextUtils.isEmpty(v) ? null : v;
    }
}
