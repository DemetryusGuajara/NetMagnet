package com.netmagnet.template;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Tiny programmatic-View helpers so the standalone wrapper needs no Compose
 * and no third-party dependency.
 *
 * AESTHETIC: monochrome grayscale scale ("indie literature" elegance) with
 * serif headings. Icons come from the same approved 60-icon minimal pack the
 * generator's IconPickerDialog uses (see IconMap). The pastel palette is
 * reserved ONLY for the icon/favorite selection modals.
 */
public final class UiKit {

    private UiKit() {
    }

    // 12 pastel colors, same set as the hub's IconCatalog (selection modals).
    public static final String[] PASTELS = new String[]{
            "#80D8FF", "#81D4FA", "#90CAF9", "#A5D6A7",
            "#C5E1A5", "#FFF59D", "#FFCC80", "#FFAB91",
            "#F48FB1", "#CE93D8", "#B39DDB", "#B0BEC5"
    };

    // ---- grayscale palette ----
    public static int bg(Context ctx)      { return isDark(ctx) ? 0xFF141414 : 0xFFFAFAF8; }
    public static int surface(Context ctx)  { return isDark(ctx) ? 0xFF1C1C1C : 0xFFF0EFEC; }
    public static int text(Context ctx)     { return isDark(ctx) ? 0xFFEDEDED : 0xFF1A1A1A; }
    public static int text2(Context ctx)    { return isDark(ctx) ? 0xFF9A9A9A : 0xFF6B6B6B; }
    public static int text3(Context ctx)    { return isDark(ctx) ? 0xFF6A6A6A : 0xFF9E9E9E; }
    public static int accent(Context ctx)   { return isDark(ctx) ? 0xFFD8D8D8 : 0xFF3A3A3A; }
    public static int onAccent(Context ctx) { return isDark(ctx) ? 0xFF141414 : 0xFFFAFAF8; }
    public static int hairline(Context ctx) { return isDark(ctx) ? 0xFF2A2A2A : 0xFFD8D7D3; }

    public static int dp(Context ctx, int v) {
        return Math.round(v * ctx.getResources().getDisplayMetrics().density);
    }

    /**
     * Override de tema do usuário (cfg_themeMode): "LIGHT" | "DARK" | null.
     * Setado pelo TemplateActivity.applyTheme() antes de qualquer UI ser
     * construída. Quando null, segue o modo do sistema.
     */
    private static volatile String sThemeOverride = null;

    public static void setThemeOverride(String mode) {
        sThemeOverride = mode;
    }

