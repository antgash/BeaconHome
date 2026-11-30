package com.beacon.homebutton;

import android.accessibilityservice.AccessibilityService;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

/**
 * Makes the remote's Home button open beacon. beacon installs this as its own small app so Android doesn't treat
 * it as a "restricted setting" (apps installed from a file can't have their Accessibility switch turned on since
 * Android 13, which is why beacon's built-in one flips straight back off on Google TV). It only looks at the Home
 * key and at which app's window comes to the front; it never reads screen content.
 */
public class HomeKeyService extends AccessibilityService {
    private static final String BEACON = "com.beacon.home", HOME = "com.beacon.home.HomeActivity";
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
    }

    @Override public void onDestroy() {
        try { unregisterReceiver(replaced); } catch (Throwable ignored) {}
        super.onDestroy();
    }

    @Override public boolean onKeyEvent(KeyEvent e) {
        if (e.getKeyCode() != KeyEvent.KEYCODE_HOME) return false;
        // With beacon gone or switched off, leave the Home button alone so the TV never gets stuck.
        if (!beaconUsable()) return false;
        if (e.getAction() == KeyEvent.ACTION_UP && !e.isCanceled()) goHome();
        return true;
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        CharSequence p = e.getPackageName(), c = e.getClassName();
        if (p == null || c == null) return;
        String pkg = p.toString(), cls = c.toString();
        // The stock home *screen* itself (after a restart, or reached another way), not its other screens.
        if ((pkg.equals("com.google.android.tvlauncher") && cls.endsWith("MainActivity"))
                || (pkg.equals("com.google.android.apps.tv.launcherx") && cls.endsWith("HomeActivity"))
                || (pkg.equals("com.google.android.tungsten.setupwraith") && cls.endsWith("HomeActivity"))) {
            if (beaconUsable()) goHome();
        }
    }

    @Override public void onInterrupt() {}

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
