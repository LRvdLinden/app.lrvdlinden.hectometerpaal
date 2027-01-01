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
// Houdt de site bruikbaar bij slecht bereik: eerst het net, anders de laatst bewaarde versie.
const CACHE = "hectometerpaal-1", DATA = "hectometerpaal-data-1";
self.addEventListener("install", (e) => { e.waitUntil(caches.open(CACHE).then((c) => c.addAll(["/waar-ben-ik", "/data/wegen.json"])).catch(() => {}).then(() => self.skipWaiting())); });
self.addEventListener("activate", (e) => { e.waitUntil(caches.keys().then((k) => Promise.all(k.filter((n) => n !== CACHE && n !== DATA).map((n) => caches.delete(n)))).then(() => self.clients.claim())); });
function net(req, naam, ms) {
  return caches.open(naam).then((c) => {
    const vers = fetch(req).then((r) => { if (r.ok && !r.redirected) c.put(req, r.clone()); return r; });
    const oud = () => c.match(req).then((r) => r || Promise.reject(new Error("geen kopie")));
    return Promise.race([vers, new Promise((_, mis) => setTimeout(mis, ms))]).catch(() => oud().catch(() => vers));
  });
}
self.addEventListener("fetch", (e) => {
  const u = new URL(e.request.url);
  if (e.request.method !== "GET" || u.origin !== location.origin || u.pathname.startsWith("/api/") || u.pathname.startsWith("/beheer") || u.pathname.startsWith("/og/")) return;
  // palen veranderen hooguit maandelijks: meteen uit de kopie, op de achtergrond bijwerken
  if (u.pathname.startsWith("/data/")) return e.respondWith(caches.open(DATA).then((c) => c.match(e.request).then((oud) => { const vers = fetch(e.request).then((r) => { if (r.ok) c.put(e.request, r.clone()); return r; }); if (oud) { e.waitUntil(vers.catch(() => {})); return oud; } return vers; })));
  if (u.pathname.startsWith("/assets/")) return e.respondWith(caches.open(CACHE).then((c) => c.match(e.request).then((r) => r || fetch(e.request).then((n) => { if (n.ok) c.put(e.request, n.clone()); return n; }))));
  e.respondWith(net(e.request, CACHE, e.request.mode === "navigate" ? 4000 : 8000));
});
