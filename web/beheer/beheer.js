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
  var ACTIE = { deel: "Plek gedeeld", route: "Route geopend", bewaar: "Paal bewaard", gps: "Waar ben ik gebruikt", bel112: "112 aangetikt", belrws: "Rijkswaterstaat aangetikt", zoek: "Gezocht", apple: "Apple Kaarten" };
  function el(t, x, k) { var e = document.createElement(t); if (x != null) e.textContent = x; if (k) e.className = k; return e; }
  function n(x) { return Number(x).toLocaleString("nl-NL"); }
  function api(p, body) { return fetch("/beheer/api/" + p, { method: body === undefined ? "GET" : "POST", credentials: "same-origin", headers: { "Content-Type": "application/json" }, body: body === undefined ? undefined : JSON.stringify(body) }).then(function (r) { return r.json().catch(function () { return {}; }).then(function (d) { if (!r.ok) { var e = new Error(d.fout || "Er ging iets mis"); e.status = r.status; throw e; } return d; }); }); }
  function inlog(ja) { $("inlog").hidden = !ja; $("bord").hidden = $("menu").hidden = ja; if (ja) $("user").focus(); }
  function laad() { return api("stand?dagen=" + $("dagen").value).then(toon).catch(function (e) { if (e.status === 401) inlog(true); else alertje(e.message); }); }
  function alertje(t) { inlog(true); $("fout").textContent = t; $("fout").hidden = false; }
  function toon(d) {
    inlog(false); var k = Object.keys(d.dagen), tot = k.reduce(function (s, x) { return [s[0] + d.dagen[x][0], s[1] + d.dagen[x][1]]; }, [0, 0]), c = $("cijfers"), v = d.dagen[k[k.length - 1]]; c.textContent = "";
    [[n(v[0]), "bezoekers vandaag"], [n(tot[0]), "bezoekers, per dag geteld"], [n(tot[1]), "pagina's bekeken"], [d.apple ? "Aan" : "Uit", "Apple Kaarten", d.apple ? "goed" : "let"], [d.data ? n(d.data.palen) : "Geen", d.data ? "palen, stand " + d.data.datum : "palendata", d.data ? "" : "let"]].forEach(function (x) { var e = el("div", null, x[2]); e.appendChild(el("b", x[0])); e.appendChild(el("span", x[1])); c.appendChild(e); });
    var g = $("grafiek"), max = Math.max.apply(null, k.map(function (x) { return d.dagen[x][0]; }).concat(1)); g.textContent = "";
    k.forEach(function (x) { var b = el("button"), i = el("i"); b.type = "button"; i.style.height = d.dagen[x][0] / max * 100 + "%"; var t = new Date(x + "T12:00:00").toLocaleDateString("nl-NL", { weekday: "short", day: "numeric", month: "long" }); b.appendChild(i); b.appendChild(el("span", t + ": " + n(d.dagen[x][0]) + " bezoekers, " + n(d.dagen[x][1]) + " pagina's")); g.appendChild(b); });
    var t = $("bronnen"); t.textContent = ""; Object.keys(d.bronnen).forEach(function (x) { var b = d.bronnen[x], r = el("tr"); r.appendChild(el("th", NAAM[x])).scope = "row"; r.appendChild(el("td", !b ? "Nog niet opgehaald" : b.ok ? "In orde" : "Fout: " + b.fout)); r.appendChild(el("td", b && b.goed ? geleden(d.nu - b.goed) : "")); r.appendChild(el("td", b && b.aantal != null ? n(b.aantal) : "")); r.appendChild(el("td", b && b.ms ? (b.ms / 1000).toFixed(1).replace(".", ",") + " s" : "")); t.appendChild(r); });
    var l = $("lijsten"); l.textContent = ""; [["Pagina's", d.paginas], ["Wegen", d.wegen], ["Palen", d.palen], ["Knoppen", d.acties.map(function (x) { return [ACTIE[x[0]] || x[0], x[1]]; })], ["Apparaat", d.apparaat]].forEach(function (x) { var s = el("div"), u = el("ul"); s.appendChild(el("h2", x[0])); if (!x[1].length) s.appendChild(el("p", "Nog geen gegevens in deze periode.", "leeg")); x[1].forEach(function (r) { var i = el("li"); i.appendChild(el("span", r[0] === "/" ? "Home" : r[0])); i.appendChild(el("b", n(r[1]))); u.appendChild(i); }); s.appendChild(u); l.appendChild(s); });
  }
  function geleden(s) { return s < 90 ? "Net" : s < 5400 ? Math.round(s / 60) + " minuten geleden" : s < 172800 ? Math.round(s / 3600) + " uur geleden" : Math.round(s / 86400) + " dagen geleden"; }
  $("inlog").onsubmit = function (e) { e.preventDefault(); $("fout").hidden = true; api("login", { user: $("user").value, password: $("pw").value }).then(function () { $("pw").value = ""; return laad(); }, function (x) { $("fout").textContent = x.message; $("fout").hidden = false; }); };
  $("uit").onclick = function () { api("logout", {}).then(function () { inlog(true); }); };
  $("ververs").onclick = function () { var b = this; b.disabled = true; b.textContent = "Bezig"; api("ververs", {}).then(toon).finally(function () { b.disabled = false; b.textContent = "Ververs verkeer"; }); };
  $("dagen").onchange = laad; laad();
})();
