package com.netmagnet.template;

import com.netmagnet.template.R;

/**
 * Maps the approved 60-icon minimal pack (same source as the generator's
 * IconPickerDialog: material-design-icons production 24px) plus the chrome
 * icons to bundled VectorDrawables.
 *
 * VectorDrawable assets are preferred; DrawableCompat keeps the tinting
 * correct on every supported API level (we support minSdk 24).
 */
public final class IconMap {

    private IconMap() {
    }

    // ===== the 60 approved icons =====
    public static final int[] PACK_ORDER = {
            R.drawable.nm_public, R.drawable.nm_home, R.drawable.nm_star,
            R.drawable.nm_bookmark, R.drawable.nm_favorite, R.drawable.nm_search,
            R.drawable.nm_code, R.drawable.nm_terminal, R.drawable.nm_cloud,
            R.drawable.nm_folder, R.drawable.nm_email, R.drawable.nm_chat,
            R.drawable.nm_forum, R.drawable.nm_send, R.drawable.nm_call,
            R.drawable.nm_camera, R.drawable.nm_video, R.drawable.nm_headphones,
            R.drawable.nm_music, R.drawable.nm_movie, R.drawable.nm_tv,
            R.drawable.nm_radio, R.drawable.nm_games, R.drawable.nm_article,
            R.drawable.nm_book, R.drawable.nm_newspaper, R.drawable.nm_school,
            R.drawable.nm_work, R.drawable.nm_business, R.drawable.nm_bank,
            R.drawable.nm_cart, R.drawable.nm_bag, R.drawable.nm_store,
            R.drawable.nm_money, R.drawable.nm_trending, R.drawable.nm_analytics,
            R.drawable.nm_dashboard, R.drawable.nm_settings, R.drawable.nm_build,
            R.drawable.nm_palette, R.drawable.nm_brush,
            R.drawable.nm_notifications, R.drawable.nm_schedule,
            R.drawable.nm_event, R.drawable.nm_location, R.drawable.nm_map,
            R.drawable.nm_explore, R.drawable.nm_car, R.drawable.nm_flight,
            R.drawable.nm_restaurant, R.drawable.nm_cafe,
            R.drawable.nm_fitness, R.drawable.nm_lock, R.drawable.nm_security,
            R.drawable.nm_shield, R.drawable.nm_key, R.drawable.nm_pets,
            R.drawable.nm_person, R.drawable.nm_group, R.drawable.nm_download
    };

    public static final String[] PACK_NAMES = {
            "Public", "Home", "Star", "Bookmark", "Favorite", "Search",
            "Code", "Terminal", "Cloud", "Folder", "Email", "Chat",
            "Forum", "Send", "Call", "Camera", "Video", "Headphones",
            "Music", "Movie", "TV", "Radio", "Games", "Article",
            "Book", "Newspaper", "School", "Work", "Business", "Bank",
            "Cart", "Bag", "Store", "Money", "Trending", "Analytics",
            "Dashboard", "Settings", "Build", "Palette", "Brush",
            "Notifications", "Schedule", "Event", "Location", "Map",
            "Explore", "Car", "Flight", "Restaurant", "Cafe",
            "Fitness", "Lock", "Security", "Shield", "Key", "Pets",
            "Person", "Group", "Download"
    };

    public static int packRes(String name) {
        if (name != null) {
            for (int i = 0; i < PACK_NAMES.length; i++) {
                if (PACK_NAMES[i].equalsIgnoreCase(name)) return PACK_ORDER[i];
            }
            // Legacy Unicode glyphs saved by older builds.
            int legacy = fromGlyph(name);
            if (legacy != R.drawable.nm_bookmark) return legacy;
        }
        return R.drawable.nm_public;
    }

    public static String packName(int res) {
        for (int i = 0; i < PACK_ORDER.length; i++) {
            if (PACK_ORDER[i] == res) return PACK_NAMES[i];
        }
        return "Public";
    }

