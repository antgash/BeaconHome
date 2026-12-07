package com.beacon.home;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * beacon's settings, with the personal ones (look, language, sounds, dock and streaming row) following the
 * active Nuvio profile. Device settings (screensaver, Reduced memory mode, weather, updates, which Nuvio app)
 * stay the same for everyone.
 *
 * Each personal setting has a shared value plus, per profile, an optional value of its own:
 *  - A profile that has never changed a setting uses the shared value.
 *  - The first profile to change a setting changes the shared value, so every profile that hasn't changed it
 *    follows along (one person with several profiles only sets things up once). It "owns" that setting from then on.
 *  - When another profile then changes the same setting, it gets its own value, which it keeps from then on.
 *  - "Use shared settings" drops a profile's own values, so it follows the shared ones again.
 * Each setting is tracked on its own: a profile can have its own language and still follow the shared theme.
 * Settings from before this existed become the shared values, with no owner yet.
 *
 * Everything still goes through {@link U#prefs}, so the rest of beacon reads and writes settings as before.
 */
final class ProfilePrefs implements SharedPreferences {
    /** Settings that follow the profile. Everything else is per device. */
    static final Set<String> PERSONAL = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            L.P_LANG, "theme", "theme_mode", "art_colours", "surface", "focus_glow", "app_style", "cw_style", "cw_rings", "cw_titles", "cw_anim", CwSources.P_ONLY, CwSources.P_LIST,
            "edge", "svc_off", NuvioCollections.P_SRC, NuvioCollections.P_SRC_TITLE, "svc_order", "svc_hidden", HomeActivity.P_SVC_ART, "live_pos", "live_hidden", "pins", Sfx.P_ON, Sfx.P_VOL)));

    private static final String P_ACTIVE = "settings_profile";   // id of the profile whose settings are in use ("" = none known)
    private static final String OWNERS = "home_owners";          // setting -> id of the profile that set the shared value

    private static ProfilePrefs inst;

    static synchronized ProfilePrefs get(Context c) {
        if (inst == null) inst = new ProfilePrefs(c.getApplicationContext() != null ? c.getApplicationContext() : c);
        return inst;
    }

    private final Context app;
    private final SharedPreferences base, owners;
    private volatile String profile;
    private volatile SharedPreferences mine;   // this profile's own values (null: no profile known)
    private final List<OnSharedPreferenceChangeListener> listeners = new CopyOnWriteArrayList<>();

    private ProfilePrefs(Context app) {
        this.app = app;
        base = app.getSharedPreferences("home", Context.MODE_PRIVATE);
        owners = app.getSharedPreferences(OWNERS, Context.MODE_PRIVATE);
        profile = base.getString(P_ACTIVE, "");
        mine = profile.isEmpty() ? null : file(profile);
    }

    private SharedPreferences file(String id) {
        return app.getSharedPreferences("home_profile_" + id.replaceAll("[^A-Za-z0-9_-]", "_"), Context.MODE_PRIVATE);
    }

    // ------------------------------------------------------------------ profiles

    /**
     * Uses the given profile's settings. Returns the personal settings whose value changed (empty when
     * nothing looks different), so Home can update just what it needs, once.
     */
    synchronized Set<String> useProfile(String id) {
        if (id == null) id = "";
        if (id.equals(profile)) return Collections.emptySet();
        Map<String, Object> before = personal();
        profile = id;
        mine = id.isEmpty() ? null : file(id);
        base.edit().putString(P_ACTIVE, id).apply();
        return diff(before, personal());
    }

    /** How many settings the active profile has of its own. */
    int ownCount() {
        SharedPreferences m = mine;
        if (m == null) return 0;
        int n = 0;
        for (String k : m.getAll().keySet()) if (PERSONAL.contains(k)) n++;
        return n;
    }

    boolean hasProfile() { return mine != null; }

    /** Drops the active profile's own values, so it follows the shared ones again. Returns what changed. */
    synchronized Set<String> useShared() {
        SharedPreferences m = mine;
        if (m == null) return Collections.emptySet();
        Map<String, Object> before = personal();
        m.edit().clear().apply();
        return diff(before, personal());
    }

    private Map<String, Object> personal() {
        Map<String, Object> out = new HashMap<>();
        for (String k : PERSONAL) out.put(k, value(k));
        return out;
    }

    private static Set<String> diff(Map<String, Object> a, Map<String, Object> b) {
        Set<String> out = new HashSet<>();
        for (String k : a.keySet()) if (!Objects.equals(a.get(k), b.get(k))) out.add(k);
        return out;
    }

    private Object value(String key) {
        return from(key).getAll().get(key);
    }

    /** Where a setting is read from: the profile's own value when it has one, else the shared one. */
    private SharedPreferences from(String key) {
        SharedPreferences m = mine;
        return m != null && key != null && PERSONAL.contains(key) && m.contains(key) ? m : base;
    }

    /** Where a change goes (see the class comment). Records the owner when it lands on the shared value. */
    private SharedPreferences to(String key, SharedPreferences.Editor ownerEdit) {
        SharedPreferences m = mine;
        String me = profile;
        if (m == null || !PERSONAL.contains(key)) return base;
        if (m.contains(key)) return m;
        String owner = owners.getString(key, "");
        if (owner.isEmpty() || owner.equals(me) || !stillAround(owner)) {
            ownerEdit.putString(key, me);
            return base;
        }
        return m;
    }

    /** False when the owner profile was deleted in Nuvio, so the shared value isn't stuck with nobody to change it. */
    private boolean stillAround(String id) {
        List<NuvioProfiles.Profile> list = NuvioProfiles.cached(app);
        if (list == null) return true;
        for (NuvioProfiles.Profile p : list) if (id.equals(String.valueOf(p.id))) return true;
        return false;
    }

    // ------------------------------------------------------------------ SharedPreferences

    @Override public Map<String, ?> getAll() {
        Map<String, Object> all = new HashMap<>(base.getAll());
        SharedPreferences m = mine;
        if (m != null) for (Map.Entry<String, ?> e : m.getAll().entrySet()) if (PERSONAL.contains(e.getKey())) all.put(e.getKey(), e.getValue());
        return all;
    }

    @Override public String getString(String key, String def) { return from(key).getString(key, def); }
    @Override public Set<String> getStringSet(String key, Set<String> def) { return from(key).getStringSet(key, def); }
    @Override public int getInt(String key, int def) { return from(key).getInt(key, def); }
    @Override public long getLong(String key, long def) { return from(key).getLong(key, def); }
    @Override public float getFloat(String key, float def) { return from(key).getFloat(key, def); }
    @Override public boolean getBoolean(String key, boolean def) { return from(key).getBoolean(key, def); }
    @Override public boolean contains(String key) { return from(key).contains(key); }

    @Override public Editor edit() { return new Ed(); }

    @Override public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {
        if (!listeners.contains(l)) listeners.add(l);
    }

    @Override public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) { listeners.remove(l); }

    private static final Object REMOVE = new Object();

    private final class Ed implements Editor {
        private final Map<String, Object> ops = new LinkedHashMap<>();
        private boolean clear;

        @Override public Editor putString(String k, String v) { ops.put(k, v == null ? REMOVE : v); return this; }
        @Override public Editor putStringSet(String k, Set<String> v) { ops.put(k, v == null ? REMOVE : new HashSet<>(v)); return this; }
        @Override public Editor putInt(String k, int v) { ops.put(k, v); return this; }
        @Override public Editor putLong(String k, long v) { ops.put(k, v); return this; }
        @Override public Editor putFloat(String k, float v) { ops.put(k, v); return this; }
        @Override public Editor putBoolean(String k, boolean v) { ops.put(k, v); return this; }
        @Override public Editor remove(String k) { ops.put(k, REMOVE); return this; }
        @Override public Editor clear() { clear = true; return this; }

        @Override public boolean commit() { return write(true); }
        @Override public void apply() { write(false); }

        @SuppressWarnings("unchecked")
        private boolean write(boolean now) {
            final Set<String> changed = new HashSet<>();
            boolean ok = true;
            synchronized (ProfilePrefs.this) {
                Map<String, Object> before = new HashMap<>();
                for (String k : ops.keySet()) before.put(k, value(k));
                Editor eb = base.edit(), eo = owners.edit();
                SharedPreferences m = mine;
                Editor em = m == null ? null : m.edit();
                if (clear) { eb.clear(); if (em != null) em.clear(); eo.clear(); }
                for (Map.Entry<String, Object> op : ops.entrySet()) {
                    String k = op.getKey();
                    Object v = op.getValue();
                    Editor e = to(k, eo) == base ? eb : em;
                    if (v == REMOVE) e.remove(k);
                    else if (v instanceof String) e.putString(k, (String) v);
                    else if (v instanceof Integer) e.putInt(k, (Integer) v);
                    else if (v instanceof Long) e.putLong(k, (Long) v);
                    else if (v instanceof Float) e.putFloat(k, (Float) v);
                    else if (v instanceof Boolean) e.putBoolean(k, (Boolean) v);
                    else if (v instanceof Set) e.putStringSet(k, (Set<String>) v);
                }
                if (now) {
                    ok = eb.commit();
                    if (em != null) ok &= em.commit();
                    eo.commit();
                } else {
                    eb.apply();
                    if (em != null) em.apply();
                    eo.apply();
                }
                for (String k : ops.keySet()) if (!Objects.equals(before.get(k), value(k))) changed.add(k);
            }
            if (!changed.isEmpty() && !listeners.isEmpty()) {
                Runnable tell = () -> { for (String k : changed) for (OnSharedPreferenceChangeListener l : listeners) l.onSharedPreferenceChanged(ProfilePrefs.this, k); };
                if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) tell.run(); else U.MAIN.post(tell);
            }
            return ok;
        }
    }
}
