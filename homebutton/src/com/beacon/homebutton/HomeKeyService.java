package com.beacon.homebutton;

import android.accessibilityservice.AccessibilityService;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.ComponentName;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

/**
 * Makes the remote's Home button open beacon. beacon installs this as its own small app so Android doesn't treat
 * it as a "restricted setting" (apps installed from a file can't have their Accessibility switch turned on since
 * Android 13, which is why beacon's built-in one flips straight back off on Google TV). It only looks at the Home
 * key and at which app's window comes to the front; it never reads screen content.
 *
 * It also stands in for the screensaver picker Google TV doesn't have: when the remote has been left alone for the
 * TV's screensaver time and nothing is playing, it opens beacon's screensaver (AmbientActivity) instead of
 * Google's Ambient mode. beacon's Screensaver menu can switch that off.
 */
public class HomeKeyService extends AccessibilityService {
    private static final String BEACON = "com.beacon.home", HOME = "com.beacon.home.HomeActivity",
            AMBIENT = "com.beacon.home.AmbientActivity", DREAMX = "com.google.android.apps.tv.dreamx";
    private long lastInput = SystemClock.uptimeMillis();
    /** beacon's screensaver was already shown since the last key press: don't show it again until one. */
    private boolean shownThisIdle;
    private String front = "";

    private final Runnable idleCheck = new Runnable() {
        @Override public void run() {
            main.removeCallbacks(this);
            long wait = screensaverDelay() - 5000; // a little before Ambient mode would start
            long idle = SystemClock.uptimeMillis() - lastInput;
            if (idle >= wait) showScreensaver(false);
            main.postDelayed(this, Math.max(5000, Math.min(30000, wait - idle)));
        }
    };
    private final Handler main = new Handler(Looper.getMainLooper());