    // ===== chrome =====
    public static final int DELETE = R.drawable.nm_delete;
    public static final int REFRESH = R.drawable.nm_refresh;
    public static final int BACK = R.drawable.nm_arrow_back;
    public static final int FORWARD = R.drawable.nm_arrow_forward;
    public static final int CLOSE = R.drawable.nm_close;
    public static final int ADD = R.drawable.nm_add;
    public static final int EDIT = R.drawable.nm_edit;
    public static final int SHARE = R.drawable.nm_share;
    public static final int OPEN_NEW = R.drawable.nm_open_in_new;
    public static final int BUG = R.drawable.nm_bug;
    public static final int ZOOM = R.drawable.nm_zoom;
    public static final int MENU = R.drawable.nm_menu;
    public static final int LANGUAGE = R.drawable.nm_language;
    public static final int READER = R.drawable.nm_reader;
    public static final int COOKIE = R.drawable.nm_cookie;
    public static final int DARKMODE = R.drawable.nm_darkmode;
    public static final int DESKTOP = R.drawable.nm_desktop;
    public static final int FULLSCREEN = R.drawable.nm_fullscreen;
    public static final int DRAG = R.drawable.nm_drag;
    public static final int LINK = R.drawable.nm_link;
    public static final int SAVE = R.drawable.nm_save;
    public static final int ANDROID = R.drawable.nm_android;
    public static final int COPY = R.drawable.nm_content_copy;
    public static final int FLAG = R.drawable.nm_flag;
    public static final int LIST = R.drawable.nm_view_list;
    public static final int INFO = R.drawable.nm_info;
    public static final int ACCOUNT = R.drawable.nm_account_circle;
    public static final int BRIGHT_2 = R.drawable.nm_brightness_2;
    public static final int BRIGHT_4 = R.drawable.nm_brightness_4;
    public static final int BRIGHT_7 = R.drawable.nm_brightness_7;
    public static final int SHIELD = R.drawable.nm_shield;
    public static final int LOCK = R.drawable.nm_lock;
    public static final int DOWNLOAD = R.drawable.nm_download;
    public static final int TERMINAL = R.drawable.nm_terminal;
    public static final int PALETTE = R.drawable.nm_palette;
    public static final int CODE = R.drawable.nm_code;
    public static final int SETTINGS_V = R.drawable.nm_settings;
    public static final int CHECK = R.drawable.nm_check;
    public static final int TEXT_SMALL = R.drawable.nm_format_size;
    public static final int TEXT_LARGE = R.drawable.nm_format_size;

    /** Resolves a legacy Unicode glyph stored in the datastore to a pack icon. */
    public static int fromGlyph(String glyph) {
        if (glyph == null || glyph.isEmpty()) return R.drawable.nm_bookmark;
        switch (glyph) {
            case "\u2605": return R.drawable.nm_star;
            case "\u271A": return R.drawable.nm_add;
            case "\u2630": return R.drawable.nm_menu;
            case "\u21BB": return R.drawable.nm_refresh;
            case "\u2190": return R.drawable.nm_arrow_back;
            case "\u2192": return R.drawable.nm_arrow_forward;
            case "\u2191": return R.drawable.nm_arrow_back;
            case "\u2193": return R.drawable.nm_arrow_forward;
            case "\u2699": return R.drawable.nm_settings;
            case "\u2600": return R.drawable.nm_brightness_7;
            case "\u263E": return R.drawable.nm_brightness_2;
            case "\u2715": return R.drawable.nm_close;
            case "\u270E": return R.drawable.nm_edit;
            case "\u27C2": return R.drawable.nm_delete;
            case "\u21E9": return R.drawable.nm_download;
            case "\u29C9": return R.drawable.nm_content_copy;
            case "\u2197": return R.drawable.nm_open_in_new;
            case "\u2691": return R.drawable.nm_flag;
            case "\u2317": return R.drawable.nm_code;
            default: return R.drawable.nm_bookmark;
        }
    }
}