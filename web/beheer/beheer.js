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
  var $ = function (i) { return document.getElementById(i); }, NAAM = { drukte: "Verkeersdrukte", borden: "Matrixborden", meldingen: "Meldingen", bruggen: "Brugopeningen" };
  var ACTIE = { deel: "Plek gedeeld", route: "Route geopend", bewaar: "Paal bewaard", gps: "Waar ben ik gebruikt", bel112: "112 aangetikt", belrws: "Rijkswaterstaat aangetikt", zoek: "Gezocht", apple: "Apple Kaarten", apk: "Android-app gedownload" };
  function el(t, x, k) { var e = document.createElement(t); if (x != null) e.textContent = x; if (k) e.className = k; return e; }
  function n(x) { return Number(x).toLocaleString("nl-NL"); }
  function api(p, body) { return fetch("/beheer/api/" + p, { method: body === undefined ? "GET" : "POST", credentials: "same-origin", headers: { "Content-Type": "application/json" }, body: body === undefined ? undefined : JSON.stringify(body) }).then(function (r) { return r.json().catch(function () { return {}; }).then(function (d) { if (!r.ok) { var e = new Error(d.fout || "Er ging iets mis"); e.status = r.status; throw e; } return d; }); }); }
  function inlog(ja) { $("inlog").hidden = !ja; $("bord").hidden = $("menu").hidden = ja; if (ja) $("user").focus(); }
  function laad() { return api("stand?dagen=" + $("dagen").value).then(toon).catch(function (e) { if (e.status === 401) inlog(true); else alertje(e.message); }); }
  function alertje(t) { inlog(true); $("fout").textContent = t; $("fout").hidden = false; }
  function toon(d) {
    inlog(false); apps(d); var k = Object.keys(d.dagen), tot = k.reduce(function (s, x) { return [s[0] + d.dagen[x][0], s[1] + d.dagen[x][1]]; }, [0, 0]), c = $("cijfers"), v = d.dagen[k[k.length - 1]]; c.textContent = "";
    [[n(v[0]), "bezoekers vandaag"], [n(tot[0]), "bezoekers, per dag geteld"], [n(tot[1]), "pagina's bekeken"], [d.apple ? "Aan" : "Uit", "Apple Kaarten", d.apple ? "goed" : "let"], [d.data ? n(d.data.palen) : "Geen", d.data ? "palen, stand " + d.data.datum : "palendata", d.data ? "" : "let"]].forEach(function (x) { var e = el("div", null, x[2]); e.appendChild(el("b", x[0])); e.appendChild(el("span", x[1])); c.appendChild(e); });
    var g = $("grafiek"), max = Math.max.apply(null, k.map(function (x) { return d.dagen[x][0]; }).concat(1)); g.textContent = "";
    k.forEach(function (x) { var b = el("button"), i = el("i"); b.type = "button"; i.style.height = d.dagen[x][0] / max * 100 + "%"; var t = new Date(x + "T12:00:00").toLocaleDateString("nl-NL", { weekday: "short", day: "numeric", month: "long" }); b.appendChild(i); b.appendChild(el("span", t + ": " + n(d.dagen[x][0]) + " bezoekers, " + n(d.dagen[x][1]) + " pagina's")); g.appendChild(b); });
    var t = $("bronnen"); t.textContent = ""; Object.keys(d.bronnen).forEach(function (x) { var b = d.bronnen[x], r = el("tr"); r.appendChild(el("th", NAAM[x])).scope = "row"; r.appendChild(el("td", !b ? "Nog niet opgehaald" : b.ok ? "In orde" : "Fout: " + b.fout)); r.appendChild(el("td", b && b.goed ? geleden(d.nu - b.goed) : "")); r.appendChild(el("td", b && b.aantal != null ? n(b.aantal) : "")); r.appendChild(el("td", b && b.ms ? (b.ms / 1000).toFixed(1).replace(".", ",") + " s" : "")); t.appendChild(r); });
    var l = $("lijsten"); l.textContent = ""; [["Pagina's", d.paginas], ["Wegen", d.wegen], ["Palen", d.palen], ["Knoppen", d.acties.map(function (x) { return [ACTIE[x[0]] || x[0], x[1]]; })], ["Apparaat", d.apparaat]].forEach(function (x) { var s = el("div"), u = el("ul"); s.appendChild(el("h2", x[0])); if (!x[1].length) s.appendChild(el("p", "Nog geen gegevens in deze periode.", "leeg")); x[1].forEach(function (r) { var i = el("li"); i.appendChild(el("span", r[0] === "/" ? "Home" : r[0])); i.appendChild(el("b", n(r[1]))); u.appendChild(i); }); s.appendChild(u); l.appendChild(s); });
  }
  function lijsten(doel, l) { doel.textContent = ""; l.forEach(function (x) { var s = el("div"), u = el("ul"); s.appendChild(el("h2", x[0])); if (!x[1].length) s.appendChild(el("p", "Nog geen gegevens.", "leeg")); x[1].forEach(function (r) { var i = el("li"); i.appendChild(el("span", r[0])); i.appendChild(el("b", n(r[1]))); u.appendChild(i); }); s.appendChild(u); doel.appendChild(s); }); }
  function apps(d) {
    var a = d.app, c = $("appcijfers"); c.textContent = "";
    [[n(a.actief.dag), "actief vandaag"], [n(a.actief.maand), "actief in 30 dagen"], [n(a.toestellen.ios), "iPhones en iPads met meldingen"], [n(a.toestellen.android), "Android-toestellen met meldingen"], [a.android ? a.android.versionName + " (" + a.android.versionCode + ")" : "Geen", "Android-versie op de site", a.android ? "" : "let"]].forEach(function (x) { var e = el("div", null, x[2]); e.appendChild(el("b", x[0])); e.appendChild(el("span", x[1])); c.appendChild(e); });
    lijsten($("applijsten"), [["Versies, 30 dagen", a.versies], ["Gevolgde wegen", a.wegen], ["Vaste trajecten", a.trajecten ? [["Ingesteld", a.trajecten]] : []]]);
    var p = a.push, oud = d.nu - p.cron > 300;
    $("pushstaat").textContent = !p.ingesteld ? "Apple-pushsleutel ontbreekt: start Hectometerpaal config." : !p.aan ? "Staan uit. Niemand krijgt nu een verkeersmelding." : oud ? "Staan aan, maar de minuuttaak op de server " + (p.cron ? "liep " + geleden(d.nu - p.cron).toLowerCase() + " voor het laatst." : "heeft nog niet gedraaid.") : "Staan aan. " + (p.wachtrij ? n(p.wachtrij) + " berichten in de wachtrij." : "Alles is verstuurd.");
    $("pushstaat").className = !p.ingesteld || !p.aan || oud ? "let" : ""; $("pushknop").textContent = p.aan ? "Zet uit" : "Zet aan"; $("pushknop").dataset.aan = p.aan ? "" : "1";
    var t = $("rondes"); t.textContent = ""; if (!a.rondes.length) { var leeg = el("tr"), q = el("td", "Nog niets verstuurd."); q.colSpan = 5; leeg.appendChild(q); t.appendChild(leeg); }
    a.rondes.forEach(function (x) { var r = el("tr"), b = el("td"); r.appendChild(el("td", new Date(x.op * 1000).toLocaleString("nl-NL", { day: "numeric", month: "short", hour: "2-digit", minute: "2-digit" }))); b.appendChild(el("strong", x.titel)); if (x.tekst) b.appendChild(el("div", x.tekst)); r.appendChild(b); r.appendChild(el("td", n(x.aantal))); r.appendChild(el("td", n(x.ok))); r.appendChild(el("td", x.fout ? n(x.fout) + (x.reden ? ", " + x.reden : "") : "0")); t.appendChild(r); });
  }
  function tab(x) { document.querySelectorAll("[data-tab]").forEach(function (b) { b.setAttribute("aria-selected", b.dataset.tab === x); }); document.querySelectorAll("[data-deel]").forEach(function (b) { b.hidden = b.dataset.deel !== x; }); }
  document.querySelectorAll("[data-tab]").forEach(function (b) { b.onclick = function () { tab(b.dataset.tab); history.replaceState(null, "", "#" + b.dataset.tab); }; });
  if (["apps", "push"].indexOf(location.hash.slice(1)) >= 0) tab(location.hash.slice(1));
  $("pushknop").onclick = function () { var b = this; b.disabled = true; api("push", { aan: !!b.dataset.aan }).then(toon).catch(function (e) { $("pushstaat").textContent = e.message; }).finally(function () { b.disabled = false; }); };
  $("nieuws").onsubmit = function (e) {
    e.preventDefault(); var f = this, b = f.querySelector("button"), u = $("n-uit"), in_ = { titel: $("n-titel").value, tekst: $("n-tekst").value, url: $("n-url").value, pf: $("n-pf").value };
    if (!b.dataset.zeker) { b.disabled = true; api("nieuws", in_).then(function (d) { u.textContent = d.ontvangers ? "Dit gaat naar " + n(d.ontvangers) + (d.ontvangers === 1 ? " toestel." : " toestellen.") : "Er zijn nog geen toestellen die berichten willen."; if (d.ontvangers) { b.dataset.zeker = "1"; b.textContent = "Ja, versturen"; } }).catch(function (x) { u.textContent = x.message; }).finally(function () { b.disabled = false; }); return; }
    b.disabled = true; in_.verstuur = true; api("nieuws", in_).then(function (d) { u.textContent = "Verstuurd naar " + n(d.ontvangers) + "."; f.reset(); return laad(); }).catch(function (x) { u.textContent = x.message; }).finally(function () { b.disabled = false; herstel(); });
  };
  function herstel() { var b = $("nieuws").querySelector("button"); delete b.dataset.zeker; b.textContent = "Versturen"; }
  $("nieuws").oninput = herstel;
  function geleden(s) { return s < 90 ? "Net" : s < 5400 ? Math.round(s / 60) + " minuten geleden" : s < 172800 ? Math.round(s / 3600) + " uur geleden" : Math.round(s / 86400) + " dagen geleden"; }
  $("inlog").onsubmit = function (e) { e.preventDefault(); $("fout").hidden = true; api("login", { user: $("user").value, password: $("pw").value }).then(function () { $("pw").value = ""; return laad(); }, function (x) { $("fout").textContent = x.message; $("fout").hidden = false; }); };
  $("uit").onclick = function () { api("logout", {}).then(function () { inlog(true); }); };
  $("ververs").onclick = function () { var b = this; b.disabled = true; b.textContent = "Bezig"; api("ververs", {}).then(toon).finally(function () { b.disabled = false; b.textContent = "Ververs verkeer"; }); };
  $("dagen").onchange = laad; laad();
})();
