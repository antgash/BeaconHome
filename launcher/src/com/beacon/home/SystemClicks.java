package com.beacon.home;

import android.graphics.Rect;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;

/**
 * Keeps Android's own navigation clicks quiet while beacon's sounds are on, so the two never play together.
 *
 * Android clicks in two places. Pressing a view clicks unless that view has its sound effects off. Moving the
 * selection clicks whenever Android does the moving itself, which is what happens to an arrow key that no view
 * or screen used, and no view setting turns that off. So beacon makes that same move first, without the click.
 * Nothing on the TV is changed: other apps keep their clicks, and so does beacon while its sounds are off.
 */
final class SystemClicks {
    private SystemClicks() {}

    /** Stands in front of the window's screen or dialog, to see each key before and after it (and tell Sfx of it). */
    static void quiet(Window w) {
        final Window.Callback inner = w.getCallback();
        if (inner == null) return;
        w.setCallback((Window.Callback) Proxy.newProxyInstance(SystemClicks.class.getClassLoader(),
                new Class<?>[] { Window.Callback.class }, (proxy, method, args) -> {
                    try {
                        boolean key = "dispatchKeyEvent".equals(method.getName());
                        if (key) Sfx.pressed((KeyEvent) args[0]);
                        else if ("dispatchTouchEvent".equals(method.getName())) Sfx.pressed((MotionEvent) args[0]);
                        if (!key || !Sfx.isEnabled()) return method.invoke(inner, args);
                        return dispatch(w.getDecorView(), inner, (KeyEvent) args[0]);
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    }
                }));
    }

    private static boolean dispatch(View root, Window.Callback inner, KeyEvent e) {
        View f = root.findFocus();
        boolean clicks = f != null && f.isSoundEffectsEnabled();
        if (clicks) f.setSoundEffectsEnabled(false);
        try {
            if (inner.dispatchKeyEvent(e)) return true;
        } finally {
            if (clicks) f.setSoundEffectsEnabled(true);
        }
        return move(root, e);
    }

    /** The move Android makes for an arrow or Tab key nobody used (ViewRootImpl.performFocusNavigation). */
    private static boolean move(View root, KeyEvent e) {
        int dir = direction(e);
        View from = dir == 0 ? null : root.findFocus();
        if (from == null) return false; // nothing selected yet: Android picks the first view, without a click
        View to = from.focusSearch(dir);
        if (to != null && to != from) {
            Rect r = new Rect();
            from.getFocusedRect(r);
            if (root instanceof ViewGroup) {
                ((ViewGroup) root).offsetDescendantRectToMyCoords(from, r);
                ((ViewGroup) root).offsetRectIntoDescendantCoords(to, r);
            }
            if (to.requestFocus(dir, r)) return true;
        }
        root.dispatchUnhandledMove(from, dir);
        return true; // or Android would search, and move, a second time
    }

    private static int direction(KeyEvent e) {
        if (e.getAction() != KeyEvent.ACTION_DOWN) return 0;
        if (e.getKeyCode() == KeyEvent.KEYCODE_TAB && e.hasModifiers(KeyEvent.META_SHIFT_ON)) return View.FOCUS_BACKWARD;
        if (!e.hasNoModifiers()) return 0;
        switch (e.getKeyCode()) {
            case KeyEvent.KEYCODE_DPAD_LEFT: return View.FOCUS_LEFT;
            case KeyEvent.KEYCODE_DPAD_RIGHT: return View.FOCUS_RIGHT;
            case KeyEvent.KEYCODE_DPAD_UP: return View.FOCUS_UP;
            case KeyEvent.KEYCODE_DPAD_DOWN: return View.FOCUS_DOWN;
            case KeyEvent.KEYCODE_TAB: return View.FOCUS_FORWARD;
            default: return 0;
        }
    }
}
