package com.beacon.home;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The Veil-style ambient screen, shared by Home's idle mode and the system screensaver: a slow, drifting
 * slideshow of artwork, the title (or its logo) with where it came from bottom-left, the clock and weather
 * top-right, and the beacon mark top-left.
 */
final class AmbientView extends FrameLayout {
    private final HeroWall wall;
    private final TextView clock, temp, label, title, line;
    private final Icon wIcon;
    private final ImageView logo;
    private TextView hint;      // the bottom line while music shows
    private LinearLayout keys;  // and while pictures do: what each button does

    // ---------------------------------------------------------------- now playing
    // While music plays in the background, the screensaver shows it instead of the title stills: the cover
    // blurred behind, the square cover (rounded corners) bottom-left, the rising dots, "Now playing · app", song and artist.
    private NowPlaying np;
    private FrameLayout music;
    private NowPlayingViews.Glow musicBg;
    private NowPlayingViews.Cover musicCover;
    private NowPlayingViews.Dots musicDots;
    private NowPlayingViews.Progress musicProgress;
    private TextView musicApp, musicTop, musicSub;
    private NowPlayingViews.Capsule controls;
    private final Runnable hideControls = () -> showControls(false);

    private void buildMusic(Context c) {
        music = new FrameLayout(c);
        music.setVisibility(View.GONE);
        musicBg = new NowPlayingViews.Glow(c);
        music.addView(musicBg, new LayoutParams(U.MATCH, U.MATCH));
        View veil = new View(c);
        veil.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[] {0xB8000000, 0x4D000000, 0x73000000}));
        music.addView(veil, new LayoutParams(U.MATCH, U.MATCH));
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        musicCover = new NowPlayingViews.Cover(c);
        musicCover.setCorner(V.dpf(12)); // the screensaver shows a square cover with slightly rounded corners
        musicCover.setElevation(V.dpf(12));
        musicCover.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View v, android.graphics.Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), V.dpf(12)); }
        });
        row.addView(musicCover, new LinearLayout.LayoutParams(V.dp(150), V.dp(150)));
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        musicDots = new NowPlayingViews.Dots(c, 2.4f);
        col.addView(musicDots, new LinearLayout.LayoutParams(U.MATCH, V.dp(NowPlayingViews.Dots.HEIGHT_DP * 2.4f)));
        musicApp = V.caps(c, "", 11, 0xFF7FD6F5);
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(U.WRAP, U.WRAP);
        ap.topMargin = V.dp(9);
        col.addView(musicApp, ap);
        musicTop = V.text(c, "", 40, 800, V.TEXT);
        musicTop.setLetterSpacing(-0.02f);
        scrolls(musicTop);
        musicTop.setMaxWidth(V.dp(620));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(U.WRAP, U.WRAP);
        tp.topMargin = V.dp(3);
        col.addView(musicTop, tp);
        musicSub = V.text(c, "", 18, 500, U.alpha(V.TEXT, 0.75f));
        scrolls(musicSub);
        musicSub.setMaxWidth(V.dp(620));
        col.addView(musicSub, new LinearLayout.LayoutParams(U.WRAP, U.WRAP));
        musicProgress = new NowPlayingViews.Progress(c);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(U.MATCH, V.dp(NowPlayingViews.Progress.HEIGHT_DP));
        pp.topMargin = V.dp(6);
        pp.leftMargin = -V.dp(5); // its bar starts 5dp in (room for the knob): line it up with the text
        pp.rightMargin = -V.dp(5);
        col.addView(musicProgress, pp);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(U.WRAP, U.WRAP);
        cp.leftMargin = V.dp(24);
        row.addView(col, cp);
        LayoutParams rl = new LayoutParams(U.WRAP, U.WRAP, Gravity.BOTTOM | Gravity.START);
        rl.leftMargin = V.dp(48);
        rl.bottomMargin = V.dp(72);
        music.addView(row, rl);

        // OK brings up previous / play-pause / next in a glass capsule above the song, play-pause selected; hides after 6 s
        controls = new NowPlayingViews.Capsule(c);
        controls.setVisibility(View.GONE);
        LayoutParams cl = new LayoutParams(U.WRAP, U.WRAP, Gravity.CENTER_HORIZONTAL | Gravity.TOP);
        music.addView(controls, cl);
        // centre it about a third of the way down, clear of the dots
        music.addOnLayoutChangeListener((v, l, t, r, b2, ol, ot, or, ob) -> {
            int top = Math.round((b2 - t) * 0.352f) - V.dp(NowPlayingViews.Capsule.H_DP) / 2;
            LayoutParams p = (LayoutParams) controls.getLayoutParams();
            if (p.topMargin != top) { p.topMargin = top; controls.setLayoutParams(p); }
        });
        addView(music, new LayoutParams(U.MATCH, U.MATCH));
    }

    /** A line that slides sideways, round and round, when it's too long to fit (instead of ending in "..."). */
    private static void scrolls(TextView t) {
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.MARQUEE);
        t.setMarqueeRepeatLimit(-1);
        t.setHorizontalFadingEdgeEnabled(true);
        t.setFadingEdgeLength(V.dp(24));
    }

    private static void setScrolling(TextView t, CharSequence s) {
        if (TextUtils.equals(t.getText(), s)) return; // same text: let it keep scrolling where it is
        t.setText(s);
        t.setSelected(false);
        t.setSelected(true); // starts the scroll (a TextView scrolls only while selected or focused)
    }

    /** True while the screensaver shows the music (OK then plays or pauses instead of opening a title). */
    boolean musicShowing() { return music != null && music.getVisibility() == View.VISIBLE; }

    void toggleMusic() { if (np != null) np.toggle(); }

    private boolean controlsOpen; // false as soon as they start to fade out, so a key then brings them back

    boolean controlsShowing() { return controlsOpen; }

    private void showControls(boolean on) { showControls(on, NowPlayingViews.Capsule.PLAY); }

    /** Opens the controls with this button selected (already open: only keeps them up longer), or closes them. */
    private void showControls(boolean on, int button) {
        U.MAIN.removeCallbacks(hideControls);
        if (on) {
            U.MAIN.postDelayed(hideControls, 6000);
            if (controlsShowing()) return;
            controlsOpen = true;
            controls.animate().cancel();
            if (controls.getVisibility() != View.VISIBLE) controls.setAlpha(0f);
            controls.setFocus(button, false);
            controls.setVisibility(View.VISIBLE);
            musicProgress.setDetail(true);
            controls.animate().alpha(1f).setDuration(200).start();
        } else if (controlsShowing()) {
            controlsOpen = false;
            musicProgress.setDetail(false);
            controls.animate().alpha(0f).setDuration(250).withEndAction(() -> controls.setVisibility(View.GONE)).start();
        }
    }

    /**
     * Keys while the music is on screen. OK opens the controls on play/pause, Right on next and Left on previous
     * (OK then presses it). With them open, Left/Right move, OK presses, Back or Up/Down close them. Returns false for keys the screensaver should handle as usual (exit).
     */
    boolean musicKey(android.view.KeyEvent e) {
        if (!musicShowing()) return false;
        int k = e.getKeyCode();
        boolean select = k == android.view.KeyEvent.KEYCODE_DPAD_CENTER || k == android.view.KeyEvent.KEYCODE_ENTER
                || k == android.view.KeyEvent.KEYCODE_NUMPAD_ENTER;
        boolean left = k == android.view.KeyEvent.KEYCODE_DPAD_LEFT, right = k == android.view.KeyEvent.KEYCODE_DPAD_RIGHT;
        boolean open = controlsShowing();
        if (!open && !select && !left && !right) return false;
        if (e.getAction() != android.view.KeyEvent.ACTION_DOWN) return true;
        if (!open) {
            if (e.getRepeatCount() == 0) showControls(true, left ? NowPlayingViews.Capsule.PREV : right ? NowPlayingViews.Capsule.NEXT : NowPlayingViews.Capsule.PLAY);
            return true;
        }
        showControls(true); // any key keeps them up a while longer
        if (left || right) {
            controls.setFocus(controls.focus() + (right ? 1 : -1), true);
        } else if (select) {
            if (e.getRepeatCount() > 0 || np == null) return true;
            controls.press();
            if (controls.focus() == NowPlayingViews.Capsule.PREV) np.previous();
            else if (controls.focus() == NowPlayingViews.Capsule.NEXT) np.next();
            else np.toggle();
        } else if (k == android.view.KeyEvent.KEYCODE_BACK || k == android.view.KeyEvent.KEYCODE_DPAD_UP
                || k == android.view.KeyEvent.KEYCODE_DPAD_DOWN || k == android.view.KeyEvent.KEYCODE_ESCAPE) {
            showControls(false);
        }
        return true;
    }

    private void showMusic(NowPlaying.Track t) {
        boolean on = t != null;
        if (on) {
            musicCover.bind(t);
            musicDots.bind(np, t);
            musicApp.setText(L.s(getContext(), R.string.np_title) + "  \u00b7  " + np.appName(t.pkg));
            // the song big on top, the artist under it, like music apps do
            setScrolling(musicTop, t.title);
            setScrolling(musicSub, t.artist != null ? t.artist : "");
            controls.setPlaying(t.playing);
            musicProgress.bind(np, t);
        } else showControls(false);
        musicBg.bind(np, t);
        if (on == musicShowing()) return;
        music.setVisibility(on ? View.VISIBLE : View.GONE);
        if (on) wall.pause(); else if (running) wall.resume();
        text.setVisibility(on ? View.INVISIBLE : View.VISIBLE);
        hint.setVisibility(on ? View.VISIBLE : View.GONE);
        keys.setVisibility(on ? View.GONE : View.VISIBLE);
    }
    private final LinearLayout text;
    private final List<Nuvio.Item> items = new ArrayList<>();
    private int idx;
    private boolean running;
    private int token;
    private Nuvio.Item current;
    private String[] currentRes; // imdb id + type found by name for the title on screen

    AmbientView(Context c) {
        super(c);
        setBackgroundColor(0xFF000000);
        wall = new HeroWall(c);
        wall.setDriftMs(17000);
        wall.setFadeMs(FADE_MS);
        addView(wall, new LayoutParams(U.MATCH, U.MATCH));

        View left = new View(c);
        left.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[] {0xAA000000, 0x00000000}));
        addView(left, new LayoutParams(U.MATCH, U.MATCH));
        View bottom = new View(c);
        bottom.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, new int[] {0xE6000000, 0x00000000}));
        addView(bottom, new LayoutParams(U.MATCH, (int) (U.H * 0.6f), Gravity.BOTTOM));
        buildMusic(c);

        // top-left mark
        LinearLayout mark = new LinearLayout(c);
        mark.setGravity(Gravity.CENTER_VERTICAL);
        Icon mi = new Icon(c, Icon.COMPASS);
        mi.setColor(U.alpha(V.TEXT, 0.7f));
        mark.addView(mi, new LinearLayout.LayoutParams(V.dp(16), V.dp(16)));
        TextView mt = V.text(c, "beacon", 14, 800, U.alpha(V.TEXT, 0.7f));
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(U.WRAP, U.WRAP);
        mp.leftMargin = V.dp(6);
        mark.addView(mt, mp);
        LayoutParams ml = new LayoutParams(U.WRAP, U.WRAP, Gravity.TOP | Gravity.START);
        ml.leftMargin = V.dp(48);
        ml.topMargin = V.dp(30);
        addView(mark, ml);

        // top-right clock + weather
        LinearLayout tr = new LinearLayout(c);
        tr.setGravity(Gravity.CENTER_VERTICAL);
        clock = V.text(c, "", 30, 400, V.TEXT);
        tr.addView(clock);
        wIcon = new Icon(c, Icon.SUN);
        wIcon.setColor(U.alpha(V.TEXT, 0.9f));
        wIcon.setVisibility(View.GONE);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(V.dp(22), V.dp(22));
        ip.leftMargin = V.dp(14);
        ip.rightMargin = V.dp(6);
        tr.addView(wIcon, ip);
        temp = V.text(c, "", 24, 400, U.alpha(V.TEXT, 0.9f));
        tr.addView(temp);
        LayoutParams tl = new LayoutParams(U.WRAP, U.WRAP, Gravity.TOP | Gravity.END);
        tl.rightMargin = V.dp(48);
        tl.topMargin = V.dp(24);
        addView(tr, tl);

        // bottom-left: where it's from, title or logo, one line
        text = new LinearLayout(c);
        text.setOrientation(LinearLayout.VERTICAL);
        label = V.caps(c, "", 10, V.accent());
        text.addView(label);
        title = V.text(c, "", 40, 800, V.TEXT);
        title.setLetterSpacing(-0.03f);
        title.setMaxLines(1);
        title.setAutoSizeTextTypeUniformWithConfiguration(18, 40, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(U.MATCH, U.WRAP);
        tp.topMargin = V.dp(6);
        text.addView(title, tp);
        logo = V.image(c, ImageView.ScaleType.FIT_START);
        logo.setVisibility(View.GONE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(V.dp(420), V.dp(120));
        lp.topMargin = V.dp(6);
        text.addView(logo, lp);
        line = V.text(c, "", 14, 400, U.alpha(V.TEXT, 0.85f));
        line.setSingleLine(true);
        LinearLayout.LayoutParams lnp = new LinearLayout.LayoutParams(U.WRAP, U.WRAP);
        lnp.topMargin = V.dp(6);
        text.addView(line, lnp);
        LayoutParams bl = new LayoutParams(V.dp(620), U.WRAP, Gravity.BOTTOM | Gravity.START);
        bl.leftMargin = V.dp(48);
        bl.bottomMargin = V.dp(56);
        addView(text, bl);
        text.setAlpha(0f);

        // small line along the bottom edge
        hint = V.text(c, L.s(c, R.string.ss_np_hint), HINT_SP, 400, U.alpha(V.TEXT, 0.72f));
        hint.setVisibility(View.GONE);
        addView(hint, bottomLine());
        keys = new LinearLayout(c);
        keys.setGravity(Gravity.CENTER_VERTICAL);
        for (int t : new int[] {Icon.LEFT, Icon.RIGHT}) {
            Icon a = new Icon(c, t);
            a.setColor(V.TEXT);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(V.dp(13), V.dp(13));
            p.rightMargin = V.dp(4);
            keys.addView(a, p);
        }
        keyText(R.string.ss_key_browse, false, 2);
        keyText(R.string.ss_key_ok, true, 22);
        keyText(R.string.ss_key_details, false, 6);
        keyText(R.string.ss_key_back, true, 22);
        keyText(R.string.ss_key_exit, false, 6);
        addView(keys, bottomLine());
    }

    private static final float HINT_SP = 12.5f;

    private static LayoutParams bottomLine() {
        LayoutParams p = new LayoutParams(U.WRAP, U.WRAP, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        p.bottomMargin = V.dp(16);
        return p;
    }

    /** One word of the bottom line: a button's name (bold white) or what it does. */
    private void keyText(int res, boolean button, int gap) {
        TextView t = V.text(getContext(), L.s(getContext(), res), HINT_SP, button ? 700 : 400, button ? V.TEXT : U.alpha(V.TEXT, 0.72f));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(U.WRAP, U.WRAP);
        p.leftMargin = V.dp(gap);
        keys.addView(t, p);
    }

    /** The title on screen right now (what Select opens), or null before the first one appears. */
    Nuvio.Item current() { return current; }

    /** Opens the title on screen in Nuvio (its info page, not playback). */
    void openCurrent() {
        Nuvio.Item it = current;
        if (it == null) return;
        if (TextUtils.isEmpty(it.imdbId) && it.tmdbId <= 0 && currentRes == null) Streaming.openDetails(getContext(), it); // lookup not done yet
        else Streaming.openResolved(getContext(), it, currentRes);
    }

    void setItems(List<Nuvio.Item> pool) {
        List<Nuvio.Item> list = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (Nuvio.Item it : pool) if (!TextUtils.isEmpty(it.art()) && seen.add(String.valueOf(it.title))) list.add(it);
        Collections.shuffle(list);
        boolean wasEmpty = items.isEmpty();
        items.clear();
        items.addAll(list);
        idx = 0;
        if (running && wasEmpty && !items.isEmpty()) { U.MAIN.removeCallbacks(next); U.MAIN.post(next); }
    }

    /** Adds more titles to the slideshow, mixed in among those still to come. */
    void addItems(List<Nuvio.Item> more) {
        Set<String> seen = new HashSet<>();
        for (Nuvio.Item it : items) seen.add(String.valueOf(it.title));
        List<Nuvio.Item> add = new ArrayList<>();
        for (Nuvio.Item it : more) if (!TextUtils.isEmpty(it.art()) && seen.add(String.valueOf(it.title))) add.add(it);
        if (add.isEmpty()) return;
        boolean wasEmpty = items.isEmpty();
        items.addAll(add);
        if (idx < items.size()) Collections.shuffle(items.subList(idx, items.size()));
        if (running && wasEmpty) { U.MAIN.removeCallbacks(next); U.MAIN.post(next); }
    }

    void start() {
        running = true;
        // Screensaver > Screensaver shows > Now playing: off keeps the artwork up while music plays.
        // Only the screensaver's own listener; the Now playing pill on Home is separate and unaffected.
        if (SsSources.on(getContext(), SsSources.P_MUSIC)) {
            if (np == null) np = new NowPlaying(getContext(), this::showMusic, 200);
            np.start();
        } else if (np != null) { np.stop(); showMusic(null); }
        wall.resume();
        tickClock.run();
        loadWeather();
        U.MAIN.removeCallbacks(next);
        if (!items.isEmpty()) U.MAIN.post(next);
    }

    void stop() {
        running = false;
        if (np != null) np.stop();
        token++;
        U.MAIN.removeCallbacks(next);
        U.MAIN.removeCallbacks(tickClock);
        wall.pause();
    }

    private final Runnable tickClock = new Runnable() {
        @Override public void run() {
            if (!running) return;
            clock.setText(DateFormat.getTimeFormat(getContext()).format(new Date()));
            U.MAIN.postDelayed(this, 20000);
        }
    };

    private static final long STAY_MS = 14000, FADE_MS = 2500, KEY_FADE_MS = 450;
    private static final int HISTORY = 60;

    // the titles shown so far, oldest first, and where in them we are; Left walks back through them
    private final List<Nuvio.Item> shown = new ArrayList<>();
    private int at = -1;

    private final Runnable next = () -> {
        if (!running || items.isEmpty()) return;
        if (musicShowing()) { nextIn(10000); return; } // the music is on screen: no stills meanwhile
        step(true, false);
    };

    private void nextIn(long ms) {
        U.MAIN.removeCallbacks(next);
        U.MAIN.postDelayed(next, ms);
    }

    /**
     * Left goes back to the picture before, Right on to the next one. Returns false for keys the screensaver
     * should handle as usual, and while the music is on screen (there are no pictures to change then).
     */
    boolean stepKey(android.view.KeyEvent e) {
        int k = e.getKeyCode();
        boolean right = k == android.view.KeyEvent.KEYCODE_DPAD_RIGHT;
        if (!right && k != android.view.KeyEvent.KEYCODE_DPAD_LEFT || musicShowing()) return false;
        if (e.getAction() == android.view.KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0 && running && !items.isEmpty()) step(right, true);
        return true;
    }

    /** Shows the next picture, or the one before; byKey = asked for with the remote, so it changes quickly. */
    private void step(final boolean forward, final boolean byKey) {
        if (!forward) {
            if (at <= 0) { if (current != null) nextIn(STAY_MS); return; } // already at the first one
            at--;
        } else if (at < shown.size() - 1) at++;
        else {
            if (idx >= items.size()) { Collections.shuffle(items); idx = 0; }
            shown.add(items.get(idx++));
            if (shown.size() > HISTORY) shown.remove(0);
            at = shown.size() - 1;
        }
        final Nuvio.Item it = shown.get(at);
        final int tk = ++token;
        U.MAIN.removeCallbacks(next);
        Img.load(getContext(), Img.sized(it.art(), "w1280"), 1280, bm -> {
            if (!running || tk != token) return;
            if (bm == null) {
                // no picture: forget it and carry on the same way
                shown.remove(at);
                if (forward) { at--; nextIn(byKey ? 100 : 1500); }
                else if (at > 0) step(false, byKey);
                else nextIn(STAY_MS); // nothing further back: stay on the one on screen
                return;
            }
            // the colour of the text above the title follows the picture, as on the home screen
            final boolean tint = V.artTint(getContext());
            U.IO.execute(() -> {
                final Integer c = tint ? ArtColor.extract(bm) : null;
                U.MAIN.post(() -> {
                    if (!running || tk != token) return;
                    wall.setFadeMs(byKey ? KEY_FADE_MS : FADE_MS);
                    wall.show(bm);
                    setText(it, tk, c == null ? V.accent() : ArtColor.asAccent(c), byKey);
                    nextIn(STAY_MS);
                    // have the one after ready, so Right doesn't wait for a download
                    Nuvio.Item after = at < shown.size() - 1 ? shown.get(at + 1) : idx < items.size() ? items.get(idx) : null;
                    if (after != null) Img.load(getContext(), Img.sized(after.art(), "w1280"), 1280, b -> {});
                });
            });
        });
    }

    private void setText(final Nuvio.Item it, final int tk, final int accent, boolean quick) {
        text.animate().cancel();
        text.animate().alpha(0f).setDuration(current == null ? 0 : quick ? 150 : 600).withEndAction(() -> {
            if (tk != token) return;
            current = it;
            currentRes = null;
            if (TextUtils.isEmpty(it.imdbId) && it.tmdbId <= 0) U.IO.execute(() -> {
                final String[] r = Streaming.resolveByTitle(getContext().getApplicationContext(), it);
                U.MAIN.post(() -> { if (current == it) currentRes = r; });
            });
            label.setTextColor(accent);
            label.setText(it.watchNext ? L.s(getContext(), R.string.cw) : !TextUtils.isEmpty(it.channel) ? it.channel : L.s(getContext(), R.string.from_nuvio));
            title.setText(it.title);
            title.setVisibility(View.VISIBLE);
            logo.setVisibility(View.GONE);
            logo.setImageDrawable(null);
            String l = !TextUtils.isEmpty(it.episode) ? it.episode : it.meta(getContext());
            line.setText(l == null ? "" : l);
            line.setVisibility(TextUtils.isEmpty(l) ? View.GONE : View.VISIBLE);
            {
                if (!TextUtils.isEmpty(it.logo)) showLogo(it.logo, tk);
                else U.IO.execute(() -> {
                    // no artwork on the item yet: look it up by title, the same way the home screen does
                    Context ac = getContext().getApplicationContext();
                    String lg = it.tmdbId > 0 ? Streaming.tmdbLogo(ac, it) : null;
                    if (lg == null) lg = Streaming.logoByTitle(ac, it);
                    final String found = lg;
                    if (found != null) U.MAIN.post(() -> { it.logo = found; if (tk == token && current == it) showLogo(found, tk); });
                });
            }
            text.animate().alpha(1f).setDuration(quick ? 350 : 1200).start();
        }).start();
    }

    private void showLogo(String url, final int tk) {
        Img.loadFit(getContext(), url, V.dp(420), V.dp(120), bm -> {   // its box: decoded at the size it's drawn
            if (tk != token || bm == null) return;
            logo.setImageBitmap(bm);
            logo.setVisibility(View.VISIBLE);
            title.setVisibility(View.GONE);
        });
    }

    private void loadWeather() {
        final android.content.SharedPreferences p = U.prefs(getContext());
        if (!p.getBoolean("weather", true)) { wIcon.setVisibility(View.GONE); temp.setText(""); return; }
        U.IO.execute(() -> {
            try {
                double lat = Double.longBitsToDouble(p.getLong("wx_lat", Double.doubleToLongBits(Double.NaN)));
                double lon = Double.longBitsToDouble(p.getLong("wx_lon", Double.doubleToLongBits(Double.NaN)));
                if (Double.isNaN(lat)) {
                    JSONObject loc = new JSONObject(Http.get("https://ipapi.co/json/"));
                    lat = loc.getDouble("latitude");
                    lon = loc.getDouble("longitude");
                    p.edit().putLong("wx_lat", Double.doubleToLongBits(lat)).putLong("wx_lon", Double.doubleToLongBits(lon)).apply();
                }
                JSONObject w = new JSONObject(Http.get("https://api.open-meteo.com/v1/forecast?latitude=" + lat + "&longitude=" + lon
                        + "&current=temperature_2m,weather_code,is_day&temperature_unit=" + (U.celsius(p) ? "celsius" : "fahrenheit"))).getJSONObject("current");
                final int t = (int) Math.round(w.getDouble("temperature_2m"));
                final int code = w.optInt("weather_code");
                final boolean day = w.optInt("is_day", 1) == 1;
                U.MAIN.post(() -> {
                    wIcon.setType(code >= 51 ? Icon.RAIN : code >= 2 ? Icon.CLOUD : day ? Icon.SUN : Icon.MOON);
                    wIcon.setVisibility(View.VISIBLE);
                    temp.setText(t + "°");
                });
            } catch (Throwable ignored) {}
        });
    }
}
