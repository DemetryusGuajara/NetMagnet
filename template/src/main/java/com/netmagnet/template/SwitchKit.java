package com.netmagnet.template;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

/** Programmatic grayscale switch (track + knob), matching the drawer toggles. */
final class SwitchKit {

    private SwitchKit() {
    }

    static FrameLayout make(Context ctx, boolean checked) {
        FrameLayout track = new FrameLayout(ctx);
        track.setBackground(UiKit.round(
                checked ? UiKit.accent(ctx) : UiKit.hairline(ctx), 12, ctx));
        int tw = UiKit.dp(ctx, 44), th = UiKit.dp(ctx, 24);
        track.setLayoutParams(new LinearLayout.LayoutParams(tw, th));

        View knob = new View(ctx);
        knob.setBackground(UiKit.circle(UiKit.isDark(ctx) ? 0xFFFAFAF8 : 0xFFFFFFFF));
        int ks = UiKit.dp(ctx, 18), mh = UiKit.dp(ctx, 3);
        FrameLayout.LayoutParams kp = new FrameLayout.LayoutParams(ks, ks);
        kp.setMargins(checked ? tw - ks - mh * 2 : mh * 2, mh, 0, 0);
        track.addView(knob, kp);
        return track;
    }
}