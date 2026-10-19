package com.netmagnet.template;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/**
 * Left drawer (favorites + account switcher) and right drawer (quick
 * controls + tools). Content is rebuilt from the DataStore every time a drawer
 * opens, so it is always fresh.
 *
 * Aesthetic: monochrome grayscale, serif labels, rounded outer drawer edge.
 */
public final class DrawerPanels {

    private DrawerPanels() {
    }

    public interface Actions {
        void onSelectBookmark(Models.Bookmark bm);

        void onOpenAccounts();

        void onAddCurrentPage();

        void onManageFavorites();

        void onReaderMode();

        void onCycleTheme();

        void onToggle(String key);

        void onShare();

        void onCopyLink();

        void onOpenExternal();

        void onOpenScripts();

        void onOpenCss();

        void onOpenSettings();
    }

    // ===== LEFT (favorites) =====

    public static View buildLeft(final Context ctx, final DataStore store, final Actions a) {
        LinearLayout col = UiKit.col(ctx);
        int pad = UiKit.dp(ctx, 20);
        col.setPadding(pad, pad, pad, pad);

        TextView title = UiKit.title(ctx, "Favoritos");
        title.setPadding(0, UiKit.dp(ctx, 8), 0, UiKit.dp(ctx, 8));
        col.addView(title);
        col.addView(UiKit.divider(ctx));

        Models.Account acc = store.getActiveAccount();
        final String accId = acc != null ? acc.id : null;
        List<Models.Bookmark> items = accId != null
                ? store.getBookmarks(accId) : new java.util.ArrayList<Models.Bookmark>();

        LinearLayout list = UiKit.col(ctx);
        if (items.isEmpty()) {
            TextView empty = UiKit.body(ctx, "Nenhum favorito ainda.\nToque em + para adicionar.");
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, UiKit.dp(ctx, 48), 0, UiKit.dp(ctx, 48));
            empty.setTextSize(15);
            list.addView(empty);
        } else {
            for (final Models.Bookmark bm : items) {
                list.addView(bookmarkRow(ctx, bm, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        a.onSelectBookmark(bm);
                    }
                }));
            }
        }
        ScrollView scroll = new ScrollView(ctx);
        scroll.setFillViewport(true);
        scroll.addView(list);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        scroll.setLayoutParams(sp);
        col.addView(scroll);

        col.addView(UiKit.divider(ctx));

        // Bottom bar: account button (weight 1) + "+" button.
        LinearLayout bar = UiKit.row(ctx);
        Button accBtn = UiKit.outlineButton(ctx, "");
        String accName = acc != null && !acc.name.isEmpty() ? acc.name : "Contas";
        accBtn.setText(accName);
        accBtn.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        DrawablePadding.padStart(accBtn, UiKit.dp(ctx, 12));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, UiKit.dp(ctx, 46), 1f);
        bp.setMarginEnd(UiKit.dp(ctx, 10));
        accBtn.setLayoutParams(bp);
        accBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                a.onOpenAccounts();
            }
        });
        bar.addView(accBtn);

        final Button plus = UiKit.iconButton(ctx, IconMap.ADD);
        plus.setBackground(UiKit.round(UiKit.accent(ctx), 14, ctx));
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(
                UiKit.dp(ctx, 46), UiKit.dp(ctx, 46));
        plus.setLayoutParams(pp);
        plus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // Rounded menu (a raw PopupMenu is a square system dialog).
                final android.app.AlertDialog dlg =
                        new android.app.AlertDialog.Builder(ctx)
                                .setView(roundedMenuItem(ctx, "Adicionar página atual",
                                        new Runnable() {
                                            @Override
                                            public void run() {
                                                a.onAddCurrentPage();
                                            }
                                        }))
                                .setView(roundedMenuItem(ctx, "Gerenciar favoritos",
                                        new Runnable() {
                                            @Override
                                            public void run() {
                                                a.onManageFavorites();
                                            }
                                        }))
                                .create();
                dlg.setOnShowListener(new android.content.DialogInterface.OnShowListener() {
                    @Override
                    public void onShow(android.content.DialogInterface dialog) {
                        android.view.Window w = dlg.getWindow();
                        if (w != null) {
                            w.setBackgroundDrawable(
                                    UiKit.round(UiKit.surface(ctx), 16, ctx));
                            w.setDimAmount(0.4f);
                            int[] loc = new int[2];
                            plus.getLocationOnScreen(loc);
                            android.view.WindowManager.LayoutParams lp = w.getAttributes();
                            lp.width = UiKit.dp(ctx, 240);
                            lp.x = loc[0] - UiKit.dp(ctx, 200);
                            lp.y = loc[1] - UiKit.dp(ctx, 130);
                            w.setAttributes(lp);
                        }
                    }
                });
                // Each row dismisses the menu then runs its action.
                View host = dlg.findViewById(android.R.id.content);
                if (host instanceof LinearLayout) {
                    final LinearLayout box = (LinearLayout) host;
                    for (int i = 0; i < box.getChildCount(); i++) {
                        final View row = box.getChildAt(i);
                        final Runnable action = (Runnable) row.getTag();
                        if (action != null) {
                            row.setOnClickListener(new View.OnClickListener() {
                                @Override
                                public void onClick(View v) {
                                    dlg.dismiss();
                                    action.run();
                                }
                            });
                        }
                    }
                }
                dlg.show();
            }
        });
        bar.addView(plus);
        col.addView(bar);
        return col;
    }

    private static View bookmarkRow(Context ctx, Models.Bookmark bm, View.OnClickListener tap) {
        LinearLayout row = UiKit.row(ctx);
        row.setPadding(UiKit.dp(ctx, 6), UiKit.dp(ctx, 10), UiKit.dp(ctx, 6), UiKit.dp(ctx, 10));
        row.setOnClickListener(tap);
        row.addView(UiKit.monoAvatar(ctx, IconMap.fromGlyph(bm.iconName), 38));

        TextView t = new TextView(ctx);
        t.setText(bm.title);
        t.setTextSize(16);
        t.setTypeface(Typeface.create(Typeface.SERIF, Typeface.NORMAL));
        t.setTextColor(UiKit.text(ctx));
        // Nome completo: quantas linhas precisar — nunca cortado (feedback do usuário).
        t.setMaxLines(Integer.MAX_VALUE);
        t.setSingleLine(false);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        p.setMarginStart(UiKit.dp(ctx, 14));
        t.setLayoutParams(p);
        row.addView(t);
        return row;
    }

    // ===== RIGHT (quick settings) =====

    public static View buildRight(final Context ctx, final DataStore store,
                                  final String themeMode, final boolean fullscreen,
                                  final Actions a) {
        LinearLayout col = UiKit.col(ctx);
        int pad = UiKit.dp(ctx, 20);
        col.setPadding(pad, pad, pad, pad);

        LinearLayout header = UiKit.row(ctx);
        TextView title = UiKit.title(ctx, "Controles");
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        title.setLayoutParams(tp);
        header.addView(title);
        Button gear = UiKit.iconButton(ctx, IconMap.SETTINGS_V);
        gear.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                a.onOpenSettings();
            }
        });
        header.addView(gear);
        col.addView(header);
        col.addView(UiKit.divider(ctx));

        LinearLayout list = UiKit.col(ctx);

        list.addView(actionRow(ctx, IconMap.READER, "Modo leitor",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        a.onReaderMode();
                    }
                }));

        String themeLabel = "Tema do app";
        int themeIcon = IconMap.BRIGHT_4;
        if ("LIGHT".equals(themeMode)) { themeLabel = "Tema: Claro"; themeIcon = IconMap.BRIGHT_7; }
        else if ("DARK".equals(themeMode)) { themeLabel = "Tema: Escuro"; themeIcon = IconMap.BRIGHT_2; }
        list.addView(actionRow(ctx, themeIcon, themeLabel, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                a.onCycleTheme();
            }
        }));

        list.addView(UiKit.divider(ctx));

        list.addView(toggleRow(ctx, IconMap.SHIELD, "Bloquear anúncios",
                store.getFlag("adblockEnabled", true), new OnToggle() {
                    @Override
                    public void run() { a.onToggle("adblockEnabled"); }
                }));
        list.addView(toggleRow(ctx, IconMap.COOKIE, "Bloquear cookies de terceiros",
                store.getFlag("thirdPartyCookiesBlocked", true), new OnToggle() {
                    @Override
                    public void run() { a.onToggle("thirdPartyCookiesBlocked"); }
                }));
        list.addView(toggleRow(ctx, IconMap.LOCK, "Bloquear avisos de cookies",
                store.getFlag("cookieFooterBlockEnabled", true), new OnToggle() {
                    @Override
                    public void run() { a.onToggle("cookieFooterBlockEnabled"); }
                }));
        list.addView(toggleRow(ctx, IconMap.DOWNLOAD, "Reprodução em 2º plano",
                store.getFlag("backgroundPlaybackEnabled", false), new OnToggle() {
                    @Override
                    public void run() { a.onToggle("backgroundPlaybackEnabled"); }
                }));
        list.addView(toggleRow(ctx, IconMap.CODE, "Ativar JavaScript",
                store.getFlag("jsEnabled", true), new OnToggle() {
                    @Override
                    public void run() { a.onToggle("jsEnabled"); }
                }));
        list.addView(toggleRow(ctx, IconMap.ZOOM, "Ativar pinch to zoom",
                store.getFlag("pinchZoomEnabled", true), new OnToggle() {
                    @Override
                    public void run() { a.onToggle("pinchZoomEnabled"); }
                }));

        list.addView(UiKit.divider(ctx));

        list.addView(toggleRow(ctx, IconMap.DESKTOP, "Modo desktop",
                store.getFlag("desktopMode", false), new OnToggle() {
                    @Override
                    public void run() { a.onToggle("desktopMode"); }
                }));
        list.addView(toggleRow(ctx, IconMap.DARKMODE, "Forçar modo escuro",
                store.getForceDark(), new OnToggle() {
                    @Override
                    public void run() { a.onToggle("forceDarkEnabled"); }
                }));
        list.addView(toggleRow(ctx, IconMap.FULLSCREEN, "Tela cheia", fullscreen,
                new OnToggle() {
                    @Override
                    public void run() { a.onToggle("fullscreen"); }
                }));

        list.addView(UiKit.divider(ctx));

        list.addView(actionRow(ctx, IconMap.TERMINAL, "Userscripts",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) { a.onOpenScripts(); }
                }));
        list.addView(actionRow(ctx, IconMap.PALETTE, "CSS personalizado",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) { a.onOpenCss(); }
                }));

        list.addView(UiKit.divider(ctx));

        list.addView(actionRow(ctx, IconMap.LINK, "Copiar link",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) { a.onCopyLink(); }
                }));
        list.addView(actionRow(ctx, IconMap.SHARE, "Compartilhar",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) { a.onShare(); }
                }));
        list.addView(actionRow(ctx, IconMap.OPEN_NEW, "Abrir no navegador",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) { a.onOpenExternal(); }
                }));

        ScrollView scroll = new ScrollView(ctx);
        scroll.setFillViewport(true);
        scroll.addView(list);
        col.addView(scroll);
        return col;
    }

    private interface OnToggle {
        void run();
    }

    /** One rounded menu row; the action is stored as the view's tag. */
    private static View roundedMenuItem(final Context ctx, String label, final Runnable action) {
        TextView t = new TextView(ctx);
        t.setText(label);
        t.setTextSize(15);
        t.setTypeface(android.graphics.Typeface.create(
                android.graphics.Typeface.SERIF, android.graphics.Typeface.NORMAL));
        t.setTextColor(UiKit.text(ctx));
        t.setPadding(UiKit.dp(ctx, 16), UiKit.dp(ctx, 14), UiKit.dp(ctx, 16), UiKit.dp(ctx, 14));
        t.setTag(action);
        return t;
    }

    private static View actionRow(Context ctx, int iconRes, String label,
                                  View.OnClickListener tap) {
        LinearLayout row = UiKit.row(ctx);
        row.setPadding(UiKit.dp(ctx, 8), UiKit.dp(ctx, 14),
                UiKit.dp(ctx, 8), UiKit.dp(ctx, 14));
        row.setOnClickListener(tap);
        row.addView(UiKit.icon(ctx, iconRes, UiKit.accent(ctx), 22));
        TextView t = new TextView(ctx);
        t.setText(label);
        t.setTextSize(16);
        t.setTypeface(Typeface.create(Typeface.SERIF, Typeface.NORMAL));
        t.setTextColor(UiKit.text(ctx));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        p.setMarginStart(UiKit.dp(ctx, 16));
        t.setLayoutParams(p);
        row.addView(t);
        return row;
    }

    private static View toggleRow(Context ctx, int iconRes, String label,
                                   boolean checked, final OnToggle onToggle) {
        LinearLayout row = UiKit.row(ctx);
        row.setPadding(UiKit.dp(ctx, 8), UiKit.dp(ctx, 8),
                UiKit.dp(ctx, 8), UiKit.dp(ctx, 8));
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { onToggle.run(); }
        });
        row.addView(UiKit.icon(ctx, iconRes, checked ? UiKit.accent(ctx) : UiKit.text3(ctx), 22));
        TextView t = new TextView(ctx);
        t.setText(label);
        t.setTextSize(16);
        t.setTypeface(Typeface.create(Typeface.SERIF, Typeface.NORMAL));
        t.setTextColor(UiKit.text(ctx));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        p.setMarginStart(UiKit.dp(ctx, 16));
        t.setLayoutParams(p);
        row.addView(t);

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
        row.addView(track);
        return row;
    }

    /** Small helper for left padding on text-only buttons. */
    static final class DrawablePadding {
        static void padStart(Button b, int px) {
            b.setPadding(px, b.getPaddingTop(), b.getPaddingRight(), b.getPaddingBottom());
        }
    }
}