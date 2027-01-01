<?php
/*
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
declare(strict_types=1);
// De pagina's. Alles staat in de HTML zelf; app.js maakt er de bediening en het live verkeer bij.

function hpV(string $f): string { return $f . '?v=' . substr(md5((string)@filemtime(HP_WEB . $f)), 0, 8); }

function hpKop(string $titel, string $oms, string $pad, string $pagina, string $og = '/og/home.png', string $ogAlt = 'Hectometerpaal: vind elke hectometerpaal van Nederland', array $ld = [], bool $index = true): void {
    header('Content-Type: text/html; charset=utf-8');
    header('Cache-Control: no-cache');
    $u = HP_SITE . $pad; ?>
<!doctype html>
<!--
© 2027 PixelForges. Alle rechten voorbehouden. Niet kopiëren, hergebruiken, aanpassen of verspreiden zonder schriftelijke toestemming.
© 2027 PixelForges. All rights reserved. Do not copy, reuse, modify or distribute without prior written permission.
https://pixelforges.nl · hallo@pixelforges.nl
-->
<html lang="nl">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
<title><?= h($titel) ?></title>
<meta name="description" content="<?= h($oms) ?>">
<?php if ($index) { ?><link rel="canonical" href="<?= h($u) ?>">
<?php } else { ?><meta name="robots" content="noindex">
<?php } ?>
<meta name="theme-color" content="#00703C">
<meta property="og:type" content="website">
<meta property="og:site_name" content="Hectometerpaal">
<meta property="og:locale" content="nl_NL">
<meta property="og:title" content="<?= h($titel) ?>">
<meta property="og:description" content="<?= h($oms) ?>">
<meta property="og:url" content="<?= h($u) ?>">
<meta property="og:image" content="<?= h(HP_SITE . $og) ?>">
<meta property="og:image:type" content="image/png">
<meta property="og:image:width" content="1200">
<meta property="og:image:height" content="630">
<meta property="og:image:alt" content="<?= h($ogAlt) ?>">
<meta name="twitter:card" content="summary_large_image">
<meta name="twitter:title" content="<?= h($titel) ?>">
<meta name="twitter:description" content="<?= h($oms) ?>">
<meta name="twitter:image" content="<?= h(HP_SITE . $og) ?>">
<meta name="twitter:image:alt" content="<?= h($ogAlt) ?>">
<link rel="icon" href="/favicon.ico" sizes="32x32">
<link rel="icon" href="/favicon.svg" type="image/svg+xml">
<link rel="apple-touch-icon" href="/apple-touch-icon.png">
<link rel="manifest" href="/site.webmanifest">
<link rel="preload" href="/assets/fonts/overpass-900.woff2" as="font" type="font/woff2" crossorigin>
<link rel="preload" href="/assets/fonts/overpass-400.woff2" as="font" type="font/woff2" crossorigin>
<link rel="stylesheet" href="<?= hpV('/assets/stijl.css') ?>">
<link rel="stylesheet" href="<?= hpV('/assets/consent.css') ?>">
<?php foreach ($ld as $x) { ?><script type="application/ld+json"><?= str_replace('</', '<\/', hpJson(['@context' => 'https://schema.org'] + $x)) ?></script>
<?php } ?>
<script src="<?= hpV('/assets/kaart.js') ?>" defer></script>
<script src="<?= hpV('/assets/app.js') ?>" defer></script>
<script src="<?= hpV('/assets/consent.js') ?>" defer></script>
</head>
<body data-pagina="<?= h($pagina) ?>">
<a class="sla" href="#inhoud">Naar de inhoud</a>
<header class="kop">
  <a class="merk" href="/"><img src="/assets/icoon.svg" alt="" width="44" height="44"><span>Hectometerpaal</span></a>
  <nav aria-label="Hoofdmenu">
    <a href="/nu"<?= $pagina === 'nu' ? ' aria-current="page"' : '' ?>>Nu op de weg</a>
    <a href="/wegen"<?= $pagina === 'wegen' ? ' aria-current="page"' : '' ?>>Alle wegen</a>
    <a class="extra" href="/#app">App</a>
    <a class="pin" href="/waar-ben-ik">Waar ben ik?</a>
  </nav>
</header>
<?php }

function hpVoet(): void {
    $v = hpLees(HP_WEB . '/data/versie.json'); ?>
<footer class="voet"><div>
  <p>Wegen, palen en snelheden: Rijkswaterstaat<?= $v ? ', bijgewerkt op ' . h(hpDatum($v['datum'])) : '' ?>. Verkeer: NDW. Aan de gegevens kun je geen rechten ontlenen. Bel bij nood altijd 112.</p>
  <nav aria-label="Voettekst">
    <a href="/android">Android-app</a>
    <a href="https://lrvdlinden.app/contact">Contact</a>
    <a href="/privacy">Privacy</a>
    <a href="/privacy#cookies" data-consent-open>Cookie-instellingen</a>
    <a href="https://lrvdlinden.app">Meer apps van de ontwikkelaar</a>
  </nav>
</div></footer>
</body>
</html>
<?php }

function hpDatum(string $d): string {
    [$j, $m, $x] = array_map('intval', explode('-', $d));
    return "$x " . ['januari', 'februari', 'maart', 'april', 'mei', 'juni', 'juli', 'augustus', 'september', 'oktober', 'november', 'december'][$m - 1] . " $j";
}
function hpSchild(string $weg, string $extra = ''): string { return '<span class="schild ' . ($weg[0] === 'A' ? 'a' : ($weg[0] === 'N' ? 'n' : 's')) . $extra . '">' . h($weg) . '</span>'; }

/** Het bord: weg, zijde, paal en eventueel een letter. */
function hpBord(string $weg, int $hm, int $z, string $l, string $klas = ''): string {
    return '<span class="bord ' . $klas . '"><span class="rand"><span class="boven">' . hpSchild($weg) . ($z ? '<span class="zijde">' . ucfirst(HP_ZIJDE[$z]) . '</span>' : '')
        . '</span><span class="onder"><span class="getal">' . hpKm($hm) . '</span>' . ($l !== '' ? '<span class="letter">' . h($l) . '</span>' : '') . '</span></span></span>';
}

