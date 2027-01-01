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
  var pagina = document.body.dataset.pagina, $ = function (i) { return document.getElementById(i); };
  var ZIJDE = ["", "Re", "Li"], KLEUR = ["#8B9492", "#3DBE76", "#FFB000", "#E0352B"], STAND = ["Geen meting", "Rijdt door", "Druk", "File"];
  function km(h) { return (h / 10).toFixed(1).replace(".", ","); }
  function naam(w, h, z, l) { return w + (z ? " " + ZIJDE[z] : "") + " " + km(h) + (l ? " " + l : ""); }
  function pad(w, h, z, l) { return "/" + w.toLowerCase() + "/" + km(h) + (z ? "/" + ZIJDE[z].toLowerCase() : "") + (l ? "/" + l : ""); }
  function el(t, k, x) { var e = document.createElement(t); if (k) e.className = k; if (x != null) e.textContent = x; return e; }
  function klasse(w) { return "schild " + (w[0] === "A" ? "a" : w[0] === "N" ? "n" : "s"); }
  function weg(w) { return HP.json("/data/weg/" + w.toLowerCase() + ".json"); }
  function meter(a, b, c, d) { return Math.hypot((a - c) * 111250, (b - d) * 111320 * Math.cos(a * Math.PI / 180)); }
  function tel(d) { try { var b = JSON.stringify(d); navigator.sendBeacon ? navigator.sendBeacon("/api/tel", b) : fetch("/api/tel", { method: "POST", body: b, keepalive: true }); } catch (e) {} }
  function actie(a) { tel({ s: "actie", a: a }); }
  function klok(t) { return new Date(t * 1000).toLocaleTimeString("nl-NL", { hour: "2-digit", minute: "2-digit", timeZone: "Europe/Amsterdam" }); }
  tel({ s: "pagina", p: location.pathname });
  document.addEventListener("click", function (e) { var a = e.target.closest && e.target.closest("[data-actie]"); if (a) actie(a.dataset.actie); });

  // ------------------------------------------------------------ verkeer
  var vk = {};
  /** Verkeer van één weg, hooguit elke minuut opnieuw. */
  function verkeer(w) {
    var v = vk[w]; if (v && Date.now() - v.op < 55000) return v.p;
    var p = fetch("/api/verkeer?weg=" + encodeURIComponent(w)).then(function (r) { if (!r.ok) throw 0; return r.json(); });
    vk[w] = { op: Date.now(), p: p }; p.catch(function () { delete vk[w]; }); return p;
  }
  function kant(z, l) { return l || String(z); }
  /** Dichtstbijzijnde meting op dezelfde baan, binnen 800 meter. */
  function meting(v, z, l, h) {
    var r = v && v.druk && v.druk[kant(z, l)], b = null; if (!r) return null;
    r.forEach(function (m) { var d = Math.abs(m[0] - h); if (d <= 8 && (!b || d < Math.abs(b[0] - h))) b = m; }); return b;
  }
  /** 0 geen meting, 1 rijdt door, 2 druk, 3 file: afgezet tegen de maximumsnelheid overdag. */
  function graad(m, max, l) { if (!m) return 0; var x = Math.min(max || 100, 100) * (l ? .6 : 1); return m[1] < x * .5 ? 3 : m[1] < x * .78 ? 2 : 1; }
  function kort(m) { return m[1] + " km/u" + (m[2] ? ", " + m[2].toLocaleString("nl-NL") + " per uur" : ""); }
  function gemeten(m) { return "Gemiddeld " + m[1] + " km/u" + (m[2] ? ", " + m[2].toLocaleString("nl-NL") + " voertuigen per uur" : ""); }

  function melding(m) {
    var a = el("a", "regel"); a.href = pad(m.weg, m.hm, m.z, m.l); a.appendChild(el("span", klasse(m.weg), m.weg));
    var d = el("span", "tekst"); d.appendChild(el("strong", "", m.titel));
    d.appendChild(el("span", "", "Bij paal " + naam("", m.hm, m.z, m.l).trim() + (m.tot ? " tot " + km(m.tot) : "") + ", " + m.plaats + (m.ri ? ". " + m.ri : "") + "."));
    if (m.tekst) d.appendChild(el("span", "", m.tekst));
    var t = m.soort === "brug" && m.van > Date.now() / 1000 ? "" : tot(m.eind); if (t) d.appendChild(el("small", "", t));
    a.appendChild(d); return a;
  }
  function tot(t) { if (!t) return ""; var d = new Date(t * 1000), vandaag = new Date().toDateString() === d.toDateString(); return "Tot " + (vandaag ? klok(t) + " uur" : d.toLocaleDateString("nl-NL", { day: "numeric", month: "long", year: d.getFullYear() === new Date().getFullYear() ? undefined : "numeric", timeZone: "Europe/Amsterdam" })); }
  function vul(doel, lijst, leeg) { doel.textContent = ""; if (!lijst.length) doel.appendChild(el("p", "leeg", leeg)); lijst.forEach(function (m) { doel.appendChild(melding(m)); }); }
  function meldingen() { return fetch("/api/meldingen").then(function (r) { if (!r.ok) throw 0; return r.json(); }); }
  function elkeMinuut(f) { f(); setInterval(function () { if (!document.hidden) f(); }, 60000); document.addEventListener("visibilitychange", function () { if (!document.hidden) f(); }); }
  var GEEN = "De meldingen zijn nu niet op te halen. Probeer het over een minuut opnieuw.";

  // ------------------------------------------------------------ bewaren en delen
  function bewaard() { try { return JSON.parse(localStorage.getItem("hectometerpaal_palen")) || []; } catch (e) { return []; } }
  function deel(tekst, url, knop) {
    actie("deel"); var oud = knop.textContent;
    function klaar(t) { knop.textContent = t; setTimeout(function () { knop.textContent = oud; }, 2500); }
    if (navigator.share) return navigator.share({ title: "Hectometerpaal", text: tekst, url: url }).catch(function () {});
    (navigator.clipboard ? navigator.clipboard.writeText(tekst + "\n" + url) : Promise.reject()).then(function () { klaar("Gekopieerd"); }, function () { window.prompt("Kopieer deze tekst", tekst + " " + url); });
  }
  function bord(w, h, z, l) {
    var b = el("span", "bord"), r = el("span", "rand"), o = el("span", "boven"), u = el("span", "onder"); o.appendChild(el("span", klasse(w), w)); if (z) o.appendChild(el("span", "zijde", ZIJDE[z]));
    u.appendChild(el("span", "getal", km(h))); if (l) u.appendChild(el("span", "letter", l)); r.appendChild(o); r.appendChild(u); b.appendChild(r); return b;
  }
  /** Gekleurde lijnen voor op de kaart, aan elkaar geregen per stuk met dezelfde stand. */
  function stromen(d, v, zijden, van, tot) {
    var uit = []; if (!v || !v.druk) return uit;
    zijden.forEach(function (z) {
      var run = null, vorig = null;
      d.p.forEach(function (p) {
        if (p[0] !== z || p[1] !== "" || p[2] < van || p[2] > tot) return;
        var k = KLEUR[graad(meting(v, z, "", p[2]), p[8])], q = [p[3] / 1e5, p[4] / 1e5], sprong = vorig && (p[2] - vorig > 5);
        if (run && !sprong) run.p.push(q);
        if (!run || sprong || run.kleur !== k) { run = { kleur: k, p: [q] }; uit.push(run); }
        vorig = p[2];
      });
    });
    return uit.filter(function (r) { return r.p.length > 1; });
  }

  // ------------------------------------------------------------ zoeken
  /** Leest "a1 86,5 re b", "N345 re 12" of een plaatsnaam. */
  function lees(t) {
    var m = /^\s*([a-z]{1,2})\s*0*(\d{1,4})(?:\s*(re|li|rechts|links))?(?:[\s,/]+(?:hmp?|km|paal)?\s*(\d{1,3})(?:[.,](\d))?)?\s*(re|li|rechts|links)?\s*([a-z])?\s*$/i.exec(t);
    if (!m) return null; var z = (m[3] || m[6] || "").toLowerCase();
    return { weg: (m[1] + m[2]).toUpperCase(), hm: m[4] == null ? null : Number(m[4]) * 10 + Number(m[5] || 0), z: z[0] === "r" ? 1 : z[0] === "l" ? 2 : 0, l: (m[7] || "").toLowerCase() };
  }
  function kaal(s) { return s.toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "").replace(/^'s-/, "").replace(/^'t /, ""); }
  var BIJNAAM = { "den haag": "'s-Gravenhage", "den bosch": "'s-Hertogenbosch" };

  // ------------------------------------------------------------ home
  function home() {
    var S = { w: null, d: null, z: 1, l: "", r: [], i: 0 }, sleep = null, v = null, rust = 0;
    var podium = $("podium"), strook = $("strook"), vakken = $("vakken"), B = 76, nodes = [];
    var kaart = new HP.Kaart($("kaart"), { marge: function (b) { return innerWidth > 1100 ? { l: 440, r: 330, t: 70, b: 128 } : { l: 0, r: 0, t: document.querySelector(".paalbord").getBoundingClientRect().bottom - podium.getBoundingClientRect().top + 62, b: podium.getBoundingClientRect().bottom - $("wijzer").getBoundingClientRect().top + 6 }; }, klik: tik });
    function tik(lat, lon, max) { dichtbij(lat, lon, 1).then(function (r) { if (r[0] && r[0].m <= Math.max(max * 2, 150)) ga(r[0].w, r[0].h, r[0].z, r[0].l); }); }
    /** Rij palen van deze baan, op volgorde van kilometer. */
    function rij(d, z, l) { return d.p.filter(function (p) { return p[0] === z && p[1] === l; }); }
    function ga(w, h, z, l, stil) {
      return weg(w).then(function (d) {
        var best = null;
        d.p.forEach(function (p) { var k = Math.abs(p[2] - h) * 10 + (p[0] === z ? 0 : 3) + (p[1] === l ? 0 : p[1] === "" ? 4 : 6); if (!best || k < best.k) best = { k: k, p: p }; });
        var p = best.p, nieuw = S.w !== w; S.w = w; S.d = d; S.z = p[0]; S.l = p[1]; S.r = rij(d, p[0], p[1]); S.i = S.r.indexOf(p);
        if (nieuw) v = null; toon(nieuw || !stil); if (nieuw) ververs(); return p;
      });
    }
    function toon(rustig) {
      var n = Math.max(0, Math.min(S.r.length - 1, Math.round(S.i))), p = S.r[n], a = S.r[Math.floor(S.i)] || p, b = S.r[Math.ceil(S.i)] || p, t = S.i - Math.floor(S.i);
      if (!p) return;
      // tussen twee palen schuift de kaart mee, behalve bij een sprong in de telling
      var q = Math.abs(a[2] - b[2]) > 3 ? p : [0, 0, 0, a[3] + (b[3] - a[3]) * t, a[4] + (b[4] - a[4]) * t];
      var titel = naam(S.w, p[2], S.z, S.l);
      $("b-hm").textContent = km(p[2]); $("b-hm").style.fontSize = km(p[2]).length > 4 ? ".78em" : "";
      var s = $("b-weg"); s.textContent = S.w; s.className = klasse(S.w); s.href = "/" + S.w.toLowerCase();
      var k = $("b-kant"), beide = S.d.p.some(function (x) { return x[0] === 1 && x[1] === ""; }) && S.d.p.some(function (x) { return x[0] === 2 && x[1] === ""; }); k.hidden = !beide;
      [].forEach.call(k.children, function (x) { x.setAttribute("aria-pressed", String(Number(x.dataset.z) === S.z && S.l === "")); });
      $("w-plaats").textContent = "Bij " + S.d.pl[p[5]]; $("w-coord").textContent = (p[3] / 1e5).toFixed(5) + ", " + (p[4] / 1e5).toFixed(5); $("w-link").href = pad(S.w, p[2], S.z, S.l);
      var sn = $("w-snel"); sn.hidden = !p[8]; if (p[8]) { sn.firstElementChild.textContent = p[8]; sn.lastElementChild.innerHTML = p[9] ? "Tussen 6 en 19 uur.<br>Daarna " + p[9] + "." : "Maximumsnelheid"; }
      kaart.merk(q[3] / 1e5, q[4] / 1e5, titel); kaart.zet(q[3] / 1e5, q[4] / 1e5, 0, !sleep && !rustig);
      druk(p); teken(); letters(p);
      clearTimeout(rust); rust = setTimeout(function () { if (sleep) return; omgeving(p); }, 180);
    }
    function letters(p) {
      var g = {}, doos = $("w-letters"); doos.textContent = "";
      S.d.p.forEach(function (q) { if (q[2] === p[2] && meter(p[3] / 1e5, p[4] / 1e5, q[3] / 1e5, q[4] / 1e5) < 600 && (q[1] !== "" || S.l !== "")) g[q[0] + "|" + q[1]] = q; });
      var r = Object.keys(g); doos.hidden = !r.length || (r.length === 1 && S.l !== "" && r[0] === S.z + "|" + S.l); if (doos.hidden) return;
      doos.appendChild(el("span", "", "Ook hier:"));
      r.slice(0, 8).forEach(function (k) { var q = g[k], b = el("button", "", q[1] || ZIJDE[q[0]] || "hoofdbaan"); b.type = "button"; b.setAttribute("aria-pressed", String(q[0] === S.z && q[1] === S.l)); b.onclick = function () { ga(S.w, q[2], q[0], q[1]); }; doos.appendChild(b); });
    }
    function druk(p) {
      var d = $("w-druk"), m = meting(v, S.z, S.l, p[2]), g = graad(m, p[8], S.l), t = d.lastElementChild; d.firstElementChild.style.background = KLEUR[g]; t.textContent = "";
      t.appendChild(el("strong", "", v ? STAND[g] : "Verkeer laden")); if (v) t.appendChild(el("span", "", m ? (innerWidth > 1100 ? gemeten(m) : kort(m)) : S.d.nr ? "Hier is nu geen meting." : "Op deze weg zijn geen openbare metingen per paal."));
      var w = $("w-meld"), b = v && v.meldingen.filter(function (x) { return (x.z === S.z || !x.z || !S.z) && p[2] >= Math.min(x.hm, x.tot || x.hm) - 5 && p[2] <= Math.max(x.hm, x.tot || x.hm) + 5; })[0]; w.hidden = !b; if (b) w.textContent = b.titel + " bij paal " + km(b.hm) + ". " + b.tekst;
    }
    /** De strook: één vak per paal, in de kleur van de drukte. */
    function teken() {
      var midden = innerWidth > 1100 ? 246 : strook.clientWidth / 2, van = Math.floor(S.i - midden / B) - 1, tot = Math.ceil(S.i + (strook.clientWidth - midden) / B) + 1, n = 0;
      for (var i = Math.max(0, van); i <= Math.min(S.r.length - 1, tot); i++) {
        var p = S.r[i], e = nodes[n] || (nodes[n] = vakken.appendChild(el("div", "vak")), nodes[n].appendChild(el("i")), nodes[n].appendChild(el("b")), nodes[n].appendChild(el("span")), nodes[n]);
        e.style.display = ""; e.style.transform = "translateX(" + (midden + (i - S.i) * B - B / 2).toFixed(1) + "px)"; e.firstChild.style.background = v ? KLEUR[graad(meting(v, S.z, S.l, p[2]), p[8], S.l)] : KLEUR[0];
        e.className = "vak" + (i === Math.round(S.i) ? " nu" : "") + (p[2] % 10 ? "" : " heel") + (i && p[2] - S.r[i - 1][2] > 5 ? " sprong" : ""); e.lastChild.textContent = km(p[2]); n++;
      }
      for (; n < nodes.length; n++) nodes[n].style.display = "none";
      strook.style.setProperty("--x", (-S.i * B % 144).toFixed(1) + "px");
    }
    function omgeving(p) {
      var n = Math.round(S.i), bij = S.r.slice(Math.max(0, n - 14), n + 15);
      kaart.palen(bij.filter(function (q) { return q !== p; }).map(function (q) { return { lat: q[3] / 1e5, lon: q[4] / 1e5, naam: naam(S.w, q[2], S.z, S.l), kies: function () { ga(S.w, q[2], q[0], q[1]); } }; }));
      kaart.stroom(stromen(S.d, v, [1, 2, 0], p[2] - 150, p[2] + 150));
    }
    function ververs() { var w = S.w; if (!w) return; verkeer(w).then(function (d) { if (w !== S.w) return; v = d; var p = S.r[Math.round(S.i)]; druk(p); teken(); omgeving(p); }, function () { if (w === S.w) { v = { druk: null, meldingen: [] }; $("w-druk").lastElementChild.textContent = "Het verkeer is nu niet op te halen."; } }); }
    function stap(n) { S.i = Math.max(0, Math.min(S.r.length - 1, Math.round(S.i) + n)); toon(); }
    $("terug").onclick = function () { stap(-1); }; $("verder").onclick = function () { stap(1); };
    $("b-kant").onclick = function (e) { var z = Number(e.target.dataset.z); if (z) ga(S.w, S.r[Math.round(S.i)][2], z, ""); };
    // slepen over de weg, met een beetje uitrollen
    var rol = 0;
    strook.addEventListener("pointerdown", function (e) { if (!S.d) return; cancelAnimationFrame(rol); sleep = { x: e.clientX, i: S.i, v: 0, t: e.timeStamp, lx: e.clientX }; strook.setPointerCapture(e.pointerId); strook.classList.add("vast"); });
    strook.addEventListener("pointermove", function (e) { if (!sleep) return; var dt = Math.max(1, e.timeStamp - sleep.t); sleep.v = sleep.v * .6 + (e.clientX - sleep.lx) / dt * .4; sleep.lx = e.clientX; sleep.t = e.timeStamp; S.i = Math.max(0, Math.min(S.r.length - 1, sleep.i - (e.clientX - sleep.x) / B)); toon(); });
    function laatLos(e) {
      if (!sleep) return; var snel = e.timeStamp - sleep.t > 80 || HP.rustig() ? 0 : sleep.v; strook.classList.remove("vast");
      var t0 = performance.now(); (function uit(t) { var dt = Math.min(40, t - t0); t0 = t; S.i = Math.max(0, Math.min(S.r.length - 1, S.i - snel * dt / B)); snel *= Math.pow(.995, dt); if (Math.abs(snel) > .05) { toon(); rol = requestAnimationFrame(uit); } else { sleep = null; S.i = Math.round(S.i); toon(); } })(t0);
    }
    strook.addEventListener("pointerup", laatLos); strook.addEventListener("pointercancel", laatLos);
    addEventListener("resize", function () { if (S.d) teken(); });

    // zoeken met suggesties
    var q = $("q"), tips = $("tips"), fout = $("zoekfout"), opties = [], keus = -1, W = null, P = null;
    HP.json("/data/wegen.json").then(function (d) { W = d; }); HP.json("/data/plaatsen.json").then(function (d) { P = d; });
    function dicht() { tips.hidden = true; q.setAttribute("aria-expanded", "false"); q.removeAttribute("aria-activedescendant"); keus = -1; }
    function zeg(t) { fout.textContent = t; fout.hidden = !t; }
    function naarPlaats(p) { if (!p[3]) return zeg("Bij " + p[0] + " staat geen hectometerpaal binnen 15 kilometer."); zeg(""); actie("zoek"); ga(p[3], p[6], p[4], p[5]); }
    function naarWeg(a) {
      var w = W && W.filter(function (x) { return x[0] === a.weg; })[0]; if (!w) return zeg("De " + a.weg + " heeft geen hectometerpalen in de gegevens van Rijkswaterstaat.");
      zeg(""); actie("zoek"); ga(a.weg, a.hm == null ? w[4] : a.hm, a.z || 1, a.l).then(function (p) { if (a.hm != null && p[2] !== a.hm) zeg("Paal " + km(a.hm) + " bestaat niet op de " + a.weg + ". Dit is de dichtstbijzijnde: " + km(p[2]) + "."); });
    }
    function zoekPlaats(t, n) { var k = kaal(BIJNAAM[t.toLowerCase().trim()] || t.trim()); if (k.length < 2 || !P) return []; return P.filter(function (p) { return kaal(p[0]).indexOf(k) === 0; }).sort(function (a, b) { return a[0].length - b[0].length; }).slice(0, n); }
    q.addEventListener("input", function () {
      zeg(""); var t = q.value.trim(), a = lees(t); opties = [];
      if (a && a.hm == null && W) opties = W.filter(function (w) { return w[0].indexOf(a.weg) === 0; }).slice(0, 6).map(function (w) { return { s: w[0], t: w[1].toLocaleString("nl-NL") + " palen", f: function () { naarWeg({ weg: w[0], hm: null, z: 0, l: "" }); q.value = w[0] + " "; } }; });
      else if (!a) opties = zoekPlaats(t, 6).map(function (p) { return { s: p[0], t: p[3] ? "bij de " + p[3] : "", f: function () { q.value = p[0]; naarPlaats(p); } }; });
      tips.textContent = ""; opties.forEach(function (o, i) { var l = el("li"); l.id = "tip" + i; l.setAttribute("role", "option"); l.appendChild(el("strong", "", o.s)); l.appendChild(el("span", "", o.t)); l.onpointerdown = function (e) { e.preventDefault(); dicht(); o.f(); }; tips.appendChild(l); });
      keus = -1; tips.hidden = !opties.length; q.setAttribute("aria-expanded", String(!!opties.length));
    });
    q.addEventListener("keydown", function (e) {
      if (tips.hidden) return; if (e.key === "Escape") return dicht(); if (e.key !== "ArrowDown" && e.key !== "ArrowUp") return; e.preventDefault();
      keus = (keus + (e.key === "ArrowDown" ? 1 : opties.length - 1) + (keus < 0 && e.key === "ArrowUp" ? 1 : 0)) % opties.length; [].forEach.call(tips.children, function (l, i) { l.setAttribute("aria-selected", String(i === keus)); }); q.setAttribute("aria-activedescendant", "tip" + keus);
    });
    q.addEventListener("blur", function () { setTimeout(dicht, 150); });
    $("zoek").addEventListener("submit", function (e) {
      e.preventDefault(); var k = keus, t = q.value.trim(); dicht(); if (k >= 0) return opties[k].f(); if (!t) return q.focus();
      var a = lees(t); if (a) { q.blur(); return naarWeg(a); } var p = zoekPlaats(t, 1)[0]; if (p) { q.blur(); return naarPlaats(p); } zeg("Niets gevonden voor " + t + ". Typ een weg met paal, zoals A1 86,5, of een plaats.");
    });

    ga("A1", 865, 1, "").then(function () { kaart.zet(S.r[Math.round(S.i)][3] / 1e5, S.r[Math.round(S.i)][4] / 1e5, 3600, false); }, function () { $("w-plaats").textContent = "De palen zijn nu niet op te halen"; });
    setInterval(function () { if (!document.hidden) ververs(); }, 60000);
    elkeMinuut(function () { meldingen().then(function (d) { var k = d.lijst.filter(function (m) { return m.soort !== "werk" && !(m.soort === "brug" && m.van > Date.now() / 1000); }); k.sort(function (a, b) { return rang(a) - rang(b); }); vul($("kort"), k.slice(0, 4), "Op dit moment zijn er geen files, ongevallen of afsluitingen gemeld."); }, function () { vul($("kort"), [], GEEN); }); });
    var b = bewaard(); if (b.length) { $("mijn").hidden = false; b.forEach(function (x) { var a = el("a"); a.href = pad(x.w, x.h, x.z, x.l); a.appendChild(bord(x.w, x.h, x.z, x.l)); a.appendChild(el("span", "", x.p)); $("mijnlijst").appendChild(a); }); }
  }

  function rang(m) { return m.soort === "file" ? 0 : m.titel === "Ongeval" ? 1 : /^(Weg|Rijbaan) dicht/.test(m.titel) ? 2 : /^(Voorwerp|Dier|Glad)/.test(m.titel) ? 3 : m.soort === "dicht" ? 4 : m.titel === "Voertuig met pech" ? 5 : 6; }

  /** Dichtstbijzijnde palen rond een punt, uit het kaartvak zelf en de buren. */
  function dichtbij(lat, lon, n) {
    var i = Math.floor(lat * 10), j = Math.floor(lon * 10), v = []; for (var a = -1; a < 2; a++) for (var b = -1; b < 2; b++) v.push(HP.vak(i + a, j + b));
    return Promise.all(v).then(function (r) { return [].concat.apply([], r).map(function (p) { return { w: p[0], z: p[1], l: p[2], h: p[3], lat: p[4] / 1e5, lon: p[5] / 1e5, m: meter(lat, lon, p[4] / 1e5, p[5] / 1e5) }; }).sort(function (a, b) { return a.m - b.m; }).slice(0, n || 12); });
  }

  // ------------------------------------------------------------ paalpagina
  function paal() {
    var D = $("paal").dataset, w = D.weg, h = Number(D.hm), z = Number(D.z), l = D.l, lat = Number(D.lat), lon = Number(D.lon), d = null;
    var kaart = new HP.Kaart($("kaart"), { klik: function (a, b, m) { dichtbij(a, b, 1).then(function (r) { if (r[0] && r[0].m <= Math.max(60, m)) location.href = pad(r[0].w, r[0].h, r[0].z, r[0].l); }); } });
    kaart.zet(lat, lon, 900, false); kaart.merk(lat, lon, naam(w, h, z, l));
    var soort = document.querySelector(".soort"); kaart.bij(function (n) { soort.querySelector('[data-soort="satelliet"]').hidden = soort.querySelector('[data-soort="kaart"]').hidden = n !== "apple"; });
    soort.addEventListener("click", function (e) { var s = e.target.dataset.soort; if (!s) return; kaart.soort(s); [].forEach.call(soort.querySelectorAll("button"), function (b) { b.setAttribute("aria-pressed", String(b === e.target)); }); });
    $("deel").onclick = function () { deel(D.deel, location.origin + location.pathname, this); };
    var b = $("bewaar"), sleutel = function (x) { return x.w === w && x.h === h && x.z === z && x.l === l; };
    function staat() { var ja = bewaard().some(sleutel); b.setAttribute("aria-pressed", String(ja)); b.textContent = ja ? "Bewaard" : "Bewaar"; } staat();
    b.onclick = function () { var r = bewaard(), ja = r.some(sleutel); r = ja ? r.filter(function (x) { return !sleutel(x); }) : [{ w: w, h: h, z: z, l: l, p: document.querySelector(".titel .bij").textContent }].concat(r).slice(0, 30); try { localStorage.setItem("hectometerpaal_palen", JSON.stringify(r)); } catch (e) {} if (!ja) actie("bewaar"); staat(); };
    weg(w).then(function (x) {
      d = x; var bij = x.p.filter(function (p) { return Math.abs(p[2] - h) <= 12 && !(p[2] === h && p[0] === z && p[1] === l) && meter(lat, lon, p[3] / 1e5, p[4] / 1e5) < 1500; });
      kaart.palen(bij.map(function (p) { return { lat: p[3] / 1e5, lon: p[4] / 1e5, naam: naam(w, p[2], p[0], p[1]), kies: function () { location.href = pad(w, p[2], p[0], p[1]); } }; }));
      elkeMinuut(function () { verkeer(w).then(live, function () { if (x.nr) $("p-druk").textContent = "Het verkeer is nu niet op te halen."; }); });
    });
    function live(v) {
      var ik = d.p.filter(function (p) { return p[2] === h && p[0] === z && p[1] === l; })[0], max = ik ? ik[8] : 100, m = meting(v, z, l, h), g = graad(m, max, l), t = $("p-druk");
      if (d.nr) { t.textContent = ""; if (m) { t.appendChild(el("strong", "", ["", "Het rijdt door.", "Het is druk.", "Er staat file."][g])); t.appendChild(document.createTextNode(" " + gemeten(m) + (v.t ? ". Gemeten om " + klok(v.t) + " uur" : "") + (m[0] !== h ? " bij paal " + km(m[0]) : "") + ".")); } else t.textContent = "Bij deze paal is nu geen meting."; }
      kaart.stroom(stromen(d, v, [1, 2, 0], h - 40, h + 40));
      var r = (v.druk && v.druk[kant(z, l)] || []).slice().sort(function (a, b) { return a[0] - b[0]; }), s = $("p-staven"), n = 0; r.forEach(function (x, i) { if (m && x[0] === m[0]) n = i; });
      r = m && !l ? r.slice(Math.max(0, n - 3), Math.max(0, n - 3) + 8).filter(function (x) { return Math.abs(x[0] - h) < 60; }) : []; if (z === 2) r.reverse(); s.hidden = r.length < 3; s.textContent = "";
      r.forEach(function (x) { var i = el("li"), b = el("i"); b.style.height = Math.max(4, Math.min(130, x[1]) * .62) + "px"; b.style.background = KLEUR[graad(x, max)]; if (x[0] === m[0]) i.className = "nu"; i.appendChild(el("b", "", x[1])); i.appendChild(b); i.appendChild(el("span", "", km(x[0]))); s.appendChild(i); });
      borden(v);
      var q = v.meldingen.filter(function (x) { return Math.abs(x.hm - h) <= 50 || (x.tot && h >= Math.min(x.hm, x.tot) && h <= Math.max(x.hm, x.tot)); }).filter(function (x) { return !z || !x.z || x.z === z; }); $("p-meld").hidden = !q.length; vul(document.querySelector("#p-meld .lijst"), q.slice(0, 5), "");
    }
    function borden(v) {
      var k = v.borden && v.borden[kant(z, l)], best = null, s = $("p-borden"); if (k) Object.keys(k).forEach(function (q) { var a = Math.abs(Number(q) * 10 - h); if (a <= 7 && (!best || a < best.a)) best = { a: a, km: q, b: k[q] }; });
      s.hidden = !best; if (!best) return; var p = s.querySelector(".portaal"), n = Object.keys(best.b).map(Number).sort(function (a, b) { return a - b; }), zin = [], uit = true; p.textContent = "";
      n.forEach(function (i) {
        var c = best.b[i], o = el("span", "matrix"), x = el("span", "beeld"), t = "";
        if (/^[rs]\d/.test(c)) { x.appendChild(el("span", c[0] === "r" ? "ring" : "cijfer", c.slice(1))); t = "strook " + i + ": " + c.slice(1) + " km/u"; }
        else if (c === "x") { x.innerHTML = '<svg viewBox="0 0 50 50"><path d="m9 9 32 32M41 9 9 41" stroke="#FF4A3D" stroke-width="7"/></svg>'; t = "strook " + i + ": dicht"; }
        else if (c === "o") { x.innerHTML = '<svg viewBox="0 0 50 50"><path d="M25 8v30M12 27l13 14 13-14" fill="none" stroke="#3DDC84" stroke-width="7"/></svg>'; t = "strook " + i + ": open"; }
        else if (c === "pl" || c === "pr") { x.innerHTML = '<svg viewBox="0 0 50 50"><path d="' + (c === "pl" ? "M40 10 12 38M12 18v20h20" : "M10 10l28 28M38 18v20H18") + '" fill="none" stroke="#fff" stroke-width="7"/></svg>'; t = "strook " + i + ": invoegen naar " + (c === "pl" ? "links" : "rechts"); }
        else if (c === "e") { x.innerHTML = '<svg viewBox="0 0 50 50"><circle cx="25" cy="25" r="19" fill="none" stroke="#fff" stroke-width="4"/><path d="M38 11 12 39" stroke="#fff" stroke-width="5"/></svg>'; t = "strook " + i + ": einde beperking"; }
        else if (c === "?") { x.appendChild(el("span", "cijfer", "?")); t = "strook " + i + ": onbekend"; }
        if (t) { zin.push(t); uit = false; } o.appendChild(x); o.appendChild(el("span", "", i)); p.appendChild(o);
      });
      var tekst = uit ? "Geen beperkingen. De borden bij " + Number(best.km).toFixed(1).replace(".", ",") + " staan uit." : "Bij " + Number(best.km).toFixed(1).replace(".", ",") + ", geteld vanaf de middenberm: " + zin.join(", ") + "."; p.setAttribute("aria-label", tekst); s.querySelector("p").textContent = tekst;
    }
  }

  // ------------------------------------------------------------ wegpagina
  function wegPagina() {
    var w = document.querySelector("main").dataset.weg, kaart = new HP.Kaart($("kaart"), { klik: function (a, b, m) { dichtbij(a, b, 1).then(function (r) { if (r[0] && r[0].m <= Math.max(150, m)) location.href = pad(r[0].w, r[0].h, r[0].z, r[0].l); }); } });
    weg(w).then(function (d) {
      var a = 90, b = 0, c = 90, e = 0; d.p.forEach(function (p) { a = Math.min(a, p[3] / 1e5); b = Math.max(b, p[3] / 1e5); c = Math.min(c, p[4] / 1e5); e = Math.max(e, p[4] / 1e5); });
      var maat = Math.max((b - a) * 111250 * 1.7, (e - c) * 68000) * 1.15; kaart.bij(function (n) { var m = d.p[d.p.length >> 2]; if (n === "apple" || maat < 36000) kaart.zet((a + b) / 2, (c + e) / 2, Math.max(1500, maat), false); else kaart.zet(m[3] / 1e5, m[4] / 1e5, 30000, false); });
      elkeMinuut(function () { verkeer(w).then(function (v) { kaart.stroom(stromen(d, v, [1, 2, 0], 0, 1e5)); vul(document.querySelector("#w-meldingen .lijst"), v.meldingen, "Op dit moment zijn er geen meldingen op de " + w + "."); }, function () { vul(document.querySelector("#w-meldingen .lijst"), [], GEEN); }); });
    });
  }

  // ------------------------------------------------------------ nu op de weg
  function nu() {
    var f = "", d = null, knop = $("filters");
    function toon() { if (!d) return; var r = d.lijst.filter(function (m) { return !f || m.soort === f; }); [].forEach.call(knop.children, function (b) { var n = b.dataset.f, a = d.lijst.filter(function (m) { return !n || m.soort === n; }).length; b.textContent = b.textContent.replace(/ \d+$/, "") + " " + a; b.setAttribute("aria-pressed", String(n === f)); }); vul($("lijst"), r, "Geen meldingen van deze soort op dit moment."); }
    knop.onclick = function (e) { if (e.target.dataset.f == null) return; f = e.target.dataset.f; toon(); };
    elkeMinuut(function () { meldingen().then(function (x) { if (!x.t) throw 0; d = x; $("stand").textContent = "Stand van " + klok(x.t) + " uur, elke minuut bijgewerkt"; toon(); }).catch(function () { if (!d) { $("stand").textContent = GEEN; } }); });
  }

  // ------------------------------------------------------------ waar ben ik
  function waar() {
    var kaart = new HP.Kaart($("kaart"), {}), keus = null, vast = false, wacht = null, laatste = null, eerste = true; kaart.zet(52.18402, 6.009, 9000, false);
    function fout(t) { $("h-fout").textContent = t; $("h-fout").hidden = false; }
    function zoek() {
      $("h-fout").hidden = true; if (!navigator.geolocation) return fout("Deze browser kan je plek niet bepalen. Zoek je paal op het bordje langs de weg."); $("h-zoek").textContent = "Zoeken met gps"; $("h-zoek").disabled = true; actie("gps");
      if (wacht != null) navigator.geolocation.clearWatch(wacht);
      wacht = navigator.geolocation.watchPosition(plek, function (e) { if (laatste) return; $("h-zoek").textContent = "Zoek mijn paal"; $("h-zoek").disabled = false; fout(e.code === 1 ? "Je browser geeft geen toegang tot je plek. Zet locatie aan voor deze site en probeer het opnieuw." : "De gps vindt je plek nog niet. Ga als het veilig is naar buiten en probeer het opnieuw."); }, { enableHighAccuracy: true, maximumAge: 5000, timeout: 20000 });
    }
    function plek(p) {
      var c = p.coords; laatste = c; kaart.ik(c.latitude, c.longitude, c.accuracy);
      dichtbij(c.latitude, c.longitude, 400).then(function (r) {
        $("h-start").hidden = true; $("h-uit").hidden = false; $("h-fout").hidden = true;
        if (!r.length) { $("h-uit").hidden = true; return fout("In je buurt staan geen hectometerpalen."); }
        // rijd je, dan kiest de rijrichting de goede rijbaan
        if (!vast) { keus = r[0]; if (c.speed > 3 && c.heading != null && r[0].z && !r[0].l) { var a = r.filter(function (q) { return q.w === r[0].w && !q.l && q.z === r[0].z; }).slice(0, 2); if (a.length > 1) { a.sort(function (x, y) { return x.h - y.h; }); var k = Math.atan2((a[1].lon - a[0].lon) * .61, a[1].lat - a[0].lat) * 180 / Math.PI + (r[0].z === 2 ? 180 : 0), v = Math.abs(((c.heading - k) % 360 + 540) % 360 - 180); if (v > 90) keus = ander(r, r[0]) || r[0]; } } }
        else { var n = r.filter(function (q) { return q.w === keus.w && q.z === keus.z && q.l === keus.l; })[0]; if (n) keus = n; }
        toon(r);
      });
    }
    function ander(r, k) { return r.filter(function (q) { return q.w === k.w && !q.l && q.z === 3 - k.z; })[0]; }
    function toon(r) {
      var k = keus, c = laatste, ver = k.m > 250; $("h-kop").textContent = ver ? "De dichtstbijzijnde paal" : "Je staat bij deze paal"; $("h-bord").textContent = ""; $("h-bord").appendChild(bord(k.w, k.h, k.z, k.l));
      var af = k.m >= 1000 ? (k.m / 1000).toFixed(1).replace(".", ",") + " kilometer" : Math.round(k.m / 5) * 5 + " meter"; $("h-tekst").textContent = (ver ? "Deze paal staat op " + af + " van je plek." : "Ongeveer " + af + " van je plek.") + " Je gps is op " + Math.round(c.accuracy) + " meter nauwkeurig.";
      weg(k.w).then(function (d) { if (keus !== k) return; var p = d.p.filter(function (q) { return q[2] === k.h && q[0] === k.z && q[1] === k.l; })[0]; if (!p) return; k.p = d.pl[p[5]]; k.g = d.gm[p[6]]; k.ri = k.z && !k.l && d.ri ? "richting " + d.ri[k.z === 1 ? 1 : 0] : ""; $("h-tekst").textContent = "Bij " + k.p + (k.ri ? ", " + k.ri : "") + ". " + $("h-tekst").textContent; });
      var o = k.z && !k.l && ander(r, k); $("h-wissel").hidden = !o || ver; $("h-wissel").onclick = function () { keus = o; vast = true; toon(r); };
      var doos = $("h-ander"), g = {}; doos.textContent = ""; r.forEach(function (q) { var s = q.w + q.z + q.l; if (!g[s] && q.m < Math.max(60, c.accuracy * 2, k.m + 40)) g[s] = q; }); var s = Object.keys(g).filter(function (x) { return x !== k.w + k.z + k.l && !(o && x === o.w + o.z + o.l); }).slice(0, 5); doos.hidden = !s.length;
      if (s.length) doos.appendChild(el("span", "", "Of staat er op het bord:")); s.forEach(function (x) { var q = g[x], b = el("button", "", naam(q.w, q.h, q.z, q.l)); b.type = "button"; b.onclick = function () { keus = q; vast = true; toon(r); }; doos.appendChild(b); });
      kaart.merk(k.lat, k.lon, naam(k.w, k.h, k.z, k.l)); kaart.zet((c.latitude + k.lat) / 2, (c.longitude + k.lon) / 2, Math.max(500, k.m * 3.5), !eerste); eerste = false;
      $("h-deel").onclick = function () { deel("Ik sta bij hectometerpaal " + naam(k.w, k.h, k.z, k.l) + (k.p ? ", bij " + k.p + " (gemeente " + k.g + ")" : "") + (k.ri ? ", " + k.ri : "") + ". Mijn coördinaten: " + c.latitude.toFixed(5) + ", " + c.longitude.toFixed(5), location.origin + pad(k.w, k.h, k.z, k.l), this); };
    }
    $("h-zoek").onclick = zoek;
    // toestemming al gegeven: meteen zoeken
    if (navigator.permissions) navigator.permissions.query({ name: "geolocation" }).then(function (p) { if (p.state === "granted") zoek(); }, function () {});
  }

  ({ home: home, paal: paal, weg: wegPagina, nu: nu, waar: waar }[pagina] || function () {})();
  if ("serviceWorker" in navigator && location.protocol === "https:") navigator.serviceWorker.register("/sw.js");
})();
