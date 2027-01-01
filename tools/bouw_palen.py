#!/usr/bin/env python3
# © 2027 PixelForges. Alle rechten voorbehouden.
# Deze code (geheel of gedeeltelijk) is eigendom van PixelForges en mag niet
# worden gekopieerd, hergebruikt, aangepast of verspreid zonder voorafgaande
# schriftelijke toestemming.
# Toestemming aanvragen: https://pixelforges.nl (contactformulier) of hallo@pixelforges.nl
#
# © 2027 PixelForges. All rights reserved.
# This code (in whole or in part) is the property of PixelForges and may not be
# copied, reused, modified or distributed without prior written permission.
# Request permission: https://pixelforges.nl (contact form) or hallo@pixelforges.nl
"""Maakt palen.bin voor de apps uit web/data, zodat ze zonder internet weten bij welke paal je staat.   python3 tools/bouw_palen.py
Indeling (little endian): "HMP1", u32 lengte van de JSON-kop, de kop, opgevuld tot een veelvoud van 4, daarna per kolom alle palen:
i32 lat*1e5, i32 lon*1e5, u16 hectometer, u16 plaats, u16 gemeente, u8 kant (zijde + 3 * letter, a = 1), u8 beheerder, u8 dag, u8 nacht.
Kop: datum, n, wegen [[naam, gebied, begin, aantal, [richting Li, richting Re] of null, 1 als er meetlussen zijn]], plaatsen, gemeenten, beheerders.
Per weg gesorteerd op kant en daarna hectometer. Draai dit na "Palen bijwerken" en maak dan nieuwe versies van de apps."""
import array, json, pathlib, struct, sys
W = pathlib.Path(__file__).resolve().parent.parent; D = W / "web/data"
lees = lambda p: json.loads(p.read_text(encoding="utf-8"))
def lijst():
    d = {}
    return d, lambda s: d.setdefault(s, len(d))
(P, ip), (G, ig), (B, ib) = lijst(), lijst(), lijst()
rijen, wegen = [], []
for w in lees(D / "wegen.json"):
    f = lees(D / f"weg/{w[0].lower()}.json"); begin = len(rijen)
    for z, l, hm, la, lo, pl, gm, bh, dag, nacht in sorted(f["p"], key=lambda r: (r[1], r[0], r[2])):
        rijen.append((la, lo, hm, ip(f["pl"][pl]), ig(f["gm"][gm]), z + 3 * (ord(l) - 96 if l else 0), ib(f["bh"][bh]), dag or 0, nacht or 0))
    wegen.append([w[0], w[3], begin, len(rijen) - begin, f.get("ri"), 1 if w[2] else 0])
kop = json.dumps({"datum": lees(D / "versie.json")["datum"], "n": len(rijen), "wegen": wegen, "plaatsen": list(P), "gemeenten": list(G), "beheerders": list(B)}, ensure_ascii=False, separators=(",", ":")).encode()
kop += b" " * (-(len(kop) + 8) % 4)
uit = b"HMP1" + struct.pack("<I", len(kop)) + kop
for i, t in enumerate("iiHHHBBBB"):
    a = array.array(t, [r[i] for r in rijen]); assert sys.byteorder == "little"; uit += a.tobytes()
for doel in ("ios/Kern/palen.bin", "android/app/src/main/assets/palen.bin"):
    p = W / doel; p.parent.mkdir(parents=True, exist_ok=True); p.write_bytes(uit)
print(f"{len(rijen)} palen, {len(wegen)} wegen, {len(uit) / 1e6:.1f} MB")