function hpHome(): void {
    hpKop('Hectometerpaal zoeken op de kaart | Hectometerpaal', 'Vind elke hectometerpaal langs de A- en N-wegen. Met kaart, verkeersdrukte, matrixborden, maximumsnelheid en de paal waar je nu staat.', '/', 'home', ld: [
        ['@type' => 'WebSite', 'name' => 'Hectometerpaal', 'url' => HP_SITE . '/', 'inLanguage' => 'nl', 'publisher' => ['@type' => 'Person', 'name' => 'LRvdLinden', 'url' => 'https://lrvdlinden.app']],
        ['@type' => 'FAQPage', 'mainEntity' => array_map(fn($x) => ['@type' => 'Question', 'name' => $x[0], 'acceptedAnswer' => ['@type' => 'Answer', 'text' => $x[1]]], hpVragen())]]); ?>
<div class="podium" id="podium">
  <div class="kaart" id="kaart" aria-label="Kaart met hectometerpalen"></div>
  <main id="inhoud" class="kolom">
    <form class="zoek" id="zoek" role="search" autocomplete="off">
      <h1>Vind elke hectometerpaal van Nederland</h1>
      <div class="veld">
        <label class="stil" for="q">Weg, paal of plaats</label>
        <input id="q" name="q" type="search" placeholder="A1 86,5 of Apeldoorn" enterkeyhint="search" autocapitalize="characters" spellcheck="false" role="combobox" aria-expanded="false" aria-controls="tips" aria-autocomplete="list">
        <button type="submit">Zoek</button>
      </div>
      <ul id="tips" class="tips" role="listbox" aria-label="Suggesties" hidden></ul>
      <p class="fout" id="zoekfout" role="status" hidden></p>
    </form>
    <div class="paalbord">
      <span class="steun l"></span><span class="steun r"></span>
      <div class="bord groot"><div class="rand">
        <div class="boven"><a id="b-weg" href="/a1" class="schild a">A1</a>
          <div class="kant" id="b-kant" role="group" aria-label="Rijbaan"><button type="button" data-z="2" aria-label="Linkerrijbaan">Li</button><button type="button" data-z="1" aria-label="Rechterrijbaan" aria-pressed="true">Re</button></div></div>
        <div class="blader"><button type="button" id="terug" aria-label="Vorige paal"><svg aria-hidden="true" viewBox="0 0 24 40"><path d="M19 5 6 20l13 15"/></svg></button>
          <output id="b-hm" class="getal">86,5</output>
          <button type="button" id="verder" aria-label="Volgende paal"><svg aria-hidden="true" viewBox="0 0 24 40"><path d="m5 5 13 15L5 35"/></svg></button></div>
      </div></div>
    </div>
  </main>
  <aside class="wijzer" id="wijzer" aria-live="polite">
    <p class="bij" id="w-plaats">Bij Lieren</p>
    <p class="coord" id="w-coord">52.18402, 6.00900</p>
    <div class="letters" id="w-letters" role="group" aria-label="Baan" hidden></div>
    <div class="snel" id="w-snel"><span class="rond">100</span><span>Tussen 6 en 19 uur.<br>Daarna 120.</span></div>
    <div class="druk" id="w-druk"><span class="stip"></span><span><strong>Verkeer laden</strong></span></div>
    <p class="meld" id="w-meld" hidden></p>
    <a class="knop" id="w-link" href="/a1/86,5/re">Bekijk deze paal</a>
  </aside>
  <div class="strook" id="strook">
    <div class="vakken" id="vakken" aria-hidden="true"></div>
    <div class="legenda"><span class="g1">Rijdt door</span><span class="g2">Druk</span><span class="g3">File</span><span class="g0">Geen meting</span></div>
  </div>
</div>
<div class="inhoud">
  <section id="mijn" class="mijn" hidden><h2>Jouw palen</h2><div class="palen" id="mijnlijst"></div></section>
  <section class="twee" id="nu">
    <div class="tekst"><h2>Nu op de weg</h2><p>Files, ongevallen en afsluitingen, gekoppeld aan de paal waar het speelt.</p><p><a href="/nu">Bekijk alle meldingen</a></p></div>
    <div class="lijst" id="kort"><p class="leeg">Meldingen laden</p></div>
  </section>
  <section id="wegen"><h2>Kies een weg</h2>
    <div class="schilden"><?php foreach (hpWegen() as $w) if ($w[0][0] === 'A') echo '<a href="/' . strtolower($w[0]) . '">' . hpSchild($w[0]) . '</a>'; ?></div>
    <p><a class="knop geel" href="/wegen#n-wegen">Alle N-wegen per provincie</a></p></section>
  <section class="app" id="app">
    <div class="apptekst"><h2>Neem de palen mee onderweg</h2>
      <p>Paalvinder is de app bij deze site. Hij laat zien bij welke paal je bent, ook zonder bereik, en geeft een seintje bij een ongeval, file of afsluiting op jouw wegen.</p>
      <p>Gratis voor Android, ook met Android Auto. De versie voor iPhone, iPad en Apple Watch komt eraan.</p><?= hpWinkels() ?></div>
    <img class="toestel" src="<?= hpV('/assets/app/nu.webp') ?>" width="600" height="1299" loading="lazy" alt="Paalvinder toont bord A1 Re 86,5 bij Lieren, met de weg en de verkeersdrukte eronder">
  </section>
  <section class="twee midden" id="uitleg">
    <div><?= hpBord('A1', 865, 1, 'b', 'les') ?></div>
    <div><h2>Het bordje lezen</h2>
      <dl class="uitleg"><dt>A1</dt><dd>Het wegnummer. Rood is een snelweg, geel een N-weg.</dd>
      <dt>Re</dt><dd>De rechterrijbaan: hier lopen de kilometers op. Op Li lopen ze af.</dd>
      <dt>86,5</dt><dd>De afstand in kilometers. Elke 100 meter staat een nieuw bordje.</dd>
      <dt>b</dt><dd>Een letter betekent dat je op een op- of afrit, verbindingsweg of parallelbaan staat.</dd></dl></div>
  </section>
  <section class="vragen" id="vragen"><h2>Veelgestelde vragen</h2>
    <?php foreach (hpVragen() as [$v, $a]) { ?><details><summary><?= h($v) ?></summary><p><?= h($a) ?></p></details>
    <?php } ?></section>
</div>
<?php hpVoet(); }

