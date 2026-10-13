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
import java.util.List;

/**
 * AlertDialog-based managers mirroring the hub's ManageAccountsDialog,
 * ManageFavoritesDialog, UserscriptsDialog, CustomCssDialog, the compact
 * half of SettingsDialog (about + backup/restore + clear data) and the
 * ReaderModeView overlay. Framework views only.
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
    }

    // ===== shared builders =====

    private static AlertDialog baseDialog(Context ctx, String title, View content) {
        ScrollView scroll = new ScrollView(ctx);
        scroll.addView(content);
        AlertDialog d = new AlertDialog.Builder(ctx)
                .setTitle(title)
                .setView(scroll)
                .setNegativeButton("Fechar", null)
                .create();
        return d;
    }

    private static LinearLayout dialogCol(Context ctx) {
        LinearLayout col = UiKit.col(ctx);
        col.setPadding(UiKit.dp(ctx, 4), UiKit.dp(ctx, 4), UiKit.dp(ctx, 4), UiKit.dp(ctx, 4));
        return col;
    }

    private static EditText field(Context ctx, String hint, String value, boolean multi) {
        EditText e = new EditText(ctx);
        e.setHint(hint);
        e.setText(value != null ? value : "");
        e.setTextColor(UiKit.text(ctx));
        e.setHintTextColor(UiKit.text2(ctx));
        if (multi) {
            e.setSingleLine(false);
            e.setMinLines(4);
            e.setGravity(Gravity.TOP);
            e.setTypeface(Typeface.MONOSPACE);
        } else {
            e.setSingleLine(true);
        }
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                multi ? UiKit.dp(ctx, 160) : LinearLayout.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, UiKit.dp(ctx, 6), 0, UiKit.dp(ctx, 6));
        e.setLayoutParams(p);
        return e;
    }

    /** Color dot grid (hub's 12 pastels) + glyph grid. Selection via holders. */
    private static View colorGrid(final Context ctx, final String[] current) {
        GridLayout g = new GridLayout(ctx);
        g.setColumnCount(4);
        for (final String hex : UiKit.PASTELS) {
            final TextView dot = new TextView(ctx);
            dot.setText(hex.equals(current[0]) ? "✓" : "");
            dot.setGravity(Gravity.CENTER);
            dot.setTextColor(0xFFFFFFFF);
            dot.setTextSize(18);
            android.graphics.drawable.GradientDrawable d =
                    new android.graphics.drawable.GradientDrawable();
            d.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            try {
                d.setColor(android.graphics.Color.parseColor(hex));
            } catch (Exception e) {
                d.setColor(0xFF80D8FF);
            }
            if (hex.equals(current[0])) {
                d.setStroke(UiKit.dp(ctx, 3), UiKit.text(ctx));
            }
            dot.setBackground(d);
            int s = UiKit.dp(ctx, 44);
            GridLayout.LayoutParams p = new GridLayout.LayoutParams();
            p.width = s;
            p.height = s;
            p.setMargins(UiKit.dp(ctx, 6), UiKit.dp(ctx, 6), UiKit.dp(ctx, 6), UiKit.dp(ctx, 6));
            dot.setLayoutParams(p);
            dot.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    current[0] = hex;
                    dot.setText("✓");
                }
            });
            g.addView(dot);
        }
        return g;
    }

    private static View glyphGrid(final Context ctx, final String[] current) {
        GridLayout g = new GridLayout(ctx);
        g.setColumnCount(4);
        for (final String gl : UiKit.GLYPHS) {
            final Button b = new Button(ctx);
            b.setText(gl);
            b.setTextSize(20);
            b.setAllCaps(false);
            b.setTextColor(gl.equals(current[0]) ? 0xFFFFFFFF : UiKit.text(ctx));
            b.setBackgroundColor(gl.equals(current[0])
                    ? UiKit.accent(ctx) : UiKit.surface(ctx));
            int s = UiKit.dp(ctx, 52);
            GridLayout.LayoutParams p = new GridLayout.LayoutParams();
            p.width = s;
            p.height = s;
            p.setMargins(UiKit.dp(ctx, 4), UiKit.dp(ctx, 4), UiKit.dp(ctx, 4), UiKit.dp(ctx, 4));
            b.setLayoutParams(p);
            b.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    current[0] = gl;
                }
            });
            g.addView(b);
        }
        return g;
    }

    private static void toast(Context ctx, String msg) {
        Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show();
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
                acc.colorHex = "#81D4FA";
                acc.isDefault = false;
                showEditAccount(act, store, acc, onChanged);
            }
        });
        col.addView(add);

        for (final Models.Account acc : accounts) {
            LinearLayout row = UiKit.row(ctx);
            row.setPadding(0, UiKit.dp(ctx, 10), 0, UiKit.dp(ctx, 10));
            String glyph = acc.name.isEmpty() ? "•" : acc.name.substring(0, 1).toUpperCase();
            if (acc.iconName != null && acc.iconName.length() == 1) glyph = acc.iconName;
            row.addView(UiKit.avatar(ctx, glyph, acc.colorHex, 44));
            LinearLayout mid = UiKit.col(ctx);
            LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            mp.setMarginStart(UiKit.dp(ctx, 12));
            mid.setLayoutParams(mp);
            TextView name = new TextView(ctx);
            name.setText(acc.name + (acc.id.equals(activeId) ? "  ● Ativa" : ""));
            name.setTextSize(17);
            name.setTypeface(Typeface.DEFAULT_BOLD);
            name.setTextColor(UiKit.text(ctx));
            mid.addView(name);
            row.addView(mid);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    store.setActiveAccountId(acc.id);
                    toast(ctx, "Conta '" + acc.name + "' ativada");
                    onChanged.run();
                }
            });

            Button edit = new Button(ctx);
            edit.setText("✎");
            edit.setAllCaps(false);
            edit.setBackgroundColor(0x00000000);
            edit.setTextColor(UiKit.accent(ctx));
            edit.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showEditAccount(act, store, acc, onChanged);
                }
            });
            row.addView(edit);

            if (accounts.size() > 1) {
                Button del = new Button(ctx);
                del.setText("🗑");
                del.setAllCaps(false);
                del.setBackgroundColor(0x00000000);
                del.setTextColor(0xFFE53935);
                del.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        List<Models.Account> all = store.getAccounts();
                        for (int i = all.size() - 1; i >= 0; i--) {
                            if (all.get(i).id.equals(acc.id)) all.remove(i);
                        }
                        store.saveAccounts(all);
                        store.deleteBookmarksForAccount(acc.id);
                        Models.Account cur = store.getActiveAccount();
                        if (cur == null && !all.isEmpty()) {
                            store.setActiveAccountId(all.get(0).id);
                        }
                        onChanged.run();
                    }
                });
                row.addView(del);
            }
            col.addView(row);
            col.addView(UiKit.divider(ctx));
        }

        baseDialog(ctx, "Contas", col).show();
    }

    private static void showEditAccount(final Activity act, final DataStore store,
                                        final Models.Account acc, final Runnable onChanged) {
        final Context ctx = act;
        LinearLayout col = dialogCol(ctx);
        final EditText nameField = field(ctx, "Nome da conta", acc.name, false);
        col.addView(nameField);
        TextView cLabel = UiKit.body(ctx, "Cor");
        col.addView(cLabel);
        final String[] color = new String[]{acc.colorHex};
        col.addView(colorGrid(ctx, color));
        TextView gLabel = UiKit.body(ctx, "Símbolo");
        col.addView(gLabel);
        final String[] glyph = new String[]{acc.iconName};
        col.addView(glyphGrid(ctx, glyph));

        AlertDialog d = new AlertDialog.Builder(ctx)
                .setTitle("Editar conta")
                .setView(new ScrollView(ctx) {{
                    addView(col);
                }})
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Salvar", null)
                .create();
        d.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface dialog) {
                Button save = ((AlertDialog) dialog).getButton(DialogInterface.BUTTON_POSITIVE);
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
                            if (all.get(i).id.equals(acc.id)) {
                                all.set(i, acc);
                                found = true;
                                break;
                            }
                        }
                        if (!found) all.add(acc);
                        store.saveAccounts(all);
                        if (store.getActiveAccount() == null) {
                            store.setActiveAccountId(acc.id);
                        }
                        onChanged.run();
                        d.dismiss();
                    }
                });
            }
        });
        d.show();
    }

    // ===== FAVORITES =====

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
                bm.iconName = "Bookmark";
                bm.colorHex = "#80D8FF";
                bm.orderIndex = items.size();
                showEditBookmark(act, store, acc, bm, onChanged);
            }
        });
        col.addView(add);

        if (items.isEmpty()) {
            TextView empty = UiKit.body(ctx, "Nenhum favorito cadastrado nesta conta.");
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, UiKit.dp(ctx, 32), 0, UiKit.dp(ctx, 32));
            col.addView(empty);
        }
        for (int i = 0; i < items.size(); i++) {
            final Models.Bookmark bm = items.get(i);
            final int index = i;
            LinearLayout row = UiKit.row(ctx);
            row.setPadding(0, UiKit.dp(ctx, 8), 0, UiKit.dp(ctx, 8));
            String glyph = bm.title.isEmpty() ? "★" : bm.title.substring(0, 1).toUpperCase();
            if (bm.iconName != null && bm.iconName.length() == 1) glyph = bm.iconName;
            row.addView(UiKit.avatar(ctx, glyph, bm.colorHex, 40));
            LinearLayout mid = UiKit.col(ctx);
            LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            mp.setMarginStart(UiKit.dp(ctx, 12));
            mid.setLayoutParams(mp);
            TextView t = new TextView(ctx);
            t.setText(bm.title);
            t.setTextSize(16);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setTextColor(UiKit.text(ctx));
            mid.addView(t);
            TextView u = new TextView(ctx);
            u.setText(bm.url);
            u.setTextSize(12);
            u.setTextColor(UiKit.text2(ctx));
            u.setSingleLine(true);
            mid.addView(u);
            row.addView(mid);

            if (index > 0) {
                Button up = smallBtn(ctx, "▲");
                up.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        List<Models.Bookmark> all = acc != null
                                ? store.getBookmarks(acc.id) : new ArrayList<Models.Bookmark>();
                        Models.Bookmark prev = all.get(index - 1);
                        Models.Bookmark cur = all.get(index);
                        int tmp = prev.orderIndex;
                        prev.orderIndex = cur.orderIndex;
                        cur.orderIndex = tmp;
                        all.set(index - 1, cur);
                        all.set(index, prev);
                        store.saveBookmarkList(all);
                        onChanged.run();
                    }
                });
                row.addView(up);
            }
            if (index < items.size() - 1) {
                Button down = smallBtn(ctx, "▼");
                down.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        List<Models.Bookmark> all = acc != null
                                ? store.getBookmarks(acc.id) : new ArrayList<Models.Bookmark>();
                        Models.Bookmark cur = all.get(index);
                        Models.Bookmark next = all.get(index + 1);
                        int tmp = next.orderIndex;
                        next.orderIndex = cur.orderIndex;
                        cur.orderIndex = tmp;
                        all.set(index, next);
                        all.set(index + 1, cur);
                        store.saveBookmarkList(all);
                        onChanged.run();
                    }
                });
                row.addView(down);
            }
            Button edit = smallBtn(ctx, "✎");
            edit.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showEditBookmark(act, store, acc, bm, onChanged);
                }
            });
            row.addView(edit);
            Button del = smallBtn(ctx, "🗑");
            del.setTextColor(0xFFE53935);
            del.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    store.deleteBookmark(bm.id);
                    onChanged.run();
                }
            });
            row.addView(del);
            col.addView(row);
            col.addView(UiKit.divider(ctx));
        }

        baseDialog(ctx, "Gerenciar favoritos", col).show();
    }

    private static Button smallBtn(Context ctx, String text) {
        Button b = new Button(ctx);
        b.setText(text);
        b.setAllCaps(false);
        b.setBackgroundColor(0x00000000);
        b.setTextColor(UiKit.text(ctx));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        return b;
    }

    public static void showEditBookmark(final Activity act, final DataStore store,
                                        final Models.Account acc, final Models.Bookmark bm,
                                        final Runnable onChanged) {
        final Context ctx = act;
        LinearLayout col = dialogCol(ctx);
        final EditText titleField = field(ctx, "Nome", bm.title, false);
        col.addView(titleField);
        final EditText urlField = field(ctx, "URL", bm.url, false);
        col.addView(urlField);
        col.addView(UiKit.body(ctx, "Cor"));
        final String[] color = new String[]{bm.colorHex};
        col.addView(colorGrid(ctx, color));
        col.addView(UiKit.body(ctx, "Símbolo"));
        final String[] glyph = new String[]{bm.iconName};
        col.addView(glyphGrid(ctx, glyph));

        AlertDialog d = new AlertDialog.Builder(ctx)
                .setTitle(bm.title.isEmpty() ? "Novo link" : "Editar favorito")
                .setView(new ScrollView(ctx) {{
                    addView(col);
                }})
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Salvar", null)
                .create();
        d.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface dialog) {
                Button save = ((AlertDialog) dialog).getButton(DialogInterface.BUTTON_POSITIVE);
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
                        d.dismiss();
                    }
                });
            }
        });
        d.show();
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
            TextView empty = UiKit.body(ctx, "Nenhum script configurado para este app.");
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, UiKit.dp(ctx, 32), 0, UiKit.dp(ctx, 32));
            col.addView(empty);
        }
        for (final Models.Userscript s : items) {
            LinearLayout row = UiKit.row(ctx);
            row.setPadding(0, UiKit.dp(ctx, 8), 0, UiKit.dp(ctx, 8));
            LinearLayout mid = UiKit.col(ctx);
            LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            mid.setLayoutParams(mp);
            TextView t = new TextView(ctx);
            t.setText(s.name);
            t.setTextSize(16);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setTextColor(UiKit.text(ctx));
            mid.addView(t);
            String first = s.code.contains("\n") ? s.code.substring(0, s.code.indexOf('\n')) : s.code;
            TextView u = new TextView(ctx);
            u.setText(first);
            u.setTextSize(12);
            u.setTypeface(Typeface.MONOSPACE);
            u.setTextColor(UiKit.text2(ctx));
            u.setSingleLine(true);
            mid.addView(u);
            row.addView(mid);

            Switch sw = new Switch(ctx);
            sw.setChecked(s.enabled);
            sw.setOnCheckedChangeListener(null);
            sw.setClickable(false);
            sw.setFocusable(false);
            row.addView(sw);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    s.enabled = !s.enabled;
                    persistScripts(store, items);
                    onChanged.run();
                }
            });

            Button edit = smallBtn(ctx, "✎");
            edit.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showEditScript(act, store, s, onChanged);
                }
            });
            row.addView(edit);
            Button del = smallBtn(ctx, "🗑");
            del.setTextColor(0xFFE53935);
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
            row.addView(del);
            col.addView(row);
            col.addView(UiKit.divider(ctx));
        }

        baseDialog(ctx, "Userscripts", col).show();
    }

    private static void persistScripts(DataStore store, List<Models.Userscript> items) {
        store.saveScripts(items);
    }

    public static void showEditScript(final Activity act, final DataStore store,
                                      final Models.Userscript s, final Runnable onChanged) {
        final Context ctx = act;
        LinearLayout col = dialogCol(ctx);
        final EditText nameField = field(ctx, "Nome do script", s.name, false);
        col.addView(nameField);
        final EditText codeField = field(ctx, "Código JavaScript", s.code, true);
        col.addView(codeField);

        AlertDialog d = new AlertDialog.Builder(ctx)
                .setTitle("Editar script")
                .setView(new ScrollView(ctx) {{
                    addView(col);
                }})
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Salvar", null)
                .create();
        d.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface dialog) {
                Button save = ((AlertDialog) dialog).getButton(DialogInterface.BUTTON_POSITIVE);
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
                            if (all.get(i).id.equals(s.id)) {
                                all.set(i, s);
                                found = true;
                                break;
                            }
                        }
                        if (!found) all.add(s);
                        store.saveScripts(all);
                        onChanged.run();
                        d.dismiss();
                    }
                });
            }
        });
        d.show();
    }

    // ===== CUSTOM CSS =====

    public static void showCss(final Activity act, final DataStore store,
                               final Runnable onChanged) {
        final Context ctx = act;
        final List<Models.CssRule> items = store.getCss();
        LinearLayout col = dialogCol(ctx);

        TextView notice = UiKit.body(ctx, "O CSS personalizado é injetado neste app.");
        col.addView(notice);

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
            TextView empty = UiKit.body(ctx, "Nenhum estilo CSS configurado para este app.");
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, UiKit.dp(ctx, 32), 0, UiKit.dp(ctx, 32));
            col.addView(empty);
        }
        for (final Models.CssRule c : items) {
            LinearLayout row = UiKit.row(ctx);
            row.setPadding(0, UiKit.dp(ctx, 8), 0, UiKit.dp(ctx, 8));
            LinearLayout mid = UiKit.col(ctx);
            LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            mid.setLayoutParams(mp);
            TextView t = new TextView(ctx);
            t.setText(c.name);
            t.setTextSize(16);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setTextColor(UiKit.text(ctx));
            mid.addView(t);
            String first = c.code.contains("\n") ? c.code.substring(0, c.code.indexOf('\n')) : c.code;
            TextView u = new TextView(ctx);
            u.setText(first);
            u.setTextSize(12);
            u.setTypeface(Typeface.MONOSPACE);
            u.setTextColor(UiKit.text2(ctx));
            u.setSingleLine(true);
            mid.addView(u);
            row.addView(mid);

            Switch sw = new Switch(ctx);
            sw.setChecked(c.enabled);
            sw.setOnCheckedChangeListener(null);
            sw.setClickable(false);
            sw.setFocusable(false);
            row.addView(sw);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    c.enabled = !c.enabled;
                    store.saveCss(items);
                    onChanged.run();
                }
            });

            Button edit = smallBtn(ctx, "✎");
            edit.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showEditCss(act, store, c, onChanged);
                }
            });
            row.addView(edit);
            Button del = smallBtn(ctx, "🗑");
            del.setTextColor(0xFFE53935);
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
            row.addView(del);
            col.addView(row);
            col.addView(UiKit.divider(ctx));
        }

        baseDialog(ctx, "CSS personalizado", col).show();
    }

    public static void showEditCss(final Activity act, final DataStore store,
                                   final Models.CssRule c, final Runnable onChanged) {
        final Context ctx = act;
        LinearLayout col = dialogCol(ctx);
        final EditText nameField = field(ctx, "Nome do estilo", c.name, false);
        col.addView(nameField);
        final EditText codeField = field(ctx, "Regras CSS", c.code, true);
        col.addView(codeField);

        AlertDialog d = new AlertDialog.Builder(ctx)
                .setTitle("Editar estilo")
                .setView(new ScrollView(ctx) {{
                    addView(col);
                }})
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Salvar", null)
                .create();
        d.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface dialog) {
                Button save = ((AlertDialog) dialog).getButton(DialogInterface.BUTTON_POSITIVE);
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
                            if (all.get(i).id.equals(c.id)) {
                                all.set(i, c);
                                found = true;
                                break;
                            }
                        }
                        if (!found) all.add(c);
                        store.saveCss(all);
                        onChanged.run();
                        d.dismiss();
                    }
                });
            }
        });
        d.show();
    }

    // ===== COMPACT SETTINGS (about + backup/restore + clear data) =====

    public static void showSettings(final Activity act, final DataStore store,
                                    final SettingsHost host, final Runnable onChanged) {
        final Context ctx = act;
        LinearLayout col = dialogCol(ctx);

        String version = "?";
        try {
            version = act.getPackageManager()
                    .getPackageInfo(act.getPackageName(), 0).versionName;
        } catch (Exception ignored) {
        }
        TextView about = UiKit.body(ctx,
                "Versão " + version + "\n" + act.getPackageName());
        col.addView(about);
        col.addView(UiKit.divider(ctx));

        Button backup = UiKit.primaryButton(ctx, "Exportar backup (JSON)");
        backup.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showBackupExport(act, store);
            }
        });
        col.addView(backup);

        Button restore = UiKit.primaryButton(ctx, "Importar backup");
        restore.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.pickJsonFile(new UriHandler() {
                    @Override
                    public void onUri(Uri uri) {
                        importBackup(act, store, uri, onChanged);
                    }
                });
            }
        });
        col.addView(restore);

        Button clear = UiKit.primaryButton(ctx, "Limpar dados de navegação");
        clear.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.clearWebData();
                toast(ctx, "Cache e cookies apagados.");
            }
        });
        col.addView(clear);

        baseDialog(ctx, "Configurações", col).show();
    }

    private static void showBackupExport(Activity act, DataStore store) {
        final Context ctx = act;
        String json;
        try {
            json = store.exportAll().toString(2);
        } catch (Exception e) {
            json = "{}";
        }
        final String payload = json;
        LinearLayout col = dialogCol(ctx);
        final EditText view = field(ctx, "Backup JSON", payload, true);
        view.setFocusable(false);
        view.setClickable(true);
        view.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ClipboardManager cm = (ClipboardManager)
                        ctx.getSystemService(Context.CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("backup", payload));
                toast(ctx, "Backup copiado!");
            }
        });
        col.addView(view);

        AlertDialog d = new AlertDialog.Builder(ctx)
                .setTitle("Backup")
                .setView(new ScrollView(ctx) {{
                    addView(col);
                }})
                .setNegativeButton("Fechar", null)
                .setPositiveButton("Salvar em Downloads", null)
                .create();
        d.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface dialog) {
                Button save = ((AlertDialog) dialog).getButton(DialogInterface.BUTTON_POSITIVE);
                save.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (saveToDownloads(ctx, "netmagnet-backup.json", payload)) {
                            toast(ctx, "Backup salvo em Downloads.");
                        } else {
                            toast(ctx, "Não foi possível salvar.");
                        }
                    }
                });
            }
        });
        d.show();
    }

    private static boolean saveToDownloads(Context ctx, String name, String text) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false;
        try {
            ContentValues values = new ContentValues();
            values.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
            values.put(MediaStore.MediaColumns.MIME_TYPE, "application/json");
            values.put(MediaStore.MediaColumns.RELATIVE_PATH,
                    Environment.DIRECTORY_DOWNLOADS + "/NetMagnet");
            Uri uri = ctx.getContentResolver().insert(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
            if (uri == null) return false;
            java.io.OutputStream out = ctx.getContentResolver().openOutputStream(uri);
            if (out == null) return false;
            out.write(text.getBytes("UTF-8"));
            out.close();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static void importBackup(Activity act, DataStore store, Uri uri,
                                     Runnable onChanged) {
        try {
            InputStream in = act.getContentResolver().openInputStream(uri);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            in.close();
            JSONObject o = new JSONObject(bos.toString("UTF-8"));
            if (store.importAll(o)) {
                toast(act, "Backup importado!");
                onChanged.run();
            } else {
                toast(act, "Arquivo inválido.");
            }
        } catch (Exception e) {
            toast(act, "Falha ao importar.");
        }
    }

    // ===== READER OVERLAY (mirror of hub ReaderModeView) =====

    public static android.app.AlertDialog showReader(final Activity act, String title, String rawHtml) {
        final Context ctx = act;
        String plain;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                plain = Html.fromHtml(rawHtml, Html.FROM_HTML_MODE_LEGACY).toString().trim();
            } else {
                plain = Html.fromHtml(rawHtml).toString().trim();
            }
        } catch (Exception e) {
            plain = rawHtml;
        }
        if (plain.isEmpty()) plain = "Nenhum conteúdo principal encontrado para extração.";

        LinearLayout col = UiKit.col(ctx);
        col.setPadding(UiKit.dp(ctx, 24), UiKit.dp(ctx, 20),
                UiKit.dp(ctx, 24), UiKit.dp(ctx, 20));
        col.setBackgroundColor(UiKit.bg(ctx));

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
                if (size[0] > 14) {
                    size[0] -= 2;
                    if (bodyRef[0] != null) bodyRef[0].setTextSize(size[0]);
                }
            }
        });
        bar.addView(minus);
        Button plus = smallBtn(ctx, "A+");
        plus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (size[0] < 28) {
                    size[0] += 2;
                    if (bodyRef[0] != null) bodyRef[0].setTextSize(size[0]);
                }
            }
        });
        bar.addView(plus);
        Button close = smallBtn(ctx, "✕");
        bar.addView(close);
        col.addView(bar);
        col.addView(UiKit.divider(ctx));

        if (title != null && !title.isEmpty()) {
            TextView t = new TextView(ctx);
            t.setText(title);
            t.setTextSize(24);
            t.setTypeface(Typeface.DEFAULT_BOLD);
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

        final AlertDialog d = new AlertDialog.Builder(ctx).setView(col).create();
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
            }
        });
        if (d.getWindow() != null) {
            d.getWindow().setLayout(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.MATCH_PARENT);
        }
        d.show();
        return d;
    }
}
