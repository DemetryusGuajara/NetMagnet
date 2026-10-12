package com.example.wrapper

import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream

object AdBlocker {

    private val AD_DOMAINS = setOf(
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
    )

    private val COOKIE_CONSENT_DOMAINS = setOf(
        "onetrust.com",
        "cookiebot.com",
        "quantcast.mgr.consensu.org",
        "didomi.io",
        "trustarc.com",
        "usercentrics.eu",
        "iubenda.com",
        "cmp.osano.com"
    )

    fun isAdOrTracker(url: String): Boolean {
        val lower = url.lowercase()
        return AD_DOMAINS.any { lower.contains(it) }
    }

    fun isCookieConsentRequest(url: String): Boolean {
        val lower = url.lowercase()
        return COOKIE_CONSENT_DOMAINS.any { lower.contains(it) } ||
                (lower.contains("cookie") && lower.contains("consent")) ||
                lower.contains("banner.js") ||
                lower.contains("cmp.js")
    }

    fun createEmptyResponse(): WebResourceResponse {
        return WebResourceResponse(
            "text/plain",
            "UTF-8",
            ByteArrayInputStream(ByteArray(0))
        )
    }

    val COOKIE_BANNER_REMOVER_JS = """
        (function() {
            var css = `
                [id*="cookie" i]:not(body):not(html),
                [class*="cookie" i]:not(body):not(html),
                [id*="consent" i]:not(body):not(html),
                [class*="consent" i]:not(body):not(html),
                [aria-label*="cookie" i],
                #cmpbox, #onetrust-consent-sdk, .cc-banner, .cookie-notice,
                #CybotCookiebotDialog, #qc-cmp2-container, .didomi-popup-open,
                .iubenda-cs-container, .eu-cookie-compliance-default {
                    display: none !important;
                    visibility: hidden !important;
                    opacity: 0 !important;
                    pointer-events: none !important;
                }
                body {
                    overflow: auto !important;
                    position: static !important;
                }
                html {
                    overflow: auto !important;
                }
            `;
            var style = document.createElement('style');
            style.type = 'text/css';
            style.appendChild(document.createTextNode(css));
            (document.head || document.documentElement).appendChild(style);
        })();
    """.trimIndent()

    val BLOB_DOWNLOAD_BRIDGE_JS = """
        (function() {
            if (window._netmagnet_blob_injected) return;
            window._netmagnet_blob_injected = true;
            
            // Intercept programmatic downloads of blob:
            var originalClick = HTMLAnchorElement.prototype.click;
            HTMLAnchorElement.prototype.click = function() {
                if (this.href && this.href.startsWith('blob:')) {
                    var filename = this.download || 'download_' + Date.now();
                    fetch(this.href)
                        .then(function(res) { return res.blob(); })
                        .then(function(blob) {
                            var reader = new FileReader();
                            reader.onloadend = function() {
                                if (window.NetMagnetBlobBridge) {
                                    window.NetMagnetBlobBridge.saveBlob(reader.result, filename);
                                }
                            };
                            reader.readAsDataURL(blob);
                        })
                        .catch(function(err) { console.error('Blob fetch error', err); });
                }
                return originalClick.apply(this, arguments);
            };
        })();
    """.trimIndent()

    fun getForceDarkCss(): String {
        return """
            (function() {
                var id = 'netmagnet_dark_override';
                var existing = document.getElementById(id);
                if (existing) return;
                var style = document.createElement('style');
                style.id = id;
                style.textContent = `
                    html, body {
                        background-color: #121212 !important;
                        color: #E0E0E0 !important;
                    }
                    p, span, h1, h2, h3, h4, h5, h6, li, label, strong, b, em {
                        color: #E0E0E0 !important;
                    }
                    a {
                        color: #80D8FF !important;
                    }
                    input, textarea, select {
                        background-color: #1E1E1E !important;
                        color: #FFFFFF !important;
                        border-color: #444 !important;
                    }
                    div:not([class*="button"]):not([class*="btn"]), section, article, nav, header, footer {
                        background-color: #121212 !important;
                    }
                `;
                (document.head || document.documentElement).appendChild(style);
            })();
        """.trimIndent()
    }
}