/** Vragen op de homepage; dezelfde tekst gaat als FAQPage naar zoekmachines. */
function hpVragen(): array {
    return [
        ['Wat is een hectometerpaal?', 'Een bordje langs de weg dat elke 100 meter laat zien waar je bent. Erop staan het wegnummer, de rijbaan en de afstand in kilometers, bijvoorbeeld A1 Re 86,5.'],
        ['Hoe weet ik bij welke hectometerpaal ik sta?', 'Kijk op het dichtstbijzijnde bordje. Zie je er geen, open dan Waar ben ik op deze site of de app Paalvinder en geef toestemming voor je locatie.'],
        ['Wat zeg ik tegen 112 als ik langs de snelweg sta?', 'Noem de weg, de rijbaan en het getal op het bordje. Bijvoorbeeld: ik sta op de A1, rechterrijbaan, bij hectometerpaal 86,5.'],
        ['Hebben provinciale wegen ook hectometerpalen?', 'Ja. Deze site heeft de palen van A-wegen, N-wegen van het Rijk en provinciale wegen. Verkeersdrukte en matrixborden zijn er alleen op rijkswegen.'],
        ['Waar komen de gegevens vandaan?', 'De palen, wegen en maximumsnelheden komen van Rijkswaterstaat. Files, matrixborden en meldingen zijn open data van NDW.'],
    ];
}

