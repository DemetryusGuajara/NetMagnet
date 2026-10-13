package com.netmagnet.template;

import java.io.ByteArrayInputStream;

/**
 * Blocklists and injected scripts ported 1:1 from the hub's AdBlocker, plus
 * the reader-mode extractor ported from the hub's ReaderModeExtractor.
 * Pure constants — no dependencies.
 */
public final class WebBits {

    private WebBits() {
    }

    // ===== Hub AdBlocker.AD_DOMAINS (exact) =====
    private static final String[] AD_DOMAINS = new String[]{
            "doubleclick.net",
            "google-analytics.com",
            "googlesyndication.com",
            "googleadservices.com",
            "adservice.google.com",
            "adnxs.com",
            "facebook.net/en_US/fbevents.js",
            "scorecardresearch.com",
            "criteo.com",
            "outbrain.com",
            "taboola.com",
            "popads.net",
            "advertising.com",
            "rubiconproject.com",
            "pubmatic.com"
    };

    // ===== Hub AdBlocker.COOKIE_CONSENT_DOMAINS (exact) =====
    private static final String[] COOKIE_CONSENT_DOMAINS = new String[]{
            "onetrust.com",
            "cookiebot.com",
            "quantcast.mgr.consensu.org",
            "didomi.io",
            "trustarc.com",
            "usercentrics.eu",
            "iubenda.com",
            "cmp.osano.com"
    };

    /** Hub AdBlocker.isAdOrTracker (exact semantics). */
    public static boolean isAdOrTracker(String url) {
        if (url == null) return false;
        String lower = url.toLowerCase();
        for (String d : AD_DOMAINS) {
            if (lower.contains(d)) return true;
        }
        return false;
    }

    /** Hub AdBlocker.isCookieConsentRequest (exact semantics). */
    public static boolean isCookieConsentRequest(String url) {
        if (url == null) return false;
        String lower = url.toLowerCase();
        for (String d : COOKIE_CONSENT_DOMAINS) {
            if (lower.contains(d)) return true;
        }
        return (lower.contains("cookie") && lower.contains("consent"))
                || lower.contains("banner.js")
                || lower.contains("cmp.js");
    }

    // ===== Hub AdBlocker.COOKIE_BANNER_REMOVER_JS (exact) =====
    public static final String COOKIE_BANNER_REMOVER_JS =
            "(function() {"
                    + "var css = '[id*=\"cookie\" i]:not(body):not(html),'"
                    + "+ '[class*=\"cookie\" i]:not(body):not(html),'"
                    + "+ '[id*=\"consent\" i]:not(body):not(html),'"
                    + "+ '[class*=\"consent\" i]:not(body):not(html),'"
                    + "+ '[aria-label*=\"cookie\" i],'"
                    + "+ \"#cmpbox, #onetrust-consent-sdk, .cc-banner, .cookie-notice,\""
                    + "+ \"#CybotCookiebotDialog, #qc-cmp2-container, .didomi-popup-open,\""
                    + "+ \".iubenda-cs-container, .eu-cookie-compliance-default\";"
                    + "var css2 = css + ' {display: none !important; visibility: hidden !important;"
                    + " opacity: 0 !important; pointer-events: none !important;}"
                    + " body {overflow: auto !important; position: static !important;}"
                    + " html {overflow: auto !important;}';"
                    + "var style = document.createElement('style');"
                    + "style.type = 'text/css';"
                    + "style.appendChild(document.createTextNode(css2));"
                    + "(document.head || document.documentElement).appendChild(style);"
                    + "})();";

