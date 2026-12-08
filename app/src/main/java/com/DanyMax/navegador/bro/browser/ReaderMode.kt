package com.DanyMax.navegador.bro.browser

import android.webkit.WebView

/**
 * Distraction-free dark Reader Mode injected cleanly into the active WebView.
 * Extracts the main article/paragraphs, strips ads & clutter, and provides A-/A+ font controls.
 */
object ReaderMode {
    private const val ENABLE_JS = """
        (function(){
          try {
            if (document.getElementById('__bro_reader')) return;
            var root = document.querySelector('article') || document.querySelector('main');
            if (!root) {
              var best = null, bestScore = 0;
              document.querySelectorAll('div,section').forEach(function(el){
                var ps = el.querySelectorAll('p');
                if (ps.length < 3) return;
                var len = 0;
                ps.forEach(function(p){ len += (p.innerText || '').trim().length; });
                if (len > bestScore) { bestScore = len; best = el; }
              });
              root = best || document.body;
            }
            var clone = root.cloneNode(true);
            clone.querySelectorAll('script,style,nav,aside,footer,iframe,form,button,ins,.ads,.ad,[class*="banner"],[class*="popup"],[class*="cookie"],[id*="cookie"]').forEach(function(e){ e.remove(); });
            var title = (document.querySelector('h1') && document.querySelector('h1').innerText) || document.title || '';
            var host = location.hostname.replace(/^www\./,'');
            var overlay = document.createElement('div');
            overlay.id = '__bro_reader';
            overlay.style.cssText = 'position:fixed;inset:0;z-index:2147483647;background:#0B1324;color:#E6EDF7;overflow-y:auto;padding:20px 18px 110px 18px;font-family:Georgia,serif;line-height:1.72;font-size:18px;box-sizing:border-box;';
            overlay.innerHTML =
              '<div style="max-width:680px;margin:0 auto;">' +
                '<div style="display:flex;align-items:center;justify-content:space-between;margin-bottom:14px;font-family:sans-serif;font-size:13px;color:#8FA3CC;">' +
                  '<span>' + host + ' · Modo lectura</span>' +
                  '<div style="display:flex;gap:8px;">' +
                    '<button id="__br_sm" style="background:#17233B;color:#fff;border:1px solid #2A3B5C;border-radius:10px;padding:4px 10px;font-weight:700;">A-</button>' +
                    '<button id="__br_lg" style="background:#17233B;color:#fff;border:1px solid #2A3B5C;border-radius:10px;padding:4px 10px;font-weight:700;">A+</button>' +
                  '</div>' +
                '</div>' +
                '<h1 style="font-family:sans-serif;font-size:24px;line-height:1.3;color:#fff;margin:0 0 18px 0;">' + title.replace(/</g,'&lt;') + '</h1>' +
                '<div id="__br_body"></div>' +
              '</div>';
            var body = overlay.querySelector('#__br_body');
            var normTitle = title.trim().toLowerCase();
            clone.querySelectorAll('h1,h2,h3,h4,p,blockquote,ul,ol,img,pre').forEach(function(el){
              if (el.tagName === 'IMG') {
                var src = el.getAttribute('src') || el.getAttribute('data-src') || '';
                if (!src || src.indexOf('data:image/svg') === 0) return;
                if ((el.naturalWidth > 0 && el.naturalWidth < 120) || (el.naturalHeight > 0 && el.naturalHeight < 80)) return;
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
                  var liTxt = (li.innerText || '').trim();
                  if (!liTxt) return;
                  var liNode = document.createElement('li');
                  liNode.style.cssText = 'margin-bottom:6px;';
                  liNode.innerText = liTxt;
                  list.appendChild(liNode);
                });
                if (list.children.length) body.appendChild(list);
              } else {
                if (el.tagName === 'P' && el.closest && el.closest('blockquote,ul,ol')) return;
                var txt = (el.innerText || '').trim();
                if (!txt) return;
                if (el.tagName === 'H1' && txt.toLowerCase() === normTitle) return;
                if (txt.length < 15 && el.tagName === 'P') return;
                var node = document.createElement(el.tagName === 'H1' ? 'h2' : el.tagName.toLowerCase());
                node.innerText = txt;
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
              }
            });
            var fs = 18;
            overlay.querySelector('#__br_sm').onclick = function(){ fs = Math.max(14, fs - 2); overlay.style.fontSize = fs + 'px'; };
            overlay.querySelector('#__br_lg').onclick = function(){ fs = Math.min(28, fs + 2); overlay.style.fontSize = fs + 'px'; };
            document.body.appendChild(overlay);
          } catch(e) {}
        })();
    """

    private const val DISABLE_JS = """
        (function(){ var o = document.getElementById('__bro_reader'); if (o) o.remove(); })();
    """

    fun apply(webView: WebView?, enable: Boolean) {
        webView?.evaluateJavascript(if (enable) ENABLE_JS else DISABLE_JS, null)
    }
}