function hpPaalPagina(array $w, array $r): void {
    [$z, $l, $hm] = $r; $naam = hpNaam($w['weg'], $hm, $z, $l); $plaats = $w['pl'][$r[5]]; $gem = $w['gm'][$r[6]];
    $lat = $r[3] / 1e5; $lon = $r[4] / 1e5; $c = sprintf('%.5f, %.5f', $lat, $lon); $ri = hpRichting($w, $r);
    $pad = hpPad($w['weg'], $hm, $z, $l);
    $voor = $na = $over = null; $hier = [];
    foreach ($w['p'] as $q) {
        if ($q[0] === $z && $q[1] === $l) { if ($q[2] < $hm && (!$voor || $q[2] > $voor[2])) $voor = $q; if ($q[2] > $hm && (!$na || $q[2] < $na[2])) $na = $q; }
        if ($q[2] === $hm && $q !== $r && hpAfstand($lat, $lon, $q[3] / 1e5, $q[4] / 1e5) < 400) { if ($l === '' && $q[1] === '' && $q[0] === 3 - $z) $over = $q; elseif (!isset($hier[$q[0] . $q[1]])) $hier[$q[0] . $q[1]] = $q; }
    }
    $snel = !$r[8] ? 'Niet bekend' : ($r[9] ? "{$r[8]} tussen 6 en 19 uur, daarna {$r[9]}" : "{$r[8]} km/u");
    $link = fn(array $q) => '<a href="' . h(hpPad($w['weg'], $q[2], $q[0], $q[1])) . '">' . h(hpNaam($w['weg'], $q[2], $q[0], $q[1])) . '</a>';
    hpKop("Hectometerpaal $naam bij $plaats | Hectometerpaal", "Hectometerpaal $naam staat bij $plaats, gemeente $gem. Bekijk de paal op de kaart, met coördinaten ($c), maximumsnelheid en het verkeer van nu.", $pad, 'paal',
        '/og/' . strtolower($w['weg']) . "-$hm-$z-$l.png", "Hectometerbord $naam bij $plaats", [
            ['@type' => 'BreadcrumbList', 'itemListElement' => [['@type' => 'ListItem', 'position' => 1, 'name' => 'Alle wegen', 'item' => HP_SITE . '/wegen'],
                ['@type' => 'ListItem', 'position' => 2, 'name' => $w['weg'], 'item' => HP_SITE . '/' . strtolower($w['weg'])], ['@type' => 'ListItem', 'position' => 3, 'name' => $naam, 'item' => HP_SITE . $pad]]],
            ['@type' => 'Place', 'name' => "Hectometerpaal $naam", 'geo' => ['@type' => 'GeoCoordinates', 'latitude' => $lat, 'longitude' => $lon]]]);
    $deel = "Hectometerpaal $naam, bij $plaats (gemeente $gem)" . ($ri ? ". $ri" : '') . ". Coördinaten: $c"; ?>
<div class="blad" id="paal" data-weg="<?= h($w['weg']) ?>" data-hm="<?= $hm ?>" data-z="<?= $z ?>" data-l="<?= h($l) ?>" data-lat="<?= $lat ?>" data-lon="<?= $lon ?>" data-deel="<?= h($deel) ?>">
  <main id="inhoud" class="info">
    <nav class="kruimel" aria-label="Kruimelpad"><a href="/wegen">Alle wegen</a><a href="/<?= strtolower($w['weg']) ?>"><?= h($w['weg']) ?></a></nav>
    <div class="titel"><h1><span class="stil">Hectometerpaal </span><?= hpBord($w['weg'], $hm, $z, $l) ?></h1>
      <div><p class="bij">Bij <?= h($plaats) ?></p><p>Gemeente <?= h($gem) ?><?= $ri ? '<br>' . h($ri) : '' ?></p><p class="coord"><?= $c ?></p></div></div>
    <div class="knoppen"><button type="button" class="knop" id="deel">Deel deze plek</button>
      <details class="route"><summary class="knop lijn">Route</summary><div>
        <a data-actie="route" href="https://maps.apple.com/?daddr=<?= "$lat,$lon" ?>">Apple Kaarten</a><a data-actie="route" href="https://www.google.com/maps/dir/?api=1&amp;destination=<?= "$lat,$lon" ?>">Google Maps</a><a data-actie="route" href="https://waze.com/ul?ll=<?= "$lat,$lon" ?>&amp;navigate=yes">Waze</a></div></details>
      <button type="button" class="knop lijn" id="bewaar" aria-pressed="false">Bewaar</button></div>
    <nav class="buren" aria-label="Palen in de buurt"><?= $voor ? '<a rel="prev" href="' . h(hpPad($w['weg'], $voor[2], $z, $l)) . '"><span>Vorige</span>' . hpKm($voor[2]) . '</a>' : '<span></span>' ?><?= $na ? '<a rel="next" href="' . h(hpPad($w['weg'], $na[2], $z, $l)) . '"><span>Volgende</span>' . hpKm($na[2]) . '</a>' : '' ?></nav>
    <section id="p-meld" hidden><h2>Nu in de buurt</h2><div class="lijst"></div></section>
    <section><h2>Verkeersdrukte</h2><p id="p-druk"><?= $w['nr'] ? 'Metingen laden' : 'Op deze weg zijn geen openbare metingen per paal.' ?></p><ul class="staven" id="p-staven" hidden aria-label="Gemiddelde snelheid in km/u per meetpunt"></ul></section>
    <section id="p-borden" hidden><h2>Borden boven de weg</h2><div class="portaal" role="img"></div><p></p></section>
    <dl class="feiten"><dt>Maximumsnelheid</dt><dd><?= h($snel) ?></dd><dt>Wegbeheerder</dt><dd><?= h($w['bh'][$r[7]]) ?></dd>
      <?= $over ? '<dt>Overkant</dt><dd>' . $link($over) . '</dd>' : '' ?><?= $hier ? '<dt>Zelfde getal</dt><dd>' . implode(', ', array_map($link, array_slice($hier, 0, 8))) . '</dd>' : '' ?></dl>
  </main>
  <div class="kaartvak"><div class="kaart" id="kaart" aria-label="Kaart rond <?= h($naam) ?>"></div>
    <div class="soort"><button type="button" data-soort="kaart" aria-pressed="true">Kaart</button><button type="button" data-soort="satelliet" aria-pressed="false">Satelliet</button><a href="https://maps.apple.com/look-around?coordinate=<?= "$lat,$lon" ?>">Rondkijken</a></div></div>
</div>
<?php hpVoet(); }

