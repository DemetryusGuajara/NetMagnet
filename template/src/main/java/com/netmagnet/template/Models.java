package com.netmagnet.template;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Plain data holders mirroring the hub's Room entities (Account / Bookmark /
 * Userscript / CustomCss), serialized as JSON inside SharedPreferences.
 * No dependencies: org.json ships with Android.
 */
public final class Models {

    private Models() {
    }

    public static String newId() {
        return UUID.randomUUID().toString();
    }

    public static final class Account {
        public String id;
        public String name;
        public String iconName = "Person";
        public String colorHex = "#80D8FF";
        public boolean isDefault = false;

        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("id", id);
                o.put("name", name);
                o.put("icon", iconName);
                o.put("color", colorHex);
                o.put("def", isDefault);
            } catch (Exception ignored) {
            }
            return o;
        }

        public static Account fromJson(JSONObject o) {
            Account a = new Account();
            a.id = o.optString("id", newId());
            a.name = o.optString("name", "Conta");
            a.iconName = o.optString("icon", "Person");
            a.colorHex = o.optString("color", "#80D8FF");
            a.isDefault = o.optBoolean("def", false);
            return a;
        }
    }

    public static final class Bookmark {
        public String id;
        public String accountId;
        public String title;
        public String url;
        public String iconName = "Bookmark";
        public String colorHex = "#80D8FF";
        public int orderIndex = 0;

        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("id", id);
                o.put("accountId", accountId);
                o.put("title", title);
                o.put("url", url);
                o.put("icon", iconName);
                o.put("color", colorHex);
                o.put("order", orderIndex);
            } catch (Exception ignored) {
            }
            return o;
        }

        public static Bookmark fromJson(JSONObject o) {
            Bookmark b = new Bookmark();
            b.id = o.optString("id", newId());
            b.accountId = o.optString("accountId", "");
            b.title = o.optString("title", "");
            b.url = o.optString("url", "");
            b.iconName = o.optString("icon", "Bookmark");
            b.colorHex = o.optString("color", "#80D8FF");
            b.orderIndex = o.optInt("order", 0);
            return b;
        }
    }

    public static final class Userscript {
        public String id;
        public String name;
        public String code;
        public boolean enabled = true;

        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("id", id);
                o.put("name", name);
                o.put("code", code);
                o.put("enabled", enabled);
            } catch (Exception ignored) {
            }
            return o;
        }

        public static Userscript fromJson(JSONObject o) {
            Userscript s = new Userscript();
            s.id = o.optString("id", newId());
            s.name = o.optString("name", "Script");
            s.code = o.optString("code", "");
            s.enabled = o.optBoolean("enabled", true);
            return s;
        }
    }

    public static final class CssRule {
        public String id;
        public String name;
        public String code;
        public boolean enabled = true;

        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("id", id);
                o.put("name", name);
                o.put("code", code);
                o.put("enabled", enabled);
            } catch (Exception ignored) {
            }
            return o;
        }

        public static CssRule fromJson(JSONObject o) {
            CssRule c = new CssRule();
            c.id = o.optString("id", newId());
            c.name = o.optString("name", "Estilo");
            c.code = o.optString("code", "");
            c.enabled = o.optBoolean("enabled", true);
            return c;
        }
    }

    public static JSONArray toArray(List<? extends Object> items) {
        JSONArray arr = new JSONArray();
        for (Object it : items) {
            try {
                if (it instanceof Account) arr.put(((Account) it).toJson());
                else if (it instanceof Bookmark) arr.put(((Bookmark) it).toJson());
                else if (it instanceof Userscript) arr.put(((Userscript) it).toJson());
                else if (it instanceof CssRule) arr.put(((CssRule) it).toJson());
            } catch (Exception ignored) {
            }
        }
        return arr;
    }

    public static List<Account> accountList(String json) {
        List<Account> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) out.add(Account.fromJson(arr.getJSONObject(i)));
        } catch (Exception ignored) {
        }
        return out;
    }

    public static List<Bookmark> bookmarkList(String json) {
        List<Bookmark> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) out.add(Bookmark.fromJson(arr.getJSONObject(i)));
        } catch (Exception ignored) {
        }
        return out;
    }

    public static List<Userscript> scriptList(String json) {
        List<Userscript> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) out.add(Userscript.fromJson(arr.getJSONObject(i)));
        } catch (Exception ignored) {
        }
        return out;
    }

    public static List<CssRule> cssList(String json) {
        List<CssRule> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) out.add(CssRule.fromJson(arr.getJSONObject(i)));
        } catch (Exception ignored) {
        }
        return out;
    }
}
