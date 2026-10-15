package com.netmagnet.template;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.List;

/**
 * Full settings SCREEN (not a modal) opened from the right drawer gear.
 * No tabs — sections stacked vertically in this order:
 *   Idioma -> Tema -> Backup (Scripts/CSS/Site/App) -> Sobre -> Privacidade.
 * Mirrors the hub's unified settings, adapted to the standalone wrapper.
 */
public final class SettingsScreen {

    private SettingsScreen() {
    }

    public static View build(final Activity act, final DataStore store,
                             final ManageDialogs.SettingsHost host,
                             final Runnable onChanged) {
        final Context ctx = act;
        ScrollView root = new ScrollView(ctx);
        root.setBackgroundColor(UiKit.bg(ctx));
        root.setFillViewport(true);

        LinearLayout col = UiKit.col(ctx);
        int pad = UiKit.dp(ctx, 24);
        col.setPadding(pad, pad, pad, UiKit.dp(ctx, 48));

        // Title
        TextView title = UiKit.title(ctx, "Configurações");
        title.setPadding(0, 0, 0, UiKit.dp(ctx, 20));
        col.addView(title);

        // ===== Idioma =====
        col.addView(sectionLabel(ctx, "Idioma"));
        col.addView(sectionCard(ctx, languageRow(ctx, store, act)));
        col.addView(UiKit.divider(ctx));

        // ===== Tema =====
        col.addView(sectionLabel(ctx, "Tema"));
        LinearLayout themeCard = sectionCard(ctx, null);
        themeCard.addView(themeOption(ctx, store, act, "Sistema", "SYSTEM"));
        themeCard.addView(themeOption(ctx, store, act, "Claro", "LIGHT"));
        themeCard.addView(themeOption(ctx, store, act, "Escuro", "DARK"));
        col.addView(themeCard);
        col.addView(UiKit.divider(ctx));

        // ===== Backup =====
        col.addView(sectionLabel(ctx, "Backup"));
        col.addView(sectionCard(ctx, backupCategory(ctx, "Scripts", "Exportar",
                store.getScripts().size(), new BackupAction() {
                    @Override
                    public void run() {
                        host.pickJsonFile(new ManageDialogs.UriHandler() {
                            @Override
                            public void onUri(Uri uri) {
                                host.exportJson(uri);
                            }
                        });
                        exportScripts(act, store, host);
                    }
                }, null)));
        col.addView(sectionCard(ctx, backupCategory(ctx, "CSS", "Exportar",
                store.getCss().size(), new BackupAction() {
                    @Override
                    public void run() {
                        exportCss(act, store, host);
                    }
                }, null)));
        col.addView(sectionCard(ctx, backupCategory(ctx, "Configurações do site", "Exportar",
                -1, new BackupAction() {
                    @Override
                    public void run() {
                        exportSite(act, store, host);
                    }
                }, new BackupAction() {
                    @Override
                    public void run() {
                        importSite(act, store, host, onChanged);
                    }
                })));
        col.addView(sectionCard(ctx, backupCategory(ctx, "Configurações do app", "Exportar",
                -1, new BackupAction() {
                    @Override
                    public void run() {
                        exportAppConfig(act, store, host);
                    }
                }, null)));
        col.addView(UiKit.divider(ctx));

        // ===== Sobre =====
        col.addView(sectionLabel(ctx, "Sobre"));
        col.addView(sectionCard(ctx, aboutRow(ctx, store)));
        col.addView(UiKit.divider(ctx));

        // ===== Privacidade =====
        col.addView(sectionLabel(ctx, "Privacidade"));
        LinearLayout privacyCard = sectionCard(ctx, null);
        privacyCard.addView(toggleRow(ctx, "⛨", "Bloquear anúncios",
                store.getFlag("adblockEnabled", true), new Runnable() {
                    @Override
                    public void run() {
                        store.setFlag("adblockEnabled", !store.getFlag("adblockEnabled", true));
                        onChanged.run();
                    }
                }));
        privacyCard.addView(toggleRow(ctx, "◑", "Bloquear cookies de terceiros",
                store.getFlag("thirdPartyCookiesBlocked", true), new Runnable() {
                    @Override
                    public void run() {
                        store.setFlag("thirdPartyCookiesBlocked",
                                !store.getFlag("thirdPartyCookiesBlocked", true));
                        onChanged.run();
                    }
                }));
        privacyCard.addView(toggleRow(ctx, "▤", "Bloquear avisos de cookies",
                store.getFlag("cookieFooterBlockEnabled", true), new Runnable() {
                    @Override
                    public void run() {
                        store.setFlag("cookieFooterBlockEnabled",
                                !store.getFlag("cookieFooterBlockEnabled", true));
                        onChanged.run();
                    }
                }));
        Button clear = UiKit.outlineButton(ctx, "Limpar dados de navegação");
        clear.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.clearWebData();
                Toast.makeText(ctx, "Cache e cookies apagados.", Toast.LENGTH_SHORT).show();
            }
        });
        privacyCard.addView(clear);
        col.addView(privacyCard);

        root.addView(col);
        return root;
    }

    // ---- helpers ----

    private static TextView sectionLabel(Context ctx, String text) {
        TextView t = UiKit.label(ctx, text);
        t.setPadding(0, UiKit.dp(ctx, 12), 0, UiKit.dp(ctx, 8));
        return t;
    }

    private static LinearLayout sectionCard(Context ctx, View firstChild) {
        LinearLayout card = UiKit.col(ctx);
        card.setBackground(UiKit.round(UiKit.surface(ctx), 18, ctx));
        card.setPadding(UiKit.dp(ctx, 18), UiKit.dp(ctx, 14), UiKit.dp(ctx, 18), UiKit.dp(ctx, 14));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, UiKit.dp(ctx, 4), 0, UiKit.dp(ctx, 8));
        card.setLayoutParams(p);
        if (firstChild != null) card.addView(firstChild);
        return card;
    }

    private static View languageRow(Context ctx, DataStore store, final Activity act) {
        LinearLayout col = UiKit.col(ctx);
        String[] labels = {"Sistema", "Português", "English", "Español"};
        String[] codes = {"system", "pt", "en", "es"};
        for (int i = 0; i < labels.length; i++) {
            final String label = labels[i];
            final String code = codes[i];
            LinearLayout row = UiKit.row(ctx);
            row.setPadding(0, UiKit.dp(ctx, 10), 0, UiKit.dp(ctx, 10));
            TextView t = new TextView(ctx);
            t.setText(label);
            t.setTextSize(16);
            t.setTypeface(Typeface.create(Typeface.SERIF, Typeface.NORMAL));
            t.setTextColor(UiKit.text(ctx));
            row.addView(t, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            col.addView(row);
        }
        return col;
    }

    private static View themeOption(Context ctx, DataStore store, final Activity act,
                                    String label, final String mode) {
        LinearLayout row = UiKit.row(ctx);
        row.setPadding(0, UiKit.dp(ctx, 10), 0, UiKit.dp(ctx, 10));
        final TextView check = new TextView(ctx);
        check.setText("●");
        check.setTextSize(16);
        TextView t = new TextView(ctx);
        t.setText(label);
        t.setTextSize(16);
        t.setTypeface(Typeface.create(Typeface.SERIF, Typeface.NORMAL));
        t.setTextColor(UiKit.text(ctx));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tp.setMarginStart(UiKit.dp(ctx, 14));
        t.setLayoutParams(tp);
        row.addView(check);
        row.addView(t);
        final String current = store.getTheme("SYSTEM");
        check.setVisibility(mode.equals(current) ? View.VISIBLE : View.INVISIBLE);
        check.setTextColor(UiKit.accent(ctx));
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                store.setTheme(mode);
                act.recreate();
            }
        });
        return row;
    }

    private interface BackupAction {
        void run();
    }

    private static View backupCategory(Context ctx, String label, String exportLabel,
                                       int count, final BackupAction onExport,
                                       final BackupAction onImport) {
        LinearLayout row = UiKit.row(ctx);
        row.setPadding(0, UiKit.dp(ctx, 6), 0, UiKit.dp(ctx, 6));
        LinearLayout mid = UiKit.col(ctx);
        mid.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView t = new TextView(ctx);
        t.setText(count >= 0 ? label + " (" + count + ")" : label);
        t.setTextSize(16);
        t.setTypeface(Typeface.create(Typeface.SERIF, Typeface.NORMAL));
        t.setTextColor(UiKit.text(ctx));
        mid.addView(t);
        row.addView(mid);
        Button exp = UiKit.outlineButton(ctx, "Exportar");
        exp.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { if (onExport != null) onExport.run(); }
        });
        row.addView(exp);
        if (onImport != null) {
            Button imp = UiKit.outlineButton(ctx, "Importar");
            imp.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) { onImport.run(); }
            });
            row.addView(imp);
        }
        return row;
    }

    private static View toggleRow(Context ctx, String glyph, String label,
                                   boolean checked, final Runnable onToggle) {
        LinearLayout row = UiKit.row(ctx);
        row.setPadding(0, UiKit.dp(ctx, 8), 0, UiKit.dp(ctx, 8));
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { onToggle.run(); }
        });
        TextView icon = new TextView(ctx);
        icon.setText(glyph);
        icon.setTextSize(18);
        icon.setGravity(Gravity.CENTER);
        icon.setTextColor(checked ? UiKit.accent(ctx) : UiKit.text3(ctx));
        row.addView(icon, new LinearLayout.LayoutParams(UiKit.dp(ctx, 26), UiKit.dp(ctx, 26)));
        TextView t = new TextView(ctx);
        t.setText(label);
        t.setTextSize(16);
        t.setTypeface(Typeface.create(Typeface.SERIF, Typeface.NORMAL));
        t.setTextColor(UiKit.text(ctx));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        p.setMarginStart(UiKit.dp(ctx, 14));
        t.setLayoutParams(p);
        row.addView(t);
        FrameLayout track = new android.widget.FrameLayout(ctx);
        track.setBackground(UiKit.round(
                checked ? UiKit.accent(ctx) : UiKit.hairline(ctx), 12, ctx));
        int tw = UiKit.dp(ctx, 44), th = UiKit.dp(ctx, 24);
        track.setLayoutParams(new LinearLayout.LayoutParams(tw, th));
        View knob = new View(ctx);
        knob.setBackground(UiKit.circle(UiKit.isDark(ctx) ? 0xFFFAFAF8 : 0xFFFFFFFF));
        int ks = UiKit.dp(ctx, 18), mh = UiKit.dp(ctx, 3);
        android.widget.FrameLayout.LayoutParams kp =
                new android.widget.FrameLayout.LayoutParams(ks, ks);
        kp.setMargins(checked ? tw - ks - mh * 2 : mh * 2, mh, 0, 0);
        track.addView(knob, kp);
        row.addView(track);
        return row;
    }

    private static View aboutRow(Context ctx, DataStore store) {
        LinearLayout col = UiKit.col(ctx);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView icon = new TextView(ctx);
        icon.setText("◈");
        icon.setTextSize(40);
        icon.setGravity(Gravity.CENTER);
        icon.setTextColor(UiKit.accent(ctx));
        col.addView(icon);
        TextView name = UiKit.title(ctx, "NetMagnet");
        name.setGravity(Gravity.CENTER);
        col.addView(name);
        TextView ver = UiKit.body(ctx, "Isolated WebApps & APK Generator");
        ver.setGravity(Gravity.CENTER);
        col.addView(ver);
        Button gh = UiKit.outlineButton(ctx, "GitHub");
        gh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    Intent i = new Intent(Intent.ACTION_VIEW,
                            Uri.parse("https://github.com/DemetryusGuajara/NetMagnet"));
                    ctx.startActivity(i);
                } catch (Exception ignored) {
                }
            }
        });
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        gp.setMargins(0, UiKit.dp(ctx, 12), 0, UiKit.dp(ctx, 12));
        gh.setLayoutParams(gp);
        col.addView(gh);
        return col;
    }

    // ---- export/import helpers ----

    private static void exportScripts(final Activity act, final DataStore store,
                                      final ManageDialogs.SettingsHost host) {
        // Exports JSON via SAF.
        try {
            org.json.JSONArray arr = new org.json.JSONArray();
            for (Models.Userscript s : store.getScripts()) {
                org.json.JSONObject o = new org.json.JSONObject();
                o.put("id", s.id); o.put("name", s.name);
                o.put("code", s.code); o.put("enabled", s.enabled);
                arr.put(o);
            }
            exportJsonViaSaf(act, "netmagnet-scripts.json", arr.toString(2), host);
        } catch (Exception e) {
            Toast.makeText(act, "Erro ao exportar scripts.", Toast.LENGTH_SHORT).show();
        }
    }

    private static void exportCss(final Activity act, final DataStore store,
                                  final ManageDialogs.SettingsHost host) {
        try {
            org.json.JSONArray arr = new org.json.JSONArray();
            for (Models.CssRule c : store.getCss()) {
                org.json.JSONObject o = new org.json.JSONObject();
                o.put("id", c.id); o.put("name", c.name);
                o.put("code", c.code); o.put("enabled", c.enabled);
                arr.put(o);
            }
            exportJsonViaSaf(act, "netmagnet-css.json", arr.toString(2), host);
        } catch (Exception e) {
            Toast.makeText(act, "Erro ao exportar CSS.", Toast.LENGTH_SHORT).show();
        }
    }

    private static void exportSite(final Activity act, final DataStore store,
                                   final ManageDialogs.SettingsHost host) {
        try {
            JSONObject o = new JSONObject();
            org.json.JSONArray accounts = new org.json.JSONArray();
            Models.Account active = store.getActiveAccount();
            for (Models.Account a : store.getAccounts()) {
                org.json.JSONObject ao = new org.json.JSONObject();
                ao.put("id", a.id); ao.put("name", a.name);
                ao.put("icon", a.iconName); ao.put("color", a.colorHex);
                ao.put("active", a.id.equals(active != null ? active.id : ""));
                accounts.put(ao);
            }
            o.put("accounts", accounts);
            org.json.JSONArray bookmarks = new org.json.JSONArray();
            if (active != null) {
                for (Models.Bookmark b : store.getBookmarks(active.id)) {
                    org.json.JSONObject bo = new org.json.JSONObject();
                    bo.put("id", b.id); bo.put("title", b.title);
                    bo.put("url", b.url); bo.put("icon", b.iconName);
                    bo.put("color", b.colorHex); bo.put("order", b.orderIndex);
                    bookmarks.put(bo);
                }
            }
            o.put("bookmarks", bookmarks);
            exportJsonViaSaf(act, "netmagnet-site.json", o.toString(2), host);
        } catch (Exception e) {
            Toast.makeText(act, "Erro ao exportar site.", Toast.LENGTH_SHORT).show();
        }
    }

    private static void exportAppConfig(final Activity act, final DataStore store,
                                        final ManageDialogs.SettingsHost host) {
        try {
            JSONObject o = store.exportAll();
            exportJsonViaSaf(act, "netmagnet-config.json", o.toString(2), host);
        } catch (Exception e) {
            Toast.makeText(act, "Erro ao exportar config.", Toast.LENGTH_SHORT).show();
        }
    }

    private static void importSite(final Activity act, final DataStore store,
                                   final ManageDialogs.SettingsHost host,
                                   final Runnable onChanged) {
        host.pickJsonFile(new ManageDialogs.UriHandler() {
            @Override
            public void onUri(Uri uri) {
                try {
                    InputStream in = act.getContentResolver().openInputStream(uri);
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
                    in.close();
                    JSONObject o = new JSONObject(bos.toString("UTF-8"));
                    // Import accounts + bookmarks
                    if (o.has("accounts")) {
                        List<Models.Account> accs = store.getAccounts();
                        for (int i = 0; i < o.getJSONArray("accounts").length(); i++) {
                            Models.Account a = Models.Account.fromJson(
                                    o.getJSONArray("accounts").getJSONObject(i));
                            accs.add(a);
                        }
                        store.saveAccounts(accs);
                    }
                    if (o.has("bookmarks") && store.getActiveAccount() != null) {
                        for (int i = 0; i < o.getJSONArray("bookmarks").length(); i++) {
                            Models.Bookmark b = Models.Bookmark.fromJson(
                                    o.getJSONArray("bookmarks").getJSONObject(i));
                            b.accountId = store.getActiveAccount().id;
                            store.saveBookmark(b);
                        }
                    }
                    Toast.makeText(act, "Importado!", Toast.LENGTH_SHORT).show();
                    onChanged.run();
                } catch (Exception e) {
                    Toast.makeText(act, "Falha ao importar.", Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private static void exportJsonViaSaf(Activity act, String filename, String json,
                                         ManageDialogs.SettingsHost host) {
        try {
            // Copy to Downloads/NetMagnet AND offer SAF.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.MediaColumns.DISPLAY_NAME, filename);
                values.put(MediaStore.MediaColumns.MIME_TYPE, "application/json");
                values.put(MediaStore.MediaColumns.RELATIVE_PATH,
                        Environment.DIRECTORY_DOWNLOADS + "/NetMagnet");
                Uri uri = act.getContentResolver().insert(
                        MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                if (uri != null) {
                    java.io.OutputStream out = act.getContentResolver().openOutputStream(uri);
                    if (out != null) {
                        out.write(json.getBytes("UTF-8"));
                        out.close();
                        Toast.makeText(act, "Salvo em Downloads/NetMagnet/", Toast.LENGTH_LONG).show();
                        return;
                    }
                }
            }
            // Clipboard fallback
            android.content.ClipboardManager cm = (android.content.ClipboardManager)
                    act.getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(android.content.ClipData.newPlainText("backup", json));
            Toast.makeText(act, "Copiado para a área de transferência.", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(act, "Erro ao salvar.", Toast.LENGTH_SHORT).show();
        }
    }
}