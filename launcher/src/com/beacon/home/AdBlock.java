package com.beacon.home;

import android.content.Context;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * System > Ad blocking. Points the TV's Private DNS at an ad-blocking DNS (AdGuard, or the user's own NextDNS),
 * so ads are blocked for every app, not only beacon. It's set once through the device's network-debugging port
 * (AdbLocal), so nothing keeps running. With a NextDNS API key, the known bad ad domains are added to the
 * user's NextDNS denylist as well.
 */
final class AdBlock {
    static final String OFF = "off", ADGUARD = "adguard", NEXTDNS = "nextdns";
    static final String P_MODE = "adblock_mode", P_ID = "nextdns_id", P_KEY = "nextdns_key";   // per device

    /** Pop-under / redirect ("Autoclick") and web-ad domains used by Sportzx 3.2 (static review, Nov 2026). */
    static final String[] SPORTZX_ADS = {
            "amrox.org", "elementarywhole.com", "prahmnatured.com", "hai8g.com", "scatteramarth.com",
            "goldfishouncereburial.com", "predictivadnetwork.com", "sportzxads.pages.dev",
    };

    private AdBlock() {}

    static String mode(Context c) { return U.prefs(c).getString(P_MODE, OFF); }

    /** Lowercase letters and digits only: a NextDNS configuration id, as typed or pasted. */
    static String cleanId(String s) {
        s = s == null ? "" : s.trim().toLowerCase(java.util.Locale.ROOT);
        if (s.endsWith(".dns.nextdns.io")) s = s.substring(0, s.length() - ".dns.nextdns.io".length());
        if (s.startsWith("https://dns.nextdns.io/")) s = s.substring("https://dns.nextdns.io/".length());
        return s.replaceAll("[^a-z0-9]", "");
    }

    /** The shell command that switches Private DNS. */
    static String command(String mode, String id) {
        if (ADGUARD.equals(mode)) return dns("dns.adguard-dns.com");
        if (NEXTDNS.equals(mode)) return dns(cleanId(id) + ".dns.nextdns.io");
        return "settings put global private_dns_mode opportunistic; settings delete global private_dns_specifier";
    }

    private static String dns(String host) {
        return "settings put global private_dns_specifier " + host + "; settings put global private_dns_mode hostname";
    }

    /** Adds SPORTZX_ADS to the NextDNS denylist. Returns how many are on it now, or -1 if the API refused. */
    static int addToNextDns(String id, String key) {
        int ok = 0;
        for (String d : SPORTZX_ADS) {
            HttpURLConnection con = null;
            try {
                con = (HttpURLConnection) new URL("https://api.nextdns.io/profiles/" + cleanId(id) + "/denylist").openConnection();
                con.setConnectTimeout(8000);
                con.setReadTimeout(12000);
                con.setRequestMethod("POST");
                con.setDoOutput(true);
                con.setRequestProperty("X-Api-Key", key.trim());
                con.setRequestProperty("Content-Type", "application/json");
                try (OutputStream out = con.getOutputStream()) {
                    out.write(("{\"id\":\"" + d + "\",\"active\":true}").getBytes(StandardCharsets.UTF_8));
                }
                int code = con.getResponseCode();
                if (code == 401 || code == 403 || code == 404) return -1;   // wrong key or id: stop early
                if (code / 100 == 2 || code == 409) ok++;                     // 409: already on the list
            } catch (Throwable ignored) {
            } finally {
                if (con != null) con.disconnect();
            }
        }
        return ok == 0 ? -1 : ok;
    }
}
