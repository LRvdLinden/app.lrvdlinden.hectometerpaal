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
"""Bouwt web/data uit open data van Rijkswaterstaat (NWB, maximumsnelheden), PDOK (plaatsen) en NDW (meetlussen).

Gebruik: python3 tools/bouw-data.py [uitvoermap]     Alleen de standaardbibliotheek, duurt een paar minuten.
Tussenbestanden komen in .cache/ (weggooien = alles opnieuw ophalen).
"""
import collections, concurrent.futures as cf, datetime, gzip, json, math, os, re, sys, time, urllib.parse, urllib.request

HIER = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
UIT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(HIER, 'web', 'data')
CACHE = os.environ.get('HM_CACHE', os.path.join(HIER, '.cache'))
WFS = 'https://geo.rijkswaterstaat.nl/services/ogc/gdr/'
os.makedirs(CACHE, exist_ok=True)


def haal(url, timeout=300):
    fout = None
    for poging in range(5):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers={'User-Agent': 'hectometerpaal.lrvdlinden.app'}), timeout=timeout) as r:
                return r.read()
        except Exception as e:
            fout = e
            time.sleep(4 * (poging + 1))
    raise fout


def bewaar(naam, maak):
    pad = os.path.join(CACHE, naam + '.json')
    if not os.path.exists(pad):
        d = maak()
        with open(pad + '.tmp', 'w') as f:
            json.dump(d, f)
        os.replace(pad + '.tmp', pad)
        print(naam, len(d), flush=True)
    with open(pad) as f:
        return json.load(f)


def laag(werkruimte, typ, velden, cql, sorteer, stap=10000):
    def deel(start):
        q = {'service': 'WFS', 'version': '2.0.0', 'request': 'GetFeature', 'typeNames': typ, 'count': stap, 'startIndex': start,
             'outputFormat': 'application/json', 'srsName': 'EPSG:4326', 'sortBy': sorteer}
        if velden: q['propertyName'] = velden
        if cql: q['CQL_FILTER'] = cql
        return json.loads(haal(WFS + werkruimte + '/ows?' + urllib.parse.urlencode(q)))
    d = deel(0)
    uit = d['features']
    with cf.ThreadPoolExecutor(3) as ex:
        for r in ex.map(deel, range(stap, d['numberMatched'], stap)):
            uit += r['features']
    if len(uit) < d['numberMatched']:
        raise SystemExit(f'{typ}: {len(uit)} van {d["numberMatched"]} ontvangen')
    return uit


def plaatsen():
    uit, start = [], 0
    while True:
        q = urllib.parse.urlencode({'q': '*:*', 'fq': 'type:woonplaats', 'rows': 100, 'start': start, 'fl': 'woonplaatsnaam,gemeentenaam,centroide_ll', 'sort': 'identificatie asc'})
        d = json.loads(haal('https://api.pdok.nl/bzk/locatieserver/search/v3_1/free?' + q))['response']
        for r in d['docs']:
            m = re.match(r'POINT\(([\d.]+) ([\d.]+)\)', r['centroide_ll'])
            uit.append([r['woonplaatsnaam'], r['gemeentenaam'], round(float(m[2]), 4), round(float(m[1]), 4)])
        start += 100
        if start >= d['numFound']: return uit


