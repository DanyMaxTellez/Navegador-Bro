package com.danymaxapps.navegadorbro.browser

import android.webkit.WebView
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature

/**
 * Smart Web Dark Mode:
 * - Never stacks ALGORITHMIC_DARKENING + filter:invert (which caused double-inversion to white).
 * - Detects if a page is already dark (computed luminance < 0.35) and leaves it untouched.
 * - Darkens light pages via semantic surface/text CSS without breaking images or position:fixed.
 */
object DarkWebMode {
    private const val STYLE_ID = "__bro_dark_v2"

    fun apply(wv: WebView?, enabled: Boolean) {
        if (wv == null) return
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(wv.settings, false)
        }
        if (!enabled) {
            wv.evaluateJavascript("(function(){var s=document.getElementById('$STYLE_ID');if(s)s.remove();})();", null)
            return
        }
        wv.evaluateJavascript(SMART_DARK_JS, null)
    }

    private const val SMART_DARK_JS = """(function(){
      if(document.getElementById('__bro_dark_v2')) return;
      function lum(rgb){
        if(!rgb||rgb==='transparent') return null;
        var m=rgb.match(/[\d.]+/g);
        if(!m||m.length<3) return null;
        if(m.length>=4 && parseFloat(m[3])===0) return null;
        return (0.299*parseFloat(m[0])+0.587*parseFloat(m[1])+0.114*parseFloat(m[2]))/255;
      }
      var bBg=lum(getComputedStyle(document.body||document.documentElement).backgroundColor);
      var hBg=lum(getComputedStyle(document.documentElement).backgroundColor);
      var cur=(bBg!==null)?bBg:hBg;
      if(cur!==null && cur<0.35) return;
      var css=':root{color-scheme:dark!important;}'
        +'html,body{background-color:#121418!important;color:#E4E8F0!important;}'
        +'header,nav,main,article,section,aside,footer,div,ul,ol,li,table,tr,td,th,dl,dd,dt,blockquote,pre,code{'
        +'background-color:rgba(18,20,24,0.92)!important;color:#E4E8F0!important;border-color:#2A3140!important;}'
        +'p,span,h1,h2,h3,h4,h5,h6,label,strong,em,b,i,small,figcaption{color:#E4E8F0!important;}'
        +'a,a *{color:#7CC4FA!important;}'
        +'input,textarea,select,button{background-color:#1C222D!important;color:#E4E8F0!important;border-color:#364152!important;}'
        +'img,video,picture,canvas,svg,iframe{background-color:transparent!important;filter:none!important;}';
      var s=document.createElement('style');
      s.id='__bro_dark_v2';
      s.textContent=css;
      (document.head||document.documentElement).appendChild(s);
    })();"""
}
