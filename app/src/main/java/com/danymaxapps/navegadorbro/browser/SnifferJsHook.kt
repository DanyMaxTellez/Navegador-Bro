package com.danymaxapps.navegadorbro.browser

/**
 * Clean-room document-start JS hook injected into the main frame and all cross-origin iframes
 * via WebViewCompat.addDocumentStartJavaScript(..., setOf("*")).
 * Captures XHR/fetch custom headers, exact iframe URL (Referer/Origin), and text manifests (#EXTM3U / JSON).
 */
object SnifferJsHook {
    const val BRIDGE_NAME = "BroMediaBridge"

    /**
     * Standalone touchstart guard that detects inner scrollable containers, iframes, canvas/inputs,
     * and non-zero page scrollTop so SwipeRefreshLayout never steals inner scroll gestures.
     */
    const val PULL_GUARD_JS = """
(function () {
  "use strict";
  if (window.__broPullGuardInstalled) return;
  window.__broPullGuardInstalled = true;
  var bridge = window.BroMediaBridge;
  if (!bridge || typeof bridge.setPullBlocked !== "function") return;

  function isScrollableOverflow(val) {
    return val === "auto" || val === "scroll" || val === "overlay";
  }

  function shouldBlockPull(e) {
    try {
      if (window !== window.top) return true;
      if (e.touches && e.touches.length > 1) return true;
      var root = document.scrollingElement || document.documentElement;
      if (root && root.scrollTop > 1) return true;
      if (window.scrollY > 1) return true;
      var el = e.target;
      while (el && el.nodeType === 1 && el !== root && el !== document.body && el !== document.documentElement) {
        var tag = el.tagName;
        if (tag === "IFRAME" || tag === "CANVAS" || tag === "TEXTAREA" || tag === "SELECT") return true;
        if (el.isContentEditable) return true;
        if (el.scrollTop > 0) return true;
        if (el.scrollHeight > el.clientHeight + 4) {
          var ov = window.getComputedStyle(el).overflowY;
          if (isScrollableOverflow(ov)) return true;
        }
        el = el.parentElement;
      }
      if (document.body && document.body !== root && document.body.scrollTop > 1) return true;
    } catch (_) {}
    return false;
  }

  document.addEventListener("touchstart", function (e) {
    try { bridge.setPullBlocked(shouldBlockPull(e)); } catch (_) {}
  }, { capture: true, passive: true });
})();
"""

    const val SCRIPT = """
(function () {
  "use strict";
  if (window.__broMediaHookInstalled) return;
  try {
    Object.defineProperty(window, "__broMediaHookInstalled", { value: true, enumerable: false });
  } catch (_) { window.__broMediaHookInstalled = true; }

  var bridge = window.BroMediaBridge;
  if (!bridge || typeof bridge.onNetworkResponse !== "function") return;

  var MAX_BODY = 512 * 1024;
  var isHttp = function (u) { return /^https?:\/\//i.test(String(u || "")); };
  var toAbs = function (raw) {
    try { return new URL(String(raw), document.baseURI).href; } catch (_) { return String(raw || ""); }
  };
  var isTextCandidate = function (url, ct) {
    var s = String(ct || "").toLowerCase();
    var u = String(url || "").toLowerCase();
    return u.indexOf(".m3u8") !== -1 || u.indexOf(".mpd") !== -1 ||
      s.indexOf("mpegurl") !== -1 || s.indexOf("dash") !== -1 ||
      s.indexOf("json") !== -1 || s.indexOf("text/plain") !== -1;
  };
  var isMediaCandidate = function (url, ct) {
    var s = String(ct || "").toLowerCase();
    return isTextCandidate(url, ct) || s.indexOf("video/") === 0 || s.indexOf("audio/") === 0;
  };
  var emit = function (payload) {
    try { bridge.onNetworkResponse(JSON.stringify(payload)); } catch (_) {}
  };

  if (typeof window.XMLHttpRequest === "function") {
    var proto = window.XMLHttpRequest.prototype;
    var origOpen = proto.open;
    var origSetHeader = proto.setRequestHeader;
    var origSend = proto.send;

    proto.setRequestHeader = function (k, v) {
      try {
        if (!this.__bmHdrs) this.__bmHdrs = {};
        var key = String(k);
        this.__bmHdrs[key] = this.__bmHdrs[key] ? (this.__bmHdrs[key] + ", " + v) : String(v);
      } catch (_) {}
      return origSetHeader.apply(this, arguments);
    };
    proto.open = function (method, url) {
      if (arguments.length >= 2) {
        this.__bmUrl = toAbs(url);
        this.__bmHdrs = {};
      }
      return origOpen.apply(this, arguments);
    };
    proto.send = function () {
      var xhr = this;
      var reqUrl = xhr.__bmUrl || "";
      if (!xhr.__bmHooked && isHttp(reqUrl)) {
        xhr.__bmHooked = true;
        xhr.addEventListener("loadend", function () {
          try {
            if (xhr.status < 200 || xhr.status >= 300) return;
            var ct = xhr.getResponseHeader("content-type") || "";
            var finalUrl = xhr.responseURL || reqUrl;
            if (!isMediaCandidate(finalUrl, ct)) return;
            var rt = String(xhr.responseType || "").toLowerCase();
            var body = "";
            if ((rt === "" || rt === "text") && typeof xhr.responseText === "string") {
              body = xhr.responseText.length <= MAX_BODY ? xhr.responseText : "";
            } else if (rt === "json" && xhr.response != null) {
              var js = JSON.stringify(xhr.response);
              if (js.length <= MAX_BODY) body = js;
            }
            emit({
              url: finalUrl,
              frameUrl: location.href || "",
              contentType: ct,
              headers: xhr.__bmHdrs || {},
              body: body
            });
          } catch (_) {}
        });
      }
      return origSend.apply(this, arguments);
    };
  }

  if (typeof window.fetch === "function") {
    var origFetch = window.fetch;
    var hdrsToObj = function (h) {
      var out = {};
      try { if (h) new Headers(h).forEach(function (v, k) { out[k] = v; }); } catch (_) {}
      return out;
    };
    window.fetch = function (input, init) {
      var isReq = typeof Request !== "undefined" && input instanceof Request;
      var reqUrl = toAbs(isReq ? input.url : input);
      var reqHdrs = hdrsToObj((init && init.headers) || (isReq && input.headers));
      return origFetch.apply(this, arguments).then(function (resp) {
        try {
          if (resp && resp.ok && isHttp(reqUrl)) {
            var ct = resp.headers ? (resp.headers.get("content-type") || "") : "";
            var finalUrl = resp.url || reqUrl;
            if (!isMediaCandidate(finalUrl, ct)) return resp;
            var payload = {
              url: finalUrl,
              frameUrl: location.href || "",
              contentType: ct,
              headers: reqHdrs,
              body: ""
            };
            if (isTextCandidate(finalUrl, ct) && typeof resp.clone === "function") {
              resp.clone().text().then(function (txt) {
                if (txt && txt.length <= MAX_BODY) payload.body = txt;
                emit(payload);
              }).catch(function () { emit(payload); });
            } else {
              emit(payload);
            }
          }
        } catch (_) {}
        return resp;
      });
    };
  }
})();
""" + PULL_GUARD_JS
}