function hpWegPagina(array $w): void {
    $n = $w['weg']; $per = []; $pl = [];
    foreach ($w['p'] as $r) { if ($r[1] === '') $per[$r[0]][$r[2]] = $r; $pl[$r[5]] = ($pl[$r[5]] ?? 0) + 1; }
    if (!$per) foreach ($w['p'] as $r) $per[$r[0]][$r[2]] = $r;
    ksort($per); arsort($pl);
    $sprong = [];
    foreach ($per as $z => $rij) { ksort($rij); $per[$z] = $rij; $v = null; foreach ($rij as $hm => $_) { if ($v !== null && $hm - $v > 5) $sprong[] = [$z, $v, $hm]; $v = $hm; } }
    $plaatsen = array_map(fn($i) => $w['pl'][$i], array_slice(array_keys($pl), 0, 5)); $aantal = number_format(count($w['p']), 0, ',', '.');
    hpKop("$n: alle hectometerpalen op de kaart | Hectometerpaal", "Alle $aantal hectometerpalen van de $n, onder meer bij " . implode(', ', array_slice($plaatsen, 0, 3)) . '. Met kaart, verkeersdrukte en actuele meldingen.', '/' . strtolower($n), 'weg', '/og/' . strtolower($n) . '.png', "Alle hectometerpalen van de $n", [
        ['@type' => 'BreadcrumbList', 'itemListElement' => [['@type' => 'ListItem', 'position' => 1, 'name' => 'Alle wegen', 'item' => HP_SITE . '/wegen'], ['@type' => 'ListItem', 'position' => 2, 'name' => $n, 'item' => HP_SITE . '/' . strtolower($n)]]]]); ?>
<main id="inhoud" class="inhoud weg" data-weg="<?= h($n) ?>">
  <div class="wegkop"><h1><?= hpSchild($n, ' reus') ?><span class="stil"> hectometerpalen</span></h1>
    <div><p class="bij"><?= $aantal ?> hectometerpalen</p><p><?= $w['ri'] ? 'Van ' . h($w['ri'][0]) . ' naar ' . h($w['ri'][1]) . '. ' : '' ?>Beheerd door <?= h(implode(', ', array_slice($w['bh'], 0, 3))) ?><?= count($w['bh']) > 3 ? ' en anderen' : '' ?>.</p></div></div>
  <div class="kaartvak breed"><div class="kaart" id="kaart" aria-label="Kaart van de <?= h($n) ?>"></div></div>
  <section id="w-meldingen"><h2>Nu op de <?= h($n) ?></h2><div class="lijst"><p class="leeg">Meldingen laden</p></div></section>
  <section><h2>Alle palen</h2><p>Kies een kilometer om de palen te zien. Palen op afritten en verbindingswegen vind je via de paal op de hoofdbaan.</p>
<?php foreach ($per as $z => $rij) { $km = []; foreach ($rij as $hm => $r) $km[intdiv($hm, 10)][] = $r; ?>
    <?= count($per) > 1 ? '<h3>' . ($z ? ($z === 1 ? 'Rechts (Re)' : 'Links (Li)') . ($w['ri'] ? ', richting ' . h($w['ri'][$z === 1 ? 1 : 0]) : '') : 'Zonder rijbaan op het bord') . '</h3>' : '' ?>
    <div class="km"><?php foreach ($km as $k => $rs) { echo "<details><summary>$k</summary><div>"; foreach ($rs as $r) echo '<a href="' . h(hpPad($n, $r[2], $r[0], $r[1])) . '">' . hpKm($r[2]) . '</a>'; echo '</div></details>'; } ?></div>
<?php } ?>
  </section>
<?php if ($sprong) { ?>  <section><h2>Sprongen in de telling</h2><p>Hier slaat de kilometertelling getallen over, bijvoorbeeld omdat de weg is omgelegd of onderbroken.</p><ul class="sprong"><?php foreach (array_slice($sprong, 0, 40) as [$z, $a, $b]) echo '<li>' . ($z ? ucfirst(HP_ZIJDE[$z]) . ': ' : '') . 'na ' . hpKm($a) . ' volgt ' . hpKm($b) . '</li>'; ?></ul></section>
<?php } ?>
</main>
<?php hpVoet(); }

function hpWegenPagina(): void {
    $g = [];
    foreach (hpWegen() as $w) $g[$w[0][0] === 'A' ? 'Snelwegen' : ($w[0][0] === 'N' ? ($w[3] === 'Rijkswegen' ? 'N-wegen van het Rijk' : $w[3]) : 'Stadsroutes en overige')][] = $w[0];
    $eerst = ['Snelwegen', 'N-wegen van het Rijk']; $n = array_diff(array_keys($g), [...$eerst, 'Stadsroutes en overige']); sort($n);
    hpKop('Alle A-wegen en N-wegen met hectometerpalen | Hectometerpaal', 'Kies uit ' . count(hpWegen()) . ' wegen en bekijk alle hectometerpalen: snelwegen, N-wegen van het Rijk en provinciale wegen per provincie.', '/wegen', 'wegen', '/og/wegen.png', 'Kies een weg: alle A-wegen en N-wegen met hectometerpalen'); ?>
<main id="inhoud" class="inhoud">
  <h1>Alle wegen</h1>
<?php foreach ([...$eerst, ...$n, 'Stadsroutes en overige'] as $k) if (isset($g[$k])) { ?>
  <section<?= $k === $eerst[1] ? ' id="n-wegen"' : '' ?>><h2><?= h($k) ?></h2><div class="schilden<?= $k === 'Snelwegen' ? '' : ' klein' ?>"><?php foreach ($g[$k] as $w) echo '<a href="/' . strtolower($w) . '">' . hpSchild($w) . '</a>'; ?></div></section>
<?php } ?>
</main>
<?php hpVoet(); }

