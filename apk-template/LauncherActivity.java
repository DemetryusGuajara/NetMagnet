package com.netmagnet.template;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Base64;
import android.util.Log;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.net.URL;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * LauncherActivity for generated standalone WebApp APKs.
 * Reads configuration from assets/netmagnet_config.json and launches a full WebView
 * with all NetMagnet features: adblock, cookie blocking, blob downloads, background playback, etc.
 */
public class LauncherActivity extends Activity {

    private static final String TAG = "NetMagnetLauncher";
    private WebView webView;
    private JSONObject config;
    private String appId;
    private String appName;
    private String appUrl;
    private String packageName;
    private boolean desktopMode = false;
    private boolean adblockEnabled = true;
    private boolean cookieBlockerEnabled = true;
    private boolean backgroundPlaybackEnabled = false;
    private boolean jsEnabled = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        // Hide title bar
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        
        // Load config from assets
        loadConfig();
        
        if (config == null) {
            Toast.makeText(this, "Configuração não encontrada", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        
        // Parse config
        parseConfig();
        
        // Setup WebView
        setupWebView();
        
        setContentView(webView);
        
        // Load initial URL
        webView.loadUrl(appUrl);
    }

    private void loadConfig() {
        try {
            AssetManager assets = getAssets();
            InputStream is = assets.open("netmagnet_config.json");
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            int nRead;
            byte[] data = new byte[16384];
            while ((nRead = is.read(data, 0, data.length)) != -1) {
                buffer.write(data, 0, nRead);
            }
            buffer.flush();
            String json = buffer.toString("UTF-8");
            config = new JSONObject(json);
        } catch (Exception e) {
            Log.e(TAG, "Failed to load config", e);
        }
    }

    private void parseConfig() {
        try {
            appId = config.optString("id", "");
            appName = config.optString("name", "NetMagnet");
            appUrl = config.optString("url", "https://google.com");
            packageName = config.optString("package", getPackageName());
            desktopMode = config.optBoolean("desktopMode", false);
            adblockEnabled = config.optBoolean("adblockEnabled", true);
            cookieBlockerEnabled = config.optBoolean("cookieBlockerEnabled", true);
            backgroundPlaybackEnabled = config.optBoolean("backgroundPlayback", false);
            jsEnabled = config.optBoolean("jsEnabled", true);
            
            setTitle(appName);
        } catch (Exception e) {
            Log.e(TAG, "Failed to parse config", e);
        }
    }

    private void setupWebView() {
        webView = new WebView(this);
        webView.setLayoutParams(new android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT));
        
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(jsEnabled);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setSupportZoom(true);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setAllowContentAccess(true);
        settings.setAllowFileAccessFromFileURLs(true);
        settings.setAllowUniversalAccessFromFileURLs(true);
        
        // Enable mixed content
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            settings.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        }
        
        // Desktop mode user-agent
        if (desktopMode) {
            settings.setUserAgentString("Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36");
        }
        