def lussen():
    """Meetpunten die per voertuigsoort meten: welke index hoort bij 'alle voertuigen'. Bij de rest is elke index dat."""
    pad = os.path.join(CACHE, 'measurement_current.xml.gz')
    if not os.path.exists(pad):
        with open(pad, 'wb') as f: f.write(haal('https://opendata.ndw.nu/measurement_current.xml.gz'))
    uit, rest = {}, ''
    with gzip.open(pad, 'rt', encoding='utf8', errors='ignore') as f:
        while True:
            blok = f.read(1 << 22)
            stukken = (rest + blok).split('</measurementSiteRecord>')
            rest = stukken.pop()
            for s in stukken:
                i = s.find('id="RWS01_MONIBAS_')
                if i < 0: continue
                idn = s[i + 4:s.index('"', i + 4)]
                if not re.fullmatch(r'RWS01_MONIBAS_\d{4}(hr[lr]|vw[a-z])\d{4}r[a-z]', idn): continue
                k = re.split(r'<measurementSpecificCharacteristics index="', s)[1:]
                alle = [int(x.split('"', 1)[0]) for x in k if 'anyVehicle' in x]
                if len(alle) != len(k): uit[idn[14:]] = alle
            if not blok: return uit


REGIO = {'ON': 'Oost-Nederland', 'WNZ': 'West-Nederland Zuid', 'WNN': 'West-Nederland Noord', 'ZN': 'Zuid-Nederland',
         'MN': 'Midden-Nederland', 'NN': 'Noord-Nederland', 'ZD': 'Zee en Delta'}


# rijrichting: [waar Li heen gaat, waar Re heen gaat (kilometers lopen op)]. Wordt hieronder tegen de palen gecontroleerd.
RICHTING = {'A1': 'Amsterdam|Duitsland|Oldenzaal', 'A2': 'Amsterdam|Maastricht', 'A4': 'Amsterdam|Bergen op Zoom', 'A6': 'Amsterdam|Joure', 'A7': 'Zaandam|Duitsland|Winschoten',
            'A8': 'Amsterdam|Zaandam', 'A9': 'Amsterdam|Alkmaar', 'A12': "Den Haag|Duitsland|Zevenaar", 'A13': 'Den Haag|Rotterdam', 'A15': 'Rotterdam|Nijmegen',
            'A16': 'Rotterdam|Breda', 'A17': 'Moerdijk|Roosendaal', 'A18': 'Zevenaar|Varsseveld', 'A20': 'Maassluis|Gouda', 'A27': 'Breda|Almere', 'A28': 'Utrecht|Groningen',
            'A29': 'Rotterdam|Willemstad', 'A30': 'Ede|Barneveld', 'A31': 'Harlingen|Leeuwarden', 'A32': 'Meppel|Leeuwarden', 'A35': 'Almelo|Enschede', 'A37': 'Hoogeveen|Duitsland|Klazienaveen',
            'A44': 'Amsterdam|Leiden', 'A50': 'Eindhoven|Zwolle', 'A58': 'Eindhoven|Vlissingen', 'A59': 'Zevenbergen|Oss', 'A65': "'s-Hertogenbosch|Tilburg", 'A67': 'België|Venlo|Hapert',
            'A73': 'Echt|Nijmegen', 'A77': 'Boxmeer|Duitsland|Gennep', 'A79': 'Maastricht|Heerlen'}


def richting(n, hoofd, plek):
    """Alleen als minstens 75% van de stappen van 5 km langs de weg echt van 'van' naar 'naar' gaat."""
    if n not in RICHTING: return None
    d = RICHTING[n].split('|')
    a = plek.get({'België': d[-1], 'Den Haag': "'s-Gravenhage"}.get(d[0], d[0])); b = plek.get(d[2] if len(d) > 2 and d[1] == 'Duitsland' else {'Den Haag': "'s-Gravenhage"}.get(d[1], d[1]))
    re_ = sorted((r for r in hoofd if r[0] == 1), key=lambda r: r[2])
    if not a or not b or len(re_) < 20: return None
    vx, vy = (b[1] - a[1]) * .61, b[0] - a[0]
    goed = tot = 0
    for i in range(0, len(re_) - 50, 25):
        p, q = re_[i], re_[i + 50]
        if q[2] - p[2] > 80: continue
        tot += 1; goed += (q[4] - p[4]) * .61 * vx + (q[3] - p[3]) * vy > 0
    ok = tot and goed / tot >= .75
    print(f'  {n}: {d[0]} -> {d[1]} {goed}/{tot}', '' if ok else 'NIET GEBRUIKT')
    return d[:2] if ok else None


