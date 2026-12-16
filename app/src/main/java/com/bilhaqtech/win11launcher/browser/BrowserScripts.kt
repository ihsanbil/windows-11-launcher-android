package com.bilhaqtech.win11launcher.browser

import org.json.JSONObject

/** JavaScript injected into pages for the built-in extensions and userscripts. */
internal object BrowserScripts {

    /** Hosts the ad blocker refuses to load (ads and trackers; subdomains included). */
    val adHosts = setOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com", "adservice.google.com",
        "pagead2.googlesyndication.com", "googletagservices.com", "adnxs.com", "adsrvr.org",
        "amazon-adsystem.com", "taboola.com", "outbrain.com", "criteo.com", "criteo.net",
        "pubmatic.com", "rubiconproject.com", "openx.net", "casalemedia.com", "scorecardresearch.com",
        "moatads.com", "adform.net", "smartadserver.com", "yieldmo.com", "media.net", "zedo.com",
        "popads.net", "popcash.net", "propellerads.com", "adsterra.com", "exoclick.com", "mgid.com",
        "revcontent.com", "onclickads.net", "trafficjunky.net", "juicyads.com", "hilltopads.net",
        "adcash.com", "clickadu.com", "bidvertiser.com", "inmobi.com", "unityads.unity3d.com",
    )

    fun isAdHost(host: String?): Boolean {
        val h = host?.lowercase() ?: return false
        return adHosts.any { h == it || h.endsWith(".$it") }
    }

    /** Dark mode for sites without one: invert the page, then invert media back. */
    const val DARK_MODE = """
(function(){
  if (document.getElementById('w11-dark')) return;
  var s = document.createElement('style'); s.id = 'w11-dark';
  s.textContent = 'html{filter:invert(1) hue-rotate(180deg)!important;background:#111!important}' +
    'img,video,picture,canvas,iframe,svg image,[style*="background-image"]{filter:invert(1) hue-rotate(180deg)!important}';
  (document.head||document.documentElement).appendChild(s);
})();"""

    /** Tells the browser whether any media element on the page is playing (tab speaker icon). */
    const val AUDIO_WATCH = """
(function(){if(window.__w11audio)return;window.__w11audio=1;
var t=0;function report(){clearTimeout(t);t=setTimeout(function(){var p=false;
document.querySelectorAll('video,audio').forEach(function(e){if(!e.paused&&!e.ended&&!e.muted&&e.volume>0)p=true});
if(window.__w11extra)p=true;try{W11Tab.audio(p)}catch(x){}},120)}
['play','playing','pause','ended','emptied','volumechange'].forEach(function(n){document.addEventListener(n,report,true)});
var op=HTMLMediaElement.prototype.play;HTMLMediaElement.prototype.play=function(){if(window.__w11muted)this.muted=true;report();return op.apply(this,arguments)};
})();"""

    /** Mutes (or unmutes) every audio and video element on the page, including ones added later. */
    fun mute(on: Boolean) = """
(function(m){window.__w11muted=m;function apply(){document.querySelectorAll('video,audio').forEach(function(e){e.muted=m})}
apply();if(m&&!window.__w11muteObs){window.__w11muteObs=new MutationObserver(function(){if(window.__w11muted)apply()});
window.__w11muteObs.observe(document.documentElement,{childList:true,subtree:true})}})($on);"""

    const val DARK_MODE_OFF = """(function(){var s=document.getElementById('w11-dark');if(s)s.remove();})();"""

    /** Lets text be selected / copied and the context menu open on sites that block it. */
    const val ALLOW_COPY = """
(function(){
  if (window.__w11copy) return; window.__w11copy = true;
  var s = document.createElement('style');
  s.textContent = '*{-webkit-user-select:text!important;user-select:text!important}';
  (document.head||document.documentElement).appendChild(s);
  ['copy','cut','paste','contextmenu','selectstart','dragstart'].forEach(function(e){
    document.addEventListener(e, function(ev){ ev.stopPropagation(); }, true);
  });
})();"""

    /** Small speed control on pages with video: −, current speed, +. */
    const val VIDEO_SPEED = """
(function(){
  if (window.__w11speed) return; window.__w11speed = true;
  function setup(){
    if (!document.querySelector('video') || document.getElementById('w11-speed')) return;
    var box = document.createElement('div'); box.id = 'w11-speed';
    box.style.cssText = 'position:fixed;right:12px;bottom:12px;z-index:2147483647;display:flex;gap:2px;' +
      'background:rgba(32,36,46,.92);border:1px solid rgba(255,255,255,.15);border-radius:6px;padding:3px;' +
      'font:12px Segoe UI,Roboto,sans-serif;color:#fff;opacity:.55;transition:opacity .15s';
    box.onmouseenter = function(){ box.style.opacity = 1 }; box.onmouseleave = function(){ box.style.opacity = .55 };
    var label = document.createElement('span'); label.style.cssText = 'min-width:38px;text-align:center;line-height:24px';
    function rate(){ var v = document.querySelector('video'); return v ? v.playbackRate : 1 }
    function apply(r){ r = Math.max(.25, Math.min(4, Math.round(r*4)/4));
      document.querySelectorAll('video').forEach(function(v){ v.playbackRate = r }); label.textContent = r + 'x' }
    function btn(t, f){ var b = document.createElement('button'); b.textContent = t;
      b.style.cssText = 'all:unset;cursor:pointer;width:24px;height:24px;text-align:center;border-radius:4px';
      b.onmouseenter = function(){ b.style.background = 'rgba(255,255,255,.12)' }; b.onmouseleave = function(){ b.style.background = '' };
      b.onclick = function(e){ e.stopPropagation(); f() }; return b }
    box.appendChild(btn('−', function(){ apply(rate() - .25) })); box.appendChild(label);
    box.appendChild(btn('+', function(){ apply(rate() + .25) })); label.textContent = rate() + 'x';
    label.onclick = function(){ apply(1) };
    document.documentElement.appendChild(box);
  }
  setup(); new MutationObserver(setup).observe(document.documentElement, {childList:true, subtree:true});
})();"""

    /** Greasemonkey / Tampermonkey API subset for userscripts. Values live in the page's localStorage. */
    fun gmShim(script: UserScript): String {
        val info = JSONObject()
            .put("name", script.name)
            .put("version", script.version)
            .put("description", script.description)
        return """
var GM_info = {script: $info, scriptHandler: 'Windows 11 Browser', version: '1.0'};
var unsafeWindow = window;
var __k = 'gm:' + ${JSONObject.quote(script.id)} + ':';
function GM_getValue(k, d){ try { var v = localStorage.getItem(__k + k); return v === null ? d : JSON.parse(v) } catch(e){ return d } }
function GM_setValue(k, v){ try { localStorage.setItem(__k + k, JSON.stringify(v)) } catch(e){} }
function GM_deleteValue(k){ try { localStorage.removeItem(__k + k) } catch(e){} }
function GM_listValues(){ var r = []; for (var i = 0; i < localStorage.length; i++){ var key = localStorage.key(i); if (key.indexOf(__k) === 0) r.push(key.substring(__k.length)) } return r }
function GM_addStyle(css){ var s = document.createElement('style'); s.textContent = css; (document.head||document.documentElement).appendChild(s); return s }
function GM_openInTab(url){ return window.open(url, '_blank') }
function GM_setClipboard(text){ if (navigator.clipboard) navigator.clipboard.writeText(text) }
function GM_log(){ console.log.apply(console, arguments) }
function GM_registerMenuCommand(){ return 0 }
function GM_xmlhttpRequest(d){
  var init = {method: d.method || 'GET', headers: d.headers || {}, body: d.data, credentials: 'include'};
  fetch(d.url, init).then(function(r){ return r.text().then(function(t){
    var res = {status: r.status, statusText: r.statusText, responseText: t, response: t, finalUrl: r.url,
      responseHeaders: Array.from(r.headers.entries()).map(function(h){ return h[0] + ': ' + h[1] }).join('\r\n')};
    if (d.onload) d.onload(res); if (d.onloadend) d.onloadend(res);
  })}).catch(function(e){ if (d.onerror) d.onerror({error: String(e)}) });
}
var GM = {info: GM_info, getValue: function(k,d){ return Promise.resolve(GM_getValue(k,d)) },
  setValue: function(k,v){ return Promise.resolve(GM_setValue(k,v)) }, deleteValue: function(k){ return Promise.resolve(GM_deleteValue(k)) },
  addStyle: GM_addStyle, openInTab: GM_openInTab, setClipboard: GM_setClipboard, xmlHttpRequest: GM_xmlhttpRequest};
"""
    }

    /** Runs a userscript once per page, isolated in its own function scope. */
    fun wrapUserScript(script: UserScript): String {
        val guard = "__w11us_" + script.id.replace(Regex("[^A-Za-z0-9_]"), "_")
        return "(function(){ if (window.$guard) return; window.$guard = true;\n" +
            gmShim(script) +
            "\ntry {\n" + script.code + "\n} catch (e) { console.error('[userscript] ' + GM_info.script.name, e) }\n})();"
    }

    /**
     * The phone/tablet user agent of a regular browser: WebView's own marks ("; wv" and
     * "Version/4.0") removed. Google refuses to sign in "embedded" browsers it recognises by them.
     */
    fun browserUserAgent(webViewUa: String): String =
        webViewUa.replace("; wv)", ")").replace(Regex(" Version/[\\d.]+"), "")

    /** Desktop user agent: Android tags removed so sites serve their full desktop layout. */
    fun desktopUserAgent(mobileUa: String): String {
        val chrome = Regex("Chrome/[\\d.]+").find(mobileUa)?.value ?: "Chrome/124.0.0.0"
        return "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) $chrome Safari/537.36"
    }
}
