package com.netmagnet.template;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.DownloadManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.view.KeyEvent;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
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
import android.widget.Toast;

import org.json.JSONObject;

import java.io.InputStream;

/**
 * Minimal standalone WebView wrapper.
 *
 * All behaviour is driven by assets/netmagnet_config.json which the generator
 * app writes while packaging the APK. This class is intentionally free of any
 * third-party dependency so the template APK stays tiny.
 */
public class TemplateActivity extends Activity {

    private WebView webView;
    private FrameLayout root;
    private ValueCallback<Uri[]> filePathCallback;
    private static final int FILE_CHOOSER_REQUEST = 1001;

    private String startUrl = "https://www.google.com";
    private String appName = "NetMagnet";
    private boolean desktopMode = false;
    private boolean adblockEnabled = true;
    private boolean cookieFooterBlockEnabled = true;
    private boolean backgroundPlaybackEnabled = false;
    private boolean jsEnabled = true;
    private String themeMode = "SYSTEM";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        loadConfig();

        if ("DARK".equals(themeMode)) {
            setTheme(android.R.style.Theme_Material_NoActionBar);
        } else if ("LIGHT".equals(themeMode)) {
            setTheme(android.R.style.Theme_Material_Light_NoActionBar);
        }

        root = new FrameLayout(this);
        root.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);

        if (backgroundPlaybackEnabled) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC);
        }

        webView = new WebView(this);
        webView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(webView);

        configureWebView();

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState);
        } else {
            webView.loadUrl(startUrl);
        }
    }

    private void loadConfig() {
        try (InputStream in = getAssets().open("netmagnet_config.json")) {
            byte[] buf = new byte[8192];
            int n;
            StringBuilder sb = new StringBuilder();
            while ((n = in.read(buf)) > 0) {
                sb.append(new String(buf, 0, n, "UTF-8"));
            }
            JSONObject json = new JSONObject(sb.toString());
            startUrl = json.optString("url", startUrl);
            appName = json.optString("name", appName);
            desktopMode = json.optBoolean("desktopMode", desktopMode);
            adblockEnabled = json.optBoolean("adblockEnabled", adblockEnabled);
            cookieFooterBlockEnabled = json.optBoolean("cookieFooterBlockEnabled", cookieFooterBlockEnabled);
            backgroundPlaybackEnabled = json.optBoolean("backgroundPlaybackEnabled", backgroundPlaybackEnabled);
            jsEnabled = json.optBoolean("jsEnabled", jsEnabled);
            themeMode = json.optString("themeMode", themeMode);
        } catch (Exception ignored) {
            // Fall back to defaults.
        }
        setTitle(appName);
    }

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    private void configureWebView() {
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(jsEnabled);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setSupportZoom(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setMediaPlaybackRequiresUserGesture(!backgroundPlaybackEnabled);

        if (desktopMode) {
            s.setUserAgentString("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                    + "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36");
            s.setUseWideViewPort(true);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
            CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true);
        }
        CookieManager.getInstance().setAcceptCookie(true);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
            WebView.setWebContentsDebuggingEnabled(false);
        }

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return handleUrl(request.getUrl().toString());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleUrl(url);
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                if (adblockEnabled) {
                    String host = request.getUrl().getHost();
                    if (host != null && AdHosts.isBlocked(host)) {
                        return new WebResourceResponse("text/plain", "utf-8",
                                new java.io.ByteArrayInputStream(new byte[0]));
                    }
                }
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                if (cookieFooterBlockEnabled) {
                    view.evaluateJavascript(CookieFooterScript.JS, null);
                }
                if ("DARK".equals(themeMode)) {
                    view.evaluateJavascript(DarkModeScript.JS, null);
                }
            }

            @Override
            public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
                handler.proceed();
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                request.grant(request.getResources());
            }

            @Override
            public boolean onShowFileChooser(WebView webView, ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (filePathCallback != null) {
                    filePathCallback.onReceiveValue(null);
                }
                filePathCallback = callback;
                try {
                    startActivityForResult(params.createIntent(), FILE_CHOOSER_REQUEST);
                    return true;
                } catch (ActivityNotFoundException e) {
                    filePathCallback = null;
                    return false;
                }
            }
        });

        webView.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String userAgent, String contentDisposition,
                                        String mimeType, long contentLength) {
                try {
                    String fileName = URLUtil.guessFileName(url, contentDisposition, mimeType);
                    DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url));
                    request.setMimeType(mimeType);
                    request.addRequestHeader("User-Agent", userAgent);
                    request.setDescription("Baixando arquivo...");
                    request.setTitle(fileName);
                    request.allowScanningByMediaScanner();
                    request.setNotificationVisibility(
                            DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                    request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName);
                    DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
                    if (dm != null) {
                        dm.enqueue(request);
                        Toast.makeText(getApplicationContext(), "Baixando " + fileName,
                                Toast.LENGTH_SHORT).show();
                    }
                } catch (Exception e) {
                    Toast.makeText(getApplicationContext(), "Falha no download",
                            Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private boolean handleUrl(String url) {
        if (url == null) {
            return false;
        }
        if (url.startsWith("http://") || url.startsWith("https://") || url.startsWith("file://")) {
            return false; // load inside the WebView
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception ignored) {
        }
        return true;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == FILE_CHOOSER_REQUEST) {
            if (filePathCallback != null) {
                filePathCallback.onReceiveValue(
                        WebChromeClient.FileChooserParams.parseResult(resultCode, data));
                filePathCallback = null;
            }
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK && webView != null && webView.canGoBack()) {
            webView.goBack();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (webView != null) {
            webView.saveState(outState);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (webView != null) {
            webView.onPause();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) {
            webView.onResume();
        }
        CookieManager.getInstance().flush();
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            root.removeView(webView);
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    /** Tiny host-based ad blocker (no external lists needed). */
    static final class AdHosts {
        private static final String[] BLOCKED = new String[]{
                "doubleclick.net",
                "googlesyndication.com",
                "googleadservices.com",
                "adservice.google.com",
                "adsystem.com",
                "adnxs.com",
                "criteo.com",
                "outbrain.com",
                "taboola.com",
                "scorecardresearch.com",
                "moatads.com",
                "amazon-adsystem.com",
                "facebook.com/tr",
                "analytics.google.com"
        };

        static boolean isBlocked(String host) {
            if (host == null) {
                return false;
            }
            String h = host.toLowerCase();
            for (String b : BLOCKED) {
                if (h.equals(b) || h.endsWith("." + b)) {
                    return true;
                }
            }
            return false;
        }
    }

    static final class CookieFooterScript {
        private CookieFooterScript() {
        }

        static final String JS =
                "(function(){" +
                        "var css='[class*=\"cookie\" i],[id*=\"cookie\" i]," +
                        "[class*=\"consent\" i],[id*=\"consent\" i]," +
                        "[class*=\"gdpr\" i],[id*=\"gdpr\" i]," +
                        "[class*=\"newsletter\" i][class*=\"popup\" i]{display:none !important;}" +
                        "var s=document.createElement('style');s.type='text/css';" +
                        "s.appendChild(document.createTextNode(css));" +
                        "document.head&&document.head.appendChild(s);" +
                        "})();";
    }

    static final class DarkModeScript {
        private DarkModeScript() {
        }

        static final String JS =
                "(function(){var css='html{filter:invert(1) hue-rotate(180deg);background:#111 !important;}" +
                        "img,video,picture,canvas,svg{filter:invert(1) hue-rotate(180deg);}' +" +
                        " ';var s=document.createElement(\"style\");s.appendChild(document.createTextNode(css));" +
                        "document.documentElement.appendChild(s);})();";
    }
}
