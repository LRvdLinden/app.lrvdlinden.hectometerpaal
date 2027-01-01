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
"""Maakt de app-iconen uit web/assets/icoon.svg: het bord in een ruim groen vlak.  python3 tools/iconen.py [svg-uitvoer]
iPhone: bord op 80%. Apple Watch en Android: kleiner, zodat de hoeken van het bord ruim binnen een ronde uitsnede vallen."""
import io, pathlib, re, sys
from PIL import Image
from playwright.sync_api import sync_playwright
W = pathlib.Path(__file__).resolve().parents[1]; s = (W / 'tools/bord.svgdeel').read_text()
def svg(f, rx=0): d = 256 * (1 - f); return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" role="img" aria-label="Hectometerbord A1 Re 86,5"><rect width="512" height="512" rx="{rx}" fill="#00703C"/><g transform="translate({d:g} {d:g}) scale({f:g})">{s}</g></svg>'
with sync_playwright() as p:
    b = p.chromium.launch(); g = b.new_page(viewport={'width': 1024, 'height': 1024})
    for f, doelen in ((.8, ['App/Assets.xcassets/AppIcon.appiconset', 'App/Assets.xcassets/AppIconDisplay.imageset']), (.73, ['Watch/Assets.xcassets/AppIcon.appiconset'])):
        g.set_content(f'<!doctype html><style>*{{margin:0}}svg{{display:block;width:1024px}}</style>{svg(f)}'); i = Image.open(io.BytesIO(g.screenshot())).convert('RGB')
        for d in doelen: (i.resize((256, 256), Image.LANCZOS) if 'Display' in d else i).save(W / 'ios' / d / 'icoon.png', optimize=True)
    b.close()
a = .103; t = 54 - 256 * a   # in een vlak van 108 dp; alles binnen de veilige cirkel van 66 dp
for n in ('ic_voor', 'ic_mono'):
    q = W / f'android/app/src/main/res/drawable/{n}.xml'; x = q.read_text()
    q.write_text(re.sub(r'android:scaleX="[^"]*" android:scaleY="[^"]*" android:translateX="[^"]*" android:translateY="[^"]*"', f'android:scaleX="{a}" android:scaleY="{a}" android:translateX="{t:.3f}" android:translateY="{t:.3f}"', x, count=1))
if len(sys.argv) > 1: pathlib.Path(sys.argv[1]).write_text(svg(.8, 104))
