package com.example.wrapper

object ReaderModeExtractor {

    val EXTRACTOR_JS = """
        (function() {
            try {
                var title = document.title || '';
                var h1 = document.querySelector('h1');
                if (h1 && h1.innerText) {
                    title = h1.innerText;
                }

                // Look for common article containers
                var article = document.querySelector('article') ||
                              document.querySelector('main') ||
                              document.querySelector('.article-body') ||
                              document.querySelector('.post-content') ||
                              document.querySelector('.entry-content') ||
                              document.querySelector('#content');

                var content = '';
                if (article) {
                    // Clone to clean up
                    var clone = article.cloneNode(true);
                    var removeSelectors = ['script', 'style', 'nav', 'header', 'footer', 'aside', '.ads', '.ad', '.social-share', 'button', 'form'];
                    removeSelectors.forEach(function(sel) {
                        var elements = clone.querySelectorAll(sel);
                        elements.forEach(function(el) { el.remove(); });
                    });
                    content = clone.innerHTML;
                } else {
                    // Collect all paragraphs with substantial text
                    var paragraphs = Array.from(document.querySelectorAll('p'))
                        .filter(function(p) { return p.innerText.trim().length > 40; })
                        .map(function(p) { return '<p>' + p.innerHTML + '</p>'; });
                    content = paragraphs.join('');
                }

                if (window.NetMagnetReaderBridge) {
                    window.NetMagnetReaderBridge.onContentExtracted(title, content);
                }
            } catch (e) {
                console.error('Reader Mode Extraction Failed', e);
            }
        })();
    """.trimIndent()
}
