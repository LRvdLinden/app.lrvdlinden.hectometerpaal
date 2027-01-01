#!/usr/bin/env python3
# © 2027 PixelForges. Alle rechten voorbehouden.
"""Zet de eigendomsverklaring van PixelForges boven elk codebestand in web/, android/, ios/, tools/ en tests/ dat hem nog mist. Vaker draaien kan geen kwaad."""
import os, re
REPO = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
T = """© 2027 PixelForges. Alle rechten voorbehouden.
Deze code (geheel of gedeeltelijk) is eigendom van PixelForges en mag niet
worden gekopieerd, hergebruikt, aangepast of verspreid zonder voorafgaande
schriftelijke toestemming.
Toestemming aanvragen: https://pixelforges.nl (contactformulier) of hallo@pixelforges.nl

© 2027 PixelForges. All rights reserved.
This code (in whole or in part) is the property of PixelForges and may not be
copied, reused, modified or distributed without prior written permission.
Request permission: https://pixelforges.nl (contact form) or hallo@pixelforges.nl"""
for map_, mappen, namen in (x for m in ('web', 'android', 'ios', 'tools', 'tests', 'social', 'AppStore') for x in os.walk(os.path.join(REPO, m))):
    mappen[:] = [m for m in mappen if m not in ('build', '.gradle', '.git')]
    for n in namen:
        p = os.path.join(map_, n); e = n.rsplit('.', 1)[-1]
        if e not in ('php', 'js', 'css', 'html', 'swift', 'kt', 'kts', 'py'): continue
        s = open(p, encoding='utf8').read()
        if 'Alle rechten voorbehouden.' in s: continue
        blok = '\n'.join((' * ' + r).rstrip() for r in T.split('\n'))
        if e == 'py': s = re.sub(r'^(#!.*\n)?', lambda m: m[0] + ''.join(('# ' + r).rstrip() + '\n' for r in T.split('\n')), s, count=1)
        elif e == 'php': s = re.sub(r'^<\?php\n', lambda m: '<?php\n/*\n' + blok + '\n */\n', s, count=1)
        elif e == 'html': s = re.sub(r'^<!doctype html>\n', lambda m: m[0] + '<!--\n' + T + '\n-->\n', s, count=1, flags=re.I)
        else: s = '/*!\n' + blok + '\n */\n' + s
        assert 'Alle rechten voorbehouden.' in s, p
        open(p, 'w', encoding='utf8').write(s); print('verklaring:', os.path.relpath(p, REPO))
