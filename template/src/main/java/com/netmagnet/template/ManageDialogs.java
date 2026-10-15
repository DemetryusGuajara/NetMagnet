package com.netmagnet.template;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * AlertDialog-based managers using the approved 60-icon pack, with working
 * drag & drop reorder for favorites / userscripts / CSS.
 */
public final class ManageDialogs {

    private ManageDialogs() {
    }

    public interface UriHandler {
        void onUri(Uri uri);
    }

    public interface SettingsHost {
        void clearWebData();
    }

    private static AlertDialog lastDialog;

    // ---- shared builders ----

    private static LinearLayout dialogCol(Context ctx) {
        LinearLayout col = UiKit.col(ctx);
        col.setPadding(UiKit.dp(ctx, 8), UiKit.dp(ctx, 8), UiKit.dp(ctx, 8), UiKit.dp(ctx, 8));
        return col;
    }

    private static ScrollView scrollWrap(Context ctx, View content) {
        ScrollView s = new ScrollView(ctx);
        s.addView(content);
        return s;
    }

    /** Rounded dialog window + transparent dim (called AFTER show()). */
    private static void styleDialog(AlertDialog dialog) {
        try {
            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawable(
                        UiKit.round(UiKit.bg(dialog.getContext()), 28, dialog.getContext()));
                android.view.Window w = dialog.getWindow();
                w.setDimAmount(0.45f);
            }
        } catch (Exception ignored) {
        }
    }

    private static void showStyled(AlertDialog dialog) {
        dialog.show();
        styleDialog(dialog);
    }

    private static EditText field(Context ctx, String hint, String value, boolean multi) {
        EditText e = new EditText(ctx);
        e.setHint(hint);
        e.setText(value != null ? value : "");
        e.setTextColor(UiKit.text(ctx));
        e.setHintTextColor(UiKit.text3(ctx));
        e.setBackground(UiKit.round(UiKit.surface(ctx), 12, ctx));
        int hp = UiKit.dp(ctx, 14);
        e.setPadding(hp, UiKit.dp(ctx, 10), hp, UiKit.dp(ctx, 10));
        if (multi) {
            e.setSingleLine(false);
            e.setMinLines(4);
            e.setGravity(Gravity.TOP);
            e.setTypeface(android.graphics.Typeface.MONOSPACE);
            e.setTextSize(13);
        } else {
            e.setSingleLine(true);
            e.setTextSize(15);
        }
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                multi ? UiKit.dp(ctx, 160) : LinearLayout.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, UiKit.dp(ctx, 6), 0, UiKit.dp(ctx, 6));
        e.setLayoutParams(p);
        return e;
    }

    /** Pastel color dots (selection modals keep the approved palette). */
    private static View colorGrid(final Context ctx, final String[] current) {
        GridLayout g = new GridLayout(ctx);
        g.setColumnCount(6);
        final List<TextView> dots = new ArrayList<>();
        for (final String hex : UiKit.PASTELS) {
            final TextView dot = new TextView(ctx);
            dot.setText("✓");
            dot.setVisibility(hex.equalsIgnoreCase(current[0]) ? View.VISIBLE : View.INVISIBLE);
            dot.setGravity(Gravity.CENTER);
            dot.setTextColor(0xFFFFFFFF);
            dot.setTextSize(15);
            android.graphics.drawable.GradientDrawable d =
                    UiKit.circle(UiKit.parse(hex, 0xFF80D8FF));
            if (hex.equalsIgnoreCase(current[0])) d.setStroke(UiKit.dp(ctx, 3), UiKit.text(ctx));
            dot.setBackground(d);
            int s = UiKit.dp(ctx, 42);
            GridLayout.LayoutParams p = new GridLayout.LayoutParams();
            p.width = s; p.height = s;
            p.setMargins(UiKit.dp(ctx, 5), UiKit.dp(ctx, 5), UiKit.dp(ctx, 5), UiKit.dp(ctx, 5));
            dot.setLayoutParams(p);
            final GridLayout grid = g;
            dot.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    current[0] = hex;
                    for (int i = 0; i < dots.size(); i++) {
                        String each = UiKit.PASTELS[i];
                        boolean sel = each.equalsIgnoreCase(hex);
                        dots.get(i).setVisibility(sel ? View.VISIBLE : View.INVISIBLE);
                        android.graphics.drawable.GradientDrawable gd =
                                UiKit.circle(UiKit.parse(each, 0xFF80D8FF));
                        if (sel) gd.setStroke(UiKit.dp(ctx, 3), UiKit.text(ctx));
                        dots.get(i).setBackground(gd);
                    }
                }
            });
            dots.add(dot);
            g.addView(dot);
        }
        return g;
    }

    /** The approved 60-icon minimal pack, tappable, with live selection. */
    private static View iconGrid(final Context ctx, final String[] currentName) {
        GridLayout g = new GridLayout(ctx);
        g.setColumnCount(6);
        final int[] selected = new int[]{IconMap.packRes(currentName[0])};
        final android.widget.ImageView[] views =
                new android.widget.ImageView[IconMap.PACK_ORDER.length];
        for (int i = 0; i < IconMap.PACK_ORDER.length; i++) {
            final int res = IconMap.PACK_ORDER[i];
            final android.widget.ImageView iv = new android.widget.ImageView(ctx);
            iv.setImageResource(res);
            iv.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
            final int pad = UiKit.dp(ctx, 10);
            int s = UiKit.dp(ctx, 48);
            GridLayout.LayoutParams p = new GridLayout.LayoutParams();
            p.width = s; p.height = s;
            p.setMargins(UiKit.dp(ctx, 4), UiKit.dp(ctx, 4), UiKit.dp(ctx, 4), UiKit.dp(ctx, 4));
            iv.setPadding(pad, pad, pad, pad);
            iv.setLayoutParams(p);
            iv.setBackground(UiKit.round(
                    res == selected[0] ? UiKit.adjustAlpha(UiKit.accent(ctx), 0.18f)
                            : UiKit.surface(ctx), 12, ctx));
            iv.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selected[0] = res;
                    currentName[0] = IconMap.packName(res);
                    for (int j = 0; j < views.length; j++) {
                        boolean sel = IconMap.PACK_ORDER[j] == selected[0];
                        views[j].setBackground(UiKit.round(
                                sel ? UiKit.adjustAlpha(UiKit.accent(ctx), 0.18f)
                                        : UiKit.surface(ctx), 12, ctx));
                    }
                }
            });
            views[i] = iv;
            g.addView(iv);
        }
        return g;
    }

    private static Button smallIconButton(Context ctx, int res) {
        Button b = new Button(ctx);
        b.setBackground(UiKit.circle(0x00000000));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(0, 0, 0, 0);
        android.graphics.drawable.Drawable d = UiKit.icon(ctx, res, UiKit.text2(ctx), 0)
                .getDrawable();
        if (d != null) {
            d = d.mutate();
            d.setColorFilter(UiKit.text2(ctx), android.graphics.PorterDuff.Mode.SRC_IN);
            int is = UiKit.dp(ctx, 20);
            d.setBounds(0, 0, is, is);
            b.setCompoundDrawablesRelative(d, null, null, null);
        }
        int s = UiKit.dp(ctx, 40);
        b.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        return b;
    }

    private static Button dragHandle(Context ctx, final int index) {
        Button b = smallIconButton(ctx, IconMap.DRAG);
        b.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                v.startDragAndDrop(
                        ClipData.newPlainText("idx", String.valueOf(index)),
                        new View.DragShadowBuilder(v), index, 0);
                return true;
            }
        });
        return b;
    }

    private static void toast(Context ctx, String msg) {
        Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show();
    }

    private static LinearLayout actionRow(Context ctx) {
        return UiKit.row(ctx);
    }

    // ===== ACCOUNTS =====

    public static void showAccounts(final Activity act, final DataStore store,
                                    final Runnable onChanged) {
        final Context ctx = act;
        List<Models.Account> accounts = store.getAccounts();
        Models.Account active = store.getActiveAccount();
        final String activeId = active != null ? active.id : "";

        LinearLayout col = dialogCol(ctx);
        Button add = UiKit.primaryButton(ctx, "+ Nova conta");
        add.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Models.Account acc = new Models.Account();
                acc.id = Models.newId();
                acc.name = "Conta " + (store.getAccounts().size() + 1);
                acc.iconName = "Person";
                acc.colorHex = "#80D8FF";
                showEditAccount(act, store, acc, onChanged);
            }
        });
        col.addView(add);

        for (final Models.Account acc : accounts) {
            LinearLayout card = UiKit.col(ctx);
            card.setBackground(UiKit.round(UiKit.surface(ctx), 16, ctx));
            card.setPadding(UiKit.dp(ctx, 14), UiKit.dp(ctx, 12), UiKit.dp(ctx, 14),
                    UiKit.dp(ctx, 12));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            cp.setMargins(0, UiKit.dp(ctx, 8), 0, UiKit.dp(ctx, 8));
            card.setLayoutParams(cp);

            LinearLayout row = UiKit.row(ctx);
            row.addView(UiKit.monoAvatar(ctx, IconMap.packRes(acc.iconName), 44));
            LinearLayout mid = UiKit.col(ctx);
            LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            mp.setMarginStart(UiKit.dp(ctx, 14));
            mid.setLayoutParams(mp);
            TextView name = new TextView(ctx);
            name.setText(acc.name + (acc.id.equals(activeId) ? "   ●" : ""));
            name.setTextSize(17);
            name.setTypeface(android.graphics.Typeface.create(
                    android.graphics.Typeface.SERIF, android.graphics.Typeface.NORMAL));
            name.setTextColor(UiKit.text(ctx));
            mid.addView(name);
            row.addView(mid);

            Button edit = smallIconButton(ctx, IconMap.EDIT);
            edit.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) { showEditAccount(act, store, acc, onChanged); }
            });
            row.addView(edit);
            if (accounts.size() > 1) {
                Button del = smallIconButton(ctx, IconMap.DELETE);
                del.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        List<Models.Account> all = store.getAccounts();
                        for (int i = all.size() - 1; i >= 0; i--) {
                            if (all.get(i).id.equals(acc.id)) all.remove(i);
                        }
                        store.saveAccounts(all);
                        store.deleteBookmarksForAccount(acc.id);
                        if (store.getActiveAccount() == null && !all.isEmpty()) {
                            store.setActiveAccountId(all.get(0).id);
                        }
                        onChanged.run();
                    }
                });
                row.addView(del);
            }
            card.addView(row);
            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    store.setActiveAccountId(acc.id);
                    toast(ctx, "Conta '" + acc.name + "' ativada");
                    onChanged.run();
                }
            });
            col.addView(card);
        }

        lastDialog = new AlertDialog.Builder(ctx)
                .setTitle("Contas")
                .setView(scrollWrap(ctx, col))
                .setNegativeButton("Fechar", null)
                .create();
        showStyled(lastDialog);
    }

    public static void showEditAccount(final Activity act, final DataStore store,
                                        final Models.Account acc, final Runnable onChanged) {
        final Context ctx = act;
        LinearLayout col = dialogCol(ctx);
        TextView t = UiKit.title(ctx, "Editar conta");
        t.setPadding(0, 0, 0, UiKit.dp(ctx, 12));
        col.addView(t);

        final EditText nameField = field(ctx, "Nome da conta", acc.name, false);
        col.addView(nameField);

        col.addView(UiKit.label(ctx, "Cor"));
        final String[] color = new String[]{acc.colorHex};
        col.addView(colorGrid(ctx, color));
        col.addView(UiKit.label(ctx, "Ícone"));
        final String[] iconName = new String[]{acc.iconName};
        col.addView(iconGrid(ctx, iconName));

        LinearLayout actions = UiKit.row(ctx);
        Button cancel = UiKit.outlineButton(ctx, "Cancelar");
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { if (lastDialog != null) lastDialog.dismiss(); }
        });
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        cp.setMarginEnd(UiKit.dp(ctx, 10));
        cancel.setLayoutParams(cp);
        actions.addView(cancel);
        Button save = UiKit.primaryButton(ctx, "Salvar");
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String name = nameField.getText().toString().trim();
                if (name.isEmpty()) return;
                acc.name = name;
                acc.iconName = iconName[0];
                acc.colorHex = color[0];
                List<Models.Account> all = store.getAccounts();
                boolean found = false;
                for (int i = 0; i < all.size(); i++) {
                    if (all.get(i).id.equals(acc.id)) { all.set(i, acc); found = true; break; }
                }
                if (!found) all.add(acc);
                store.saveAccounts(all);
                if (store.getActiveAccount() == null) store.setActiveAccountId(acc.id);
                onChanged.run();
                if (lastDialog != null) lastDialog.dismiss();
            }
        });
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        save.setLayoutParams(sp);
        actions.addView(save);
        col.addView(actions);

        lastDialog = new AlertDialog.Builder(ctx).setView(scrollWrap(ctx, col)).create();
        showStyled(lastDialog);
    }

    // ===== FAVORITES (drag & drop) =====

    public static void showFavorites(final Activity act, final DataStore store,
                                     final Models.Account acc, final Runnable onChanged) {
        final Context ctx = act;
        final List<Models.Bookmark> items = acc != null
                ? store.getBookmarks(acc.id) : new ArrayList<Models.Bookmark>();
        final LinearLayout listHost = UiKit.col(ctx);

        LinearLayout col = dialogCol(ctx);
        Button add = UiKit.primaryButton(ctx, "+ Novo link");
        add.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Models.Bookmark bm = new Models.Bookmark();
                bm.id = Models.newId();
                bm.accountId = acc != null ? acc.id : "";
                bm.title = "";
                bm.url = "https://";
                bm.iconName = "Bookmark";
                bm.colorHex = "#80D8FF";
                bm.orderIndex = items.size();
                showEditBookmark(act, store, acc, bm, onChanged);
            }
        });
        col.addView(add);
        col.addView(UiKit.body(ctx, "Segure a alça para arrastar e reordenar."));
        col.addView(listHost);

        lastDialog = new AlertDialog.Builder(ctx)
                .setTitle("Favoritos")
                .setView(scrollWrap(ctx, col))
                .setNegativeButton("Fechar", null)
                .create();
        showStyled(lastDialog);

        final Runnable[] rebuild = new Runnable[1];
        rebuild[0] = new Runnable() {
            @Override
            public void run() {
                listHost.removeAllViews();
                for (int i = 0; i < items.size(); i++) {
                    listHost.addView(bookmarkCard(ctx, store, acc, items, i, rebuild[0], onChanged));
                }
            }
        };
        rebuild[0].run();
    }

    private static View bookmarkCard(final Context ctx, final DataStore store,
                                     final Models.Account acc,
                                     final List<Models.Bookmark> items, final int index,
                                     final Runnable rebuild, final Runnable onChanged) {
        final Models.Bookmark bm = items.get(index);
        LinearLayout card = UiKit.row(ctx);
        card.setBackground(UiKit.round(UiKit.surface(ctx), 14, ctx));
        card.setPadding(UiKit.dp(ctx, 4), UiKit.dp(ctx, 8), UiKit.dp(ctx, 6), UiKit.dp(ctx, 8));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cp.setMargins(0, UiKit.dp(ctx, 4), 0, UiKit.dp(ctx, 4));
        card.setLayoutParams(cp);

        card.addView(dragHandle(ctx, index));
        card.addView(UiKit.avatar(ctx, IconMap.packRes(bm.iconName), bm.colorHex, 40));

        LinearLayout mid = UiKit.col(ctx);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        mp.setMarginStart(UiKit.dp(ctx, 10));
        mid.setLayoutParams(mp);
        TextView t = new TextView(ctx);
        t.setText(bm.title);
        t.setTextSize(16);
        t.setTypeface(android.graphics.Typeface.create(
                android.graphics.Typeface.SERIF, android.graphics.Typeface.NORMAL));
        t.setTextColor(UiKit.text(ctx));
        mid.addView(t);
        TextView u = new TextView(ctx);
        u.setText(bm.url);
        u.setTextSize(12);
        u.setTextColor(UiKit.text3(ctx));
        u.setSingleLine(true);
        mid.addView(u);
        card.addView(mid);

        Button edit = smallIconButton(ctx, IconMap.EDIT);
        edit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { showEditBookmark((Activity) ctx, store, acc, bm, onChanged); }
        });
        card.addView(edit);
        Button del = smallIconButton(ctx, IconMap.DELETE);
        del.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                store.deleteBookmark(bm.id);
                items.remove(bm);
                persistOrder(store, items);
                rebuild.run();
                onChanged.run();
            }
        });
        card.addView(del);

        // Drop target: swap with the dragged row.
        card.setOnDragListener(new View.OnDragListener() {
            @Override
            public boolean onDrag(View view, android.view.DragEvent event) {
                switch (event.getAction()) {
                    case android.view.DragEvent.ACTION_DRAG_STARTED:
                        return event.getClipDescription() != null
                                && "idx".equals(event.getClipDescription().getLabel());
                    case android.view.DragEvent.ACTION_DROP:
                        int from = (Integer) event.getLocalState();
                        if (from != index && from >= 0 && from < items.size()) {
                            Models.Bookmark moved = items.remove(from);
                            items.add(index, moved);
                            persistOrder(store, items);
                            rebuild.run();
                        }
                        return true;
                    default:
                        return true;
                }
            }
        });
        return card;
    }

    private static void persistOrder(DataStore store, List<Models.Bookmark> items) {
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            items.get(i).orderIndex = i;
            ids.add(items.get(i).id);
        }
        store.reorderBookmarks(ids);
    }

    public static void showEditBookmark(final Activity act, final DataStore store,
                                        final Models.Account acc, final Models.Bookmark bm,
                                        final Runnable onChanged) {
        final Context ctx = act;
        LinearLayout col = dialogCol(ctx);
        TextView t = UiKit.title(ctx, bm.title.isEmpty() ? "Novo favorito" : "Editar favorito");
        t.setPadding(0, 0, 0, UiKit.dp(ctx, 12));
        col.addView(t);

        final EditText titleField = field(ctx, "Nome", bm.title, false);
        col.addView(titleField);
        final EditText urlField = field(ctx, "URL", bm.url, false);
        col.addView(urlField);

        col.addView(UiKit.label(ctx, "Cor"));
        final String[] color = new String[]{bm.colorHex};
        col.addView(colorGrid(ctx, color));
        col.addView(UiKit.label(ctx, "Ícone"));
        final String[] iconName = new String[]{bm.iconName};
        col.addView(iconGrid(ctx, iconName));

        LinearLayout actions = UiKit.row(ctx);
        Button cancel = UiKit.outlineButton(ctx, "Cancelar");
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { if (lastDialog != null) lastDialog.dismiss(); }
        });
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        cp.setMarginEnd(UiKit.dp(ctx, 10));
        cancel.setLayoutParams(cp);
        actions.addView(cancel);
        Button save = UiKit.primaryButton(ctx, "Salvar");
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String url = urlField.getText().toString().trim();
                if (url.isEmpty()) return;
                String title = titleField.getText().toString().trim();
                bm.title = title.isEmpty() ? url : title;
                bm.url = url;
                bm.iconName = iconName[0];
                bm.colorHex = color[0];
                if (acc != null && (bm.accountId == null || bm.accountId.isEmpty())) {
                    bm.accountId = acc.id;
                }
                store.saveBookmark(bm);
                onChanged.run();
                if (lastDialog != null) lastDialog.dismiss();
            }
        });
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        save.setLayoutParams(sp);
        actions.addView(save);
        col.addView(actions);

        lastDialog = new AlertDialog.Builder(ctx).setView(scrollWrap(ctx, col)).create();
        showStyled(lastDialog);
    }

    // ===== USERSCRIPTS (drag & drop) =====

    public static void showScripts(final Activity act, final DataStore store,
                                   final Runnable onChanged) {
        final Context ctx = act;
        final List<Models.Userscript> items = store.getScripts();
        final LinearLayout listHost = UiKit.col(ctx);

        LinearLayout col = dialogCol(ctx);
        Button add = UiKit.primaryButton(ctx, "+ Novo script");
        add.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Models.Userscript s = new Models.Userscript();
                s.id = Models.newId();
                s.name = "Meu Script";
                s.code = "// JavaScript injetado automaticamente\n"
                        + "console.log('NetMagnet script executado');";
                s.enabled = true;
                showEditScript(act, store, s, onChanged);
            }
        });
        col.addView(add);
        col.addView(UiKit.body(ctx, "Segure a alça para arrastar e reordenar."));
        col.addView(listHost);

        lastDialog = new AlertDialog.Builder(ctx)
                .setTitle("Userscripts")
                .setView(scrollWrap(ctx, col))
                .setNegativeButton("Fechar", null)
                .create();
        showStyled(lastDialog);

        final Runnable[] rebuild = new Runnable[1];
        rebuild[0] = new Runnable() {
            @Override
            public void run() {
                listHost.removeAllViews();
                for (int i = 0; i < items.size(); i++) {
                    listHost.addView(scriptCard(ctx, store, items, i, rebuild[0], onChanged));
                }
            }
        };
        rebuild[0].run();
    }

    private static View scriptCard(final Context ctx, final DataStore store,
                                   final List<Models.Userscript> items, final int index,
                                   final Runnable rebuild, final Runnable onChanged) {
        final Models.Userscript s = items.get(index);
        LinearLayout card = UiKit.row(ctx);
        card.setBackground(UiKit.round(UiKit.surface(ctx), 14, ctx));
        card.setPadding(UiKit.dp(ctx, 4), UiKit.dp(ctx, 8), UiKit.dp(ctx, 6), UiKit.dp(ctx, 8));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cp.setMargins(0, UiKit.dp(ctx, 4), 0, UiKit.dp(ctx, 4));
        card.setLayoutParams(cp);

        card.addView(dragHandle(ctx, index));

        LinearLayout mid = UiKit.col(ctx);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        mp.setMarginStart(UiKit.dp(ctx, 10));
        mid.setLayoutParams(mp);
        TextView t = new TextView(ctx);
        t.setText(s.name);
        t.setTextSize(16);
        t.setTypeface(android.graphics.Typeface.create(
                android.graphics.Typeface.SERIF, android.graphics.Typeface.NORMAL));
        t.setTextColor(UiKit.text(ctx));
        mid.addView(t);
        String first = s.code.contains("\n") ? s.code.substring(0, s.code.indexOf('\n')) : s.code;
        TextView u = new TextView(ctx);
        u.setText(first);
        u.setTextSize(12);
        u.setTypeface(android.graphics.Typeface.MONOSPACE);
        u.setTextColor(UiKit.text3(ctx));
        u.setSingleLine(true);
        mid.addView(u);
        card.addView(mid);

        Button on = UiKit.iconButton(ctx, IconMap.CHECK);
        on.setBackground(UiKit.circle(s.enabled ? UiKit.accent(ctx) : 0x00000000));
        on.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                s.enabled = !s.enabled;
                store.saveScripts(items);
                rebuild.run();
                onChanged.run();
            }
        });
        card.addView(on);
        Button edit = smallIconButton(ctx, IconMap.EDIT);
        edit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showEditScript((Activity) ctx, store, s, onChanged);
            }
        });
        card.addView(edit);
        Button del = smallIconButton(ctx, IconMap.DELETE);
        del.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                items.remove(s);
                store.saveScripts(items);
                rebuild.run();
                onChanged.run();
            }
        });
        card.addView(del);

        card.setOnDragListener(new View.OnDragListener() {
            @Override
            public boolean onDrag(View view, android.view.DragEvent event) {
                switch (event.getAction()) {
                    case android.view.DragEvent.ACTION_DRAG_STARTED:
                        return event.getClipDescription() != null
                                && "idx".equals(event.getClipDescription().getLabel());
                    case android.view.DragEvent.ACTION_DROP:
                        int from = (Integer) event.getLocalState();
                        if (from != index && from >= 0 && from < items.size()) {
                            items.add(index, items.remove(from));
                            store.reorderScripts(idsOf(items));
                            rebuild.run();
                        }
                        return true;
                    default:
                        return true;
                }
            }
        });
        return card;
    }

    private static List<String> idsOf(List<Models.Userscript> items) {
        List<String> ids = new ArrayList<>();
        for (Models.Userscript s : items) ids.add(s.id);
        return ids;
    }

    private static List<String> idsOfCss(List<Models.CssRule> items) {
        List<String> ids = new ArrayList<>();
        for (Models.CssRule c : items) ids.add(c.id);
        return ids;
    }

    public static void showEditScript(final Activity act, final DataStore store,
                                      final Models.Userscript s, final Runnable onChanged) {
        final Context ctx = act;
        LinearLayout col = dialogCol(ctx);
        TextView t = UiKit.title(ctx, "Editar script");
        t.setPadding(0, 0, 0, UiKit.dp(ctx, 12));
        col.addView(t);
        final EditText nameField = field(ctx, "Nome do script", s.name, false);
        col.addView(nameField);
        final EditText codeField = field(ctx, "Código JavaScript", s.code, true);
        col.addView(codeField);
        LinearLayout actions = UiKit.row(ctx);
        Button cancel = UiKit.outlineButton(ctx, "Cancelar");
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { if (lastDialog != null) lastDialog.dismiss(); }
        });
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        cp.setMarginEnd(UiKit.dp(ctx, 10));
        cancel.setLayoutParams(cp);
        actions.addView(cancel);
        Button save = UiKit.primaryButton(ctx, "Salvar");
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String name = nameField.getText().toString().trim();
                if (name.isEmpty()) return;
                s.name = name;
                s.code = codeField.getText().toString();
                List<Models.Userscript> all = store.getScripts();
                boolean found = false;
                for (int i = 0; i < all.size(); i++) {
                    if (all.get(i).id.equals(s.id)) { all.set(i, s); found = true; break; }
                }
                if (!found) all.add(s);
                store.saveScripts(all);
                onChanged.run();
                if (lastDialog != null) lastDialog.dismiss();
            }
        });
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        save.setLayoutParams(sp);
        actions.addView(save);
        col.addView(actions);
        lastDialog = new AlertDialog.Builder(ctx).setView(scrollWrap(ctx, col)).create();
        showStyled(lastDialog);
    }

    // ===== CSS (drag & drop) =====

    public static void showCss(final Activity act, final DataStore store,
                               final Runnable onChanged) {
        final Context ctx = act;
        final List<Models.CssRule> items = store.getCss();
        final LinearLayout listHost = UiKit.col(ctx);

        LinearLayout col = dialogCol(ctx);
        Button add = UiKit.primaryButton(ctx, "+ Novo estilo");
        add.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Models.CssRule c = new Models.CssRule();
                c.id = Models.newId();
                c.name = "Meu Estilo CSS";
                c.code = "/* CSS injetado globalmente */\nbody {\n  font-size: 16px;\n}";
                c.enabled = true;
                showEditCss(act, store, c, onChanged);
            }
        });
        col.addView(add);
        col.addView(UiKit.body(ctx, "Segure a alça para arrastar e reordenar."));
        col.addView(listHost);

        lastDialog = new AlertDialog.Builder(ctx)
                .setTitle("CSS")
                .setView(scrollWrap(ctx, col))
                .setNegativeButton("Fechar", null)
                .create();
        showStyled(lastDialog);

        final Runnable[] rebuild = new Runnable[1];
        rebuild[0] = new Runnable() {
            @Override
            public void run() {
                listHost.removeAllViews();
                for (int i = 0; i < items.size(); i++) {
                    listHost.addView(cssCard(ctx, store, items, i, rebuild[0], onChanged));
                }
            }
        };
        rebuild[0].run();
    }

    private static View cssCard(final Context ctx, final DataStore store,
                                final List<Models.CssRule> items, final int index,
                                final Runnable rebuild, final Runnable onChanged) {
        final Models.CssRule c = items.get(index);
        LinearLayout card = UiKit.row(ctx);
        card.setBackground(UiKit.round(UiKit.surface(ctx), 14, ctx));
        card.setPadding(UiKit.dp(ctx, 4), UiKit.dp(ctx, 8), UiKit.dp(ctx, 6), UiKit.dp(ctx, 8));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cp.setMargins(0, UiKit.dp(ctx, 4), 0, UiKit.dp(ctx, 4));
        card.setLayoutParams(cp);

        card.addView(dragHandle(ctx, index));

        LinearLayout mid = UiKit.col(ctx);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        mp.setMarginStart(UiKit.dp(ctx, 10));
        mid.setLayoutParams(mp);
        TextView t = new TextView(ctx);
        t.setText(c.name);
        t.setTextSize(16);
        t.setTypeface(android.graphics.Typeface.create(
                android.graphics.Typeface.SERIF, android.graphics.Typeface.NORMAL));
        t.setTextColor(UiKit.text(ctx));
        mid.addView(t);
        String first = c.code.contains("\n") ? c.code.substring(0, c.code.indexOf('\n')) : c.code;
        TextView u = new TextView(ctx);
        u.setText(first);
        u.setTextSize(12);
        u.setTypeface(android.graphics.Typeface.MONOSPACE);
        u.setTextColor(UiKit.text3(ctx));
        u.setSingleLine(true);
        mid.addView(u);
        card.addView(mid);

        Button on = UiKit.iconButton(ctx, IconMap.CHECK);
        on.setBackground(UiKit.circle(c.enabled ? UiKit.accent(ctx) : 0x00000000));
        on.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                c.enabled = !c.enabled;
                store.saveCss(items);
                rebuild.run();
                onChanged.run();
            }
        });
        card.addView(on);
        Button edit = smallIconButton(ctx, IconMap.EDIT);
        edit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showEditCss((Activity) ctx, store, c, onChanged);
            }
        });
        card.addView(edit);
        Button del = smallIconButton(ctx, IconMap.DELETE);
        del.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                items.remove(c);
                store.saveCss(items);
                rebuild.run();
                onChanged.run();
            }
        });
        card.addView(del);

        card.setOnDragListener(new View.OnDragListener() {
            @Override
            public boolean onDrag(View view, android.view.DragEvent event) {
                switch (event.getAction()) {
                    case android.view.DragEvent.ACTION_DRAG_STARTED:
                        return event.getClipDescription() != null
                                && "idx".equals(event.getClipDescription().getLabel());
                    case android.view.DragEvent.ACTION_DROP:
                        int from = (Integer) event.getLocalState();
                        if (from != index && from >= 0 && from < items.size()) {
                            items.add(index, items.remove(from));
                            store.reorderCss(idsOfCss(items));
                            rebuild.run();
                        }
                        return true;
                    default:
                        return true;
                }
            }
        });
        return card;
    }

    public static void showEditCss(final Activity act, final DataStore store,
                                   final Models.CssRule c, final Runnable onChanged) {
        final Context ctx = act;
        LinearLayout col = dialogCol(ctx);
        TextView t = UiKit.title(ctx, "Editar estilo");
        t.setPadding(0, 0, 0, UiKit.dp(ctx, 12));
        col.addView(t);
        final EditText nameField = field(ctx, "Nome do estilo", c.name, false);
        col.addView(nameField);
        final EditText codeField = field(ctx, "Regras CSS", c.code, true);
        col.addView(codeField);
        LinearLayout actions = UiKit.row(ctx);
        Button cancel = UiKit.outlineButton(ctx, "Cancelar");
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { if (lastDialog != null) lastDialog.dismiss(); }
        });
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        cp.setMarginEnd(UiKit.dp(ctx, 10));
        cancel.setLayoutParams(cp);
        actions.addView(cancel);
        Button save = UiKit.primaryButton(ctx, "Salvar");
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String name = nameField.getText().toString().trim();
                if (name.isEmpty()) return;
                c.name = name;
                c.code = codeField.getText().toString();
                List<Models.CssRule> all = store.getCss();
                boolean found = false;
                for (int i = 0; i < all.size(); i++) {
                    if (all.get(i).id.equals(c.id)) { all.set(i, c); found = true; break; }
                }
                if (!found) all.add(c);
                store.saveCss(all);
                onChanged.run();
                if (lastDialog != null) lastDialog.dismiss();
            }
        });
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        save.setLayoutParams(sp);
        actions.addView(save);
        col.addView(actions);
        lastDialog = new AlertDialog.Builder(ctx).setView(scrollWrap(ctx, col)).create();
        showStyled(lastDialog);
    }

    // ===== READER OVERLAY =====

    public static AlertDialog showReader(final Activity act, String title, String rawHtml) {
        final Context ctx = act;
        String plain;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                plain = android.text.Html.fromHtml(rawHtml,
                        android.text.Html.FROM_HTML_MODE_LEGACY).toString().trim();
            } else {
                plain = android.text.Html.fromHtml(rawHtml).toString().trim();
            }
        } catch (Exception e) {
            plain = rawHtml;
        }
        if (plain == null || plain.isEmpty()) plain = "Nenhum conteúdo encontrado.";

        LinearLayout col = UiKit.col(ctx);
        col.setPadding(UiKit.dp(ctx, 24), UiKit.dp(ctx, 20),
                UiKit.dp(ctx, 24), UiKit.dp(ctx, 20));

        LinearLayout bar = UiKit.row(ctx);
        TextView head = UiKit.title(ctx, "Modo leitor");
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        head.setLayoutParams(hp);
        bar.addView(head);
        final int[] size = new int[]{18};
        final android.widget.TextView[] bodyRef = new android.widget.TextView[1];
        Button minus = smallIconButton(ctx, IconMap.TEXT_SMALL);
        bar.addView(minus);
        Button plus = smallIconButton(ctx, IconMap.TEXT_LARGE);
        bar.addView(plus);
        final Button close = smallIconButton(ctx, IconMap.CLOSE);
        bar.addView(close);
        col.addView(bar);
        col.addView(UiKit.divider(ctx));

        if (title != null && !title.isEmpty()) {
            TextView t = new TextView(ctx);
            t.setText(title);
            t.setTextSize(22);
            t.setTypeface(android.graphics.Typeface.create(
                    android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD));
            t.setTextColor(UiKit.text(ctx));
            col.addView(t);
            col.addView(UiKit.divider(ctx));
        }

        android.widget.TextView body = new android.widget.TextView(ctx);
        body.setText(plain);
        body.setTextSize(size[0]);
        body.setTypeface(android.graphics.Typeface.SERIF);
        body.setTextColor(UiKit.text(ctx));
        body.setLineSpacing(0, 1.6f);
        bodyRef[0] = body;
        ScrollView scroll = new ScrollView(ctx);
        scroll.addView(body);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        scroll.setLayoutParams(slp);
        col.addView(scroll);

        final AlertDialog d = new AlertDialog.Builder(ctx).setView(col).create();
        minus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (size[0] > 14) {
                    size[0] -= 2;
                    bodyRef[0].setTextSize(size[0]);
                }
            }
        });
        plus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (size[0] < 28) {
                    size[0] += 2;
                    bodyRef[0].setTextSize(size[0]);
                }
            }
        });
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { d.dismiss(); }
        });
        d.show();
        styleDialog(d);
        return d;
    }
}