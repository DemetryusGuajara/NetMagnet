package com.netmagnet.template;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Standalone replacement for the hub's Room database.
 *
 * Everything lives in SharedPreferences as JSON. On first run the store is
 * seeded from assets/netmagnet_config.json (settings + userscripts + css
 * embedded by the generator); favorites/accounts start the same way the hub
 * starts them: one default "Principal" account, no bookmarks.
 */
public final class DataStore {

    private static final String PREFS = "nm_store";
    private static final String K_SEEDED = "seeded_v1";
    private static final String K_ACCOUNTS = "accounts";
    private static final String K_BOOKMARKS = "bookmarks";
    private static final String K_SCRIPTS = "scripts";
    private static final String K_CSS = "css";
    private static final String K_ACTIVE_ACCOUNT = "active_account";

    private final SharedPreferences prefs;

    public DataStore(Context ctx) {
        prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // ===== seeding =====

    public boolean isSeeded() {
        return prefs.getBoolean(K_SEEDED, false);
    }

    /**
     * First-run seed. Settings flags always come from the config (they are
     * the generator's snapshot); lists are seeded only when empty so runtime
     * edits made inside the standalone app are never overwritten.
     */
    public void seedIfNeeded(JSONObject config) {
        if (isSeeded()) return;
        SharedPreferences.Editor ed = prefs.edit();
        // Default account, mirroring WrapperViewModel.init().
        Models.Account acc = new Models.Account();
        acc.id = Models.newId();
        acc.name = "Principal";
        acc.iconName = "Person";
        acc.colorHex = "#80D8FF";
        acc.isDefault = true;
        List<Models.Account> accounts = new ArrayList<>();
        accounts.add(acc);
        ed.putString(K_ACCOUNTS, Models.toArray(accounts).toString());
        ed.putString(K_ACTIVE_ACCOUNT, acc.id);
        ed.putString(K_BOOKMARKS, "[]");
        JSONArray scripts = config != null ? config.optJSONArray("userscripts") : null;
        ed.putString(K_SCRIPTS, scripts != null ? scripts.toString() : "[]");
        JSONArray css = config != null ? config.optJSONArray("customCss") : null;
        ed.putString(K_CSS, css != null ? css.toString() : "[]");
        ed.putBoolean(K_SEEDED, true);
        ed.apply();
    }

    // ===== settings flags (seeded from config, then user-owned) =====

    public boolean getFlag(String key, boolean def) {
        return prefs.getBoolean("cfg_" + key, def);
    }

    public void setFlag(String key, boolean value) {
        prefs.edit().putBoolean("cfg_" + key, value).apply();
    }

    public String getTheme(String def) {
        return prefs.getString("cfg_themeMode", def);
    }

    public void setTheme(String mode) {
        prefs.edit().putString("cfg_themeMode", mode).apply();
    }

    public void seedFlags(boolean desktop, boolean adblock, boolean cookie,
                          boolean background, boolean js, String theme) {
        if (prefs.contains("cfg_desktopMode")) return;
        SharedPreferences.Editor ed = prefs.edit();
        ed.putBoolean("cfg_desktopMode", desktop);
        ed.putBoolean("cfg_adblockEnabled", adblock);
        ed.putBoolean("cfg_cookieFooterBlockEnabled", cookie);
        ed.putBoolean("cfg_backgroundPlaybackEnabled", background);
        ed.putBoolean("cfg_jsEnabled", js);
        ed.putString("cfg_themeMode", theme);
        ed.putBoolean("cfg_thirdPartyCookiesBlocked", true);
        ed.putBoolean("cfg_pinchZoomEnabled", true);
        ed.putBoolean("cfg_forceDarkEnabled", false);
        ed.putInt("cfg_zoomPercent", 100);
        ed.apply();
    }

    // ===== extra flags / zoom =====

    public boolean getForceDark() { return getFlag("forceDarkEnabled", false); }

    public void setForceDark(boolean v) { setFlag("forceDarkEnabled", v); }

    public int getZoomPercent() { return prefs.getInt("cfg_zoomPercent", 100); }

    public void setZoomPercent(int pct) {
        prefs.edit().putInt("cfg_zoomPercent", pct).apply();
    }

    public String getLanguage() { return prefs.getString("cfg_language", "system"); }

    public void setLanguage(String lang) {
        prefs.edit().putString("cfg_language", lang).apply();
    }

    /** Site config export: accounts + active-account bookmarks (no cookies). */
    public JSONObject exportSiteConfig() {
        JSONObject o = new JSONObject();
        try {
            JSONArray accounts = new JSONArray();
            Models.Account active = getActiveAccount();
            for (Models.Account a : getAccounts()) {
                JSONObject ao = a.toJson();
                ao.put("active", a.id.equals(active != null ? active.id : ""));
                accounts.put(ao);
            }
            o.put("accounts", accounts);
            JSONArray bookmarks = new JSONArray();
            if (active != null) {
                for (Models.Bookmark b : getBookmarks(active.id)) {
                    bookmarks.put(b.toJson());
                }
            }
            o.put("bookmarks", bookmarks);
            o.put("activeAccount", active != null ? active.id : "");
        } catch (Exception ignored) {
        }
        return o;
    }

    /** Site config import: replaces accounts + active-account bookmarks. */
    public void importSiteConfig(JSONObject o) {
        try {
            SharedPreferences.Editor ed = prefs.edit();
            JSONArray accounts = o.optJSONArray("accounts");
            ed.putString(K_ACCOUNTS, accounts != null ? accounts.toString() : "[]");
            JSONArray bookmarks = o.optJSONArray("bookmarks");
            List<Models.Bookmark> all = new ArrayList<>();
            String activeId = o.optString("activeAccount", "");
            if (bookmarks != null) {
                for (int i = 0; i < bookmarks.length(); i++) {
                    Models.Bookmark b = Models.Bookmark.fromJson(bookmarks.getJSONObject(i));
                    b.accountId = activeId;
                    b.orderIndex = i;
                    all.add(b);
                }
            }
            ed.putString(K_BOOKMARKS, Models.toArray(all).toString());
            if (activeId.isEmpty()) {
                activeId = getAccounts().isEmpty() ? "" : getAccounts().get(0).id;
            }
            ed.putString(K_ACTIVE_ACCOUNT, activeId);
            ed.putBoolean(K_SEEDED, true);
            ed.apply();
        } catch (Exception ignored) {
        }
    }

    /** Reorders bookmarks by the given id order. */
    public void reorderBookmarks(List<String> orderedIds) {
        List<Models.Bookmark> all = Models.bookmarkList(prefs.getString(K_BOOKMARKS, "[]"));
        for (int i = 0; i < orderedIds.size(); i++) {
            final String id = orderedIds.get(i);
            for (int j = 0; j < all.size(); j++) {
                if (all.get(j).id.equals(id)) {
                    all.get(j).orderIndex = i;
                    break;
                }
            }
        }
        persistBookmarks(all);
    }

    /** Reorders userscripts by the given id order. */
    public void reorderScripts(List<String> orderedIds) {
        List<Models.Userscript> all = Models.scriptList(prefs.getString(K_SCRIPTS, "[]"));
        // Reorder in place by rebuilding the array in the given id order,
        // appending any not mentioned (keeps everything).
        java.util.List<Models.Userscript> ordered = new ArrayList<>();
        for (String id : orderedIds) {
            for (Models.Userscript s : all) {
                if (s.id.equals(id)) { ordered.add(s); break; }
            }
        }
        for (Models.Userscript s : all) {
            if (!orderedIds.contains(s.id)) ordered.add(s);
        }
        saveScripts(ordered);
    }

    /** Reorders css rules by the given id order. */
    public void reorderCss(List<String> orderedIds) {
        List<Models.CssRule> all = Models.cssList(prefs.getString(K_CSS, "[]"));
        java.util.List<Models.CssRule> ordered = new ArrayList<>();
        for (String id : orderedIds) {
            for (Models.CssRule c : all) {
                if (c.id.equals(id)) { ordered.add(c); break; }
            }
        }
        for (Models.CssRule c : all) {
            if (!orderedIds.contains(c.id)) ordered.add(c);
        }
        saveCss(ordered);
    }

    // ===== accounts =====

    public List<Models.Account> getAccounts() {
        return Models.accountList(prefs.getString(K_ACCOUNTS, "[]"));
    }

    public void saveAccounts(List<Models.Account> accounts) {
        prefs.edit().putString(K_ACCOUNTS, Models.toArray(accounts).toString()).apply();
    }

    public Models.Account getActiveAccount() {
        String id = prefs.getString(K_ACTIVE_ACCOUNT, null);
        List<Models.Account> all = getAccounts();
        if (id != null) {
            for (Models.Account a : all) {
                if (id.equals(a.id)) return a;
            }
        }
        for (Models.Account a : all) {
            if (a.isDefault) {
                setActiveAccountId(a.id);
                return a;
            }
        }
        if (!all.isEmpty()) {
            setActiveAccountId(all.get(0).id);
            return all.get(0);
        }
        return null;
    }

    public void setActiveAccountId(String id) {
        prefs.edit().putString(K_ACTIVE_ACCOUNT, id).apply();
    }

    // ===== bookmarks (ordered per account) =====

    public List<Models.Bookmark> getBookmarks(String accountId) {
        List<Models.Bookmark> out = new ArrayList<>();
        for (Models.Bookmark b : Models.bookmarkList(prefs.getString(K_BOOKMARKS, "[]"))) {
            if (accountId != null && accountId.equals(b.accountId)) out.add(b);
        }
        Collections.sort(out, new Comparator<Models.Bookmark>() {
            @Override
            public int compare(Models.Bookmark a, Models.Bookmark b) {
                return Integer.compare(a.orderIndex, b.orderIndex);
            }
        });
        return out;
    }

    public void saveBookmark(Models.Bookmark bm) {
        List<Models.Bookmark> all = Models.bookmarkList(prefs.getString(K_BOOKMARKS, "[]"));
        boolean replaced = false;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id.equals(bm.id)) {
                all.set(i, bm);
                replaced = true;
                break;
            }
        }
        if (!replaced) all.add(bm);
        persistBookmarks(all);
    }

    public void deleteBookmark(String id) {
        List<Models.Bookmark> all = Models.bookmarkList(prefs.getString(K_BOOKMARKS, "[]"));
        for (int i = all.size() - 1; i >= 0; i--) {
            if (all.get(i).id.equals(id)) all.remove(i);
        }
        persistBookmarks(all);
    }

    public void deleteBookmarksForAccount(String accountId) {
        List<Models.Bookmark> all = Models.bookmarkList(prefs.getString(K_BOOKMARKS, "[]"));
        for (int i = all.size() - 1; i >= 0; i--) {
            if (accountId.equals(all.get(i).accountId)) all.remove(i);
        }
        persistBookmarks(all);
    }

    private void persistBookmarks(List<Models.Bookmark> all) {
        prefs.edit().putString(K_BOOKMARKS, Models.toArray(all).toString()).apply();
    }

    /** Merges a (possibly reordered) list back into the full store. */
    public void saveBookmarkList(List<Models.Bookmark> bookmarks) {
        List<Models.Bookmark> all = Models.bookmarkList(prefs.getString(K_BOOKMARKS, "[]"));
        for (Models.Bookmark b : bookmarks) {
            boolean replaced = false;
            for (int i = 0; i < all.size(); i++) {
                if (all.get(i).id.equals(b.id)) {
                    all.set(i, b);
                    replaced = true;
                    break;
                }
            }
            if (!replaced) all.add(b);
        }
        persistBookmarks(all);
    }

    // ===== userscripts / css =====

    public List<Models.Userscript> getScripts() {
        return Models.scriptList(prefs.getString(K_SCRIPTS, "[]"));
    }

    public void saveScripts(List<Models.Userscript> scripts) {
        prefs.edit().putString(K_SCRIPTS, Models.toArray(scripts).toString()).apply();
    }

    public List<Models.CssRule> getCss() {
        return Models.cssList(prefs.getString(K_CSS, "[]"));
    }

    public void saveCss(List<Models.CssRule> css) {
        prefs.edit().putString(K_CSS, Models.toArray(css).toString()).apply();
    }

    // ===== backup / restore =====

    public JSONObject exportAll() {
        JSONObject o = new JSONObject();
        try {
            o.put("accounts", new JSONArray(prefs.getString(K_ACCOUNTS, "[]")));
            o.put("bookmarks", new JSONArray(prefs.getString(K_BOOKMARKS, "[]")));
            o.put("scripts", new JSONArray(prefs.getString(K_SCRIPTS, "[]")));
            o.put("css", new JSONArray(prefs.getString(K_CSS, "[]")));
            o.put("activeAccount", prefs.getString(K_ACTIVE_ACCOUNT, ""));
            JSONObject flags = new JSONObject();
            flags.put("desktopMode", getFlag("desktopMode", false));
            flags.put("adblockEnabled", getFlag("adblockEnabled", true));
            flags.put("cookieFooterBlockEnabled", getFlag("cookieFooterBlockEnabled", true));
            flags.put("backgroundPlaybackEnabled", getFlag("backgroundPlaybackEnabled", false));
            flags.put("jsEnabled", getFlag("jsEnabled", true));
            flags.put("themeMode", getTheme("SYSTEM"));
            o.put("flags", flags);
        } catch (Exception ignored) {
        }
        return o;
    }

    public boolean importAll(JSONObject o) {
        try {
            SharedPreferences.Editor ed = prefs.edit();
            ed.putString(K_ACCOUNTS, o.optJSONArray("accounts") != null
                    ? o.optJSONArray("accounts").toString() : "[]");
            ed.putString(K_BOOKMARKS, o.optJSONArray("bookmarks") != null
                    ? o.optJSONArray("bookmarks").toString() : "[]");
            ed.putString(K_SCRIPTS, o.optJSONArray("scripts") != null
                    ? o.optJSONArray("scripts").toString() : "[]");
            ed.putString(K_CSS, o.optJSONArray("css") != null
                    ? o.optJSONArray("css").toString() : "[]");
            ed.putString(K_ACTIVE_ACCOUNT, o.optString("activeAccount", ""));
            JSONObject flags = o.optJSONObject("flags");
            if (flags != null) {
                ed.putBoolean("cfg_desktopMode", flags.optBoolean("desktopMode", false));
                ed.putBoolean("cfg_adblockEnabled", flags.optBoolean("adblockEnabled", true));
                ed.putBoolean("cfg_cookieFooterBlockEnabled",
                        flags.optBoolean("cookieFooterBlockEnabled", true));
                ed.putBoolean("cfg_backgroundPlaybackEnabled",
                        flags.optBoolean("backgroundPlaybackEnabled", false));
                ed.putBoolean("cfg_jsEnabled", flags.optBoolean("jsEnabled", true));
                ed.putString("cfg_themeMode", flags.optString("themeMode", "SYSTEM"));
            }
            ed.putBoolean(K_SEEDED, true);
            ed.apply();
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
