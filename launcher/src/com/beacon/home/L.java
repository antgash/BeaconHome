package com.beacon.home;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.text.TextUtils;

import java.util.Locale;

/**
 * beacon's language. By default it follows the TV's own language (one without a translation shows English). System > Language can pick one instead. Every piece of on-screen text goes
 * through here, so a change shows as soon as Home is rebuilt, with no restart.
 */
final class L {
    static final String P_LANG = "app_lang"; // "" = device language, else one of CODES
    static final String[] CODES = {"", "en", "id", "de", "es", "fr", "it", "pl", "pt", "vi", "tr", "ru", "hi"};

    private static Resources cached;
    private static String cachedTag;

    private L() {}

    static String code(Context c) { return U.prefs(c).getString(P_LANG, ""); }

    /** The locale beacon shows: the chosen language, or the TV's own. */
    static Locale locale(Context c) {
        String code = code(c);
        if ("pt".equals(code)) return new Locale("pt", "BR");
        if (!TextUtils.isEmpty(code)) return new Locale(code);
        Locale sys = Resources.getSystem().getConfiguration().getLocales().get(0);
        return sys == null ? Locale.ENGLISH : sys;
    }

    static Resources res(Context c) {
        Locale loc = locale(c);
        String tag = loc.toLanguageTag();
        Resources r = cached;
        if (r == null || !tag.equals(cachedTag)) {
            Context app = c.getApplicationContext() != null ? c.getApplicationContext() : c;
            Configuration conf = new Configuration(app.getResources().getConfiguration());
            conf.setLocale(loc);
            r = app.createConfigurationContext(conf).getResources();
            cached = r;
            cachedTag = tag;
            Locale.setDefault(loc); // dates, times and numbers follow too
        }
        return r;
    }

    /** A translated string, with arguments filled in when given. */
    static String s(Context c, int id, Object... args) {
        Resources r = res(c);
        return args.length == 0 ? r.getString(id) : r.getString(id, args);
    }

    /** A translated string that changes with a number ("1 app hidden", "5 apps hidden"); the number is %1$d. */
    static String p(Context c, int id, int n, Object... more) {
        Object[] a = new Object[more.length + 1];
        a[0] = n;
        System.arraycopy(more, 0, a, 1, more.length);
        return res(c).getQuantityString(id, n, a);
    }

    /** The language row's value: what each choice is called, in its own language. */
    static String name(Context c, String code) {
        switch (code) {
            case "en": return "English";
            case "id": return "Bahasa Indonesia";
            case "de": return "Deutsch";
            case "es": return "Español";
            case "fr": return "Français";
            case "it": return "Italiano";
            case "pl": return "Polski";
            case "pt": return "Português (Brasil)";
            case "vi": return "Tiếng Việt";
            case "tr": return "Türkçe";
            case "ru": return "Русский";
            case "hi": return "हिन्दी";
            default: return s(c, R.string.lang_device);
        }
    }

    static void set(Context c, String code) {
        U.prefs(c).edit().putString(P_LANG, code).apply();
        reset();
    }

    static void reset() { cached = null; cachedTag = null; }
}
