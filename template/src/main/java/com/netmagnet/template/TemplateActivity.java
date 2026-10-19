package com.netmagnet.template;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.DownloadManager;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.animation.TranslateAnimation;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.SslErrorHandler;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.net.http.SslError;
import android.widget.FrameLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.InputStream;

/**
 * Standalone WebView wrapper — the app that actually ships inside each
 * generated APK.
 *
 * Features ported from the hub's wrapper:
 *  - Edge-drag drawers: left = favorites + accounts, right = quick controls
 *  - Full settings SCREEN (idioma / tema / backup / sobre / privacidade)
 *  - Back / refresh / forward navigation bar + zoom slider
 *  - Native Chromium FORCE_DARK (API 29+) for the "forçar dark" toggle
 *  - Desktop mode: desktop UA, fills canvas, NO zoom on text fields
 *  - True immersive fullscreen (hides status + nav bars)
 *  - Adblock, cookie/consent blocking, background playback, JS, pinch zoom
 *  - Userscripts + custom CSS injection, blob-download + reader bridges
 *
 * Framework views only, grayscale aesthetic, zero dependencies.
 */
public class TemplateActivity extends Activity
        implements DrawerPanels.Actions, ManageDialogs.SettingsHost {

    private WebView webView;
    private FrameLayout root;
    private FrameLayout leftBox;
    private FrameLayout rightBox;
    private View scrim;
    private int drawerState = 0; // 0 none, 1 left, 2 right
    private int drawerWidthPx;
    private FrameLayout settingsOverlay;

    private DataStore store;
    private boolean fullscreen = false;
    private boolean settingsOpen = false;
    /** true enquanto há <audio>/<video> tocando (mantido pelo NetMagnetMediaBridge). */
    private volatile boolean mediaPlaying = false;
    private boolean navBarVisible = true;

    private ValueCallback<Uri[]> filePathCallback;
    private static final int FILE_CHOOSER_REQUEST = 1001;
    private static final int IMPORT_JSON_REQUEST = 1002;
    private ManageDialogs.UriHandler pendingJsonHandler;

    private android.app.AlertDialog readerDialog;

    private String startUrl = "https://www.google.com";
    private String appName = "NetMagnet";
    private String currentUrl = "";
    private String currentTitle = "";
    private TextView urlLabel;

    private static final String DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                    + "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        JSONObject config = loadConfig();
        store = new DataStore(this);
        store.seedFlags(
                config.optBoolean("desktopMode", false),
                config.optBoolean("adblockEnabled", true),
                config.optBoolean("cookieFooterBlockEnabled", true),
                config.optBoolean("backgroundPlaybackEnabled", false),
                config.optBoolean("jsEnabled", true),
                config.optString("themeMode", "SYSTEM"));
        store.seedIfNeeded(config);

        applyTheme(store.getTheme("SYSTEM"));
        super.onCreate(savedInstanceState);

        drawerWidthPx = UiKit.dp(this, 330);

        root = new FrameLayout(this) {
            private float downX;
            private boolean watching;

            @Override
            public boolean onInterceptTouchEvent(MotionEvent ev) {
                if (settingsOpen) return false;
                int action = ev.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) {
                    downX = ev.getX();
                    watching = true;
                } else if (watching && action == MotionEvent.ACTION_MOVE) {
                    float dx = ev.getX() - downX;
                    int w = getWidth();
                    if (dx > 24 && downX < 220) {
                        openLeftDrawer();
                        watching = false;
                    } else if (dx < -24 && downX > w - 220) {
                        openRightDrawer();
                        watching = false;
                    }
                } else if (action == MotionEvent.ACTION_UP
                        || action == MotionEvent.ACTION_CANCEL) {
                    watching = false;
                }
                return false;
            }
        };
        root.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);

        if (store.getFlag("backgroundPlaybackEnabled", false)) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC);
        }

        // WebView fills the screen; nav bar overlays at the bottom.
        webView = new WebView(this);
        webView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(webView);

        // Scrim
        scrim = new View(this);
        scrim.setBackgroundColor(0x59000000);
        scrim.setVisibility(View.GONE);
        scrim.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeDrawers();
            }
        });
        root.addView(scrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Left drawer — rounded on the RIGHT (outer) side.
        leftBox = new FrameLayout(this);
        leftBox.setVisibility(View.GONE);
        leftBox.setBackground(UiKit.roundOuter(UiKit.bg(this), 28, this, false));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                drawerWidthPx, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.START);
        root.addView(leftBox, lp);

        // Right drawer — rounded on the LEFT (outer) side.
        rightBox = new FrameLayout(this);
        rightBox.setVisibility(View.GONE);
        rightBox.setBackground(UiKit.roundOuter(UiKit.bg(this), 28, this, true));
        FrameLayout.LayoutParams rp = new FrameLayout.LayoutParams(
                drawerWidthPx, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.END);
        root.addView(rightBox, rp);

        // Navigation bar overlay (back / refresh / forward + zoom slider).
        buildNavBar();

        configureWebView();

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState);
        } else {
            webView.loadUrl(startUrl);
        }
        applyFullscreen(false);
    }

    private void buildNavBar() {
        final int barH = UiKit.dp(this, 56);
        FrameLayout bar = new FrameLayout(this);
        bar.setBackground(UiKit.roundTop(UiKit.surface(this), 20, this));

        LinearLayoutHolder holder = new LinearLayoutHolder();
        android.widget.LinearLayout controls = holder.create(this);
        android.widget.LinearLayout.LayoutParams ctlLp = new android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        controls.setLayoutParams(ctlLp);

        android.widget.LinearLayout row = new android.widget.LinearLayout(this);
        row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);

        android.widget.Button back = UiKit.iconButton(this, IconMap.BACK);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (webView != null && webView.canGoBack()) webView.goBack();
            }
        });
        row.addView(back);

        android.widget.Button refresh = UiKit.iconButton(this, IconMap.REFRESH);
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (webView != null) webView.reload();
            }
        });
        row.addView(refresh);

        android.widget.Button forward = UiKit.iconButton(this, IconMap.FORWARD);
        forward.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (webView != null && webView.canGoForward()) webView.goForward();
            }
        });
        row.addView(forward);

        TextView url = new TextView(this);
        url.setTextSize(11);
        url.setSingleLine(true);
        url.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        url.setTextColor(UiKit.text2(this));
        url.setGravity(Gravity.CENTER);
        android.widget.LinearLayout.LayoutParams urlLp = new android.widget.LinearLayout.LayoutParams(
                0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        url.setLayoutParams(urlLp);
        row.addView(url);
        this.urlLabel = url;

        controls.addView(row);

        // Zoom slider (Chromium-style page zoom: scales layout + fonts).
        SeekBar zoom = new SeekBar(this);
        zoom.setMax(200);
        zoom.setProgress(store.getZoomPercent());
        zoom.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
            }

            @Override
            public void onStartTrackingTouch(SeekBar sb) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar sb) {
                int pct = sb.getProgress();
                store.setZoomPercent(pct);
                applyZoom(pct);
            }
        });
        controls.addView(zoom);

        bar.addView(controls, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM));

        FrameLayout.LayoutParams barLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, barH, Gravity.BOTTOM);
        root.addView(bar, barLp);
        navBarVisible = true;
    }

    /** Applies Chromium-style page zoom via CSS zoom (scales everything). */
    private void applyZoom(int pct) {
        if (webView == null) return;
        final double factor = pct / 100.0;
        webView.evaluateJavascript(
                "(function(){try{"
                        + "document.documentElement.style.zoom='" + factor + "';"
                        + "}catch(e){}})();", null);
    }

    private boolean isDarkTheme() {
        String mode = store != null ? store.getTheme("SYSTEM") : "SYSTEM";
        if ("DARK".equals(mode)) return true;
        if ("LIGHT".equals(mode)) return false;
        return UiKit.isDark(this);
    }

    private void applyTheme(String mode) {
        boolean dark = "DARK".equals(mode)
                || ("SYSTEM".equals(mode) && UiKit.isDark(this));
        // Propaga a preferência para o UiKit ANTES de qualquer UI ser
        // construída — todas as cores (bg/surface/text/...) consultam
        // UiKit.isDark(), que agora respeita o cfg_themeMode.
        UiKit.setThemeOverride("DARK".equals(mode) ? "DARK"
                : ("LIGHT".equals(mode) ? "LIGHT" : null));
        setTheme(dark ? android.R.style.Theme_Material_NoActionBar
                : android.R.style.Theme_Material_Light_NoActionBar);
    }

    // ===== drawers =====

    private void openLeftDrawer() {
        settingsOpen = false;
        removeSettingsOverlay();
        leftBox.removeAllViews();
        leftBox.addView(DrawerPanels.buildLeft(this, store, this),
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        showDrawer(1);
    }

    private void openRightDrawer() {
        settingsOpen = false;
        removeSettingsOverlay();
        rightBox.removeAllViews();
        rightBox.addView(DrawerPanels.buildRight(this, store,
                store.getTheme("SYSTEM"), fullscreen, this),
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        showDrawer(2);
    }

    private void showDrawer(int which) {
        drawerState = which;
        scrim.setVisibility(View.VISIBLE);
        scrim.bringToFront();
        FrameLayout box = which == 1 ? leftBox : rightBox;
        box.bringToFront();
        box.setVisibility(View.VISIBLE);
        TranslateAnimation anim = new TranslateAnimation(
                which == 1 ? -drawerWidthPx : drawerWidthPx, 0, 0, 0);
        anim.setDuration(90);
        box.startAnimation(anim);
    }

    private void closeDrawers() {
        if (drawerState == 0) return;
        final FrameLayout box = drawerState == 1 ? leftBox : rightBox;
        final int which = drawerState;
        TranslateAnimation anim = new TranslateAnimation(
                0, which == 1 ? -drawerWidthPx : drawerWidthPx, 0, 0);
        anim.setDuration(70);
        box.startAnimation(anim);
        box.setVisibility(View.GONE);
        scrim.setVisibility(View.GONE);
        drawerState = 0;
    }

    private void refreshDrawers() {
        if (drawerState == 1) {
            leftBox.removeAllViews();
            leftBox.addView(DrawerPanels.buildLeft(this, store, this));
        } else if (drawerState == 2) {
            rightBox.removeAllViews();
            rightBox.addView(DrawerPanels.buildRight(this, store,
                    store.getTheme("SYSTEM"), fullscreen, this));
        }
    }

    // ===== settings SCREEN (opened from gear) =====

    private void openSettingsScreen() {
        closeDrawers();
        settingsOpen = true;
        removeSettingsOverlay();
        settingsOverlay = new FrameLayout(this);
        settingsOverlay.setBackgroundColor(UiKit.bg(this));
        settingsOverlay.addView(SettingsScreen.build(this, store, appName, this, new Runnable() {
            @Override
            public void run() {
                // Re-apply every runtime switch after the settings screen changed one.
                applyUserAgent();
                applyPinchZoom();
                applyForceDark();
                applyDesktopInputRules();
                try {
                    CookieManager.getInstance().setAcceptThirdPartyCookies(webView,
                            !store.getFlag("thirdPartyCookiesBlocked", true));
                } catch (Exception ignored) {
                }
                if (webView != null) {
                    webView.getSettings().setJavaScriptEnabled(store.getFlag("jsEnabled", true));
                    webView.getSettings().setMediaPlaybackRequiresUserGesture(
                            !store.getFlag("backgroundPlaybackEnabled", false));
                    webView.reload();
                }
            }
        }), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        // Close button (top-right).
        android.widget.Button close = UiKit.iconButton(this, IconMap.CLOSE);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                UiKit.dp(this, 48), UiKit.dp(this, 48), Gravity.TOP | Gravity.END);
        clp.setMargins(0, UiKit.dp(this, 20), UiKit.dp(this, 20), 0);
        close.setLayoutParams(clp);
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                removeSettingsOverlay();
            }
        });
        settingsOverlay.addView(close);
        settingsOverlay.bringToFront();
        root.addView(settingsOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void removeSettingsOverlay() {
        settingsOpen = false;
        if (settingsOverlay != null) {
            root.removeView(settingsOverlay);
            settingsOverlay = null;
        }
    }

    // ===== DrawerPanels.Actions =====

    @Override
    public void onSelectBookmark(Models.Bookmark bm) {
        if (bm != null && bm.url != null && !bm.url.isEmpty()) {
            webView.loadUrl(bm.url);
        }
        closeDrawers();
    }

    @Override
    public void onOpenAccounts() {
        ManageDialogs.showAccounts(this, store, new Runnable() {
            @Override
            public void run() {
                refreshDrawers();
            }
        });
    }

    @Override
    public void onAddCurrentPage() {
        Models.Account acc = store.getActiveAccount();
        if (acc == null) return;
        String url = currentUrl.isEmpty() ? startUrl : currentUrl;
        Models.Bookmark bm = new Models.Bookmark();
        bm.id = Models.newId();
        bm.accountId = acc.id;
        bm.title = currentTitle.isEmpty() ? url : currentTitle;
        bm.url = url;
        bm.iconName = "Bookmark";
        bm.colorHex = acc.colorHex;
        bm.orderIndex = store.getBookmarks(acc.id).size();
        store.saveBookmark(bm);
        Toast.makeText(this, "Favorito adicionado!", Toast.LENGTH_SHORT).show();
        refreshDrawers();
    }

    @Override
    public void onManageFavorites() {
        ManageDialogs.showFavorites(this, store, store.getActiveAccount(),
                new Runnable() {
                    @Override
                    public void run() {
                        refreshDrawers();
                    }
                });
    }

    @Override
    public void onReaderMode() {
        closeDrawers();
        webView.evaluateJavascript(WebBits.READER_EXTRACTOR_JS, null);
    }

    @Override
    public void onCycleTheme() {
        String cur = store.getTheme("SYSTEM");
        String next = "SYSTEM".equals(cur) ? "LIGHT" : ("LIGHT".equals(cur) ? "DARK" : "SYSTEM");
        store.setTheme(next);
        recreate();
    }

    @Override
    public void onToggle(String key) {
        if ("fullscreen".equals(key)) {
            fullscreen = !fullscreen;
            applyFullscreen(fullscreen);
            refreshDrawers();
            return;
        }
        boolean cur = store.getFlag(key, defaultFor(key));
        store.setFlag(key, !cur);
        if ("desktopMode".equals(key)) {
            applyUserAgent();
            applyPinchZoom();
            webView.reload();
        } else if ("jsEnabled".equals(key)) {
            webView.getSettings().setJavaScriptEnabled(!cur);
        } else if ("forceDarkEnabled".equals(key)) {
            applyForceDark();
            webView.reload();
        } else if ("thirdPartyCookiesBlocked".equals(key)) {
            CookieManager.getInstance().setAcceptThirdPartyCookies(webView, !cur);
        } else if ("backgroundPlaybackEnabled".equals(key)) {
            webView.getSettings().setMediaPlaybackRequiresUserGesture(!cur);
            if (cur) {
                getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            } else {
                getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC);
            }
            if (webView != null) webView.pauseTimers();
            webView.resumeTimers();
        } else if ("pinchZoomEnabled".equals(key)) {
            applyPinchZoom();
        }
        refreshDrawers();
    }

    private boolean defaultFor(String key) {
        if ("adblockEnabled".equals(key)) return true;
        if ("cookieFooterBlockEnabled".equals(key)) return true;
        if ("thirdPartyCookiesBlocked".equals(key)) return true;
        if ("jsEnabled".equals(key)) return true;
        if ("pinchZoomEnabled".equals(key)) return true;
        return false;
    }

    @Override
    public void onOpenExternal() {
        String url = currentUrl.isEmpty() ? startUrl : currentUrl;
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception ignored) {
        }
    }

    private void updateUrlLabel() {
        if (urlLabel != null) {
            urlLabel.setText(currentUrl.isEmpty() ? startUrl : currentUrl);
        }
    }

    @Override
    public void onShare() {
        String url = currentUrl.isEmpty() ? startUrl : currentUrl;
        String title = currentTitle.isEmpty() ? appName : currentTitle;
        try {
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(Intent.EXTRA_SUBJECT, title);
            send.putExtra(Intent.EXTRA_TEXT, title + "\n" + url);
            startActivity(Intent.createChooser(send, "Compartilhar"));
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onCopyLink() {
        String url = currentUrl.isEmpty() ? startUrl : currentUrl;
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("url", url));
        Toast.makeText(this, "Link copiado!", Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onOpenScripts() {
        ManageDialogs.showScripts(this, store, new Runnable() {
            @Override
            public void run() {
                refreshDrawers();
            }
        });
    }

    @Override
    public void onOpenCss() {
        ManageDialogs.showCss(this, store, new Runnable() {
            @Override
            public void run() {
                refreshDrawers();
            }
        });
    }

    @Override
    public void onOpenSettings() {
        openSettingsScreen();
    }

    // ===== ManageDialogs.SettingsHost =====

    @Override
    public void clearWebData() {
        if (webView != null) {
            webView.clearCache(true);
            webView.clearHistory();
        }
        try {
            CookieManager cm = CookieManager.getInstance();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                cm.removeAllCookies(null);
            } else {
                cm.removeAllCookie();
            }
        } catch (Exception ignored) {
        }
    }

    public void pickJsonFileUnused(ManageDialogs.UriHandler handler) {
        return;
    }



    // ===== config =====

    private JSONObject loadConfig() {
        JSONObject config = new JSONObject();
        try {
            InputStream in = getAssets().open("netmagnet_config.json");
            byte[] buf = new byte[8192];
            int n;
            StringBuilder sb = new StringBuilder();
            while ((n = in.read(buf)) > 0) {
                sb.append(new String(buf, 0, n, "UTF-8"));
            }
            in.close();
            config = new JSONObject(sb.toString());
            startUrl = config.optString("url", startUrl);
            appName = config.optString("name", appName);
        } catch (Exception ignored) {
        }
        setTitle(appName);
        return config;
    }

    // ===== webview =====

    private void applyUserAgent() {
        if (store.getFlag("desktopMode", false)) {
            webView.getSettings().setUserAgentString(DESKTOP_UA);
        } else {
            webView.getSettings().setUserAgentString(null);
        }
    }

    /** Desktop mode: no pinch zoom on input fields, fills canvas. */
    private void applyPinchZoom() {
        WebSettings s = webView.getSettings();
        boolean pinch = store.getFlag("pinchZoomEnabled", true) && !store.getFlag("desktopMode", false);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setSupportZoom(pinch);
        s.setBuiltInZoomControls(!store.getFlag("desktopMode", false));
        if (store.getFlag("desktopMode", false)) {
            // Desktop: fill width, no initial zoom, no form-field zoom.
            s.setUseWideViewPort(true);
            s.setLoadWithOverviewMode(true);
            s.setSupportZoom(false);
            s.setBuiltInZoomControls(false);
        }
    }

    /**
     * Desktop mode must never zoom when the user taps a text field.
     * Android zooms into <input>s below 16px, so we enforce the floor after
     * every page load (and observe late-injected forms).
     */
    private void applyDesktopInputRules() {
        if (!store.getFlag("desktopMode", false)) return;
        webView.evaluateJavascript(
                "(function(){try{"
                        + "function fix(){document.querySelectorAll('input,textarea,select')"
                        + ".forEach(function(el){var s=parseFloat(getComputedStyle(el).fontSize)"
                        + "||0; if(s<16){el.style.fontSize='16px';}});}"
                        + "fix();"
                        + "if(!window.__nmInputWatcher){window.__nmInputWatcher=1;"
                        + "new MutationObserver(fix).observe(document.body||document.documentElement,"
                        + "{childList:true,subtree:true});}"
                        + "}catch(e){}})();", null);
    }

    /**
     * Native Chromium FORCE_DARK — the same mechanism behind
     * chrome://flags/#enable-force-dark. Only paints pages that have NO
     * dark support of their own; sites that already adapt to the system
     * theme are left untouched. Never uses injected CSS.
     */
    private void applyForceDark() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return;
        try {
            WebSettings s = webView.getSettings();
            if (store.getForceDark()) {
                s.setForceDark(WebSettings.FORCE_DARK_ON);
                // Chromium's refined darkening (API 33+), invoked reflectively
                // so older API levels simply use the default heuristic.
                invokeIfPresent(s, "setForceDarkAlgorithmSupportsDarken", 2);
                invokeIfPresent(s, "setAlgorithmicDarkeningAllowed", false);
            } else {
                s.setForceDark(WebSettings.FORCE_DARK_OFF);
                invokeIfPresent(s, "setAlgorithmicDarkeningAllowed", false);
            }
        } catch (Exception ignored) {
        }
    }

    /** Calls an optional WebSettings method (API 33+) without hard-linking it. */
    private void invokeIfPresent(Object target, String method, Object arg) {
        try {
            java.lang.reflect.Method m = null;
            for (java.lang.reflect.Method c : target.getClass().getMethods()) {
                if (c.getName().equals(method) && c.getParameterTypes().length == 1
                        && c.getParameterTypes()[0] == int.class) {
                    m = c;
                    break;
                }
                if (c.getName().equals(method) && c.getParameterTypes().length == 1
                        && c.getParameterTypes()[0] == boolean.class) {
                    m = c;
                    break;
                }
            }
            if (m != null) {
                if (m.getParameterTypes()[0] == int.class) {
                    m.invoke(target, (Integer) arg);
                } else {
                    m.invoke(target, (Boolean) arg);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void applyFullscreen(boolean on) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                WindowInsetsController c = getWindow().getInsetsController();
                if (c != null) {
                    if (on) {
                        c.hide(WindowInsets.Type.statusBars()
                                | WindowInsets.Type.navigationBars());
                        c.setSystemBarsBehavior(
                                WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                    } else {
                        c.show(WindowInsets.Type.statusBars()
                                | WindowInsets.Type.navigationBars());
                    }
                }
            } catch (Exception ignored) {
            }
        } else {
            try {
                View decor = getWindow().getDecorView();
                if (on) {
                    decor.setSystemUiVisibility(
                            View.SYSTEM_UI_FLAG_FULLSCREEN
                                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                                    | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
                } else {
                    decor.setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
                }
            } catch (Exception ignored) {
            }
        }
    }

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    private void configureWebView() {
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(store.getFlag("jsEnabled", true));
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setMediaPlaybackRequiresUserGesture(
                !store.getFlag("backgroundPlaybackEnabled", false));
        applyUserAgent();
        applyPinchZoom();
        applyForceDark();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
            CookieManager.getInstance().setAcceptThirdPartyCookies(webView,
                    !store.getFlag("thirdPartyCookiesBlocked", true));
        }
        CookieManager.getInstance().setAcceptCookie(true);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
            WebView.setWebContentsDebuggingEnabled(false);
        }

        webView.addJavascriptInterface(new Object() {
            @JavascriptInterface
            public void saveBlob(String base64Data, String fileName) {
                try {
                    String clean = base64Data.contains(",")
                            ? base64Data.substring(base64Data.indexOf(",") + 1) : base64Data;
                    final byte[] bytes = Base64.decode(clean, Base64.DEFAULT);
                    saveBlobToDownloads(fileName, bytes);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            Toast.makeText(TemplateActivity.this,
                                    "Download concluído: " + fileName,
                                    Toast.LENGTH_LONG).show();
                        }
                    });
                } catch (Exception ignored) {
                }
            }
        }, "NetMagnetBlobBridge");

        webView.addJavascriptInterface(new Object() {
            @JavascriptInterface
            public void onContentExtracted(final String title, final String content) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        openReader(title, content);
                    }
                });
            }
        }, "NetMagnetReaderBridge");

        // ===== Background playback (A2): a página reporta play/pause/ended =====
        // para esta flag Java. O onPause() consulta a flag (síncrona) em vez de
        // chamar evaluateJavascript (assíncrono — o callback nunca chegaria
        // antes do pause efetivo).
        webView.addJavascriptInterface(new Object() {
            @JavascriptInterface
            public void onMediaState(boolean playing) {
                mediaPlaying = playing;
            }
        }, "NetMagnetMediaBridge");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    return false;
                }
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                } catch (Exception ignored) {
                }
                return true;
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view,
                                                              WebResourceRequest request) {
                String url = request.getUrl().toString();
                if (store.getFlag("adblockEnabled", true)
                        && WebBits.isAdOrTracker(url)) {
                    return new WebResourceResponse("text/plain", "UTF-8",
                            WebBits.emptyResponseStream());
                }
                if (store.getFlag("cookieFooterBlockEnabled", true)
                        && WebBits.isCookieConsentRequest(url)) {
                    return new WebResourceResponse("text/plain", "UTF-8",
                            WebBits.emptyResponseStream());
                }
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                currentUrl = url != null ? url : currentUrl;
                try {
                    currentTitle = view.getTitle() != null ? view.getTitle() : currentTitle;
                } catch (Exception ignored) {
                }
                if (!store.getFlag("desktopMode", false)) {
                    applyZoom(store.getZoomPercent());
                }
                applyDesktopInputRules();
                updateUrlLabel();
                // 1. Cookie banner cleaner
                if (store.getFlag("cookieFooterBlockEnabled", true)) {
                    view.evaluateJavascript(WebBits.COOKIE_BANNER_REMOVER_JS, null);
                }
                // 2. Blob bridge
                view.evaluateJavascript(WebBits.BLOB_DOWNLOAD_BRIDGE_JS, null);
                // 2b. Media state bridge (background playback): a página
                // passa a reportar play/pause/ended para a flag Java.
                view.evaluateJavascript(WebBits.MEDIA_STATE_BRIDGE_JS, null);
                // 3. Userscripts
                for (Models.Userscript script : store.getScripts()) {
                    if (script.enabled && script.code != null) {
                        view.evaluateJavascript(script.code, null);
                    }
                }
                // 4. Custom CSS
                for (Models.CssRule css : store.getCss()) {
                    if (css.enabled && css.code != null) {
                        view.evaluateJavascript(WebBits.cssInjectJs(css.code), null);
                    }
                }
            }

            @Override
            public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
                handler.proceed();
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                try {
                    currentUrl = view.getUrl() != null ? view.getUrl() : currentUrl;
                    currentTitle = view.getTitle() != null ? view.getTitle() : currentTitle;
                } catch (Exception ignored) {
                }
                updateUrlLabel();
            }

            @Override
            public void onReceivedTitle(WebView view, String title) {
                if (title != null) currentTitle = title;
            }

            @Override
            public boolean onShowFileChooser(WebView webView, ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (filePathCallback != null) filePathCallback.onReceiveValue(null);
                filePathCallback = callback;
                boolean allowMultiple = params != null
                        && params.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE;
                String mime = "*/*";
                try {
                    if (params != null && params.getAcceptTypes() != null
                            && params.getAcceptTypes().length > 0
                            && params.getAcceptTypes()[0] != null
                            && !params.getAcceptTypes()[0].isEmpty()) {
                        mime = params.getAcceptTypes()[0];
                    }
                } catch (Exception ignored) {
                }
                Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType(mime);
                if (allowMultiple) intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                try {
                    startActivityForResult(
                            Intent.createChooser(intent, "Selecionar Arquivo"),
                            FILE_CHOOSER_REQUEST);
                    return true;
                } catch (ActivityNotFoundException e) {
                    filePathCallback = null;
                    return false;
                }
            }

            @Override
            public boolean onJsAlert(WebView view, String url, String message,
                                     android.webkit.JsResult result) {
                if (store.getFlag("cookieFooterBlockEnabled", true) && message != null
                        && (message.toLowerCase().contains("cookie")
                        || message.toLowerCase().contains("consent"))) {
                    result.confirm();
                    return true;
                }
                return super.onJsAlert(view, url, message, result);
            }
        });

        webView.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String userAgent, String contentDisposition,
                                        String mimeType, long contentLength) {
                try {
                    String fileName = URLUtil.guessFileName(url, contentDisposition, mimeType);
                    DownloadManager.Request request =
                            new DownloadManager.Request(Uri.parse(url));
                    request.setMimeType(mimeType);
                    request.addRequestHeader("User-Agent", userAgent);
                    request.setTitle(fileName);
                    request.allowScanningByMediaScanner();
                    request.setNotificationVisibility(
                            DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                    request.setDestinationInExternalPublicDir(
                            Environment.DIRECTORY_DOWNLOADS, fileName);
                    DownloadManager dm = (DownloadManager) getSystemService(
                            Context.DOWNLOAD_SERVICE);
                    if (dm != null) dm.enqueue(request);
                } catch (Exception ignored) {
                }
            }
        });
    }

    private void saveBlobToDownloads(String fileName, byte[] bytes) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.MediaColumns.DISPLAY_NAME, fileName);
                values.put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream");
                values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                Uri uri = getContentResolver().insert(
                        MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                if (uri == null) return;
                java.io.OutputStream out = getContentResolver().openOutputStream(uri);
                if (out == null) return;
                out.write(bytes);
                out.close();
            }
        } catch (Exception ignored) {
        }
    }

    private void openReader(String title, String content) {
        if (readerDialog != null && readerDialog.isShowing()) readerDialog.dismiss();
        readerDialog = ManageDialogs.showReader(this,
                title != null ? title : "", content != null ? content : "");
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == FILE_CHOOSER_REQUEST) {
            if (filePathCallback != null) {
                if (resultCode == Activity.RESULT_OK && data != null) {
                    ClipData clip = data.getClipData();
                    if (clip != null && clip.getItemCount() > 0) {
                        Uri[] results = new Uri[clip.getItemCount()];
                        for (int i = 0; i < clip.getItemCount(); i++) {
                            results[i] = clip.getItemAt(i).getUri();
                        }
                        filePathCallback.onReceiveValue(results);
                    } else if (data.getData() != null) {
                        filePathCallback.onReceiveValue(new Uri[]{data.getData()});
                    } else {
                        filePathCallback.onReceiveValue(null);
                    }
                } else {
                    filePathCallback.onReceiveValue(null);
                }
                filePathCallback = null;
            }
            return;
        }
        if (requestCode == IMPORT_JSON_REQUEST) {
            if (pendingJsonHandler != null) {
                if (resultCode == Activity.RESULT_OK && data != null && data.getData() != null) {
                    pendingJsonHandler.onUri(data.getData());
                }
                pendingJsonHandler = null;
            }
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (settingsOpen) { removeSettingsOverlay(); return true; }
            if (readerDialog != null && readerDialog.isShowing()) {
                readerDialog.dismiss();
                readerDialog = null;
                return true;
            }
            if (drawerState != 0) { closeDrawers(); return true; }
            if (webView != null && webView.canGoBack()) { webView.goBack(); return true; }
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (webView != null) webView.saveState(outState);
    }

    @Override
    protected void onPause() {
        super.onPause();
        // Background playback (A2): só pausa o WebView quando NÃO há mídia
        // ativa. A flag é mantida atualizada pelo NetMagnetMediaBridge (JS
        // reporta play/pause/ended), então a consulta aqui é síncrona e
        // confiável — evaluateJavascript não serve (callback assíncrono).
        if (webView != null && !mediaPlaying) webView.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) webView.onResume();
        applyFullscreen(fullscreen);
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            try { root.removeView(webView); } catch (Exception ignored) {}
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    // Small helper to keep the nav bar construction tidy.
    private static final class LinearLayoutHolder {
        android.widget.LinearLayout create(Context ctx) {
            android.widget.LinearLayout l = new android.widget.LinearLayout(ctx);
            l.setOrientation(android.widget.LinearLayout.VERTICAL);
            return l;
        }
    }
}