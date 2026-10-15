package com.netmagnet.template;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.text.Html;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * AlertDialog-based managers mirroring the hub's dialogs, adapted to the
 * standalone wrapper. Includes:
 *  - Accounts manager + profile edit (name + color + glyph)
 *  - Favorites manager with real drag & drop reorder + edit (name + URL + color + glyph)
 *  - Userscripts / CSS managers with drag & drop
 *  - Full settings screen content (unified, no tabs)
 *  - Reader overlay
 * Framework views only, grayscale aesthetic.
 */
public final class ManageDialogs {

    private ManageDialogs() {
    }

    public interface UriHandler {
        void onUri(Uri uri);
    }

    public interface SettingsHost {
        void clearWebData();

        void pickJsonFile(UriHandler handler);

        void pickTextFile(UriHandler handler);

        void exportJson(Uri uri);
    }

    private static LinearLayout dialogCol(Context ctx) {
        LinearLayout col = UiKit.col(ctx);
        col.setPadding(UiKit.dp(ctx, 8), UiKit.dp(ctx, 8), UiKit.dp(ctx, 8), UiKit.dp(ctx, 8));
        return col;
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
            e.setTypeface(Typeface.MONOSPACE);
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

    /** Pastel color dot grid (selection modals keep the hub's pastel palette). */
    private static View colorGrid(final Context ctx, final String[] current,
                                  final Runnable onChanged) {
        GridLayout g = new GridLayout(ctx);
        g.setColumnCount(6);
        for (final String hex : UiKit.PASTELS) {
            final TextView dot = new TextView(ctx);
            dot.setText(hex.equalsIgnoreCase(current[0]) ? "✓" : "");
            dot.setGravity(Gravity.CENTER);
            dot.setTextColor(0xFFFFFFFF);
            dot.setTextSize(15);
            android.graphics.drawable.GradientDrawable d = UiKit.circle(
                    UiKit.parse(hex, 0xFF80D8FF));
            if (hex.equalsIgnoreCase(current[0])) {
                d.setStroke(UiKit.dp(ctx, 3), UiKit.text(ctx));
            }
            dot.setBackground(d);
            int s = UiKit.dp(ctx, 42);
            GridLayout.LayoutParams p = new GridLayout.LayoutParams();
            p.width = s; p.height = s;
            p.setMargins(UiKit.dp(ctx, 5), UiKit.dp(ctx, 5), UiKit.dp(ctx, 5), UiKit.dp(ctx, 5));
            dot.setLayoutParams(p);
            dot.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    current[0] = hex;
                    if (onChanged != null) onChanged.run();
                    for (int i = 0; i < g.getChildCount(); i++) {
                        View c = g.getChildAt(i);
                        if (c instanceof TextView && c != dot) ((TextView) c).setText("");
                    }
                    dot.setText("✓");
                }
            });
            g.addView(dot);
        }
        return g;
    }

    /** Minimalist glyph grid (selection modals). */
    private static View glyphGrid(final Context ctx, final String[] current) {
        GridLayout g = new GridLayout(ctx);
        g.setColumnCount(6);
        for (final String gl : UiKit.GLYPHS) {
            final Button b = new Button(ctx);
            b.setText(gl);
            b.setTextSize(18);
            b.setAllCaps(false);
            boolean sel = gl.equals(current[0]);
            b.setTextColor(sel ? UiKit.onAccent(ctx) : UiKit.text(ctx));
            b.setBackground(sel ? UiKit.round(UiKit.accent(ctx), 12, ctx)
                    : UiKit.round(UiKit.surface(ctx), 12, ctx));
            int s = UiKit.dp(ctx, 46);
            GridLayout.LayoutParams p = new GridLayout.LayoutParams();
            p.width = s; p.height = s;
            p.setMargins(UiKit.dp(ctx, 3), UiKit.dp(ctx, 3), UiKit.dp(ctx, 3), UiKit.dp(ctx, 3));
            b.setLayoutParams(p);
            b.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    current[0] = gl;
                    for (int i = 0; i < g.getChildCount(); i++) {
                        View c = g.getChildAt(i);
                        if (c instanceof Button && c != b) {
                            ((Button) c).setTextColor(UiKit.text(ctx));
                            ((Button) c).setBackground(UiKit.round(UiKit.surface(ctx), 12, ctx));
                        }
                    }
                    b.setTextColor(UiKit.onAccent(ctx));
                    b.setBackground(UiKit.round(UiKit.accent(ctx), 12, ctx));
                }
            });
            g.addView(b);
        }
        return g;
    }

    private static Button smallBtn(Context ctx, String text) {
        Button b = new Button(ctx);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(16);
        b.setTextColor(UiKit.text2(ctx));
        b.setBackground(UiKit.circle(0x00000000));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        return b;
    }

    private static void toast(Context ctx, String msg) {
        Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show();
    }

    private static ScrollView scrollWrap(Context ctx, View content) {
        ScrollView s = new ScrollView(ctx);
        s.addView(content);
        return s;
    }

    private static void styleDialog(Activity act) {
        // Rounded dialog window + serif feel.
        try {
            int bg = UiKit.bg(act);
            act.getWindow().setBackgroundDrawable(UiKit.round(bg, 28, act));
        } catch (Exception ignored) {
        }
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
                acc.iconName = UiKit.GLYPHS[1];
                acc.colorHex = "#80D8FF";
                showEditAccount(act, store, acc, onChanged);
            }
        });
        col.addView(add);

        for (final Models.Account acc : accounts) {
            LinearLayout card = UiKit.col(ctx);
            card.setBackground(UiKit.round(UiKit.surface(ctx), 16, ctx));
            card.setPadding(UiKit.dp(ctx, 14), UiKit.dp(ctx, 12), UiKit.dp(ctx, 14), UiKit.dp(ctx, 12));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            cp.setMargins(0, UiKit.dp(ctx, 8), 0, UiKit.dp(ctx, 8));
            card.setLayoutParams(cp);

            LinearLayout row = UiKit.row(ctx);
            String glyph = acc.name.isEmpty() ? "•" : acc.name.substring(0, 1).toUpperCase();
            if (acc.iconName != null && (acc.iconName.length() == 1
                    || contains(UiKit.GLYPHS, acc.iconName))) glyph = acc.iconName;
            row.addView(UiKit.avatar(ctx, glyph, acc.colorHex, 44));

            LinearLayout mid = UiKit.col(ctx);
            LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            mp.setMarginStart(UiKit.dp(ctx, 14));
            mid.setLayoutParams(mp);
            TextView name = new TextView(ctx);
            name.setText(acc.name + (acc.id.equals(activeId) ? "   ●" : ""));
            name.setTextSize(17);
            name.setTypeface(Typeface.create(Typeface.SERIF, Typeface.NORMAL));
            name.setTextColor(UiKit.text(ctx));
            mid.addView(name);
            row.addView(mid);

            Button edit = smallBtn(ctx, "✎");
            edit.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showEditAccount(act, store, acc, onChanged);
                }
            });
            row.addView(edit);
            if (accounts.size() > 1) {
                Button del = smallBtn(ctx, "✕");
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

        final AlertDialog d = new AlertDialog.Builder(ctx)
                .setView(scrollWrap(ctx, col))
                .setNegativeButton("Fechar", null)
                .create();
        styleDialog(act);
        d.show();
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
        col.addView(colorGrid(ctx, color, null));
        col.addView(UiKit.label(ctx, "Símbolo"));
        final String[] glyph = new String[]{acc.iconName};
        col.addView(glyphGrid(ctx, glyph));

        LinearLayout actions = UiKit.row(ctx);
        Button cancel = UiKit.outlineButton(ctx, "Cancelar");
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (lastDialog != null) lastDialog.dismiss();
            }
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
                acc.iconName = glyph[0];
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
        styleDialog(act);
        lastDialog.show();
    }

    private static AlertDialog lastDialog;

    // ===== FAVORITES (with drag & drop reorder) =====

    public static void showFavorites(final Activity act, final DataStore store,
                                     final Models.Account acc, final Runnable onChanged) {
        final Context ctx = act;
        final List<Models.Bookmark> items = acc != null
                ? store.getBookmarks(acc.id) : new ArrayList<Models.Bookmark>();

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
                bm.iconName = UiKit.GLYPHS[0];
                bm.colorHex = "#80D8FF";
                bm.orderIndex = items.size();
                showEditBookmark(act, store, acc, bm, onChanged);
            }
        });
        col.addView(add);

        if (items.isEmpty()) {
            TextView empty = UiKit.body(ctx, "Nenhum favorito nesta conta.");
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, UiKit.dp(ctx, 32), 0, UiKit.dp(ctx, 32));
            col.addView(empty);
        } else {
            col.addView(UiKit.body(ctx, "Segure e arraste a alça ⠿ para reordenar."));
            for (int i = 0; i < items.size(); i++) {
                final Models.Bookmark bm = items.get(i);
                final int index = i;
                LinearLayout card = UiKit.row(ctx);
                card.setBackground(UiKit.round(UiKit.surface(ctx), 14, ctx));
                card.setPadding(UiKit.dp(ctx, 8), UiKit.dp(ctx, 10), UiKit.dp(ctx, 8), UiKit.dp(ctx, 10));
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                cp.setMargins(0, UiKit.dp(ctx, 4), 0, UiKit.dp(ctx, 4));
                card.setLayoutParams(cp);

                // Drag handle (dotted ⠿) — long-press to drag.
                TextView handle = new TextView(ctx);
                handle.setText("⠿");
                handle.setTextSize(22);
                handle.setTextColor(UiKit.text3(ctx));
                handle.setGravity(Gravity.CENTER);
                handle.setBackground(UiKit.round(0x00000000, 10, ctx));
                handle.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override
                    public boolean onLongClick(View v) {
                        v.startDragAndDrop(
                                android.content.ClipData.newPlainText("bm", bm.id),
                                new View.DragShadowBuilder(v), bm, 0);
                        return true;
                    }
                });
                card.addView(handle, new LinearLayout.LayoutParams(UiKit.dp(ctx, 34), UiKit.dp(ctx, 40)));

                String glyph = bm.title.isEmpty() ? "★" : bm.title.substring(0, 1).toUpperCase();
                if (bm.iconName != null && (bm.iconName.length() == 1
                        || contains(UiKit.GLYPHS, bm.iconName))) glyph = bm.iconName;
                card.addView(UiKit.avatar(ctx, glyph, bm.colorHex, 40));

                LinearLayout mid = UiKit.col(ctx);
                LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                mp.setMarginStart(UiKit.dp(ctx, 12));
                mid.setLayoutParams(mp);
                TextView t = new TextView(ctx);
                t.setText(bm.title);
                t.setTextSize(16);
                t.setTypeface(Typeface.create(Typeface.SERIF, Typeface.NORMAL));
                t.setTextColor(UiKit.text(ctx));
                mid.addView(t);
                TextView u = new TextView(ctx);
                u.setText(bm.url);
                u.setTextSize(12);
                u.setTextColor(UiKit.text3(ctx));
                u.setSingleLine(true);
                mid.addView(u);
                card.addView(mid);

                Button edit = smallBtn(ctx, "✎");
                edit.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showEditBookmark(act, store, acc, bm, onChanged);
                    }
                });
                card.addView(edit);
                Button del = smallBtn(ctx, "✕");
                del.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        store.deleteBookmark(bm.id);
                        onChanged.run();
                    }
                });
                card.addView(del);
                card.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        // load bookmark
                        if (lastDialog != null) lastDialog.dismiss();
                        onChanged.run();
                    }
                });
                col.addView(card);
            }
        }

        lastDialog = new AlertDialog.Builder(ctx)
                .setTitle("Favoritos")
                .setView(scrollWrap(ctx, col))
                .setNegativeButton("Fechar", null)
                .create();
        styleDialog(act);
        lastDialog.show();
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
        col.addView(colorGrid(ctx, color, null));
        col.addView(UiKit.label(ctx, "Símbolo"));
        final String[] glyph = new String[]{bm.iconName};
        col.addView(glyphGrid(ctx, glyph));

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
                bm.iconName = glyph[0];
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
        styleDialog(act);
        lastDialog.show();
    }

    private static boolean contains(String[] arr, String s) {
        for (String x : arr) if (x.equals(s)) return true;
        return false;
    }

    // ===== USERSCRIPTS =====

    public static void showScripts(final Activity act, final DataStore store,
                                   final Runnable onChanged) {
        final Context ctx = act;
        final List<Models.Userscript> items = store.getScripts();
        LinearLayout col = dialogCol(ctx);
        Button add = UiKit.primaryButton(ctx, "+ Novo script");
        add.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Models.Userscript s = new Models.Userscript();
                s.id = Models.newId();
                s.name = "Meu Script";
                s.code = "// JavaScript injetado automaticamente\nconsole.log('NetMagnet script executado');";
                s.enabled = true;
                showEditScript(act, store, s, onChanged);
            }
        });
        col.addView(add);
        if (items.isEmpty()) {
            TextView e = UiKit.body(ctx, "Nenhum script configurado.");
            e.setGravity(Gravity.CENTER);
            e.setPadding(0, UiKit.dp(ctx, 32), 0, UiKit.dp(ctx, 32));
            col.addView(e);
        } else {
            col.addView(UiKit.body(ctx, "Segure a alça ⠿ para reordenar."));
            for (final Models.Userscript s : items) {
                LinearLayout card = UiKit.row(ctx);
                card.setBackground(UiKit.round(UiKit.surface(ctx), 14, ctx));
                card.setPadding(UiKit.dp(ctx, 8), UiKit.dp(ctx, 10), UiKit.dp(ctx, 8), UiKit.dp(ctx, 10));
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                cp.setMargins(0, UiKit.dp(ctx, 4), 0, UiKit.dp(ctx, 4));
                card.setLayoutParams(cp);
                TextView handle = new TextView(ctx);
                handle.setText("⠿");
                handle.setTextSize(22);
                handle.setTextColor(UiKit.text3(ctx));
                handle.setGravity(Gravity.CENTER);
                handle.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override
                    public boolean onLongClick(View v) {
                        v.startDragAndDrop(android.content.ClipData.newPlainText("script", s.id),
                                new View.DragShadowBuilder(v), s, 0);
                        return true;
                    }
                });
                card.addView(handle, new LinearLayout.LayoutParams(UiKit.dp(ctx, 34), UiKit.dp(ctx, 40)));
                LinearLayout mid = UiKit.col(ctx);
                LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                mp.setMarginStart(UiKit.dp(ctx, 12));
                mid.setLayoutParams(mp);
                TextView t = new TextView(ctx);
                t.setText(s.name);
                t.setTextSize(16);
                t.setTypeface(Typeface.create(Typeface.SERIF, Typeface.NORMAL));
                t.setTextColor(UiKit.text(ctx));
                mid.addView(t);
                String first = s.code.contains("\n") ? s.code.substring(0, s.code.indexOf('\n')) : s.code;
                TextView u = new TextView(ctx);
                u.setText(first);
                u.setTextSize(12);
                u.setTypeface(Typeface.MONOSPACE);
                u.setTextColor(UiKit.text3(ctx));
                u.setSingleLine(true);
                mid.addView(u);
                card.addView(mid);
                Switch sw = new Switch(ctx);
                sw.setChecked(s.enabled);
                sw.setOnCheckedChangeListener(null);
                sw.setClickable(false); sw.setFocusable(false);
                card.addView(sw);
                Button edit = smallBtn(ctx, "✎");
                edit.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) { showEditScript(act, store, s, onChanged); }
                });
                card.addView(edit);
                Button del = smallBtn(ctx, "✕");
                del.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        List<Models.Userscript> all = store.getScripts();
                        for (int i = all.size() - 1; i >= 0; i--) {
                            if (all.get(i).id.equals(s.id)) all.remove(i);
                        }
                        store.saveScripts(all);
                        onChanged.run();
                    }
                });
                card.addView(del);
                col.addView(card);
            }
        }
        lastDialog = new AlertDialog.Builder(ctx).setTitle("Userscripts")
                .setView(scrollWrap(ctx, col)).setNegativeButton("Fechar", null).create();
        styleDialog(act);
        lastDialog.show();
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
        styleDialog(act);
        lastDialog.show();
    }

    // ===== CUSTOM CSS =====

    public static void showCss(final Activity act, final DataStore store,
                               final Runnable onChanged) {
        final Context ctx = act;
        final List<Models.CssRule> items = store.getCss();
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
        if (items.isEmpty()) {
            TextView e = UiKit.body(ctx, "Nenhum estilo CSS configurado.");
            e.setGravity(Gravity.CENTER);
            e.setPadding(0, UiKit.dp(ctx, 32), 0, UiKit.dp(ctx, 32));
            col.addView(e);
        } else {
            col.addView(UiKit.body(ctx, "Segure a alça ⠿ para reordenar."));
            for (final Models.CssRule c : items) {
                LinearLayout card = UiKit.row(ctx);
                card.setBackground(UiKit.round(UiKit.surface(ctx), 14, ctx));
                card.setPadding(UiKit.dp(ctx, 8), UiKit.dp(ctx, 10), UiKit.dp(ctx, 8), UiKit.dp(ctx, 10));
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                cp.setMargins(0, UiKit.dp(ctx, 4), 0, UiKit.dp(ctx, 4));
                card.setLayoutParams(cp);
                TextView handle = new TextView(ctx);
                handle.setText("⠿");
                handle.setTextSize(22);
                handle.setTextColor(UiKit.text3(ctx));
                handle.setGravity(Gravity.CENTER);
                handle.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override
                    public boolean onLongClick(View v) {
                        v.startDragAndDrop(android.content.ClipData.newPlainText("css", c.id),
                                new View.DragShadowBuilder(v), c, 0);
                        return true;
                    }
                });
                card.addView(handle, new LinearLayout.LayoutParams(UiKit.dp(ctx, 34), UiKit.dp(ctx, 40)));
                LinearLayout mid = UiKit.col(ctx);
                LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                mp.setMarginStart(UiKit.dp(ctx, 12));
                mid.setLayoutParams(mp);
                TextView t = new TextView(ctx);
                t.setText(c.name);
                t.setTextSize(16);
                t.setTypeface(Typeface.create(Typeface.SERIF, Typeface.NORMAL));
                t.setTextColor(UiKit.text(ctx));
                mid.addView(t);
                String first = c.code.contains("\n") ? c.code.substring(0, c.code.indexOf('\n')) : c.code;
                TextView u = new TextView(ctx);
                u.setText(first);
                u.setTextSize(12);
                u.setTypeface(Typeface.MONOSPACE);
                u.setTextColor(UiKit.text3(ctx));
                u.setSingleLine(true);
                mid.addView(u);
                card.addView(mid);
                Switch sw = new Switch(ctx);
                sw.setChecked(c.enabled);
                sw.setOnCheckedChangeListener(null);
                sw.setClickable(false); sw.setFocusable(false);
                card.addView(sw);
                Button edit = smallBtn(ctx, "✎");
                edit.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) { showEditCss(act, store, c, onChanged); }
                });
                card.addView(edit);
                Button del = smallBtn(ctx, "✕");
                del.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        List<Models.CssRule> all = store.getCss();
                        for (int i = all.size() - 1; i >= 0; i--) {
                            if (all.get(i).id.equals(c.id)) all.remove(i);
                        }
                        store.saveCss(all);
                        onChanged.run();
                    }
                });
                card.addView(del);
                col.addView(card);
            }
        }
        lastDialog = new AlertDialog.Builder(ctx).setTitle("CSS")
                .setView(scrollWrap(ctx, col)).setNegativeButton("Fechar", null).create();
        styleDialog(act);
        lastDialog.show();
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
        styleDialog(act);
        lastDialog.show();
    }

    // ===== READER OVERLAY =====

    public static AlertDialog showReader(final Activity act, String title, String rawHtml) {
        final Context ctx = act;
        String plain;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                plain = android.text.Html.fromHtml(rawHtml, android.text.Html.FROM_HTML_MODE_LEGACY).toString().trim();
            } else {
                plain = android.text.Html.fromHtml(rawHtml).toString().trim();
            }
        } catch (Exception e) {
            plain = rawHtml;
        }
        if (plain.isEmpty()) plain = "Nenhum conteúdo encontrado para extração.";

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
        final TextView[] bodyRef = new TextView[1];
        Button minus = smallBtn(ctx, "A-");
        minus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (size[0] > 14) { size[0] -= 2; if (bodyRef[0] != null) bodyRef[0].setTextSize(size[0]); }
            }
        });
        bar.addView(minus);
        Button plus = smallBtn(ctx, "A+");
        plus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (size[0] < 28) { size[0] += 2; if (bodyRef[0] != null) bodyRef[0].setTextSize(size[0]); }
            }
        });
        bar.addView(plus);
        final AlertDialog d = new AlertDialog.Builder(ctx).setView(col).create();
        Button close = smallBtn(ctx, "✕");
        bar.addView(close);
        col.addView(bar);
        col.addView(UiKit.divider(ctx));

        if (title != null && !title.isEmpty()) {
            TextView t = new TextView(ctx);
            t.setText(title);
            t.setTextSize(22);
            t.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
            t.setTextColor(UiKit.text(ctx));
            col.addView(t);
            col.addView(UiKit.divider(ctx));
        }

        TextView body = new TextView(ctx);
        body.setText(plain);
        body.setTextSize(size[0]);
        body.setTypeface(Typeface.SERIF);
        body.setTextColor(UiKit.text(ctx));
        body.setLineSpacing(0, 1.6f);
        bodyRef[0] = body;
        ScrollView scroll = new ScrollView(ctx);
        scroll.addView(body);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        scroll.setLayoutParams(slp);
        col.addView(scroll);

        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { d.dismiss(); }
        });
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(UiKit.round(UiKit.bg(ctx), 24, ctx));
        }
        d.show();
        return d;
    }
}