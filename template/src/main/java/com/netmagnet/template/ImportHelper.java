package com.netmagnet.template;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Invisible helper activity that opens the system file picker (SAF) for both
 * exporting and importing backup JSON, then writes/reads the file. Used by
 * SettingsScreen's Backup section so every Export/Import opens the real
 * Android file finder, as requested.
 */
public class ImportHelper extends Activity {

    public static final String KIND = "kind";
    public static final String MODE = "mode";       // "import" | "export"
    public static final String BODY = "body";
    public static final String NAME = "name";

    private static final int PICK_IMPORT = 4001;
    private static final int CREATE_EXPORT = 4002;

    private String kind;
    private String mode;
    private String body;
    private String name;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        kind = getIntent().getStringExtra(KIND);
        mode = getIntent().getStringExtra(MODE);
        body = getIntent().getStringExtra(BODY);
        name = getIntent().getStringExtra(NAME);
        if ("export".equals(mode)) {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("application/json");
            i.putExtra(Intent.EXTRA_TITLE, name != null ? name : "netmagnet-backup.json");
            startActivityForResult(i, CREATE_EXPORT);
        } else {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            startActivityForResult(i, PICK_IMPORT);
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != Activity.RESULT_OK || data == null || data.getData() == null) {
            finish();
            return;
        }
        Uri uri = data.getData();
        try {
            if (req == CREATE_EXPORT) {
                java.io.OutputStream out = getContentResolver().openOutputStream(uri);
                if (out != null && body != null) {
                    out.write(body.getBytes("UTF-8"));
                    out.close();
                }
            } else if (req == PICK_IMPORT) {
                InputStream in = getContentResolver().openInputStream(uri);
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
                in.close();
                DataStore store = new DataStore(this);
                JSONObject o = new JSONObject(bos.toString("UTF-8"));
                if ("scripts".equals(kind)) {
                    List<Models.Userscript> list = new ArrayList<>();
                    JSONArray arr = o.optJSONArray("scripts");
                    if (arr == null) arr = o.optJSONArray("data");
                    if (arr == null) arr = new JSONArray(bos.toString("UTF-8"));
                    for (int i = 0; i < arr.length(); i++) {
                        list.add(Models.Userscript.fromJson(arr.getJSONObject(i)));
                    }
                    store.saveScripts(list);
                } else if ("css".equals(kind)) {
                    List<Models.CssRule> list = new ArrayList<>();
                    JSONArray arr = o.optJSONArray("css");
                    if (arr == null) arr = o.optJSONArray("data");
                    if (arr == null) arr = new JSONArray(bos.toString("UTF-8"));
                    for (int i = 0; i < arr.length(); i++) {
                        list.add(Models.CssRule.fromJson(arr.getJSONObject(i)));
                    }
                    store.saveCss(list);
                } else if ("site".equals(kind)) {
                    store.importSiteConfig(o);
                } else if ("config".equals(kind)) {
                    store.importAll(o);
                }
            }
        } catch (Exception ignored) {
        }
        finish();
    }
}