function hpNu(): void {
    hpKop('Nu op de weg: files, ongevallen en afsluitingen | Hectometerpaal', 'Actuele files, ongevallen, pech, werkzaamheden en brugopeningen op de A- en N-wegen, elke minuut bijgewerkt en gekoppeld aan de hectometerpaal.', '/nu', 'nu', '/og/nu.png', 'Nu op de weg: actuele meldingen per hectometerpaal'); ?>
<main id="inhoud" class="inhoud smal">
  <h1>Nu op de weg</h1><p class="stand" id="stand">Meldingen laden</p>
  <div class="filters" id="filters" role="group" aria-label="Filter"><button type="button" data-f="" aria-pressed="true">Alles</button><button type="button" data-f="file">Files</button><button type="button" data-f="ongeval">Ongeval en pech</button><button type="button" data-f="dicht">Dicht</button><button type="button" data-f="werk">Werk</button><button type="button" data-f="brug">Bruggen</button></div>
  <div class="lijst" id="lijst"></div>
  <noscript><p>Zet JavaScript aan om de actuele meldingen te zien.</p></noscript>
</main>
<?php hpVoet(); }

function hpWaar(): void {
    hpKop('Waar ben ik? Vind de hectometerpaal bij jou | Hectometerpaal', 'Sta je stil langs de weg? Zie meteen bij welke hectometerpaal je staat, deel je plek en bel 112 of Rijkswaterstaat.', '/waar-ben-ik', 'waar', '/og/waar-ben-ik.png', 'Waar ben ik: zie meteen bij welke hectometerpaal je staat'); ?>
<main id="inhoud" class="hier">
  <div class="kaartvak"><div class="kaart" id="kaart" aria-label="Kaart van je plek"></div></div>
  <div class="paneel">
    <h1 id="h-kop">Waar ben ik?</h1>
    <div id="h-start"><p>We zoeken met de gps van je telefoon de dichtstbijzijnde paal. Je plek blijft op je toestel.</p><button type="button" class="knop vol" id="h-zoek">Zoek mijn paal</button></div>
    <p id="h-fout" class="fout" role="alert" hidden></p>
    <div id="h-uit" hidden>
      <div id="h-bord" aria-live="polite"></div>
      <div class="naast"><p id="h-tekst"></p><button type="button" class="knop lijn" id="h-wissel" hidden>Wissel rijbaan</button></div>
      <div id="h-ander" class="letters" role="group" aria-label="Andere palen dichtbij"></div>
      <button type="button" class="knop vol" id="h-deel">Stuur mijn plek</button>
    </div>
    <div class="bel"><a data-actie="belrws" href="tel:08008002">Rijkswaterstaat<small>0800-8002</small></a><a class="nood" data-actie="bel112" href="tel:112">Bel 112</a></div>
    <p class="tip">Sta je stil? Wacht achter de vangrail.</p>
  </div>
</main>
<?php hpVoet(); }