    /** beacon was updated: its old window is gone, so bring it back to the front. */
    private final BroadcastReceiver replaced = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (i.getData() != null && BEACON.equals(i.getData().getSchemeSpecificPart())) {
                main.postDelayed(new Runnable() { @Override public void run() { goHome(); } }, 1500);
            }
        }
    };

    @Override protected void onServiceConnected() {
        IntentFilter f = new IntentFilter(Intent.ACTION_PACKAGE_REPLACED);
        f.addDataScheme("package");
        try { registerReceiver(replaced, f); } catch (Throwable ignored) {}
        IntentFilter w = new IntentFilter(Intent.ACTION_SCREEN_ON);
        w.addAction(Intent.ACTION_DREAMING_STOPPED);
        try { registerReceiver(woke, w); } catch (Throwable ignored) {}
        main.postDelayed(idleCheck, 30000);
    }

    /** The TV woke up or a screensaver ended: count idle time from now. */
    private final BroadcastReceiver woke = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_SCREEN_ON.equals(i.getAction())) touched();
        }
    };

    private void touched() {
        lastInput = SystemClock.uptimeMillis();
        shownThisIdle = false;
        main.removeCallbacks(idleCheck);
        main.postDelayed(idleCheck, 5000);
    }

    /** The TV's "start Ambient mode after" time (the screen-off timeout); at least a minute. */
    private long screensaverDelay() {
        long t = 300000;
        try { t = Settings.System.getLong(getContentResolver(), Settings.System.SCREEN_OFF_TIMEOUT); } catch (Throwable ignored) {}
        return Math.max(60000, t);
    }

    /**
     * Opens beacon's screensaver unless: it's switched off in beacon, it was already shown since the last key
     * press, the screen is off, something is playing sound, or beacon's own screensaver is already on screen.
     */
    private void showScreensaver(boolean overAmbient) {
        if (shownThisIdle || !ambientOn()) return;
        if (AMBIENT.equals(front)) { shownThisIdle = true; return; }
        try {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            if (pm != null && !pm.isInteractive()) return;
            AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
            if (am != null && am.isMusicActive()) return;
        } catch (Throwable ignored) {}
        shownThisIdle = true;
        try {
            startActivity(new Intent().setClassName(BEACON, AMBIENT).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_NO_ANIMATION | (overAmbient ? Intent.FLAG_ACTIVITY_CLEAR_TOP : 0)));
        } catch (Throwable ignored) {}
    }

    /**
     * beacon has a screensaver screen, it isn't switched off (beacon disables the component for Off), and this is
     * a Google TV whose screensaver is still Google's. Shield and other Android TV devices pick beacon's real
     * screensaver in their own Settings, so the helper leaves them alone.
     */
    private boolean ambientOn() {
        if (!beaconUsable() || !googleAmbient(this)) return false;
        try {
            ActivityInfo ai = getPackageManager().getActivityInfo(new ComponentName(BEACON, AMBIENT), 0);
            return ai != null && ai.enabled;
        } catch (Throwable notThere) {
            return false;
        }
    }

    @Override public void onDestroy() {
        try { unregisterReceiver(replaced); } catch (Throwable ignored) {}
        try { unregisterReceiver(woke); } catch (Throwable ignored) {}
        main.removeCallbacks(idleCheck);
        super.onDestroy();
    }

    @Override public boolean onKeyEvent(KeyEvent e) {
        touched();
        if (e.getKeyCode() != KeyEvent.KEYCODE_HOME) return false;
        // With beacon gone or switched off, leave the Home button alone so the TV never gets stuck.
        if (!beaconUsable()) return false;
        if (e.getAction() == KeyEvent.ACTION_UP && !e.isCanceled()) {
            // A quick second press opens the recent apps list, like the TV does without beacon.
            if (e.getDownTime() - lastHomeUp < DOUBLE_PRESS_MS) {
                lastHomeUp = 0;
                if (!performGlobalAction(GLOBAL_ACTION_RECENTS)) goHome();
            } else {
                lastHomeUp = e.getEventTime();
                goHome();
            }
        }
        return true;
    }

    /** Time allowed between the first Home press ending and the second one starting for a double press. */
    private static final long DOUBLE_PRESS_MS = 450;
    private long lastHomeUp;

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        CharSequence p = e.getPackageName(), c = e.getClassName();
        if (p == null || c == null) return;
        String pkg = p.toString(), cls = c.toString();
        if (!pkg.startsWith("android") && !pkg.equals("com.android.systemui")) front = cls.startsWith(".") ? pkg + cls : cls;
        // Google's Ambient mode got there first (its timer and ours differ a little): put beacon's over it
        if (pkg.equals(DREAMX)) { showScreensaver(true); return; }
        // The stock home *screen* itself (after a restart, or reached another way), not its other screens.
        if ((pkg.equals("com.google.android.tvlauncher") && cls.endsWith("MainActivity"))
                || (pkg.equals("com.google.android.apps.tv.launcherx") && cls.endsWith("HomeActivity"))
                || (pkg.equals("com.google.android.tungsten.setupwraith") && cls.endsWith("HomeActivity"))) {
            if (beaconUsable()) goHome();
        }
    }

    @Override public void onInterrupt() {}

    /** Google TV's Ambient mode is installed and (as far as can be read) still the chosen screensaver. */
    static boolean googleAmbient(Context c) {
        try {
            int st = c.getPackageManager().getApplicationEnabledSetting(DREAMX);
            if (st != PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && st != PackageManager.COMPONENT_ENABLED_STATE_ENABLED) return false;
        } catch (Throwable notGoogleTv) {
            return false;
        }
        try {
            String ss = Settings.Secure.getString(c.getContentResolver(), "screensaver_components");
            if (ss != null && ss.contains(BEACON + "/")) return false; // beacon's own screensaver was set (adb): it runs itself
        } catch (Throwable unreadable) {}
        return true;
    }

    private boolean beaconUsable() {
        try {
            int st = getPackageManager().getApplicationEnabledSetting(BEACON);
            return st == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT || st == PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
        } catch (Throwable notInstalled) {
            return false;
        }
    }

    private void goHome() {
        try {
            startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setClassName(BEACON, HOME).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP));
        } catch (Throwable ignored) {
            // never crash; the stock home stays as a fallback
        }
    }
}
