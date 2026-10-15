package com.netmagnet.template;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.util.List;

/**
 * Full settings SCREEN opened from the right drawer gear.
 * No tabs — sections stacked vertically in this exact order:
 *   Idioma -> Tema -> Backup (Scripts / CSS / Site / App) -> Sobre -> Privacidade.
 */
public final class SettingsScreen {

    private SettingsScreen() {
    }

    private static final String REPO = "https://github.com/DemetryusGuajara/NetMagnet";

    public static View build(final Activity act, final DataStore store,
                             final String appName,
                             final ManageDialogs.SettingsHost host,
                             final Runnable onChanged) {
        final Context ctx = act;
        ScrollView root = new ScrollView(ctx);
        root.setBackgroundColor(UiKit.bg(ctx));
        root.setFillViewport(true);
        root.setClipToPadding(false);

        LinearLayout col = UiKit.col(ctx);
        int pad = UiKit.dp(ctx, 24);
        col.setPadding(pad, pad + UiKit.dp(ctx, 12), pad, UiKit.dp(ctx, 56));

        TextView title = UiKit.title(ctx, "Configurações");
        col.addView(title);

        // ===== a) Idioma =====
        col.addView(sectionLabel(ctx, "Idioma"));
        LinearLayout langCard = sectionCard(ctx);
        String[] langs = {"Sistema", "Português (Brasil)", "English", "Español"};
        String[] codes = {"system", "pt", "en", "es"};
        for (int i = 0; i < langs.length; i++) {
            final String code = codes[i];
            final LinearLayout row = UiKit.row(ctx);
            row.setPadding(0, UiKit.dp(ctx, 12), 0, UiKit.dp(ctx, 12));
            final ImageView check = UiKit.icon(ctx, IconMap.CHECK, UiKit.accent(ctx), 20);
            check.setVisibility(code.equals(store.getLanguage()) ? View.VISIBLE : View.INVISIBLE);
            row.addView(check, new LinearLayout.LayoutParams(UiKit.dp(ctx, 24), UiKit.dp(ctx, 24)));
            TextView t = new TextView(ctx);
            t.setText(langs[i]);
            t.setTextSize(16);
            t.setTypeface(serif());
            t.setTextColor(UiKit.text(ctx));
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            tp.setMarginStart(UiKit.dp(ctx, 14));
            t.setLayoutParams(tp);
            row.addView(t);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    store.setLanguage(code);
                    act.recreate();
                }
            });
            langCard.addView(row);
        }
        col.addView(langCard);

        // ===== b) Tema (app UI only, never touches pages) =====
        col.addView(sectionLabel(ctx, "Tema"));
        LinearLayout themeCard = sectionCard(ctx);
        final String[] modes = {"SYSTEM", "LIGHT", "DARK"};
        final String[] modeLabels = {"Sistema", "Claro", "Escuro"};
        for (int i = 0; i < modes.length; i++) {
            final String mode = modes[i];
            LinearLayout row = UiKit.row(ctx);
            row.setPadding(0, UiKit.dp(ctx, 12), 0, UiKit.dp(ctx, 12));
            final ImageView check = UiKit.icon(ctx, IconMap.CHECK, UiKit.accent(ctx), 20);
            check.setVisibility(mode.equals(store.getTheme("SYSTEM"))
                    ? View.VISIBLE : View.INVISIBLE);
            row.addView(check, new LinearLayout.LayoutParams(UiKit.dp(ctx, 24), UiKit.dp(ctx, 24)));
            TextView t = new TextView(ctx);
            t.setText(modeLabels[i]);
            t.setTextSize(16);
            t.setTypeface(serif());
            t.setTextColor(UiKit.text(ctx));
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            tp.setMarginStart(UiKit.dp(ctx, 14));
            t.setLayoutParams(tp);
            row.addView(t);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    store.setTheme(mode);
                    act.recreate();
                }
            });
            themeCard.addView(row);
        }
        col.addView(themeCard);

        // ===== c) Backup (4 categories, each Export + Import via SAF) =====
        col.addView(sectionLabel(ctx, "Backup"));
        col.addView(backupRow(ctx, "Scripts", store.getScripts().size(),
                new Runnable() {
                    @Override
                    public void run() { exportScripts(act, store, host); }
                }, new Runnable() {
                    @Override
                    public void run() { importScripts(act, store, onChanged); }
                }));
        col.addView(backupRow(ctx, "CSS", store.getCss().size(),
                new Runnable() {
                    @Override
                    public void run() { exportCss(act, store, host); }
                }, new Runnable() {
                    @Override
                    public void run() { importCss(act, store, onChanged); }
                }));
        col.addView(backupRow(ctx, "Configurações do site",
                store.getActiveAccount() != null
                        ? store.getBookmarks(store.getActiveAccount().id).size() : 0,
                new Runnable() {
                    @Override
                    public void run() { exportSite(act, store, host); }
                }, new Runnable() {
                    @Override
                    public void run() { importSite(act, store, onChanged); }
                }));
        col.addView(backupRow(ctx, "Configurações do App", -1,
                new Runnable() {
                    @Override
                    public void run() { exportAppConfig(act, store, host); }
                }, new Runnable() {
                    @Override
                    public void run() { importAppConfig(act, store, onChanged); }
                }));

        // ===== d) Sobre =====
        col.addView(sectionLabel(ctx, "Sobre"));
        col.addView(aboutCard(ctx, store, appName));

        // ===== e) Privacidade =====
        col.addView(sectionLabel(ctx, "Privacidade"));
        LinearLayout priv = sectionCard(ctx);
        priv.addView(toggleRow(ctx, IconMap.SHIELD, "Bloquear anúncios",
                store.getFlag("adblockEnabled", true), new Runnable() {
                    @Override
                    public void run() {
                        store.setFlag("adblockEnabled", !store.getFlag("adblockEnabled", true));
                        onChanged.run();
                    }
                }));
        priv.addView(toggleRow(ctx, IconMap.COOKIE, "Bloquear cookies de terceiros",
                store.getFlag("thirdPartyCookiesBlocked", true), new Runnable() {
                    @Override
                    public void run() {
                        store.setFlag("thirdPartyCookiesBlocked",
                                !store.getFlag("thirdPartyCookiesBlocked", true));
                        onChanged.run();
                    }
                }));
        priv.addView(toggleRow(ctx, IconMap.LOCK, "Bloquear avisos de cookies",
                store.getFlag("cookieFooterBlockEnabled", true), new Runnable() {
                    @Override
                    public void run() {
                        store.setFlag("cookieFooterBlockEnabled",
                                !store.getFlag("cookieFooterBlockEnabled", true));
                        onChanged.run();
                    }
                }));
        priv.addView(toggleRow(ctx, IconMap.DOWNLOAD, "Reprodução em 2º plano",
                store.getFlag("backgroundPlaybackEnabled", false), new Runnable() {
                    @Override
                    public void run() {
                        store.setFlag("backgroundPlaybackEnabled",
                                !store.getFlag("backgroundPlaybackEnabled", false));
                        onChanged.run();
                    }
                }));
        priv.addView(toggleRow(ctx, IconMap.CODE, "Ativar JavaScript",
                store.getFlag("jsEnabled", true), new Runnable() {
                    @Override
                    public void run() {
                        store.setFlag("jsEnabled", !store.getFlag("jsEnabled", true));
                        onChanged.run();
                    }
                }));
        priv.addView(toggleRow(ctx, IconMap.ZOOM, "Ativar pinch to zoom",
                store.getFlag("pinchZoomEnabled", true), new Runnable() {
                    @Override
                    public void run() {
                        store.setFlag("pinchZoomEnabled",
                                !store.getFlag("pinchZoomEnabled", true));
                        onChanged.run();
                    }
                }));
        priv.addView(toggleRow(ctx, IconMap.DESKTOP, "Modo desktop",
                store.getFlag("desktopMode", false), new Runnable() {
                    @Override
                    public void run() {
                        store.setFlag("desktopMode", !store.getFlag("desktopMode", false));
                        onChanged.run();
                    }
                }));
        priv.addView(toggleRow(ctx, IconMap.DARKMODE, "Forçar modo escuro na página",
                store.getForceDark(), new Runnable() {
                    @Override
                    public void run() {
                        store.setForceDark(!store.getForceDark());
                        onChanged.run();
                    }
                }));
        Button clear = UiKit.outlineButton(ctx, "Limpar dados de navegação");
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.setMargins(0, UiKit.dp(ctx, 12), 0, 0);
        clear.setLayoutParams(clp);
        clear.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.clearWebData();
                ToastMsg.show(act, "Cache e cookies apagados.");
            }
        });
        priv.addView(clear);
        col.addView(priv);

        root.addView(col);
        return root;
    }

    // ---- small helpers ----

    static android.graphics.Typeface serif() {
        return android.graphics.Typeface.create(android.graphics.Typeface.SERIF,
                android.graphics.Typeface.NORMAL);
    }

    private static final class ToastMsg {
        static void show(Context ctx, String m) {
            android.widget.Toast.makeText(ctx, m, android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    private static TextView sectionLabel(Context ctx, String text) {
        TextView t = UiKit.label(ctx, text);
        t.setPadding(0, UiKit.dp(ctx, 20), 0, UiKit.dp(ctx, 8));
        return t;
    }

    private static LinearLayout sectionCard(Context ctx) {
        LinearLayout card = UiKit.col(ctx);
        card.setBackground(UiKit.round(UiKit.surface(ctx), 18, ctx));
        card.setPadding(UiKit.dp(ctx, 18), UiKit.dp(ctx, 8), UiKit.dp(ctx, 18), UiKit.dp(ctx, 8));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, 0, 0, UiKit.dp(ctx, 4));
        card.setLayoutParams(p);
        return card;
    }

    private static View backupRow(Context ctx, String label, int count,
                                   final Runnable onExport, final Runnable onImport) {
        LinearLayout card = UiKit.col(ctx);
        card.setBackground(UiKit.round(UiKit.surface(ctx), 18, ctx));
        card.setPadding(UiKit.dp(ctx, 18), UiKit.dp(ctx, 14), UiKit.dp(ctx, 18), UiKit.dp(ctx, 14));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cp.setMargins(0, UiKit.dp(ctx, 4), 0, UiKit.dp(ctx, 4));
        card.setLayoutParams(cp);

        TextView t = new TextView(ctx);
        t.setText(count >= 0 ? label + "  (" + count + ")" : label);
        t.setTextSize(16);
        t.setTypeface(serif());
        t.setTextColor(UiKit.text(ctx));
        card.addView(t);

        LinearLayout actions = UiKit.row(ctx);
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ap.setMargins(0, UiKit.dp(ctx, 10), 0, 0);
        actions.setLayoutParams(ap);
        Button exp = UiKit.outlineButton(ctx, "Exportar");
        LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        ep.setMarginEnd(UiKit.dp(ctx, 8));
        exp.setLayoutParams(ep);
        exp.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { onExport.run(); }
        });
        actions.addView(exp);
        Button imp = UiKit.outlineButton(ctx, "Importar");
        imp.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { onImport.run(); }
        });
        actions.addView(imp);
        card.addView(actions);
        return card;
    }

    private static View toggleRow(Context ctx, int iconRes, String label,
                                   boolean checked, final Runnable onToggle) {
        LinearLayout row = UiKit.row(ctx);
        row.setPadding(0, UiKit.dp(ctx, 12), 0, UiKit.dp(ctx, 12));
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { onToggle.run(); }
        });
        row.addView(UiKit.icon(ctx, iconRes,
                checked ? UiKit.accent(ctx) : UiKit.text3(ctx), 22));
        TextView t = new TextView(ctx);
        t.setText(label);
        t.setTextSize(16);
        t.setTypeface(serif());
        t.setTextColor(UiKit.text(ctx));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        p.setMarginStart(UiKit.dp(ctx, 16));
        t.setLayoutParams(p);
        row.addView(t);
        row.addView(SwitchKit.make(ctx, checked));
        return row;
    }

    private static View aboutCard(Context ctx, DataStore store, String appName) {
        LinearLayout card = UiKit.col(ctx);
        card.setBackground(UiKit.round(UiKit.surface(ctx), 18, ctx));
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(UiKit.dp(ctx, 24), UiKit.dp(ctx, 24), UiKit.dp(ctx, 24), UiKit.dp(ctx, 24));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cp.setMargins(0, 0, 0, UiKit.dp(ctx, 4));
        card.setLayoutParams(cp);

        // The icon the user chose for THIS app (square, rounded).
        Bitmap chosen = chosenIcon(ctx);
        ImageView icon = new ImageView(ctx);
        if (chosen != null) {
            icon.setImageBitmap(chosen);
        } else {
            icon.setImageResource(R.drawable.nm_android);
            icon.setColorFilter(UiKit.bg(ctx), android.graphics.PorterDuff.Mode.SRC_IN);
        }
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int is = UiKit.dp(ctx, 84);
        FrameLayout holder = new FrameLayout(ctx);
        holder.setBackground(UiKit.round(UiKit.accent(ctx), 22, ctx));
        FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(is + UiKit.dp(ctx, 12),
                is + UiKit.dp(ctx, 12));
        holder.setLayoutParams(hp);
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(is, is, Gravity.CENTER);
        icon.setLayoutParams(ip);
        holder.addView(icon);
        card.addView(holder);

        TextView name = UiKit.title(ctx, appName);
        name.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        np.setMargins(0, UiKit.dp(ctx, 16), 0, UiKit.dp(ctx, 4));
        name.setLayoutParams(np);
        card.addView(name);

        TextView by = UiKit.body(ctx, "por NetMagnet");
        by.setGravity(Gravity.CENTER);
        card.addView(by);

        TextView version = UiKit.body(ctx, "Versão " + versionName(ctx));
        version.setGravity(Gravity.CENTER);
        card.addView(version);

        Button gh = UiKit.outlineButton(ctx, "GitHub");
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        gp.setMargins(0, UiKit.dp(ctx, 18), 0, 0);
        gh.setLayoutParams(gp);
        gh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    ctx.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(REPO)));
                } catch (Exception ignored) {
                }
            }
        });
        card.addView(gh);
        return card;
    }

    private static Bitmap chosenIcon(Context ctx) {
        try {
            String[] icons = ctx.getAssets().list("");
            if (icons != null) {
                for (String n : icons) {
                    if (n.endsWith(".png")) {
                        InputStream in = ctx.getAssets().open(n);
                        Bitmap b = BitmapFactory.decodeStream(in);
                        in.close();
                        if (b != null) return b;
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static String versionName(Context ctx) {
        try {
            return ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "1.0";
        }
    }

    // ---- export / import: always through the system file picker ----

    private static void exportJson(final Activity act, final String name, final String body) {
        try {
            act.startActivity(new Intent(act, ImportHelper.class)
                    .putExtra(ImportHelper.MODE, "export")
                    .putExtra(ImportHelper.NAME, name)
                    .putExtra(ImportHelper.BODY, body));
        } catch (Exception e) {
            ToastMsg.show(act, "Erro ao exportar.");
        }
    }

    private static void importJson(final Activity act, final String kind) {
        try {
            act.startActivity(new Intent(act, ImportHelper.class)
                    .putExtra(ImportHelper.MODE, "import")
                    .putExtra(ImportHelper.KIND, kind));
        } catch (Exception e) {
            ToastMsg.show(act, "Erro ao importar.");
        }
    }

    private static void exportScripts(final Activity act, final DataStore store,
                                      final ManageDialogs.SettingsHost host) {
        try {
            JSONArray arr = new JSONArray();
            for (Models.Userscript s : store.getScripts()) {
                JSONObject o = new JSONObject();
                o.put("id", s.id);
                o.put("name", s.name);
                o.put("code", s.code);
                o.put("enabled", s.enabled);
                arr.put(o);
            }
            JSONObject root = new JSONObject();
            root.put("kind", "scripts");
            root.put("scripts", arr);
            exportJson(act, "netmagnet-scripts.json", root.toString(2));
        } catch (Exception e) {
            ToastMsg.show(act, "Erro ao exportar.");
        }
    }

    private static void exportCss(final Activity act, final DataStore store,
                                  final ManageDialogs.SettingsHost host) {
        try {
            JSONArray arr = new JSONArray();
            for (Models.CssRule c : store.getCss()) {
                JSONObject o = new JSONObject();
                o.put("id", c.id);
                o.put("name", c.name);
                o.put("code", c.code);
                o.put("enabled", c.enabled);
                arr.put(o);
            }
            JSONObject root = new JSONObject();
            root.put("kind", "css");
            root.put("css", arr);
            exportJson(act, "netmagnet-css.json", root.toString(2));
        } catch (Exception e) {
            ToastMsg.show(act, "Erro ao exportar.");
        }
    }

    private static void exportSite(final Activity act, final DataStore store,
                                   final ManageDialogs.SettingsHost host) {
        try {
            exportJson(act, "netmagnet-site.json", store.exportSiteConfig().toString(2));
        } catch (Exception e) {
            ToastMsg.show(act, "Erro ao exportar.");
        }
    }

    private static void exportAppConfig(final Activity act, final DataStore store,
                                        final ManageDialogs.SettingsHost host) {
        try {
            exportJson(act, "netmagnet-config.json", store.exportAll().toString(2));
        } catch (Exception e) {
            ToastMsg.show(act, "Erro ao exportar.");
        }
    }

    private static void importScripts(final Activity act, final DataStore store,
                                      final Runnable onChanged) {
        importJson(act, "scripts");
    }

    private static void importCss(final Activity act, final DataStore store,
                                  final Runnable onChanged) {
        importJson(act, "css");
    }

    private static void importSite(final Activity act, final DataStore store,
                                   final Runnable onChanged) {
        importJson(act, "site");
    }

    private static void importAppConfig(final Activity act, final DataStore store,
                                        final Runnable onChanged) {
        importJson(act, "config");
    }
}