/*!
 * © 2027 PixelForges. Alle rechten voorbehouden.
 * Deze code (geheel of gedeeltelijk) is eigendom van PixelForges en mag niet
 * worden gekopieerd, hergebruikt, aangepast of verspreid zonder voorafgaande
 * schriftelijke toestemming.
 * Toestemming aanvragen: https://pixelforges.nl (contactformulier) of hallo@pixelforges.nl
 *
 * © 2027 PixelForges. All rights reserved.
 * This code (in whole or in part) is the property of PixelForges and may not be
 * copied, reused, modified or distributed without prior written permission.
 * Request permission: https://pixelforges.nl (contact form) or hallo@pixelforges.nl
 */
(function () {
  "use strict";
  // Twee kaarten met dezelfde bediening:
  //  - Apple Kaarten, als de bezoeker daarmee akkoord is en de server een token geeft;
  //  - anders een eigen kaart, getekend uit de wegen en palen op onze eigen server (niets van derden).
  // zet(lat, lon, meters, zacht) · merk(lat, lon, naam) · stroom([{kleur, p: [[lat, lon], …]}]) · palen([{lat, lon, naam, kies}]) · ik(lat, lon, m) · soort('kaart'|'satelliet')

  var RAD = Math.PI / 180, cache = {};
  function json(u) { return cache[u] || (cache[u] = fetch(u).then(function (r) { if (!r.ok) throw new Error(r.status); return r.json(); }).catch(function (e) { delete cache[u]; throw e; })); }
  function vak(i, j) { return json("/data/vak/" + i + "_" + j + ".json").catch(function () { return []; }); }
  function rustig() { return matchMedia("(prefers-reduced-motion: reduce)").matches; }

  // ------------------------------------------------------------ eigen kaart
  function Eigen(el, opt) {
    var c = document.createElement("canvas"), x = c.getContext("2d"), zelf = this;
    el.appendChild(c);
    var bij = document.createElement("p"); bij.className = "bron"; bij.textContent = "Eigen kaart, data van Rijkswaterstaat"; el.appendChild(bij);
    var M = { lat: 52.18402, lon: 6.009, mpp: 4 }, B = 0, H = 0, lijnen = {}, bezig = {}, plaatsen = [], merk = null, ik = null, stroom = [], palen = [], anim = 0, teken = 0;
    function marge() { return opt.marge ? opt.marge(B, H) : { l: 0, r: 0, t: 0, b: 0 }; }
    function midden() { var m = marge(); return [(m.l + B - m.r) / 2, (m.t + H - m.b) / 2]; }
    function px(lat, lon) { var m = midden(); return [m[0] + (lon - M.lon) * 111320 * Math.cos(M.lat * RAD) / M.mpp, m[1] - (lat - M.lat) * 111250 / M.mpp]; }
    function geo(a, b) { var m = midden(); return [M.lat - (b - m[1]) * M.mpp / 111250, M.lon + (a - m[0]) * M.mpp / (111320 * Math.cos(M.lat * RAD))]; }
    function maat() {
      var r = el.getBoundingClientRect(), d = Math.min(2, devicePixelRatio || 1);
      if (!r.width) return; B = r.width; H = r.height; c.width = B * d; c.height = H * d; c.style.width = B + "px"; c.style.height = H + "px"; x.setTransform(d, 0, 0, d, 0, 0); vraag();
    }
    function laad() {
      var a = geo(0, H), b = geo(B, 0), i0 = Math.floor(a[0] * 10), i1 = Math.floor(b[0] * 10), j0 = Math.floor(a[1] * 10), j1 = Math.floor(b[1] * 10);
      for (var i = i0; i <= i1; i++) for (var j = j0; j <= j1; j++) (function (k, i, j) {
        if (lijnen[k] || bezig[k]) return; bezig[k] = 1;
        vak(i, j).then(function (d) {
          var g = {}, uit = [];
          d.forEach(function (p) { (g[p[0] + "|" + p[1] + "|" + p[2]] = g[p[0] + "|" + p[1] + "|" + p[2]] || []).push(p); });
          Object.keys(g).forEach(function (q) {
            var r = g[q].sort(function (a, b) { return a[3] - b[3]; }), l = [], v = null;
            function klaar() { if (l.length) uit.push({ w: r[0][0], z: r[0][1], l: r[0][2], p: l }); l = []; }
            r.forEach(function (p) {
              if (v && (p[3] - v[3] > 3 || Math.hypot((p[4] - v[4]) * 1.11, (p[5] - v[5]) * .68) > 450)) klaar();
              l.push([p[4] / 1e5, p[5] / 1e5, p[3]]); v = p;
            }); klaar();
          });
          lijnen[k] = uit; delete bezig[k]; vraag();
        });
      })(i + "_" + j, i, j);
    }
    function pad(p) { x.beginPath(); for (var i = 0; i < p.length; i++) { var q = px(p[i][0], p[i][1]); i ? x.lineTo(q[0], q[1]) : x.moveTo(q[0], q[1]); } }
    function vraag() { if (!teken) teken = requestAnimationFrame(tekenen); }
    function tekenen() {
      teken = 0; if (!B) return; laad();
      x.fillStyle = "#F3F1EC"; x.fillRect(0, 0, B, H); x.lineCap = x.lineJoin = "round";
      var alle = []; Object.keys(lijnen).forEach(function (k) { lijnen[k].forEach(function (l) {
        var a = px(l.p[0][0], l.p[0][1]), b = px(l.p[l.p.length - 1][0], l.p[l.p.length - 1][1]);
        if (Math.max(a[0], b[0]) < -900 || Math.min(a[0], b[0]) > B + 900 || Math.max(a[1], b[1]) < -900 || Math.min(a[1], b[1]) > H + 900) return; alle.push(l); }); });
      var dik = Math.max(1.6, Math.min(9, 22 / M.mpp));
      [["#B9B4A8", 2.4], [null, 0]].forEach(function (laag) {
        ["N", "A"].forEach(function (s) { alle.forEach(function (l) {
          if ((l.w[0] === "A") !== (s === "A")) return;
          pad(l.p); x.lineWidth = dik * (l.l ? .55 : s === "A" ? 1.15 : .9) + laag[1]; x.strokeStyle = laag[0] || (s === "A" ? "#FFB24D" : "#FFE28A"); x.stroke();
        }); });
      });
      stroom.forEach(function (l) { pad(l.p); x.lineWidth = Math.max(5, dik) + 3; x.strokeStyle = "#fff"; x.stroke(); });
      stroom.forEach(function (l) { pad(l.p); x.lineWidth = Math.max(5, dik); x.strokeStyle = l.kleur; x.stroke(); });
      // plaatsnamen
      x.textAlign = "center"; x.lineWidth = 4; x.strokeStyle = "#F3F1EC"; x.fillStyle = "#515B57"; x.font = "600 15px Overpass, sans-serif";
      var bezet = [];
      if (M.mpp < 60) plaatsen.forEach(function (p) { var q = px(p[1], p[2]); if (q[0] < -40 || q[0] > B + 40 || q[1] < 0 || q[1] > H + 20) return;
        var b = x.measureText(p[0]).width / 2 + 8; if (bezet.some(function (o) { return Math.abs(o[0] - q[0]) < o[2] + b && Math.abs(o[1] - q[1]) < 24; })) return;
        bezet.push([q[0], q[1], b]); x.strokeText(p[0], q[0], q[1]); x.fillText(p[0], q[0], q[1]); });
      // wegnummers, hooguit een paar per weg
      var los = []; x.font = "800 13px Overpass, sans-serif"; x.textBaseline = "middle";
      alle.forEach(function (l) { if (l.l || l.p.length < 6) return;
        var q = px(l.p[l.p.length >> 1][0], l.p[l.p.length >> 1][1]); if (q[0] < 20 || q[0] > B - 20 || q[1] < 20 || q[1] > H - 20) return;
        if (bezet.some(function (o) { return Math.abs(o[0] - q[0]) < o[2] + 20 && Math.abs(o[1] - 6 - q[1]) < 20; })) return; if (los.some(function (o) { return Math.hypot(o[0] - q[0], o[1] - q[1]) < (o[2] === l.w ? 260 : 44); })) return; los.push([q[0], q[1], l.w]);
        var b = x.measureText(l.w).width + 12; x.fillStyle = l.w[0] === "A" ? "#C8102E" : l.w[0] === "N" ? "#FFC917" : "#515B57"; vlak(q[0] - b / 2, q[1] - 10, b, 20, 5); x.fillStyle = l.w[0] === "N" ? "#1D2422" : "#fff"; x.fillText(l.w, q[0], q[1] + 2); });
      x.textBaseline = "alphabetic";
      if (M.mpp < 14) palen.forEach(function (p) { var q = px(p.lat, p.lon); stip(q, 6, "#fff"); stip(q, 4.2, "#00703C"); });
      if (ik) { var q = px(ik[0], ik[1]); x.globalAlpha = .16; stip(q, Math.max(22, ik[2] / M.mpp), "#0A6CFF"); x.globalAlpha = 1; stip(q, 12, "#fff"); stip(q, 8.5, "#0A6CFF"); }
      if (merk) { var s = px(merk.lat, merk.lon); x.globalAlpha = .2; stip(s, 26, "#00703C"); x.globalAlpha = 1; stip(s, 13, "#fff"); stip(s, 9, "#00703C");
        x.font = "800 19px Overpass, sans-serif"; var w = x.measureText(merk.naam).width + 26; x.fillStyle = "#00703C"; vlak(s[0] - w / 2, s[1] - 72, w, 38, 8); x.fillStyle = "#fff"; x.fillText(merk.naam, s[0], s[1] - 46); }
    }
    function stip(q, r, k) { x.beginPath(); x.arc(q[0], q[1], r, 0, 7); x.fillStyle = k; x.fill(); }
    function vlak(a, b, w, h, r) { x.beginPath(); x.moveTo(a + r, b); x.arcTo(a + w, b, a + w, b + h, r); x.arcTo(a + w, b + h, a, b + h, r); x.arcTo(a, b + h, a, b, r); x.arcTo(a, b, a + w, b, r); x.fill(); }
    // slepen, knijpen en scrollen
    var vast = {}, ver = 0, knijp = 0;
    c.addEventListener("pointerdown", function (e) { c.setPointerCapture(e.pointerId); vast[e.pointerId] = [e.offsetX, e.offsetY]; ver = Object.keys(vast).length > 1 ? 99 : 0; cancelAnimationFrame(anim); });
    c.addEventListener("pointermove", function (e) {
      var v = vast[e.pointerId]; if (!v) return; var k = Object.keys(vast), dx = e.offsetX - v[0], dy = e.offsetY - v[1];
      if (k.length === 1) { ver += Math.abs(dx) + Math.abs(dy); var g = geo(midden()[0] - dx, midden()[1] - dy); M.lat = g[0]; M.lon = g[1]; }
      vast[e.pointerId] = [e.offsetX, e.offsetY];
      if (k.length === 2) { var a = vast[k[0]], b = vast[k[1]], d = Math.hypot(a[0] - b[0], a[1] - b[1]); if (knijp) zoom(knijp / d, (a[0] + b[0]) / 2, (a[1] + b[1]) / 2); knijp = d; }
      vraag();
    });
    function los(e) { if (!vast[e.pointerId]) return; delete vast[e.pointerId]; knijp = 0; if (e.type === "pointerup" && ver < 6 && opt.klik) { var g = geo(e.offsetX, e.offsetY); opt.klik(g[0], g[1], Math.max(30, 26 * M.mpp)); } }
    c.addEventListener("pointerup", los); c.addEventListener("pointercancel", los);
    function zoom(f, a, b) { var g = geo(a, b), n = Math.max(.6, Math.min(45, M.mpp * f)); f = n / M.mpp; M.mpp = n; M.lat = g[0] + (M.lat - g[0]) * f; M.lon = g[1] + (M.lon - g[1]) * f; vraag(); }
    c.addEventListener("wheel", function (e) { if (!e.ctrlKey && !opt.scroll) return; e.preventDefault(); zoom(Math.exp(e.deltaY * .002), e.offsetX, e.offsetY); }, { passive: false });
    var z = document.createElement("div"); z.className = "zoom";
    [["Inzoomen", "M9 2v14M2 9h14", .6], ["Uitzoomen", "M2 9h14", 1.67]].forEach(function (k) { var b = document.createElement("button"); b.type = "button"; b.setAttribute("aria-label", k[0]); b.innerHTML = '<svg aria-hidden="true" viewBox="0 0 18 18"><path d="' + k[1] + '"/></svg>'; b.onclick = function () { var m = midden(); zoom(k[2], m[0], m[1]); }; z.appendChild(b); });
    el.appendChild(z);
    var ro = new ResizeObserver(maat); ro.observe(el);
    json("/data/plaatsen.json").then(function (d) { plaatsen = d.map(function (p) { return [p[0].replace(/ \(.*/, ""), p[1], p[2]]; }); vraag(); }, function () {});
    if (document.fonts) document.fonts.ready.then(vraag);
    zelf.naam = "eigen";
    zelf.zet = function (lat, lon, m, zacht) {
      cancelAnimationFrame(anim); var mpp = m ? m / Math.max(280, Math.min(B || 800, 900)) : M.mpp, a = { lat: M.lat, lon: M.lon, mpp: M.mpp };
      var ver = Math.hypot((lat - a.lat) * 111250, (lon - a.lon) * 68000) / M.mpp;
      if (!zacht || rustig() || ver > 1500) { M.lat = lat; M.lon = lon; M.mpp = mpp; return vraag(); }
      var t0 = performance.now(); (function stap(t) { var k = Math.min(1, (t - t0) / 350), e = 1 - Math.pow(1 - k, 3); M.lat = a.lat + (lat - a.lat) * e; M.lon = a.lon + (lon - a.lon) * e; M.mpp = a.mpp + (mpp - a.mpp) * e; vraag(); if (k < 1) anim = requestAnimationFrame(stap); })(t0);
    };
    zelf.merk = function (lat, lon, naam) { merk = { lat: lat, lon: lon, naam: naam }; vraag(); };
    zelf.stroom = function (s) { stroom = s; vraag(); };
    zelf.palen = function (p) { palen = p; vraag(); };
    zelf.ik = function (a, b, m) { ik = [a, b, m]; vraag(); };
    zelf.soort = function () { return false; };
    zelf.weg = function () { ro.disconnect(); cancelAnimationFrame(anim); el.textContent = ""; };
    maat();
  }

  // ------------------------------------------------------------ Apple Kaarten
  var appleKlaar = null;
  function laadApple() {
    return appleKlaar || (appleKlaar = fetch("/api/kaart", { cache: "no-store" }).then(function (r) { if (!r.ok) throw new Error("geen token"); return r.json(); }).then(function (eerste) {
      return new Promise(function (ok, mis) {
        var s = document.createElement("script"); s.src = "https://cdn.apple-mapkit.com/mk/5.x.x/mapkit.js"; s.crossOrigin = "anonymous"; s.onerror = mis;
        var klok = setTimeout(mis, 12000);
        s.onload = function () {
          mapkit.addEventListener("configuration-change", function (e) { if (e.status === "Initialized") { clearTimeout(klok); ok(); } });
          mapkit.addEventListener("error", function (e) { mis(e); window.dispatchEvent(new Event("hp-applefout")); });
          mapkit.init({ language: "nl", authorizationCallback: function (klaar) {
            if (eerste) { var t = eerste.token; eerste = null; return klaar(t); }
            fetch("/api/kaart", { cache: "no-store" }).then(function (r) { return r.json(); }).then(function (d) { klaar(d.token); });
          } });
          // zonder kaart op de pagina meldt MapKit zich pas bij de eerste kaart
          setTimeout(function () { clearTimeout(klok); ok(); }, 1500);
        };
        document.head.appendChild(s);
      });
    }));
  }
  function Apple(el, opt) {
    var k = mapkit, zelf = this, m = opt.marge ? opt.marge(el.clientWidth, el.clientHeight) : { t: 0, r: 0, b: 0, l: 0 };
    var kaart = new k.Map(el, { mapType: k.Map.MapTypes.MutedStandard, colorScheme: k.Map.ColorSchemes.Light, tintColor: "#00703C", showsMapTypeControl: false, showsCompass: k.FeatureVisibility.Hidden,
      showsScale: k.FeatureVisibility.Hidden, showsZoomControl: true, showsUserLocationControl: false, isRotationEnabled: false, isScrollEnabled: true, padding: new k.Padding(m.t, m.r, m.b, m.l) });
    var merk = null, ik = null, kring = null, lijnen = [], punten = [], span = 3200;
    function plek(a, b) { return new k.Coordinate(a, b); }
    function dom(klas, tekst) { return function () { var d = document.createElement("div"); d.className = klas; if (tekst) d.textContent = tekst; return d; }; }
    zelf.naam = "apple";
    zelf.zet = function (lat, lon, meter, zacht) {
      if (meter && meter !== span || !kaart._hp) { span = meter || span; kaart._hp = true; var g = span / 111250; kaart.setRegionAnimated(new k.CoordinateRegion(plek(lat, lon), new k.CoordinateSpan(g * .62, g / Math.cos(lat * RAD))), !!zacht && !rustig()); }
      else kaart.setCenterAnimated(plek(lat, lon), !!zacht && !rustig());
    };
    zelf.merk = function (lat, lon, naam) {
      if (merk && merk._naam === naam) { merk.coordinate = plek(lat, lon); return; }
      if (merk) kaart.removeAnnotation(merk);
      merk = new k.Annotation(plek(lat, lon), function () { var d = document.createElement("div"); d.className = "ap-merk"; d.innerHTML = "<b></b><i></i>"; d.firstChild.textContent = naam; return d; },
        { calloutEnabled: false, animates: false, enabled: false, displayPriority: 1000, anchorOffset: new DOMPoint(0, -26), accessibilityLabel: naam });
      merk._naam = naam; kaart.addAnnotation(merk);
    };
    zelf.stroom = function (s) {
      if (lijnen.length) kaart.removeOverlays(lijnen);
      lijnen = s.map(function (l) { return new k.PolylineOverlay(l.p.map(function (p) { return plek(p[0], p[1]); }), { style: new k.Style({ lineWidth: 6, strokeColor: l.kleur, strokeOpacity: .95, lineJoin: "round" }), enabled: false }); });
      kaart.addOverlays(lijnen);
    };
    zelf.palen = function (p) {
      if (punten.length) kaart.removeAnnotations(punten);
      punten = p.map(function (q) { var a = new k.Annotation(plek(q.lat, q.lon), dom("ap-stip"), { calloutEnabled: false, animates: false, displayPriority: 500, accessibilityLabel: q.naam }); if (q.kies) a.addEventListener("select", q.kies); return a; });
      kaart.addAnnotations(punten);
    };
    zelf.ik = function (a, b, m) {
      if (ik) { ik.coordinate = plek(a, b); } else { ik = new k.Annotation(plek(a, b), dom("ap-ik"), { calloutEnabled: false, animates: false, enabled: false, displayPriority: 1000, anchorOffset: new DOMPoint(0, -12) }); kaart.addAnnotation(ik); }
      if (kring) kaart.removeOverlay(kring);
      kring = new k.CircleOverlay(plek(a, b), m, { style: new k.Style({ fillColor: "#0A6CFF", fillOpacity: .14, strokeOpacity: 0 }), enabled: false }); kaart.addOverlay(kring);
    };
    zelf.soort = function (s) { kaart.mapType = s === "satelliet" ? k.Map.MapTypes.Hybrid : k.Map.MapTypes.MutedStandard; return true; };
    if (opt.klik) kaart.addEventListener("single-tap", function (e) { var c = kaart.convertPointOnPageToCoordinate(e.pointOnPage); opt.klik(c.latitude, c.longitude, Math.max(30, span / 30)); });
    zelf.weg = function () { kaart.destroy(); el.textContent = ""; };
  }

  /** Kiest de kaart, onthoudt de laatste opdrachten en wisselt zonder herladen als de keuze verandert. */
  function Kaart(el, opt) {
    var nu = null, stand = {}, zelf = this, klaar = [];
    function speel() { ["zet", "merk", "stroom", "palen", "ik", "soort"].forEach(function (n) { if (stand[n]) nu[n].apply(nu, stand[n]); }); klaar.forEach(function (f) { f(nu.naam); }); }
    function kies(apple) {
      if (!apple) { if (nu && nu.naam === "eigen") return; if (nu) nu.weg(); nu = new Eigen(el, opt); return speel(); }
      laadApple().then(function () { var oud = nu; if (oud) oud.weg(); nu = new Apple(el, opt); speel(); }, function () { appleKlaar = null; });
    }
    ["zet", "merk", "stroom", "palen", "ik", "soort"].forEach(function (n) { zelf[n] = function () { var a = [].slice.call(arguments); stand[n] = n === "zet" ? [a[0], a[1], a[2] || (stand.zet && stand.zet[2]), false] : a; if (nu) nu[n].apply(nu, a); }; });
    zelf.bij = function (f) { klaar.push(f); if (nu) f(nu.naam); };
    kies(false);
    function ok() { var c = window.SiteConsent && window.SiteConsent.get(); return !!c && c.choice === "all"; }
    if (ok()) kies(true); else if (!window.SiteConsent) document.addEventListener("DOMContentLoaded", function () { if (ok()) kies(true); });
    window.addEventListener("hp-applefout", function () { kies(false); });
    window.addEventListener("consent", function (e) { kies(e.detail === "all"); });
  }

  window.HP = { Kaart: Kaart, json: json, vak: vak, rustig: rustig };
})();
