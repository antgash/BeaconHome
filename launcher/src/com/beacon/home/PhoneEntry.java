package com.beacon.home;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Lets a phone on the same Wi-Fi fill in a form for the TV (typing a 40-character API key with a remote is no fun).
 * A tiny web server on the TV serves one page at a random path, shown as a QR code; when the phone sends the form,
 * the values go to the callback and the server stops. It also stops after 10 minutes or when stop() is called.
 */
final class PhoneEntry {
    interface Result { void got(Map<String, String> fields); }
    /** Called on the main thread the first time a phone opens the page. */
    interface Opened { void opened(); }

    /** One form field: name, label, whether it's a password-style box, and its current value. */
    static final class Field {
        final String name, label, value;
        final boolean secret;
        Field(String name, String label, boolean secret, String value) {
            this.name = name; this.label = label; this.secret = secret; this.value = value == null ? "" : value;
        }
    }

    private final String title, saveLabel, doneText;
    private final Field[] fields;
    private final Result result;
    private final String token;
    private volatile ServerSocket server;
    private volatile boolean done, seen;
    private volatile Opened onOpened;

    PhoneEntry(String title, String saveLabel, String doneText, Field[] fields, Result result) {
        this.title = title;
        this.saveLabel = saveLabel;
        this.doneText = doneText;
        this.fields = fields;
        this.result = result;
        byte[] r = new byte[9];
        new SecureRandom().nextBytes(r);
        StringBuilder t = new StringBuilder();
        for (byte b : r) t.append(String.format("%02x", b & 0xff));
        token = t.toString();
    }

    void onOpened(Opened o) { onOpened = o; }

    /** Starts listening; returns the URL to put in the QR code, or null when the TV has no local network address. */
    String start(android.content.Context ctx) {
        String ip = localIp(ctx);
        if (ip == null) return null;
        try {
            final ServerSocket ss = new ServerSocket(0);
            server = ss;
            Thread th = new Thread(() -> loop(ss), "beacon-phone-entry");
            th.setDaemon(true);
            th.start();
            U.MAIN.postDelayed(this::stop, 10 * 60_000L);
            return "http://" + ip + ":" + ss.getLocalPort() + "/" + token;
        } catch (Throwable t) {
            return null;
        }
    }

    void stop() {
        done = true;
        ServerSocket ss = server;
        server = null;
        if (ss != null) try { ss.close(); } catch (Throwable ignored) {}
    }

    /**
     * Each connection gets its own short-lived thread: phone browsers open spare connections that send nothing (and
     * Chrome may first try https), and served one at a time those held the real page up for 8 seconds each.
     */
    private void loop(ServerSocket ss) {
        while (!done) {
            final Socket s;
            try {
                s = ss.accept();
            } catch (Throwable t) {
                if (ss.isClosed()) return;
                continue;
            }
            try {
                Thread th = new Thread(() -> {
                    try (Socket c = s) {
                        c.setSoTimeout(8000);
                        handle(c);
                    } catch (Throwable ignored) {}
                }, "beacon-phone-entry-conn");
                th.setDaemon(true);
                th.start();
            } catch (Throwable t) {
                try { s.close(); } catch (Throwable ignored) {}
            }
        }
    }

    private void handle(Socket s) throws Exception {
        InputStream in = new java.io.BufferedInputStream(s.getInputStream());
        // A TLS hello (Chrome trying https first): close straight away so the browser falls back to http quickly.
        in.mark(1);
        int first0 = in.read();
        if (first0 < 0 || first0 == 0x16) return;
        in.reset();
        String head = readHead(in);
        if (head == null) return;
        String first = head.substring(0, Math.max(0, head.indexOf("\r\n")));
        String[] parts = first.split(" ");
        if (parts.length < 2 || !parts[1].equals("/" + token)) { reply(s, "404 Not Found", "Not found"); return; }
        if (parts[0].equals("POST")) {
            int len = 0;
            for (String line : head.split("\r\n"))
                if (line.toLowerCase(java.util.Locale.ROOT).startsWith("content-length:")) len = Integer.parseInt(line.substring(15).trim());
            if (len <= 0 || len > 4096) { reply(s, "400 Bad Request", "Bad request"); return; }
            byte[] body = new byte[len];
            int got = 0;
            while (got < len) {
                int n = in.read(body, got, len - got);
                if (n < 0) break;
                got += n;
            }
            final Map<String, String> f = new HashMap<>();
            for (String kv : new String(body, 0, got, StandardCharsets.UTF_8).split("&")) {
                int eq = kv.indexOf('=');
                if (eq > 0) f.put(URLDecoder.decode(kv.substring(0, eq), "UTF-8"), URLDecoder.decode(kv.substring(eq + 1), "UTF-8").trim());
            }
            synchronized (this) {
                if (done) { reply(s, "200 OK", page(true)); return; }
                done = true;
            }
            reply(s, "200 OK", page(true));
            U.MAIN.post(() -> { stop(); result.got(f); });
        } else {
            reply(s, "200 OK", page(false));
            if (!seen) {
                seen = true;
                final Opened o = onOpened;
                if (o != null) U.MAIN.post(o::opened);
            }
        }
    }

