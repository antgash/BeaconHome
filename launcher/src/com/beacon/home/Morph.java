package com.beacon.home;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Outline;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.animation.DecelerateInterpolator;

/**
 * Opens a panel out of something smaller (the beacon pill, the control center) and folds it back: only the panel's
 * rounded outline moves, so its contents stay put and nothing is laid out again on the way.
 */
final class Morph {
    private Morph() {}

    /**
     * Runs the outline between {@code small} (in the panel's own coordinates) and the whole panel.
     * r0 and r1 are the corner radii, in dp, of the small shape and the panel.
     */
    static void run(final View v, final Rect small, final float r0, final float r1, final boolean open, long ms, final Runnable done) {
        final float[] f = {open ? 0f : 1f};
        final ViewOutlineProvider shape = new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline o) {
                float t = f[0];
                o.setRoundRect(Math.round(small.left * (1 - t)), Math.round(small.top * (1 - t)),
                        Math.round(small.right + (view.getWidth() - small.right) * t),
                        Math.round(small.bottom + (view.getHeight() - small.bottom) * t),
                        V.dpf(r0 + (r1 - r0) * t));
            }
        };
        v.setOutlineProvider(shape);
        v.setClipToOutline(true);
        ValueAnimator a = ValueAnimator.ofFloat(f[0], open ? 1f : 0f);
        a.setDuration(ms);
        a.setInterpolator(new DecelerateInterpolator(open ? 2f : 1.5f));
        a.addUpdateListener(an -> { f[0] = (Float) an.getAnimatedValue(); v.invalidateOutline(); });
        a.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator an) {
                if (open && v.getOutlineProvider() == shape) v.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
                if (done != null) done.run();
            }
        });
        a.start();
    }
}
