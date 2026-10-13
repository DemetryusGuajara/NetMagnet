package com.netmagnet.template;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Tiny programmatic-View helpers so the standalone wrapper needs no resources
 * and no dependencies. Colors follow a simple dark/light pair.
 */
public final class UiKit {

    private UiKit() {
    }

    // 12 pastel colors, same set as the hub's IconCatalog.
    public static final String[] PASTELS = new String[]{
            "#80D8FF", "#81D4FA", "#90CAF9", "#A5D6A7",
            "#C5E1A5", "#FFF59D", "#FFCC80", "#FFAB91",
            "#F48FB1", "#CE93D8", "#B39DDB", "#B0BEC5"
    };

    // A small glyph set standing in for the hub's vector icon catalog.
    public static final String[] GLYPHS = new String[]{
            "★", "♥", "✈", "☕", "⚽", "✉", "♫", "✿",
            "⚙", "✚", "☀", "☾", "♦", "♣", "♠", "❖"
    };

    public static int dp(Context ctx, int v) {
        return Math.round(v * ctx.getResources().getDisplayMetrics().density);
    }

    public static int parse(String hex, int fallback) {
        try {
            return Color.parseColor(hex);
        } catch (Exception e) {
            return fallback;
        }
    }

    public static boolean isDark(Context ctx) {
        int night = ctx.getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        return night == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    public static int bg(Context ctx) {
        return isDark(ctx) ? 0xFF121212 : 0xFFFFFFFF;
    }

    public static int surface(Context ctx) {
        return isDark(ctx) ? 0xFF1E1E1E : 0xFFF5F5F5;
    }

    public static int text(Context ctx) {
        return isDark(ctx) ? 0xFFE0E0E0 : 0xFF212121;
    }

    public static int text2(Context ctx) {
        return isDark(ctx) ? 0xFF9E9E9E : 0xFF757575;
    }

    public static int accent(Context ctx) {
        return isDark(ctx) ? 0xFF80D8FF : 0xFF0277BD;
    }

    /** Colored circle with a centered glyph/letter, like the hub's icon chips. */
    public static TextView avatar(Context ctx, String glyph, String colorHex, int sizeDp) {
        TextView t = new TextView(ctx);
        t.setText(glyph == null || glyph.isEmpty() ? "•" : glyph);
        t.setGravity(Gravity.CENTER);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        int c = parse(colorHex, 0xFF80D8FF);
        t.setTextColor(c);
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(adjustAlpha(c, 0.22f));
        t.setBackground(d);
        int s = dp(ctx, sizeDp);
        t.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        t.setTextSize(sizeDp > 30 ? 18 : 14);
        return t;
    }

    public static int adjustAlpha(int color, float factor) {
        int a = Math.round(Color.alpha(color) * factor);
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color));
    }

    public static TextView title(Context ctx, String text) {
        TextView t = new TextView(ctx);
        t.setText(text);
        t.setTextSize(20);
        t.setTypeface(Typeface.DEFAULT_BOLD);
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

    public static Button primaryButton(Context ctx, String text) {
        Button b = new Button(ctx);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(0xFFFFFFFF);
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(dp(ctx, 14));
        d.setColor(accent(ctx));
        b.setBackground(d);
        return b;
    }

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
        v.setBackgroundColor(isDark(ctx) ? 0xFF333333 : 0xFFE0E0E0);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 1));
        p.setMargins(0, dp(ctx, 8), 0, dp(ctx, 8));
        v.setLayoutParams(p);
        return v;
    }
}