    private static String readHead(InputStream in) throws Exception {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        int c, state = 0;
        while ((c = in.read()) >= 0) {
            b.write(c);
            if (b.size() > 8192) return null;
            state = c == '\r' ? (state == 2 ? 3 : 1) : (c == '\n' && (state == 1 || state == 3)) ? state + 1 : 0;
            if (state == 4) return b.toString("UTF-8");
        }
        return null;
    }

    private static void reply(Socket s, String status, String html) throws Exception {
        byte[] body = html.getBytes(StandardCharsets.UTF_8);
        OutputStream out = s.getOutputStream();
        out.write(("HTTP/1.1 " + status + "\r\nContent-Type: text/html; charset=utf-8\r\nCache-Control: no-store\r\n"
                + "Content-Length: " + body.length + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(body);
        out.flush();
    }

    private String page(boolean saved) {
        StringBuilder h = new StringBuilder("<!doctype html><html><head><meta charset=utf-8>"
                + "<meta name=viewport content='width=device-width,initial-scale=1'><title>beacon</title><style>"
                + "body{margin:0;font:16px system-ui,sans-serif;background:#0b0f1a;color:#eef2ff;padding:24px 16px}"
                + "h1{font-size:20px;margin:0 0 20px}label{display:block;font-size:14px;opacity:.75;margin:16px 0 6px}"
                + "input{box-sizing:border-box;width:100%;padding:12px;border-radius:10px;border:1px solid #33405e;background:#141b2d;color:#fff;font-size:16px}"
                + "button{margin-top:24px;width:100%;padding:14px;border:0;border-radius:10px;background:#5ad1ff;color:#0b0f1a;font-size:17px;font-weight:600}"
                + "</style></head><body><h1>beacon · ").append(esc(title)).append("</h1>");
        if (saved) {
            h.append("<p>").append(esc(doneText)).append("</p>");
        } else {
            h.append("<form method=post action='/").append(token).append("'>");
            for (Field f : fields)
                h.append("<label>").append(esc(f.label)).append("</label><input name='").append(f.name)
                        .append("' autocomplete=off autocapitalize=off spellcheck=false value='").append(esc(f.value)).append("'>");
            h.append("<button type=submit>").append(esc(saveLabel)).append("</button></form>");
        }
        return h.append("</body></html>").toString();
    }

    private static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("'", "&#39;").replace("\"", "&quot;");
    }

    /**
     * The TV's address on the home network. Asks Android which network is the Wi-Fi or Ethernet one first; listing the
     * network interfaces directly can pick Wi-Fi Direct (p2p, 192.168.49.x) or come back empty on newer Android.
     */
    static String localIp(android.content.Context ctx) {
        try {
            android.net.ConnectivityManager cm = ctx.getSystemService(android.net.ConnectivityManager.class);
            java.util.List<android.net.Network> nets = new java.util.ArrayList<>();
            android.net.Network active = cm.getActiveNetwork();
            if (active != null) nets.add(active);
            for (android.net.Network n : cm.getAllNetworks()) if (!n.equals(active)) nets.add(n);
            for (android.net.Network n : nets) {
                android.net.NetworkCapabilities nc = cm.getNetworkCapabilities(n);
                if (nc == null || !(nc.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI)
                        || nc.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET))) continue;
                android.net.LinkProperties lp = cm.getLinkProperties(n);
                if (lp == null) continue;
                for (android.net.LinkAddress la : lp.getLinkAddresses()) {
                    InetAddress a = la.getAddress();
                    if (a instanceof Inet4Address && !a.isLoopbackAddress() && !a.isLinkLocalAddress()) return a.getHostAddress();
                }
            }
        } catch (Throwable ignored) {}
        try {
            String fallback = null;
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                String name = ni.getName();
                if (ni.isLoopback() || name.startsWith("tun") || name.startsWith("p2p") || name.startsWith("ap")
                        || name.startsWith("rmnet") || name.startsWith("dummy") || name.startsWith("docker")) continue;
                for (InetAddress a : Collections.list(ni.getInetAddresses()))
                    if (a instanceof Inet4Address && a.isSiteLocalAddress()) {
                        if (name.startsWith("wlan") || name.startsWith("eth")) return a.getHostAddress();
                        if (fallback == null) fallback = a.getHostAddress();
                    }
            }
            return fallback;
        } catch (Throwable ignored) {}
        return null;
    }
}