/** De twee winkelknoppen. De App Store-knop is de officiële Nederlandse van Apple. */
function hpWinkels(): string {
    return '<div class="winkels"><span class="winkel" role="img" aria-label="App Store: binnenkort"><img src="/assets/app-store-nl.svg" width="165" height="55" alt=""><span class="binnenkort">Binnenkort</span></span>'
        . '<a class="winkel" href="/android" aria-label="Download voor Android (APK)"><img src="/assets/android-knop.svg" width="164" height="55" alt=""></a></div>';
}
function hpAndroid(): void {
    $a = hpLees(HP_WEB . '/download/android.json'); $apk = $a && is_file(HP_WEB . '/download/paalvinder.apk'); $mb = $a ? number_format(($a['size'] ?? 0) / 1e6, 1, ',', '') . ' MB' : 'Nog niet bekend';
    hpKop('Hectometerpaal-app voor Android (APK) | Paalvinder', 'Download Paalvinder voor Android als gratis APK. Zie bij welke hectometerpaal je bent, ook zonder bereik, met verkeersmeldingen en Android Auto.', '/android', 'android', '/og/android.png', 'Paalvinder voor Android: gratis APK zonder reclame', [
        ['@type' => 'MobileApplication', 'name' => 'Paalvinder voor Android', 'url' => HP_SITE . '/android', 'operatingSystem' => 'Android 8.0 of nieuwer', 'applicationCategory' => 'TravelApplication', 'inLanguage' => 'nl', 'offers' => ['@type' => 'Offer', 'price' => '0', 'priceCurrency' => 'EUR'], 'author' => ['@type' => 'Person', 'name' => 'Léon van der Linden', 'url' => 'https://lrvdlinden.app']] + ($a ? ['softwareVersion' => $a['versionName']] : []),
        ['@type' => 'BreadcrumbList', 'itemListElement' => [['@type' => 'ListItem', 'position' => 1, 'name' => 'Hectometerpaal', 'item' => HP_SITE . '/'], ['@type' => 'ListItem', 'position' => 2, 'name' => 'Android', 'item' => HP_SITE . '/android']]]]);
    $blok = function (array $l): void { echo '<div class="blokken">'; foreach ($l as [$t, $x]) echo '<div><h3>' . h($t) . '</h3><p>' . h($x) . '</p></div>'; echo '</div>'; }; ?>
<main id="inhoud" class="inhoud android">
  <section class="app"><div class="apptekst"><nav class="kruimel" aria-label="Kruimelpad"><a href="/">Hectometerpaal</a><span aria-current="page">Android</span></nav>
    <h1>Paalvinder voor Android</h1><p>Zie meteen bij welke hectometerpaal je bent, wat er verderop op je weg gebeurt en wat je tegen 112 zegt. Gratis, zonder reclame en zonder account.</p>
    <p><?= $apk ? '<a class="knop groot-knop" href="/download/paalvinder.apk" download data-actie="apk"><svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 3v12m0 0 5-5m-5 5-5-5M4 20h16"/></svg>Download voor Android (APK)</a>' : 'De download staat hier binnenkort.' ?></p>
    <dl class="feiten"><dt>Versie</dt><dd><?= $a ? h($a['versionName']) . ' (' . (int)$a['versionCode'] . ')' : 'Binnenkort' ?></dd><dt>Grootte</dt><dd><?= $mb ?></dd><dt>Gepubliceerd</dt><dd><?= $a ? h(hpDatum(substr($a['published'], 0, 10))) : 'Nog niet' ?></dd><dt>Vereist</dt><dd>Android 8.0 of nieuwer</dd>
      <?= $a ? '<dt>Wat is nieuw</dt><dd>' . h($a['notes']['nl'] ?? '') . '</dd><dt>SHA-256-controlegetal</dt><dd class="sha">' . h($a['sha256']) . '</dd>' : '' ?></dl></div>
    <img class="toestel" src="<?= hpV('/assets/app/nu.webp') ?>" width="600" height="1299" alt="Paalvinder op Android: bord A1 Re 86,5 bij Lieren"></section>
  <section><h2>Wat de app doet</h2><?php $blok([['Waar ben ik', 'Het bord springt mee terwijl je rijdt, met weg, rijbaan en paal. Alle 160.000 palen zitten in de app, dus dit werkt ook zonder bereik.'], ['Verderop op je weg', 'Files, ongevallen, dichte rijstroken en open bruggen, met de afstand erbij. Ook de matrixborden boven de weg.'], ['Meldingen', 'Volg hele wegen of een vast traject op dagen en tijden die jij kiest. Je krijgt een seintje als daar iets gebeurt.'],
      ['Hulp bij pech', 'Lees voor wat er in beeld staat en bel met één tik 112 of Rijkswaterstaat.'], ['Kaart en zoeken', 'Zoek op weg, paal of plaats en blader per 100 meter. Bewaar palen die je vaker nodig hebt.'], ['Android Auto', 'Het bord groot op het scherm van je auto, met de drukte op de weg eronder.']]); ?></section>
  <div class="schermen"><?php foreach (['meldingen' => 'Meldingen op de wegen die je volgt', 'hulp' => 'Hulpscherm met de tekst voor de telefoon', 'paal' => 'Alle gegevens van één paal', 'nu-donker' => 'Het beginscherm in het donker'] as $f => $t) echo '<img class="toestel" src="' . hpV("/assets/app/$f.webp") . '" width="600" height="1299" loading="lazy" alt="' . h($t) . '">'; ?></div>
  <section><h2>Installeren in vier stappen</h2><p class="inl">Paalvinder staat niet in Google Play. Je installeert de APK zelf vanaf deze pagina.</p><ol class="stappen">
    <li><h3>Downloaden</h3><p>Open deze pagina op je telefoon en tik op Download voor Android. Je browser bewaart paalvinder.apk.</p></li>
    <li><h3>Onbekende apps toestaan</h3><p>Open het bestand. De eerste keer vraagt Android om toestemming: tik op Instellingen, zet Toestaan van deze bron aan en ga terug.</p></li>
    <li><h3>Installeren en openen</h3><p>Tik op Installeren en daarna op Openen. Google Play Protect kan eerst vragen de app te scannen, omdat hij niet uit Google Play komt.</p></li>
    <li><h3>Wegen kiezen</h3><p>Geef toestemming voor je locatie en kies de wegen waarvan je meldingen wilt.</p></li></ol></section>
  <section class="twee"><div class="tekst"><h2>In Android Auto</h2><p>Android Auto verbergt apps die niet uit Google Play komen. Zo zet je Paalvinder aan:</p></div><ol class="genummerd"><li>Open op je telefoon de instellingen van Android Auto.</li><li>Tik tien keer op Versie en bevestig dat je de ontwikkelaarsinstellingen wilt.</li><li>Open die via de drie puntjes en zet Onbekende bronnen aan.</li><li>Sluit je telefoon opnieuw aan en kies Paalvinder in het menu.</li></ol></section>
  <section class="proza"><h2>Goed om te weten</h2><p>De app gebruikt geen Google-diensten. Daarom haalt hij meldingen zelf op, ongeveer elk kwartier. Komen ze te laat, zet dan accubesparing voor Paalvinder uit.</p>
    <p>Is er een nieuwe versie, dan meldt de app dat. Installeer hem over de oude heen: je wegen en instellingen blijven staan.</p><p>Wat de app wel en niet doorgeeft, lees je in de <a href="/privacy#app">privacyverklaring</a>. Vragen? Gebruik het <a href="https://lrvdlinden.app/contact">contactformulier</a>.</p></section>
</main>
<?php hpVoet(); }

