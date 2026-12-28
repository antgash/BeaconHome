package com.beacon.home;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * Features > Continue watching > Apps: a pop-up bubble listing the apps that can fill the row, Nuvio on top by
 * default. Each line has the app, an ON / OFF field and up / down arrows; apps higher up come first in the row.
 * Same look as the long-press sheet: the focused field turns solid white with dark text.
 */
final class CwAppsDialog {
    private final Activity act;
    private final Runnable changed;
    private Dialog d;
    private LinearLayout list;
    private List<CwSources.Entry> entries;

    private CwAppsDialog(Activity act, Runnable changed) {
        this.act = act;
        this.changed = changed;
    }

    static void show(Activity act, Runnable changed) { new CwAppsDialog(act, changed).open(); }

    private void open() {
        d = new Dialog(act, android.R.style.Theme_DeviceDefault_Dialog_NoActionBar);
        Window w = d.getWindow();
        if (w != null) w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        V.matchPopup(act);
        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(V.dp(9), V.dp(9), V.dp(9), V.dp(9));
        col.setBackground(V.panel(18));
        TextView t = V.text(act, L.s(act, R.string.cws_page), 10, 500, U.alpha(V.TEXT, 0.8f));
        V.ellipsize(t);
        t.setPadding(V.dp(8), V.dp(4), 0, V.dp(2));
        col.addView(t, new LinearLayout.LayoutParams(U.MATCH, U.WRAP));
        TextView hint = V.text(act, L.s(act, R.string.cws_order_hint), 8.5f, 400, U.alpha(V.TEXT, 0.7f));
        hint.setPadding(V.dp(8), 0, V.dp(8), V.dp(6));
        col.addView(hint, new LinearLayout.LayoutParams(U.MATCH, U.WRAP));
        list = new LinearLayout(act);
        list.setOrientation(LinearLayout.VERTICAL);
        entries = CwSources.list(act);
        android.widget.ScrollView sv = new android.widget.ScrollView(act);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(list);
        col.addView(sv, new LinearLayout.LayoutParams(U.MATCH, U.WRAP));
        if (entries.size() > 7) sv.getLayoutParams().height = V.dp(7 * 38 + 4);
        if (entries.size() <= 1) {
            TextView none = V.text(act, L.s(act, R.string.cws_none), 8.5f, 400, U.alpha(V.TEXT, 0.55f));
            none.setPadding(V.dp(8), V.dp(8), V.dp(8), V.dp(4));
            col.addView(none, new LinearLayout.LayoutParams(U.MATCH, U.WRAP));
        }
        fill(-1, 0);
        d.setContentView(col, new android.view.ViewGroup.LayoutParams(V.dp(300), U.WRAP));
        Popups.track(d);
        d.show();
        Sfx.watch(d.getWindow());
        Sfx.open();
    }

    /** (Re)draws the lines; then focuses field `part` (0 toggle, 1 up, 2 down) on line `at`, or the first toggle. */
    private void fill(int at, int part) {
        list.removeAllViews();
        View focus = null;
        for (int i = 0; i < entries.size(); i++) {
            final int idx = i;
            final CwSources.Entry e = entries.get(i);
            LinearLayout row = new LinearLayout(act);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(V.dp(8), 0, 0, 0);
            ImageView ic = new ImageView(act);
            try {
                Drawable dr = act.getPackageManager().getApplicationIcon(e.pkg());
                ic.setImageDrawable(dr);
            } catch (Throwable ignored) {}
            row.addView(ic, new LinearLayout.LayoutParams(V.dp(16), V.dp(16)));
            TextView name = V.text(act, CwSources.label(act, e), 11, 600, V.TEXT);
            V.ellipsize(name);
            LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(0, U.WRAP, 1f);
            np.leftMargin = V.dp(8);
            np.rightMargin = V.dp(6);
            row.addView(name, np);

            final TextView onOff = V.text(act, "", 9.5f, 800, V.TEXT);
            onOff.setGravity(Gravity.CENTER);
            final Runnable paint = () -> onOff.setText(L.s(act, e.on ? R.string.on_caps : R.string.off_caps));
            paint.run();
            View tog = field(onOff, V.dp(52));
            tog.setOnClickListener(v -> {
                Sfx.select();
                e.on = !e.on;
                paint.run();
                save();
            });
            row.addView(tog, fieldLp(V.dp(52)));

            View up = field(arrow(true, idx > 0), V.dp(30));
            up.setOnClickListener(v -> move(idx, -1, 1));
            row.addView(up, fieldLp(V.dp(30)));
            View down = field(arrow(false, idx < entries.size() - 1), V.dp(30));
            down.setOnClickListener(v -> move(idx, 1, 2));
            row.addView(down, fieldLp(V.dp(30)));

            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(U.MATCH, V.dp(34));
            rp.topMargin = V.dp(4);
            list.addView(row, rp);
            if (i == at) focus = part == 1 ? up : part == 2 ? down : tog;
            if (focus == null && at < 0) focus = tog;
        }
        final View f = focus;
        if (f != null) f.post(f::requestFocus);
    }

    private void move(int idx, int dir, int part) {
        int to = idx + dir;
        if (to < 0 || to >= entries.size()) return;   // already at the top / bottom
        Sfx.select();
        entries.add(to, entries.remove(idx));
        save();
        fill(to, to == 0 && part == 1 ? 2 : to == entries.size() - 1 && part == 2 ? 1 : part);   // at an end, hop to the arrow that still works
    }

    private void save() {
        CwSources.save(act, entries);
        if (changed != null) changed.run();
    }

    private View arrow(boolean upward, boolean usable) {
        Icon a = new Icon(act, Icon.CHEVRON_DOWN);
        if (upward) a.setRotation(180f);
        a.setColor(V.TEXT);
        a.setAlpha(usable ? 1f : 0.3f);
        return a;
    }

    /** A capsule field: solid like the menu's rows at rest, solid white with dark content when focused. */
    private View field(View content, int w) {
        final LinearLayout f = new LinearLayout(act);
        f.setGravity(Gravity.CENTER);
        f.setFocusable(true);
        f.setFocusableInTouchMode(true);
        f.setBackground(V.raised(V.MENU_ROW, 14));
        boolean icon = content instanceof Icon;
        f.addView(content, icon ? new LinearLayout.LayoutParams(V.dp(11), V.dp(11)) : new LinearLayout.LayoutParams(U.WRAP, U.WRAP));
        f.setOnFocusChangeListener((v, has) -> {
            f.setBackground(has ? V.shape(V.TEXT, 14, 0) : V.raised(V.MENU_ROW, 14));
            V.tint(f, has ? V.INK : V.TEXT);
        });
        return f;
    }

    private LinearLayout.LayoutParams fieldLp(int w) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, V.dp(28));
        p.leftMargin = V.dp(4);
        return p;
    }
}
