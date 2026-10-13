package com.netmagnet.template;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import java.util.List;

/**
 * Left drawer (favorites + account switcher) and right drawer (quick
 * settings + tools), mirroring the hub's LeftDrawerContent /
 * RightDrawerContent. Content is rebuilt from the DataStore every time a
 * drawer opens, so it is always fresh.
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

        void onOpenExternal();

        void onOpenScripts();

        void onOpenCss();

        void onOpenSettings();
    }

    // ===== LEFT (favorites) =====

    public static View buildLeft(final Context ctx, final DataStore store, final Actions a) {
        LinearLayout col = UiKit.col(ctx);
        int pad = UiKit.dp(ctx, 16);
        col.setPadding(pad, pad, pad, pad);
        col.setBackgroundColor(UiKit.bg(ctx));

        TextView title = UiKit.title(ctx, "Favoritos");
        title.setPadding(0, UiKit.dp(ctx, 12), 0, UiKit.dp(ctx, 12));
        col.addView(title);
        col.addView(UiKit.divider(ctx));

        Models.Account acc = store.getActiveAccount();
        final String accId = acc != null ? acc.id : null;
        List<Models.Bookmark> items = accId != null
                ? store.getBookmarks(accId) : new java.util.ArrayList<Models.Bookmark>();

        LinearLayout list = UiKit.col(ctx);
        if (items.isEmpty()) {
            TextView empty = UiKit.body(ctx, "Nenhum favorito ainda.\nToque no '+' para adicionar!");
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, UiKit.dp(ctx, 48), 0, UiKit.dp(ctx, 48));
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
        scroll.addView(list);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        scroll.setLayoutParams(sp);
        col.addView(scroll);

        col.addView(UiKit.divider(ctx));

        // Bottom bar: account button (weight 1) + "+" button.
        LinearLayout bar = UiKit.row(ctx);
        Button accBtn = new Button(ctx);
        String accName = acc != null ? acc.name : "Contas";
        String glyph = accName.isEmpty() ? "•" : accName.substring(0, 1).toUpperCase();
        accBtn.setText(glyph + "  " + accName);
        accBtn.setAllCaps(false);
        accBtn.setTextColor(UiKit.text(ctx));
        accBtn.setBackgroundColor(UiKit.surface(ctx));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        bp.setMarginEnd(UiKit.dp(ctx, 10));
        accBtn.setLayoutParams(bp);
        accBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                a.onOpenAccounts();
            }
        });
        bar.addView(accBtn);

        final Button plus = new Button(ctx);
        plus.setText("+");
        plus.setTextSize(22);
        plus.setTextColor(0xFFFFFFFF);
        plus.setBackgroundColor(UiKit.accent(ctx));
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(
                UiKit.dp(ctx, 46), UiKit.dp(ctx, 46));
        plus.setLayoutParams(pp);
        plus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PopupMenu menu = new PopupMenu(ctx, plus);
                menu.getMenu().add("Adicionar página atual");
                menu.getMenu().add("Gerenciar favoritos");
                menu.setOnMenuItemClickListener(
                        new PopupMenu.OnMenuItemClickListener() {
                            @Override
                            public boolean onMenuItemClick(android.view.MenuItem item) {
                                if (item.getTitle().toString().startsWith("Adicionar")) {
                                    a.onAddCurrentPage();
                                } else {
                                    a.onManageFavorites();
                                }
                                return true;
                            }
                        });
                menu.show();
            }
        });
        bar.addView(plus);
        col.addView(bar);
        return col;
    }

    private static View bookmarkRow(Context ctx, Models.Bookmark bm, View.OnClickListener tap) {
        LinearLayout row = UiKit.row(ctx);
        row.setPadding(UiKit.dp(ctx, 8), UiKit.dp(ctx, 10), UiKit.dp(ctx, 8), UiKit.dp(ctx, 10));
        row.setOnClickListener(tap);
        String glyph = bm.title != null && !bm.title.isEmpty()
                ? bm.title.substring(0, 1).toUpperCase() : "★";
        // If a glyph was explicitly picked, prefer it.
        if (bm.iconName != null && bm.iconName.length() == 1) glyph = bm.iconName;
        else if (bm.iconName != null && isGlyph(bm.iconName)) glyph = bm.iconName;
        row.addView(UiKit.avatar(ctx, glyph, bm.colorHex, 38));
        TextView t = new TextView(ctx);
        t.setText(bm.title);
        t.setTextSize(16);
        t.setTextColor(UiKit.text(ctx));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        p.setMarginStart(UiKit.dp(ctx, 12));
        t.setLayoutParams(p);
        row.addView(t);
        return row;
    }

    private static boolean isGlyph(String s) {
        for (String g : UiKit.GLYPHS) {
            if (g.equals(s)) return true;
        }
        return false;
    }

    // ===== RIGHT (quick settings) =====

    public static View buildRight(final Context ctx, final DataStore store,
                                  final String themeMode, final boolean fullscreen,
                                  final Actions a) {
        LinearLayout col = UiKit.col(ctx);
        int pad = UiKit.dp(ctx, 16);
        col.setPadding(pad, pad, pad, pad);
        col.setBackgroundColor(UiKit.bg(ctx));

        LinearLayout header = UiKit.row(ctx);
        TextView title = UiKit.title(ctx, "Controles rápidos");
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        title.setLayoutParams(tp);
        header.addView(title);
        Button gear = new Button(ctx);
        gear.setText("⚙");
        gear.setTextSize(20);
        gear.setTextColor(UiKit.accent(ctx));
        gear.setBackgroundColor(0x00000000);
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

        list.addView(actionRow(ctx, "📖", "Modo leitor", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                a.onReaderMode();
            }
        }));

        String themeLabel = "Tema: Sistema";
        String themeGlyph = "◐";
        if ("LIGHT".equals(themeMode)) {
            themeLabel = "Tema: Claro";
            themeGlyph = "☀";
        } else if ("DARK".equals(themeMode)) {
            themeLabel = "Tema: Escuro";
            themeGlyph = "☾";
        }
        list.addView(actionRow(ctx, themeGlyph, themeLabel, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                a.onCycleTheme();
            }
        }));

        list.addView(UiKit.divider(ctx));

        list.addView(toggleRow(ctx, "🖥", "Modo desktop",
                store.getFlag("desktopMode", false), new OnToggle() {
                    @Override
                    public void run() {
                        a.onToggle("desktopMode");
                    }
                }));
        list.addView(toggleRow(ctx, "🛡", "Adblock",
                store.getFlag("adblockEnabled", true), new OnToggle() {
                    @Override
                    public void run() {
                        a.onToggle("adblockEnabled");
                    }
                }));
        list.addView(toggleRow(ctx, "🍪", "Bloquear avisos de cookies",
                store.getFlag("cookieFooterBlockEnabled", true), new OnToggle() {
                    @Override
                    public void run() {
                        a.onToggle("cookieFooterBlockEnabled");
                    }
                }));
        list.addView(toggleRow(ctx, "🎧", "Reprodução em 2º plano",
                store.getFlag("backgroundPlaybackEnabled", false), new OnToggle() {
                    @Override
                    public void run() {
                        a.onToggle("backgroundPlaybackEnabled");
                    }
                }));
        list.addView(toggleRow(ctx, "⌨", "JavaScript",
                store.getFlag("jsEnabled", true), new OnToggle() {
                    @Override
                    public void run() {
                        a.onToggle("jsEnabled");
                    }
                }));
        list.addView(toggleRow(ctx, "⛶", "Tela cheia", fullscreen, new OnToggle() {
            @Override
            public void run() {
                a.onToggle("fullscreen");
            }
        }));

        list.addView(UiKit.divider(ctx));

        list.addView(actionRow(ctx, "⚙", "Userscripts", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                a.onOpenScripts();
            }
        }));
        list.addView(actionRow(ctx, "🎨", "CSS personalizado", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                a.onOpenCss();
            }
        }));
        list.addView(actionRow(ctx, "↗", "Abrir no navegador", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                a.onOpenExternal();
            }
        }));

        ScrollView scroll = new ScrollView(ctx);
        scroll.addView(list);
        col.addView(scroll);
        return col;
    }

    private interface OnToggle {
        void run();
    }

    private static View actionRow(Context ctx, String glyph, String label,
                                  View.OnClickListener tap) {
        LinearLayout row = UiKit.row(ctx);
        row.setPadding(UiKit.dp(ctx, 12), UiKit.dp(ctx, 12),
                UiKit.dp(ctx, 12), UiKit.dp(ctx, 12));
        row.setOnClickListener(tap);
        TextView icon = new TextView(ctx);
        icon.setText(glyph);
        icon.setTextSize(24);
        icon.setTextColor(UiKit.accent(ctx));
        row.addView(icon);
        TextView t = new TextView(ctx);
        t.setText(label);
        t.setTextSize(16);
        t.setTextColor(UiKit.text(ctx));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        p.setMarginStart(UiKit.dp(ctx, 16));
        t.setLayoutParams(p);
        row.addView(t);
        return row;
    }

    private static View toggleRow(Context ctx, String glyph, String label,
                                   boolean checked, final OnToggle onToggle) {
        LinearLayout row = UiKit.row(ctx);
        row.setPadding(UiKit.dp(ctx, 12), UiKit.dp(ctx, 6),
                UiKit.dp(ctx, 12), UiKit.dp(ctx, 6));
        TextView icon = new TextView(ctx);
        icon.setText(glyph);
        icon.setTextSize(24);
        icon.setTextColor(checked ? UiKit.accent(ctx) : UiKit.text2(ctx));
        row.addView(icon);
        TextView t = new TextView(ctx);
        t.setText(label);
        t.setTextSize(16);
        t.setTextColor(UiKit.text(ctx));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        p.setMarginStart(UiKit.dp(ctx, 16));
        t.setLayoutParams(p);
        row.addView(t);
        Switch sw = new Switch(ctx);
        sw.setChecked(checked);
        sw.setOnCheckedChangeListener(null);
        sw.setClickable(false);
        sw.setFocusable(false);
        row.addView(sw);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onToggle.run();
            }
        });
        return row;
    }
}