        // Force dark mode
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                settings.setForceDark(WebSettings.FORCE_DARK_ON);
            } catch (Exception ignored) {}
        }
        
        // JavaScript interfaces for blob downloads and reader mode
        webView.addJavascriptInterface(new BlobBridge(), "NetMagnetBlobBridge");
        webView.addJavascriptInterface(new ReaderBridge(), "NetMagnetReaderBridge");
        
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                super.onProgressChanged(view, newProgress);
                // Could show progress in status bar
            }
            
            @Override
            public boolean onShowFileChooser(WebView webView, ValueCallback<Uri[]> filePathCallback,
                    WebChromeClient.FileChooserParams fileChooserParams) {
                Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType(fileChooserParams.getAcceptTypes()[0]);
                if (fileChooserParams.getMode() == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE) {
                    intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                }
                startActivityForResult(Intent.createChooser(intent, "Selecionar Arquivo"), 
                    new FileChooserCallback(filePathCallback));
                return true;
            }
            
            @Override
            public boolean onJsAlert(WebView view, String url, String message, android.webkit.JsResult result) {
                if (cookieBlockerEnabled && message != null && 
                    (message.toLowerCase().contains("cookie") || message.toLowerCase().contains("consent"))) {
                    result.confirm();
                    return true;
                }
                return super.onJsAlert(view, url, message, result);
            }
        });
        
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    return false;
                }
                try {
                    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                    startActivity(intent);
                    return true;
                } catch (Exception e) {
                    return true;
                }
            }
            
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                
                if (adblockEnabled && isAdOrTracker(url)) {
                    return createEmptyResponse();
                }
                if (cookieBlockerEnabled && isCookieConsentRequest(url)) {
                    return createEmptyResponse();
                }
                return super.shouldInterceptRequest(view, request);
            }
            
            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                
                // Inject cookie banner remover
                if (cookieBlockerEnabled) {
                    view.evaluateJavascript(getCookieBannerRemoverJS(), null);
                }
                
                // Inject blob download bridge
                view.evaluateJavascript(getBlobDownloadBridgeJS(), null);
                
                // Inject force dark CSS if needed
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || 
                    webView.getSettings().getForceDark() == WebSettings.FORCE_DARK_OFF) {
                    view.evaluateJavascript(getForceDarkCSS(), null);
                }
            }
        });
        
        // Enable background audio playback
        if (backgroundPlaybackEnabled) {
            webView.getSettings().setMediaPlaybackRequiresUserGesture(false);
        }
    }
    
    // File chooser callback helper
    private static class FileChooserCallback implements Runnable {
        private final ValueCallback<Uri[]> callback;
        private final int requestCode;
        
        FileChooserCallback(ValueCallback<Uri[]> callback) {
            this.callback = callback;
            this.requestCode = 1001; // Fixed request code
        }
        
        @Override
        public void run() {
            // This will be called from onActivityResult
        }
    }
    
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 1001) {
            // Find the blob bridge callback via reflection or store it
            // Simplified: we need to store the callback in a static field
            if (BlobBridge.fileChooserCallback != null) {
                if (resultCode == RESULT_OK && data != null) {
                    java.util.ArrayList<Uri> results = new java.util.ArrayList<>();
                    if (data.getClipData() != null) {
                        for (int i = 0; i < data.getClipData().getItemCount(); i++) {
                            results.add(data.getClipData().getItemAt(i).getUri());
                        }
                    } else if (data.getData() != null) {
                        results.add(data.getData());
                    }
                    BlobBridge.fileChooserCallback.onReceiveValue(results.toArray(new Uri[0]));
                } else {
                    BlobBridge.fileChooserCallback.onReceiveValue(null);
                }
                BlobBridge.fileChooserCallback = null;
            }
        }
    }

    // Blob download bridge
    public static class BlobBridge {
        public static ValueCallback<Uri[]> fileChooserCallback;
        
        @JavascriptInterface
        public void saveBlob(String base64Data, String fileName) {
            try {
                String cleanData = base64Data.contains(",") ? 
                    base64Data.substring(base64Data.indexOf(",") + 1) : base64Data;
                byte[] bytes = Base64.decode(cleanData, Base64.DEFAULT);
                
                // Save to Downloads
                File downloadsDir = android.os.Environment.getExternalStoragePublicDirectory(
                    android.os.Environment.DIRECTORY_DOWNLOADS);
                File file = new File(downloadsDir, fileName);
                FileOutputStream fos = new FileOutputStream(file);
                fos.write(bytes);
                fos.close();
                
                // Notify user
                runOnUiThread(() -> {
                    Toast.makeText(LauncherActivity.this, "Download: " + fileName, Toast.LENGTH_LONG).show();
                });
            } catch (Exception e) {
                Log.e(TAG, "Blob save failed", e);
            }
        }
    }
    
    // Reader mode bridge
    public static class ReaderBridge {
        @JavascriptInterface
        public void onContentExtracted(String title, String content) {
            // Could open reader mode view
        }
    }

    private boolean isAdOrTracker(String url) {
        String lower = url.toLowerCase();
        String[] adDomains = {
            "doubleclick.net", "google-analytics.com", "googlesyndication.com",
            "googleadservices.com", "adnxs.com", "facebook.net", "scorecardresearch.com",
            "criteo.com", "outbrain.com", "taboola.com"
        };
        for (String domain : adDomains) {
            if (lower.contains(domain)) return true;
        }
        return false;
    }
    
    private boolean isCookieConsentRequest(String url) {
        String lower = url.toLowerCase();
        String[] cookieDomains = {
            "onetrust.com", "cookiebot.com", "quantcast.mgr.consensu.org",
            "didomi.io", "trustarc.com", "usercentrics.eu", "iubenda.com", "cmp.osano.com"
        };
        for (String domain : cookieDomains) {
            if (lower.contains(domain)) return true;
        }
        return lower.contains("cookie") && lower.contains("consent") ||
               lower.contains("banner.js") || lower.contains("cmp.js");
    }
    
    private WebResourceResponse createEmptyResponse() {
        return new WebResourceResponse("text/plain", "UTF-8", new java.io.ByteArrayInputStream(new byte[0]));
    }
    
    private String getCookieBannerRemoverJS() {
        return "(function() {" +
            "var css = `" +
            "[id*='cookie' i]:not(body):not(html), [class*='cookie' i]:not(body):not(html)," +
            "[id*='consent' i]:not(body):not(html), [class*='consent' i]:not(body):not(html)," +
            "[aria-label*='cookie' i], #cmpbox, #onetrust-consent-sdk, .cc-banner, .cookie-notice," +
            "#CybotCookiebotDialog, #qc-cmp2-container, .didomi-popup-open," +
            ".iubenda-cs-container, .eu-cookie-compliance-default {" +
            "display: none !important; visibility: hidden !important; opacity: 0 !important; pointer-events: none !important;" +
            "} body { overflow: auto !important; position: static !important; }" +
            "`; var style = document.createElement('style'); style.type = 'text/css';" +
            "style.appendChild(document.createTextNode(css));" +
            "(document.head || document.documentElement).appendChild(style);" +
            "})();";
    }
    
    private String getBlobDownloadBridgeJS() {
        return "(function() {" +
            "if (window._netmagnet_blob_injected) return; window._netmagnet_blob_injected = true;" +
            "var originalClick = HTMLAnchorElement.prototype.click;" +
            "HTMLAnchorElement.prototype.click = function() {" +
            "if (this.href && this.href.startsWith('blob:')) {" +
            "var filename = this.download || 'download_' + Date.now();" +
            "fetch(this.href).then(function(res) { return res.blob(); })" +
            ".then(function(blob) { var reader = new FileReader();" +
            "reader.onloadend = function() { if (window.NetMagnetBlobBridge) {" +
            "window.NetMagnetBlobBridge.saveBlob(reader.result, filename); } };" +
            "reader.readAsDataURL(blob); }).catch(function(err) { console.error(err); });" +
            "} return originalClick.apply(this, arguments); }; })();";
    }
    
    private String getForceDarkCSS() {
        return "(function() {" +
            "var id = 'netmagnet_dark_override'; if (document.getElementById(id)) return;" +
            "var style = document.createElement('style'); style.id = id;" +
            "style.textContent = `" +
            "html, body { background-color: #121212 !important; color: #E0E0E0 !important; }" +
            "p, span, h1, h2, h3, h4, h5, h6, li, label, strong, b, em { color: #E0E0E0 !important; }" +
            "a { color: #80D8FF !important; }" +
            "input, textarea, select { background-color: #1E1E1E !important; color: #FFFFFF !important; border-color: #444 !important; }" +
            "div:not([class*='button']):not([class*='btn']), section, article, nav, header, footer {" +
            "background-color: #121212 !important; }" +
            "`; (document.head || document.documentElement).appendChild(style); })();";
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (webView != null) {
            webView.destroy();
        }
    }
    
    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }
}