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
 * Each profile is either Shared or Personal (Menu > Profiles > Profile settings):
 *  - Shared (the default): it reads and changes the shared values, together with every other Shared profile.
 *  - Personal: it has a full set of its own. Its changes stay its own, and changes made elsewhere never reach it.
 * The first time a profile goes Personal it starts from the shared values, so nothing looks different. Back on Shared,
 * its own set is put aside rather than deleted, and Personal brings it back.
 *
 * Before this, each setting was shared or a profile's own separately. A profile that had any of its own becomes
 * Personal, with the rest filled in from the shared values ({@link #upgrade}), so it looks the same.
 *
 * Everything still goes through {@link U#prefs}, so the rest of beacon reads and writes settings as before.
 */
final class ProfilePrefs implements SharedPreferences {
    /** Settings that follow the profile. Everything else is per device. */
    static final Set<String> PERSONAL = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            L.P_LANG, "theme", "theme_mode", "art_colours", "surface", "focus_glow", "focus_style", "app_style", "cw_style", "cw_rings", "cw_titles", "cw_anim", CwSources.P_ONLY, CwSources.P_LIST,
            "edge", "svc_off", NuvioCollections.P_SRC, NuvioCollections.P_SRC_TITLE, "svc_order", "svc_hidden", HomeActivity.P_SVC_ART, "live_pos", "live_hidden", "pins", Sfx.P_ON, Sfx.P_VOL)));

    private static final String P_ACTIVE = "settings_profile";   // id of the profile whose settings are in use ("" = none known)
    private static final String UNIQUE = "unique";               // in a profile's own file: Personal (true) or Shared; the choice was called Unique at first

    private static ProfilePrefs inst;

    static synchronized ProfilePrefs get(Context c) {
        if (inst == null) inst = new ProfilePrefs(c.getApplicationContext() != null ? c.getApplicationContext() : c);
        return inst;
    }

    private final Context app;
    private final SharedPreferences base;
    private volatile String profile;
    private volatile SharedPreferences mine;   // the active profile's own values (null: it is Shared, or no profile is known)
    private final List<OnSharedPreferenceChangeListener> listeners = new CopyOnWriteArrayList<>();

    private ProfilePrefs(Context app) {
        this.app = app;
        base = app.getSharedPreferences("home", Context.MODE_PRIVATE);
        profile = base.getString(P_ACTIVE, "");
        mine = own(profile);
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
        mine = own(id);
        base.edit().putString(P_ACTIVE, id).apply();
        return diff(before, personal());
    }

    boolean hasProfile() { return !profile.isEmpty(); }

    /** True when the active profile uses its own settings, false when it uses the shared ones. */
    boolean unique() { return mine != null; }

    /** Switches the active profile between its own settings and the shared ones. Returns what changed. */
    synchronized Set<String> setUnique(boolean on) {
        if (profile.isEmpty() || on == unique()) return Collections.emptySet();
        Map<String, Object> before = personal();
        SharedPreferences f = file(profile);
        if (on) {
            Editor e = f.edit().putBoolean(UNIQUE, true);
            if (!hasOwn(f)) fill(f, e);   // the first time: start from the shared values
            e.apply();
            mine = f;
        } else {
            Editor e = f.edit();
            if (sameAsShared(f)) e.clear();   // nothing of its own to keep: next time starts from the shared values again
            e.putBoolean(UNIQUE, false).apply();
            mine = null;
        }
        return diff(before, personal());
    }

    /** The profile's own values if it is Personal, else null. */
    private SharedPreferences own(String id) {
        if (id.isEmpty()) return null;
        SharedPreferences f = file(id);
        if (!f.contains(UNIQUE)) upgrade(f);
        return f.getBoolean(UNIQUE, false) ? f : null;
    }

    /** Once per profile: one that had some settings of its own from before Shared / Personal becomes Personal, looking the same. */
    private void upgrade(SharedPreferences f) {
        if (!hasOwn(f)) return;
        Editor e = f.edit().putBoolean(UNIQUE, true);
        fill(f, e);
        e.apply();
    }

    private static boolean hasOwn(SharedPreferences f) {
        for (String k : f.getAll().keySet()) if (PERSONAL.contains(k)) return true;
        return false;
    }

    private boolean sameAsShared(SharedPreferences f) {
        Map<String, ?> a = f.getAll(), b = base.getAll();
        for (String k : PERSONAL) if (!Objects.equals(a.get(k), b.get(k))) return false;
        return true;
    }

    /** Copies the shared value of every personal setting the profile has no value for. */
    private void fill(SharedPreferences f, Editor e) {
        Map<String, ?> shared = base.getAll();
        for (String k : PERSONAL) if (!f.contains(k) && shared.get(k) != null) put(e, k, shared.get(k));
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
        return at(key).getAll().get(key);
    }

    /** Where a setting is read from and written to: the profile's own values when it is Personal, else the shared ones. */
    private SharedPreferences at(String key) {
        SharedPreferences m = mine;
        return m != null && key != null && PERSONAL.contains(key) ? m : base;
    }

    @SuppressWarnings("unchecked")
    private static void put(Editor e, String k, Object v) {
        if (v instanceof String) e.putString(k, (String) v);
        else if (v instanceof Integer) e.putInt(k, (Integer) v);
        else if (v instanceof Long) e.putLong(k, (Long) v);
        else if (v instanceof Float) e.putFloat(k, (Float) v);
        else if (v instanceof Boolean) e.putBoolean(k, (Boolean) v);
        else if (v instanceof Set) e.putStringSet(k, new HashSet<>((Set<String>) v));
    }

    // ------------------------------------------------------------------ SharedPreferences

    @Override public Map<String, ?> getAll() {
        Map<String, Object> all = new HashMap<>(base.getAll());
        SharedPreferences m = mine;
        if (m != null) {
            all.keySet().removeAll(PERSONAL);
            for (Map.Entry<String, ?> e : m.getAll().entrySet()) if (PERSONAL.contains(e.getKey())) all.put(e.getKey(), e.getValue());
        }
        return all;
    }

    @Override public String getString(String key, String def) { return at(key).getString(key, def); }
    @Override public Set<String> getStringSet(String key, Set<String> def) { return at(key).getStringSet(key, def); }
    @Override public int getInt(String key, int def) { return at(key).getInt(key, def); }
    @Override public long getLong(String key, long def) { return at(key).getLong(key, def); }
    @Override public float getFloat(String key, float def) { return at(key).getFloat(key, def); }
    @Override public boolean getBoolean(String key, boolean def) { return at(key).getBoolean(key, def); }
    @Override public boolean contains(String key) { return at(key).contains(key); }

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

        private boolean write(boolean now) {
            final Set<String> changed = new HashSet<>();
            boolean ok = true;
            synchronized (ProfilePrefs.this) {
                Map<String, Object> before = new HashMap<>();
                for (String k : ops.keySet()) before.put(k, value(k));
                Editor eb = base.edit();
                SharedPreferences m = mine;
                Editor em = m == null ? null : m.edit();
                if (clear) { eb.clear(); if (em != null) em.clear().putBoolean(UNIQUE, true); }
                for (Map.Entry<String, Object> op : ops.entrySet()) {
                    String k = op.getKey();
                    Object v = op.getValue();
                    Editor e = at(k) == base ? eb : em;
                    if (v == REMOVE) e.remove(k); else put(e, k, v);
                }
                if (now) {
                    ok = eb.commit();
                    if (em != null) ok &= em.commit();
                } else {
                    eb.apply();
                    if (em != null) em.apply();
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
