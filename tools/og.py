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
"""Maakt de deelafbeeldingen web/og/android.png en web/og/wegen.png (1200 x 630, Nederlands).  python3 tools/og.py"""
import base64, pathlib
from playwright.sync_api import sync_playwright
W = pathlib.Path(__file__).resolve().parents[1] / 'web'
b = lambda p: base64.b64encode((W / p).read_bytes()).decode()
F = ''.join(f'@font-face{{font-family:O;font-weight:{w};src:url(data:font/woff2;base64,{b(f"assets/fonts/overpass-{w}.woff2")})}}' for w in (600, 900))
BASIS = f'<!doctype html><meta charset="utf-8"><style>{F}*{{margin:0;box-sizing:border-box}}body{{width:1200px;height:630px;font-family:O;overflow:hidden;position:relative}}'
android = BASIS + f'''body{{background:#00703C;color:#fff}}h1{{font-weight:900;font-size:84px;line-height:1.02;letter-spacing:-.015em;position:absolute;left:72px;top:170px;width:640px}}p{{position:absolute;left:72px;top:385px;width:560px;font-weight:600;font-size:32px;line-height:1.3}}img.t{{position:absolute;right:88px;top:58px;width:330px;border:9px solid #10181A;border-radius:46px}}.i{{position:absolute;left:72px;top:54px;display:flex;gap:16px;align-items:center;font-weight:900;font-size:34px}}.i img{{width:80px;margin:-8px -6px -8px -8px}}.i span{{padding-top:8px}}.w{{position:absolute;left:0;right:0;bottom:0;height:54px;background:#2E3432;border-top:5px solid #fff}}.w i{{position:absolute;top:21px;width:60px;height:7px;background:#fff}}</style><div class=w>{"".join(f'<i style="left:{x}px"></i>' for x in range(20, 1200, 120))}</div><div class=i><img src="data:image/svg+xml;base64,{b("assets/icoon.svg")}"><span>Paalvinder</span></div><h1>Weet altijd waar je staat</h1><p>Gratis app voor Android, zonder reclame en zonder account</p><img class=t src="data:image/webp;base64,{b("assets/app/nu.webp")}">'''
WEGEN = 'A1 A2 A4 A6 A7 A12 A15 A27 A28 N33 N50 N57 N99 N348 N786'.split()
wegen = BASIS + f'''body{{background:#E3E8E4;color:#1F2625}}.s{{position:absolute;left:72px;top:82px;width:530px;display:grid;grid-template-columns:repeat(3,1fr);gap:16px}}b{{height:72px;border-radius:12px;border:4px solid #fff;display:grid;place-items:center;font-weight:900;font-size:38px;color:#fff;background:#C8102E}}b span{{padding-top:7px}}b.n{{background:#FFC917;color:#1F2625;border-color:#1F2625}}h1{{position:absolute;left:670px;top:140px;width:470px;font-weight:900;font-size:62px;line-height:1.02}}p{{position:absolute;left:670px;top:296px;width:450px;font-weight:600;font-size:29px;line-height:1.3}}u{{position:absolute;left:670px;top:447px;text-decoration:none;color:#00703C;font-weight:600;font-size:27px}}.g{{position:absolute;left:0;right:0;top:548px;height:12px;background:#3DBE76}}.weg{{position:absolute;left:0;right:0;top:560px;bottom:0;background:#333938}}.weg i{{position:absolute;top:41px;width:56px;height:7px;background:#fff}}</style><div class=s>{"".join(f'<b class="{x[0].lower()}"><span>{x}</span></b>' for x in WEGEN)}</div><h1>Alle A-wegen en N-wegen</h1><p>Kies een weg en vind elke paal</p><u>hectometerpaal.lrvdlinden.app</u><div class=g></div><div class=weg>{"".join(f'<i style="left:{x}px"></i>' for x in range(20, 1200, 144))}</div>'''
with sync_playwright() as p:
    x = p.chromium.launch(); g = x.new_page(viewport={'width': 1200, 'height': 630})
    for n, h in (('android', android), ('wegen', wegen)): g.set_content(h); g.wait_for_timeout(400); g.screenshot(path=str(W / f'og/{n}.png'))
    x.close()