    // ===== Hub AdBlocker.BLOB_DOWNLOAD_BRIDGE_JS (exact) =====
    public static final String BLOB_DOWNLOAD_BRIDGE_JS =
            "(function() {"
                    + "if (window._netmagnet_blob_injected) return;"
                    + "window._netmagnet_blob_injected = true;"
                    + "var originalClick = HTMLAnchorElement.prototype.click;"
                    + "HTMLAnchorElement.prototype.click = function() {"
                    + "if (this.href && this.href.startsWith('blob:')) {"
                    + "var filename = this.download || 'download_' + Date.now();"
                    + "fetch(this.href)"
                    + ".then(function(res) { return res.blob(); })"
                    + ".then(function(blob) {"
                    + "var reader = new FileReader();"
                    + "reader.onloadend = function() {"
                    + "if (window.NetMagnetBlobBridge) {"
                    + "window.NetMagnetBlobBridge.saveBlob(reader.result, filename);"
                    + "}"
                    + "};"
                    + "reader.readAsDataURL(blob);"
                    + "})"
                    + ".catch(function(err) { console.error('Blob fetch error', err); });"
                    + "}"
                    + "return originalClick.apply(this, arguments);"
                    + "};"
                    + "})();";

    // ===== Hub AdBlocker.getForceDarkCss (exact) =====
    public static String forceDarkCss() {
        return "(function() {"
                + "var id = 'netmagnet_dark_override';"
                + "var existing = document.getElementById(id);"
                + "if (existing) return;"
                + "var style = document.createElement('style');"
                + "style.id = id;"
                + "style.textContent = 'html, body {background-color: #121212 !important; color: #E0E0E0 !important;}'"
                + "+ 'p, span, h1, h2, h3, h4, h5, h6, li, label, strong, b, em {color: #E0E0E0 !important;}'"
                + "+ 'a {color: #80D8FF !important;}'"
                + "+ 'input, textarea, select {background-color: #1E1E1E !important; color: #FFFFFF !important; border-color: #444 !important;}'"
                + "+ 'div:not([class*=\"button\"]):not([class*=\"btn\"]), section, article, nav, header, footer {background-color: #121212 !important;}';"
                + "(document.head || document.documentElement).appendChild(style);"
                + "})();";
    }

    // ===== Hub ReaderModeExtractor.EXTRACTOR_JS (exact) =====
    public static final String READER_EXTRACTOR_JS =
            "(function() {"
                    + "try {"
                    + "var title = document.title || '';"
                    + "var h1 = document.querySelector('h1');"
                    + "if (h1 && h1.innerText) { title = h1.innerText; }"
                    + "var article = document.querySelector('article') ||"
                    + " document.querySelector('main') ||"
                    + " document.querySelector('.article-body') ||"
                    + " document.querySelector('.post-content') ||"
                    + " document.querySelector('.entry-content') ||"
                    + " document.querySelector('#content');"
                    + "var content = '';"
                    + "if (article) {"
                    + "var clone = article.cloneNode(true);"
                    + "var removeSelectors = ['script', 'style', 'nav', 'header', 'footer', 'aside', '.ads', '.ad', '.social-share', 'button', 'form'];"
                    + "removeSelectors.forEach(function(sel) {"
                    + "var elements = clone.querySelectorAll(sel);"
                    + "elements.forEach(function(el) { el.remove(); });"
                    + "});"
                    + "content = clone.innerHTML;"
                    + "} else {"
                    + "var paragraphs = Array.from(document.querySelectorAll('p'))"
                    + ".filter(function(p) { return p.innerText.trim().length > 40; })"
                    + ".map(function(p) { return '<p>' + p.innerHTML + '</p>'; });"
                    + "content = paragraphs.join('');"
                    + "}"
                    + "if (window.NetMagnetReaderBridge) {"
                    + "window.NetMagnetReaderBridge.onContentExtracted(title, content);"
                    + "}"
                    + "} catch (e) { console.error('Reader Mode Extraction Failed', e); }"
                    + "})();";

    /** Hub CustomCss injection wrapper (backtick escaping included). */
    public static String cssInjectJs(String cssCode) {
        String safe = cssCode == null ? "" : cssCode.replace("`", "\\`");
        return "(function() {"
                + "var style = document.createElement('style');"
                + "style.textContent = `" + safe + "`;"
                + "(document.head || document.documentElement).appendChild(style);"
                + "})();";
    }

    public static java.io.InputStream emptyResponseStream() {
        return new ByteArrayInputStream(new byte[0]);
    }
}
