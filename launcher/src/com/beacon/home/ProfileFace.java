package com.beacon.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

/** A Nuvio profile's round picture, with its colour and initial until the picture is in. */
final class ProfileFace extends FrameLayout {
    private final ImageView img;
    private final TextView initial;
    private final Icon person;
    private final float size;

    ProfileFace(Context c, float sizeDp) {
        super(c);
        size = sizeDp;
        V.circle(this);
        initial = V.text(c, "", sizeDp * 0.46f, 800, V.TEXT);
        initial.setGravity(Gravity.CENTER);
        addView(initial, new LayoutParams(U.MATCH, U.MATCH));
        img = V.image(c, ImageView.ScaleType.CENTER_CROP);
        addView(img, new LayoutParams(U.MATCH, U.MATCH));
        person = new Icon(c, Icon.PERSON);
        person.setVisibility(View.GONE);
        addView(person, U.flp(V.dp(sizeDp * 0.56f), V.dp(sizeDp * 0.56f), Gravity.CENTER));
    }

    /** Null: Nuvio hasn't said whose profile is active yet, so a plain person shows. */
    void paint(NuvioProfiles.Profile p) {
        person.setVisibility(p == null ? View.VISIBLE : View.GONE);
        if (p == null) {
            setBackground(V.shape(U.alpha(V.TEXT, 0.16f), size / 2f, 0));
            initial.setText("");
            img.setTag(null);
            img.setImageDrawable(null);
            person.setColor(U.alpha(V.TEXT, 0.85f));
            return;
        }
        setBackground(V.shape(p.colorInt(), size / 2f, 0));
        initial.setText(p.initial());
        picture(img, p, size > 40 ? 160 : 96);
    }

    /** The row or pill it sits in changed colour: only the plain person follows, a profile keeps its own colours. */
    void tint(int color) { if (person.getVisibility() == VISIBLE) person.setColor(U.alpha(color, 0.85f)); }

    static void picture(final ImageView iv, NuvioProfiles.Profile p, int px) {
        final String uri = p.avatar;
        iv.setTag(uri);
        if (TextUtils.isEmpty(uri)) { iv.setImageDrawable(null); return; }
        Bitmap hit = Img.cached(uri, px);
        if (hit != null) { iv.setImageBitmap(hit); return; }
        iv.setImageDrawable(null);
        Img.load(iv.getContext(), uri, px, bmp -> { if (uri.equals(iv.getTag())) iv.setImageBitmap(bmp); });
    }
}
