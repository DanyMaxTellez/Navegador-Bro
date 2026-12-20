package com.danymaxapps.navegadorbro.browser

import android.webkit.WebView

/**
 * Distraction-free dark Reader Mode injected cleanly into the active WebView.
 * Picks the richest article container, uses textContent (safe on detached clones in Chromium),
 * blocks background scroll & pull-to-refresh while reading, and offers A-/A+ and close controls.
 */
object ReaderMode {
    private const val ENABLE_JS = """
        (function(){
          try {
            var existing = document.getElementById('__bro_reader');
            if (existing) existing.remove();

            function cleanText(node) {
              return ((node && (node.textContent || node.innerText)) || '').replace(/\s+/g, ' ').trim();
            }

            // Pick the richest <article>, <main>, or content <div>/<section> by real paragraph text length
            var candidates = Array.prototype.slice.call(document.querySelectorAll('article, main, [role="main"], section, div'));
            var best = null, bestScore = 0;
            for (var i = 0; i < candidates.length; i++) {
              var el = candidates[i];
              if (!el || el === document.body || el === document.documentElement) continue;
              var ps = el.querySelectorAll('p');
              if (ps.length < 2) continue;
              var len = 0;
              for (var j = 0; j < ps.length; j++) {
                var t = cleanText(ps[j]);
                if (t.length >= 25) len += t.length;
              }
              // Prefer semantic <article>/<main> containers slightly over huge wrapper <div>s
              var tagBonus = (el.tagName === 'ARTICLE' || el.tagName === 'MAIN') ? 1.25 : 1.0;
              var depthPenalty = el.querySelectorAll('article, nav, aside').length > 2 ? 0.55 : 1.0;
              var score = len * tagBonus * depthPenalty;
              if (score > bestScore) { bestScore = score; best = el; }
            }
            var root = best || document.querySelector('article') || document.querySelector('main') || document.body;
            var clone = root.cloneNode(true);
            clone.querySelectorAll('script,style,noscript,svg,nav,aside,footer,header,iframe,form,button,input,select,ins,.ads,.ad,[class*="banner"],[class*="popup"],[class*="cookie"],[id*="cookie"],[class*="share"],[class*="related"],[class*="newsletter"]').forEach(function(e){ e.remove(); });

            var h1El = document.querySelector('article h1') || document.querySelector('main h1') || document.querySelector('h1');
            var title = cleanText(h1El) || (document.title || '').trim();
            var host = location.hostname.replace(/^www\./,'');

            // Save & lock background scroll
            window.__broPrevHtmlOv = document.documentElement.style.overflow;
            window.__broPrevBodyOv = document.body ? document.body.style.overflow : '';
            document.documentElement.style.overflow = 'hidden';
            if (document.body) document.body.style.overflow = 'hidden';
            try { if (window.BroMediaBridge && window.BroMediaBridge.setPullBlocked) window.BroMediaBridge.setPullBlocked(true); } catch(_) {}

            var overlay = document.createElement('div');
            overlay.id = '__bro_reader';
            overlay.style.cssText = 'position:fixed;inset:0;z-index:2147483647;background:#0B1324;color:#E6EDF7;overflow-y:auto;-webkit-overflow-scrolling:touch;padding:20px 18px 110px 18px;font-family:Georgia,serif;line-height:1.72;font-size:18px;box-sizing:border-box;';
            var svgSpeak = '<svg viewBox="0 0 24 24" width="18" height="18" fill="currentColor" style="display:block;"><path d="M3 9v6h4l5 5V4L7 9H3zm13.5 3c0-1.77-1.02-3.29-2.5-4.03v8.05c1.48-.73 2.5-2.25 2.5-4.02zM14 3.23v2.06c2.89.86 5 3.54 5 6.71s-2.11 5.85-5 6.71v2.06c4.01-.91 7-4.49 7-8.77s-2.99-7.86-7-8.77z"/></svg>';
            var svgStop = '<svg viewBox="0 0 24 24" width="18" height="18" fill="currentColor" style="display:block;"><path d="M6 6h12v12H6z"/></svg>';
            var svgClose = '<svg viewBox="0 0 24 24" width="18" height="18" fill="currentColor" style="display:block;"><path d="M19 6.41L17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z"/></svg>';

            overlay.innerHTML =
              '<div style="max-width:680px;margin:0 auto;">' +
                '<div style="display:flex;align-items:center;justify-content:space-between;margin-bottom:14px;font-family:sans-serif;font-size:13px;color:#8FA3CC;gap:8px;">' +
                  '<span style="overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">' + host + ' · Modo lectura</span>' +
                  '<div style="display:flex;gap:8px;flex-shrink:0;align-items:center;">' +
                    '<button id="__br_tts" aria-label="Leer en voz alta" style="background:#0F3554;color:#7DD3FC;border:1px solid #2A5B84;border-radius:10px;padding:6px 10px;display:flex;align-items:center;justify-content:center;">' + svgSpeak + '</button>' +
                    '<button id="__br_sm" style="background:#17233B;color:#fff;border:1px solid #2A3B5C;border-radius:10px;padding:5px 11px;font-weight:700;">A-</button>' +
                    '<button id="__br_lg" style="background:#17233B;color:#fff;border:1px solid #2A3B5C;border-radius:10px;padding:5px 11px;font-weight:700;">A+</button>' +
                    '<button id="__br_close" aria-label="Cerrar" style="background:#1E293B;color:#FCA5A5;border:1px solid #334155;border-radius:10px;padding:6px 10px;display:flex;align-items:center;justify-content:center;">' + svgClose + '</button>' +
                  '</div>' +
                '</div>' +
                '<h1 style="font-family:sans-serif;font-size:24px;line-height:1.3;color:#fff;margin:0 0 18px 0;">' + title.replace(/</g,'&lt;') + '</h1>' +
                '<div id="__br_body"></div>' +
              '</div>';

            var body = overlay.querySelector('#__br_body');
            var normTitle = title.toLowerCase();
            var seen = {};
            var addedBlocks = 0;

            clone.querySelectorAll('h1,h2,h3,h4,p,blockquote,ul,ol,img,pre').forEach(function(el){
              if (el.tagName === 'IMG') {
                var src = el.getAttribute('src') || el.getAttribute('data-src') || el.getAttribute('data-lazy-src') || '';
                if (!src || src.indexOf('data:image/') === 0) return;
                if (seen['img:' + src]) return;
                seen['img:' + src] = true;
                var w = parseInt(el.getAttribute('width') || '0', 10);
                var h = parseInt(el.getAttribute('height') || '0', 10);
                if ((w > 0 && w < 120) || (h > 0 && h < 80)) return;
                var img = document.createElement('img');
                img.src = src;
                img.alt = el.getAttribute('alt') || '';
                img.style.cssText = 'max-width:100%;height:auto;border-radius:12px;margin:14px 0;display:block;';
                body.appendChild(img);
              } else if (el.tagName === 'UL' || el.tagName === 'OL') {
                var items = el.querySelectorAll(':scope > li');
                if (!items.length) return;
                var list = document.createElement(el.tagName.toLowerCase());
                list.style.cssText = 'margin:0 0 14px 0;padding-left:22px;';
                items.forEach(function(li){
                  var liTxt = cleanText(li);
                  if (!liTxt || liTxt.length < 3) return;
                  var liNode = document.createElement('li');
                  liNode.style.cssText = 'margin-bottom:6px;';
                  liNode.textContent = liTxt;
                  list.appendChild(liNode);
                });
                if (list.children.length) { body.appendChild(list); addedBlocks++; }
              } else {
                if (el.tagName === 'P' && el.closest && el.closest('blockquote,ul,ol')) return;
                var txt = cleanText(el);
                if (!txt) return;
                if (el.tagName === 'H1' && txt.toLowerCase() === normTitle) return;
                if (txt.length < 15 && el.tagName === 'P') return;
                var key = txt.slice(0, 90);
                if (seen[key]) return;
                seen[key] = true;
                var node = document.createElement(el.tagName === 'H1' ? 'h2' : el.tagName.toLowerCase());
                node.textContent = txt;
                if (el.tagName === 'PRE') {
                  node.style.cssText = 'background:#141E30;padding:12px;border-radius:10px;overflow-x:auto;font-family:monospace;font-size:13px;color:#BAE6FD;';
                } else if (el.tagName === 'BLOCKQUOTE') {
                  node.style.cssText = 'border-left:3px solid #22D3EE;padding-left:12px;color:#94A3B8;margin:14px 0;';
                } else if (/^H[1-4]$/.test(el.tagName)) {
                  node.style.cssText = 'font-family:sans-serif;color:#fff;margin:20px 0 8px 0;line-height:1.35;';
                } else {
                  node.style.cssText = 'margin:0 0 14px 0;';
                }
                body.appendChild(node);
                addedBlocks++;
              }
            });

            // Fallback for modern news sites that wrap article text in <div> instead of <p>
            if (addedBlocks === 0) {
              var fallbackText = cleanText(clone);
              if (fallbackText.length > 40) {
                var p = document.createElement('p');
                p.style.cssText = 'margin:0 0 14px 0;white-space:pre-line;';
                p.textContent = fallbackText;
                body.appendChild(p);
              }
            }

            var isSpeaking = false;
            var ttsBtn = overlay.querySelector('#__br_tts');
            function stopTts() {
              isSpeaking = false;
              if (ttsBtn) { ttsBtn.innerHTML = svgSpeak; ttsBtn.style.color = '#7DD3FC'; }
              try { if (window.BroMediaBridge && window.BroMediaBridge.stopReaderTts) window.BroMediaBridge.stopReaderTts(); } catch(_) {}
            }
            ttsBtn.onclick = function() {
              if (isSpeaking) {
                stopTts();
                return;
              }
              var parts = [];
              if (title) parts.push(title);
              body.querySelectorAll('h2,h3,h4,p,li,blockquote').forEach(function(n){
                var t = cleanText(n);
                if (t && t.length > 2) parts.push(t);
              });
              if (parts.length <= 1) {
                var rawBody = cleanText(body);
                if (rawBody) parts.push(rawBody);
              }
              var speechText = parts.join('\n');
              if (speechText && window.BroMediaBridge && window.BroMediaBridge.speakReaderText) {
                isSpeaking = true;
                ttsBtn.innerHTML = svgStop;
                ttsBtn.style.color = '#FCA5A5';
                window.BroMediaBridge.speakReaderText(speechText);
              }
            };

            function closeReader() {
              stopTts();
              var o = document.getElementById('__bro_reader');
              if (o) o.remove();
              document.documentElement.style.overflow = window.__broPrevHtmlOv || '';
              if (document.body) document.body.style.overflow = window.__broPrevBodyOv || '';
              try { if (window.BroMediaBridge && window.BroMediaBridge.setPullBlocked) window.BroMediaBridge.setPullBlocked(false); } catch(_) {}
            }

            var fs = 18;
            overlay.querySelector('#__br_sm').onclick = function(){ fs = Math.max(14, fs - 2); overlay.style.fontSize = fs + 'px'; };
            overlay.querySelector('#__br_lg').onclick = function(){ fs = Math.min(28, fs + 2); overlay.style.fontSize = fs + 'px'; };
            overlay.querySelector('#__br_close').onclick = closeReader;
            overlay.addEventListener('touchstart', function(){
              try { if (window.BroMediaBridge && window.BroMediaBridge.setPullBlocked) window.BroMediaBridge.setPullBlocked(true); } catch(_) {}
            }, { passive: true });
            document.body.appendChild(overlay);
          } catch(e) {}
        })();
    """

    private const val DISABLE_JS = """
        (function(){
          try {
            if (window.BroMediaBridge && window.BroMediaBridge.stopReaderTts) window.BroMediaBridge.stopReaderTts();
            var o = document.getElementById('__bro_reader');
            if (o) o.remove();
            document.documentElement.style.overflow = window.__broPrevHtmlOv || '';
            if (document.body) document.body.style.overflow = window.__broPrevBodyOv || '';
            if (window.BroMediaBridge && window.BroMediaBridge.setPullBlocked) window.BroMediaBridge.setPullBlocked(false);
          } catch(e) {}
        })();
    """

    fun apply(webView: WebView?, enable: Boolean) {
        webView?.evaluateJavascript(if (enable) ENABLE_JS else DISABLE_JS, null)
    }
}