function hpPrivacy(): void {
    hpKop('Privacy en cookies | Hectometerpaal', 'Wat Hectometerpaal wel en niet van je bewaart: geen account, geen tracking en je gps-plek verlaat je toestel niet.', '/privacy', 'privacy'); ?>
<main id="inhoud" class="inhoud smal proza">
  <h1>Privacy</h1>
  <p>Hectometerpaal werkt zonder account, zonder advertenties en zonder tracking.</p>
  <h2>Je plek</h2><p>Bij Waar ben ik vraagt je browser of de site je gps mag gebruiken. Het zoeken gebeurt op je eigen toestel. Je coördinaten gaan niet naar onze server. Wel haalt je toestel de palen op van het gebied waar je bent, in vakken van ongeveer 7 bij 11 kilometer. Je plek wordt pas gedeeld als jij op Stuur mijn plek tikt.</p>
  <h2>Bewaarde palen</h2><p>Palen die je bewaart, staan alleen in je eigen browser. Wis je de gegevens van deze site, dan zijn ze weg.</p>
  <h2>Bezoekcijfers</h2><p>We tellen hoe vaak pagina's, wegen en knoppen worden gebruikt. Daarvoor plaatsen we geen cookie. Om bezoekers niet dubbel te tellen maken we van je IP-adres en browsertype een code met een sleutel die elke dag wisselt. Het IP-adres zelf slaan we hiervoor niet op. De hosting kan voor beveiliging een eigen logboek bijhouden.</p>
  <h2 id="app">De app Paalvinder</h2><p>Alle palen zitten in de app. Je locatie blijft op je toestel. Voor verkeer vraagt de app alleen de gegevens op van de weg waar je bent of die je bekijkt.</p>
  <p>Zet je meldingen aan, dan bewaren we een willekeurig nummer, de wegen en trajecten die je kiest, de soort meldingen, je app-versie en op iPhone en iPad de code waarmee Apple de melding bezorgt. Die code gaat ook naar stats.lrvdlinden.app, onze eigen server, voor bericht over een nieuwe versie. Zet je meldingen uit, dan wissen we je wegen meteen. Gebruik je de app 200 dagen niet, dan gaat alles vanzelf weg.</p>
  <p>De Android-app telt hooguit één keer per dag mee met een willekeurig nummer, je app-versie en Android-versie. Zo weten we welke versies in gebruik zijn.</p>
  <p>Kaarten komen op iPhone en iPad van Apple en op Android van PDOK. Die ontvangen je IP-adres en het deel van de kaart dat je bekijkt.</p>
  <h2 id="cookies">Cookies en Apple Kaarten</h2>
  <p>Kies je voor Accepteren, dan laden we Apple Kaarten. Apple ontvangt dan je IP-adres en het deel van de kaart dat je bekijkt. Kies je voor Alleen noodzakelijk, dan tekenen we zelf een eenvoudige kaart en gaat er niets naar Apple.</p>
  <p>We bewaren je keuze 12 maanden in je browser onder de naam <code>hectometerpaal_consent</code>, als cookie en in de lokale opslag.</p>
  <p><a href="#cookies" data-consent-open>Keuze aanpassen</a></p>
  <p>Lees ook <a href="https://www.apple.com/legal/privacy/data/nl/apple-maps/">hoe Apple met kaartgegevens omgaat</a>.</p>
  <h2>Vragen</h2><p>Stuur een bericht via <a href="https://lrvdlinden.app/contact">lrvdlinden.app/contact</a>.</p>
</main>
<?php hpVoet(); }

function hpNietGevonden(string $tekst, ?array $w): void {
    http_response_code(404);
    hpKop('Niet gevonden | Hectometerpaal', $tekst, '/', '404', index: false); ?>
<main id="inhoud" class="inhoud smal"><h1>Hier staat geen paal</h1><p><?= h($tekst) ?></p>
<p><?= $w ? '<a class="knop" href="/' . strtolower($w['weg']) . '">Alle palen van de ' . h($w['weg']) . '</a>' : '<a class="knop" href="/">Zoek een paal</a>' ?></p></main>
<?php hpVoet(); }

function hpSitemap(): void {
    header('Content-Type: application/xml; charset=utf-8');
    $d = hpLees(HP_WEB . '/data/versie.json')['datum'] ?? null;
    echo '<?xml version="1.0" encoding="UTF-8"?>' . "\n" . '<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">' . "\n";
    foreach (['/', '/nu', '/wegen', '/waar-ben-ik', '/android', '/privacy'] as $p) echo '<url><loc>' . HP_SITE . $p . "</loc></url>\n";
    foreach (hpWegen() as $w) echo '<url><loc>' . HP_SITE . '/' . strtolower($w[0]) . '</loc>' . ($d ? "<lastmod>$d</lastmod>" : '') . "</url>\n";
    echo "</urlset>\n";
}