    public static boolean isDark(Context ctx) {
        // 1) Preferência explícita do usuário (cfg_themeMode) vence.
        if ("DARK".equals(sThemeOverride)) return true;
        if ("LIGHT".equals(sThemeOverride)) return false;
        // 2) Sem preferência: segue o sistema.
        int night = ctx.getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        return night == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    public static int parse(String hex, int fallback) {
        try { return Color.parseColor(hex); } catch (Exception e) { return fallback; }
    }

    public static int adjustAlpha(int color, float factor) {
        int a = Math.round(Color.alpha(color) * factor);
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color));
    }

    // ---- rounded backgrounds ----

    public static GradientDrawable round(int color, int radiusDp, Context ctx) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(color);
        d.setCornerRadius(dp(ctx, radiusDp));
        return d;
    }

    /** Only the OUTER corners rounded (drawer edges); inner edge stays square. */
    public static GradientDrawable roundOuter(int color, int radiusDp, Context ctx,
                                              boolean leftEdge) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(color);
        float r = dp(ctx, radiusDp);
        if (leftEdge) {
            d.setCornerRadii(new float[]{r, r, 0, 0, 0, 0, r, r});
        } else {
            d.setCornerRadii(new float[]{0, 0, r, r, r, r, 0, 0});
        }
        return d;
    }

    /** Only TOP corners rounded (bottom bars). */
    public static GradientDrawable roundTop(int color, int radiusDp, Context ctx) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(color);
        float r = dp(ctx, radiusDp);
        d.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        return d;
    }

    public static GradientDrawable circle(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        return d;
    }

    // ---- icon view ----

    /** Tinted vector icon. Uses setColorFilter so no androidx dependency is needed. */
    public static ImageView icon(Context ctx, int resId, int tint, int sizeDp) {
        ImageView v = new ImageView(ctx);
        v.setImageResource(resId);
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if (tint != 0) {
            v.setColorFilter(tint, PorterDuff.Mode.SRC_IN);
        }
        int s = dp(ctx, sizeDp);
        v.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        return v;
    }

    public static ImageView icon(Context ctx, int resId, int tint, int sizeDp,
                                 android.view.ViewGroup.LayoutParams lp) {
        ImageView v = new ImageView(ctx);
        v.setImageResource(resId);
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if (tint != 0) {
            v.setColorFilter(tint, PorterDuff.Mode.SRC_IN);
        }
        v.setLayoutParams(lp);
        return v;
    }

    // ---- text helpers ----

    public static TextView title(Context ctx, String text) {
        TextView t = new TextView(ctx);
        t.setText(text);
        t.setTextSize(21);
        t.setTypeface(Typeface.create(Typeface.SERIF, Typeface.NORMAL));
        t.setLetterSpacing(0.02f);
        t.setTextColor(text(ctx));
        return t;
    }

    public static TextView body(Context ctx, String text) {
        TextView t = new TextView(ctx);
        t.setText(text);
        t.setTextSize(14);
        t.setTextColor(text2(ctx));
        return t;
    }

    public static TextView label(Context ctx, String text) {
        TextView t = new TextView(ctx);
        t.setText(text.toUpperCase());
        t.setTextSize(11);
        t.setTypeface(Typeface.create(Typeface.SERIF, Typeface.NORMAL));
        t.setLetterSpacing(0.12f);
        t.setTextColor(text3(ctx));
        return t;
    }

    // ---- buttons (all rounded) ----

    public static android.widget.Button primaryButton(Context ctx, String text) {
        android.widget.Button b = new android.widget.Button(ctx);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTextColor(onAccent(ctx));
        b.setTypeface(Typeface.create(Typeface.SERIF, Typeface.NORMAL));
        b.setBackground(round(accent(ctx), 14, ctx));
        b.setPadding(dp(ctx, 16), dp(ctx, 6), dp(ctx, 16), dp(ctx, 6));
        return b;
    }

    public static android.widget.Button outlineButton(Context ctx, String text) {
        android.widget.Button b = new android.widget.Button(ctx);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTextColor(text(ctx));
        b.setTypeface(Typeface.create(Typeface.SERIF, Typeface.NORMAL));
        GradientDrawable d = round(surface(ctx), 14, ctx);
        d.setStroke(dp(ctx, 1), hairline(ctx));
        b.setBackground(d);
        b.setPadding(dp(ctx, 16), dp(ctx, 6), dp(ctx, 16), dp(ctx, 6));
        return b;
    }

    /** Square icon button (rounded, transparent) with a vector glyph. */
    public static android.widget.Button iconButton(Context ctx, int resId) {
        android.widget.Button b = new android.widget.Button(ctx);
        b.setBackground(circle(0x00000000));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(0, 0, 0, 0);
        Drawable d = ctx.getResources().getDrawable(resId, ctx.getTheme()).mutate();
        d.setColorFilter(text2(ctx), PorterDuff.Mode.SRC_IN);
        int iconSize = dp(ctx, 22);
        d.setBounds(0, 0, iconSize, iconSize);
        b.setCompoundDrawablesRelative(d, null, null, null);
        int s = dp(ctx, 46);
        b.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        return b;
    }

    /** Same, but with an explicit tint (used for the accent "+" button). */
    public static android.widget.Button tintedIconButton(Context ctx, int resId, int tint) {
        android.widget.Button b = new android.widget.Button(ctx);
        b.setBackground(circle(0x00000000));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(0, 0, 0, 0);
        Drawable d = ctx.getResources().getDrawable(resId, ctx.getTheme()).mutate();
        d.setColorFilter(tint, PorterDuff.Mode.SRC_IN);
        int iconSize = dp(ctx, 24);
        d.setBounds(0, 0, iconSize, iconSize);
        b.setCompoundDrawablesRelative(d, null, null, null);
        int s = dp(ctx, 46);
        b.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        return b;
    }

    // ---- avatars ----

    /** Colored circle avatar using a vector icon (selection modals). */
    public static FrameLayout avatar(Context ctx, int iconRes, String colorHex, int sizeDp) {
        int c = parse(colorHex, 0xFF80D8FF);
        FrameLayout f = new FrameLayout(ctx);
        f.setBackground(circle(adjustAlpha(c, 0.22f)));
        int s = dp(ctx, sizeDp);
        f.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        int pad = Math.round(sizeDp * 0.26f);
        ImageView iv = icon(ctx, iconRes, c, 0, new FrameLayout.LayoutParams(
                s - dp(ctx, pad * 2), s - dp(ctx, pad * 2), Gravity.CENTER));
        f.addView(iv);
        return f;
    }

    /** Monochrome circle avatar (current list aesthetic). */
    public static FrameLayout monoAvatar(Context ctx, int iconRes, int sizeDp) {
        FrameLayout f = new FrameLayout(ctx);
        f.setBackground(circle(isDark(ctx) ? 0xFFD8D8D8 : 0xFF3A3A3A));
        int s = dp(ctx, sizeDp);
        f.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        int pad = Math.round(sizeDp * 0.26f);
        ImageView iv = icon(ctx, iconRes,
                isDark(ctx) ? 0xFF141414 : 0xFFFAFAF8, 0,
                new FrameLayout.LayoutParams(s - dp(ctx, pad * 2),
                        s - dp(ctx, pad * 2), Gravity.CENTER));
        f.addView(iv);
        return f;
    }

    // ---- layout helpers ----

    public static LinearLayout row(Context ctx) {
        LinearLayout l = new LinearLayout(ctx);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout col(Context ctx) {
        LinearLayout l = new LinearLayout(ctx);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static View divider(Context ctx) {
        View v = new View(ctx);
        v.setBackgroundColor(hairline(ctx));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 1));
        p.setMargins(0, dp(ctx, 8), 0, dp(ctx, 8));
        v.setLayoutParams(p);
        return v;
    }
}