def beheerder(p):
    n, s = p['wegbehnaam'], p['wegbehsrt']
    if s == 'R': return 'Rijkswaterstaat ' + REGIO.get(n.split(' ')[0], '')
    if s == 'P': return 'Provincie ' + n
    if s == 'G': return 'Gemeente ' + n
    return n


def schrijf(pad, d):
    pad = os.path.join(UIT, pad)
    os.makedirs(os.path.dirname(pad), exist_ok=True)
    with open(pad, 'w', encoding='utf8') as f:
        json.dump(d, f, ensure_ascii=False, separators=(',', ':'))


def main():
    weg = bewaar('wegvakken', lambda: laag('nwb_wegen', 'nwb_wegen:wegvakken', 'wvk_id,wegbehsrt,wegnummer,bst_code,wpsnaam,gme_naam,wegbehnaam,routeltr,routenr', "wegnummer<>''", 'wvk_id'))
    pnt = bewaar('hectopunten', lambda: laag('nwb_wegen', 'nwb_wegen:hectopunten', None, None, 'wvk_id,hectomtrng'))
    snl = bewaar('snel', lambda: laag('maximum_snelheden_wegen', 'maximum_snelheden_wegen:maximum_snelheden_overdag', 'wvk_id,wegnummer,maxshd,maxshd_alt,begintijd,eindtijd,van,naar', "wegnummer<>' '", 'wvk_id,van'))
    plt = bewaar('plaatsen', plaatsen)
    lus = bewaar('lussen', lussen)

    W = {f['properties']['wvk_id']: f['properties'] for f in weg}
    S = collections.defaultdict(list)
    for f in snl:
        p = f['properties']
        if str(p['maxshd']).isdigit():
            S[p['wvk_id']].append((p['van'], p['naar'], int(p['maxshd']), p['maxshd_alt'] or 0))

    # rijkswegen hebben een kaal nummer (001): A of N komt uit de routeletter, op- en afritten volgen de dichtstbijzijnde paal
    bekend = collections.defaultdict(list)
    for f in pnt:
        p = f['properties']; w = W.get(p['wvk_id'])
        if w and w['wegnummer'][0].isdigit() and w['routeltr'] in ('A', 'N') and w['routenr'] == int(w['wegnummer']):
            bekend[w['wegnummer']].append((p['hectomtrng'], w['routeltr']))
    def naam(w, hm):
        n = w['wegnummer'].strip().upper()
        if not n[0].isdigit(): return n
        if w['routeltr'] in ('A', 'N') and w['routenr'] == int(n): return w['routeltr'] + str(int(n))
        b = bekend.get(n)
        return (min(b, key=lambda x: abs(x[0] - hm))[1] if b else 'N') + str(int(n))

    wegen, los = collections.defaultdict(dict), 0
    for f in pnt:
        p = f['properties']; w = W.get(p['wvk_id'])
        if not w: los += 1; continue
        hm, lon, lat = p['hectomtrng'], *f['geometry']['coordinates'][:2]
        z = {'Re': 1, 'Li': 2}.get(p['zijde'], 0)
        l = p['hecto_lttr'].strip('# ').lower()
        v = S.get(w['wvk_id'], [])
        sn = next((x for x in v if x[0] <= p['afstand'] <= x[1]), v[0] if v else (0, 0, 0, 0))
        n = naam(w, hm)
        if not re.fullmatch(r'[A-Z]{1,2}\d{1,4}[A-Z]?', n): los += 1; continue
        rij = wegen[n].setdefault((z, l, hm), [])
        e = (round(lat * 1e5), round(lon * 1e5), w['wpsnaam'], w['gme_naam'], beheerder(w), sn[2], sn[3] if sn[3] != sn[2] else 0, w['wegbehsrt'], w['wegnummer'])
        # zelfde paal op een ander wegvak (binnen 60 m) is geen nieuwe paal
        if all(math.hypot((e[0] - o[0]) * 1.11, (e[1] - o[1]) * .68) > 60 for o in rij): rij.append(e)

    os.makedirs(UIT, exist_ok=True)
    plek = {p[0]: p[2:] for p in reversed(sorted(plt))}
    index, vak, dubbel, totaal = [], collections.defaultdict(list), 0, 0
    for n in sorted(wegen, key=lambda n: (n[0] != 'A', n[0], int(re.sub(r'\D', '', n)), n)):
        pl, gm, bh, rijen = [], [], [], []
        def nr(lijst, x):
            if x not in lijst: lijst.append(x)
            return lijst.index(x)
        for (z, l, hm), es in sorted(wegen[n].items()):
            dubbel += len(es) - 1
            for e in es:
                rijen.append([z, l, hm, e[0], e[1], nr(pl, e[2]), nr(gm, e[3]), nr(bh, e[4]), e[5], e[6]])
                vak[f'{e[0] // 10000}_{e[1] // 10000}'].append([n, z, l, hm, e[0], e[1]])
        totaal += len(rijen)
        hoofd = [r for r in rijen if r[1] == '' and r[0] in (0, 1)] or rijen
        a, b = min(hoofd, key=lambda r: r[2]), max(hoofd, key=lambda r: r[2])
        ri = richting(n, hoofd, plek)
        nummers = collections.Counter(e[8] for es in wegen[n].values() for e in es)
        rw = nummers.most_common(1)[0][0]
        rw = rw if rw[0].isdigit() else None
        prov = collections.Counter(x[10:] for x in (e[4] for es in wegen[n].values() for e in es) if x.startswith('Provincie ')).most_common(1)
        schrijf(f'weg/{n.lower()}.json', {'weg': n, 'nr': rw, 'ri': ri, 'pl': pl, 'gm': gm, 'bh': bh, 'p': rijen})
        index.append([n, len(rijen), rw, 'Rijkswegen' if rw else prov[0][0] if prov else 'Gemeenten', a[2], b[2], ri])
    schrijf('wegen.json', index)
    for k, v in vak.items(): schrijf(f'vak/{k}.json', v)

    # plaats -> dichtstbijzijnde paal (binnen 15 km), voor het zoekveld en de namen op de kaart
    def dichtst(lat, lon):
        best = None
        for r in (1, 2):
            for i in range(-r, r + 1):
                for j in range(-r, r + 1):
                    for q in vak.get(f'{int(lat * 1e5) // 10000 + i}_{int(lon * 1e5) // 10000 + j}', ()):
                        d = math.hypot((q[4] - lat * 1e5) * 1.11, (q[5] - lon * 1e5) * .68)
                        if q[2] == '' and (best is None or d < best[0]): best = (d, q)
            if best and best[0] < 10000 * r: break
        return best[1] if best and best[0] < 15000 else None
    teller = collections.Counter(p[0] for p in plt)
    op_weg = collections.Counter(w['wpsnaam'] for w in W.values())
    lijst = []
    for p, g, lat, lon in sorted(plt):
        q = dichtst(lat, lon)
        lijst.append([p if teller[p] == 1 else f'{p} ({g})', lat, lon, *(q[:4] if q else (None, 0, '', 0))])
    schrijf('plaatsen.json', lijst)
    schrijf('lussen.json', lus)
    schrijf('versie.json', {'datum': datetime.date.today().isoformat(), 'palen': totaal, 'wegen': len(index), 'plaatsen': len(lijst)})
    print(f'{totaal} palen op {len(index)} wegen, {dubbel} met een dubbel nummer, {los} zonder weg, {len(vak)} kaartvakken, {len(lijst)} plaatsen')


if __name__ == '__main__':
    main()
