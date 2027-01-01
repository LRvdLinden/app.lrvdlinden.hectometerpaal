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
// Live verkeer uit de open data van NDW. Elke bron wordt hooguit één keer per minuut opgehaald, alleen als er bezoekers zijn.

const HP_NDW = 'https://opendata.ndw.nu/';
const HP_BRON = ['drukte' => 60, 'borden' => 60, 'meldingen' => 60, 'bruggen' => 300]; // seconden

function hpCache(string $n): string { $d = hpPrive() . '/cache'; if (!is_dir($d)) @mkdir($d, 0700); return "$d/$n.json"; }
function hpOud(string $n): bool { $t = @filemtime(hpCache($n)); return !$t || time() - $t >= HP_BRON[$n]; }

/** Ververst één bron; een tweede verzoek wacht niet maar krijgt de vorige stand. */
function hpVervers(string $n, bool $nu = false): bool {
    if (!$nu && !hpOud($n)) return true;
    $slot = @fopen(hpCache($n) . '.slot', 'c');
    if (!$slot || !flock($slot, LOCK_EX | (is_file(hpCache($n)) ? LOCK_NB : 0))) return false;
    clearstatcache();
    if (!$nu && !hpOud($n)) { fclose($slot); return true; }
    $st = hpLees(hpCache('status-' . $n)) ?? [];
    // na een fout een halve minuut rust voor we het opnieuw proberen
    if (!$nu && !empty($st['fout']) && time() - ($st['op'] ?? 0) < 30) { fclose($slot); return false; }
    $t = microtime(true); $tmp = tempnam(sys_get_temp_dir(), 'hp');
    try {
        $d = match ($n) { 'drukte' => hpDrukte($tmp), 'borden' => hpBorden($tmp), 'meldingen' => hpMeldingen($tmp), 'bruggen' => hpBruggen($tmp) };
        hpSchrijf(hpCache($n), hpJson($d));
        $st = ['ok' => true, 'op' => time(), 'goed' => time(), 'ms' => (int)((microtime(true) - $t) * 1000), 'aantal' => $d['aantal'], 'meting' => $d['t'] ?? null];
    } catch (Throwable $e) {
        $st = ['ok' => false, 'op' => time(), 'goed' => $st['goed'] ?? null, 'fout' => mb_substr($e->getMessage(), 0, 160)];
    }
    @unlink($tmp);
    hpSchrijf(hpCache('status-' . $n), hpJson($st));
    fclose($slot);
    return !empty($st['ok']);
}
/** Gegevens van een bron, of null als ze ouder zijn dan 10 minuten (liever niets dan een oude file). */
function hpStand(string $n): ?array {
    $t = @filemtime(hpCache($n));
    return $t && time() - $t < 600 ? hpLees(hpCache($n)) : null;
}
/** Eerst antwoorden, daarna pas verversen als de server dat kan. */
function hpNaAntwoord(array $bronnen): void {
    $oud = array_filter($bronnen, 'hpOud');
    if (!$oud) return;
    if (function_exists('fastcgi_finish_request')) fastcgi_finish_request();
    elseif (function_exists('litespeed_finish_request')) litespeed_finish_request();
    foreach ($oud as $n) hpVervers($n);
    // bezoekers van de site verversen ook: dan meteen kijken of iemand een melding wil
    if (in_array('meldingen', $oud, true) && function_exists('hpKijk') && hpKijk()) hpVerstuur(10);
}

/** Leest een .xml.gz in stukken die eindigen op $eind, zodat het geheugen klein blijft. */
function hpStukken(string $bestand, string $eind): Generator {
    $f = gzopen($bestand, 'rb');
    if (!$f) throw new RuntimeException('Bestand niet leesbaar');
    $rest = '';
    while (!gzeof($f)) {
        $b = gzread($f, 1 << 18);
        if ($b === false || $b === '') break;
        $d = explode($eind, $rest . $b);
        $rest = (string)array_pop($d);
        foreach ($d as $x) yield $x;
    }
    gzclose($f);
}

/** Snelheid en aantal voertuigen per meetlus op de rijkswegen. De naam van de lus bevat weg, zijde en hectometer. */
function hpDrukte(string $tmp): array {
    hpHttp(HP_NDW . 'trafficspeed.xml.gz', 40, $tmp);
    $alle = hpLees(HP_WEB . '/data/lussen.json') ?? [];
    $uit = []; $n = 0; $t = null;
    foreach (hpStukken($tmp, '</siteMeasurements>') as $s) {
        $i = strpos($s, 'id="RWS01_MONIBAS_');
        if ($i === false) continue;
        $id = substr($s, $i + 18, strpos($s, '"', $i + 4) - $i - 18);
        if (!preg_match('/^(\d{3})\d(hr[lr](?=\d{4}ra$)|vw[a-z])(\d{4})r[a-z]$/', $id, $m)) continue;
        if (!$t && preg_match('/<measurementTimeDefault>([^<]+)/', $s, $x)) $t = strtotime($x[1]) ?: null;
        $stroom = []; $snel = [];
        foreach (array_slice(explode('<measuredValue index="', $s), 1) as $v) {
            $k = (int)$v;
            if (isset($alle[$id]) && !in_array($k, $alle[$id], true)) continue;
            if (preg_match('/<vehicleFlowRate>(\d+)/', $v, $x)) $stroom[] = (int)$x[1];
            elseif (preg_match('/<speed>([-\d.]+)/', $v, $x)) $snel[] = (float)$x[1];
        }
        $som = 0.0; $g = 0;
        foreach ($snel as $q => $v) if ($v > 0) { $w = max(1, $stroom[$q] ?? 1); $som += $v * $w; $g += $w; }
        if (!$g) continue;
        $kant = $m[2] === 'hrr' ? '1' : ($m[2] === 'hrl' ? '2' : $m[2][2]);
        $uit[$m[1]][$kant][] = [(int)$m[3], (int)round($som / $g), array_sum($stroom)];
        $n++;
    }
    if (!$n) throw new RuntimeException('Geen metingen gevonden');
    return ['t' => $t, 'aantal' => $n, 'wegen' => $uit];
}

/** Matrixborden: per weg, kant en kilometer de stand per rijstrook. */
function hpBorden(string $tmp): array {
    hpHttp(HP_NDW . 'Matrixsignaalinformatie.xml.gz', 40, $tmp);
    $plek = []; $beeld = [];
    foreach (hpStukken($tmp, '</event>') as $e) {
        if (!preg_match('/<sign_id><uuid>([^<]+)/', $e, $u)) continue;
        if (preg_match('~<road>([^<]+)</road><carriageway>([^<]*)</carriageway><lane>(\d+)</lane><km>([\d.]+)~', $e, $m)) $plek[$u[1]] = $m;
        if (preg_match('~<display>(.*?)</display>~s', $e, $m)) {
            $d = $m[1];
            $beeld[$u[1]] = match (true) {
                (bool)preg_match('/<speedlimit[^>]*red_ring="(true|false)"[^>]*>(\d+)/', $d, $x) => ($x[1] === 'true' ? 'r' : 's') . $x[2],
                str_contains($d, '<lane_closed_ahead') => str_contains($d, 'left') ? 'pl' : (str_contains($d, 'right') ? 'pr' : 'pl'),
                str_contains($d, '<lane_closed') => 'x',
                str_contains($d, '<lane_open') => 'o',
                str_contains($d, '<restriction_end') => 'e',
                str_contains($d, '<blank') => '',
                default => '?',
            };
        }
    }
    $uit = [];
    foreach ($plek as $u => $m) {
        $kant = $m[2] === 'R' ? '1' : ($m[2] === 'L' ? '2' : strtolower($m[2]));
        $uit[strtoupper($m[1])][$kant][$m[4]][(int)$m[3]] = $beeld[$u] ?? '?';
    }
    if (!$plek) throw new RuntimeException('Geen borden gevonden');
    return ['t' => time(), 'aantal' => count($plek), 'wegen' => $uit];
}

function hpTag(string $n, string $s): ?string { return preg_match("~<(?:\w+:)?$n>([^<]+)~", $s, $m) ? html_entity_decode(trim($m[1]), ENT_QUOTES | ENT_XML1, 'UTF-8') : null; }
/** Alle punten (lat, lon) van de locatie van een melding, zonder de omleidingsroute. */
function hpPunten(string $s): array {
    $s = preg_replace('~<sit:alternativeRoute.*?</sit:alternativeRoute>~s', '', $s) ?? $s;
    $p = [];
    if (preg_match_all('~posList[^>]*>([\d.\s-]+)<~', $s, $m)) foreach ($m[1] as $l) foreach (array_chunk(preg_split('/\s+/', trim($l)), 2) as $c) if (count($c) === 2) $p[] = [(float)$c[0], (float)$c[1]];
    if (!$p && preg_match('~<loc:latitude>([\d.]+)</loc:latitude><loc:longitude>([\d.]+)~', $s, $m)) $p[] = [(float)$m[1], (float)$m[2]];
    return $p;
}
/** Koppelt punten aan een paal en kiest de zijde met de rijrichting van de melding. */
function hpKoppel(array $punten, ?float $koers, float $max = 120): ?array {
    if (!$punten) return null;
    $a = hpDichtbij($punten[0][0], $punten[0][1], $max);
    if (!$a) return null;
    $b = count($punten) > 1 ? hpDichtbij(end($punten)[0], end($punten)[1], $max) : null;
    [, $weg, $z, $l, $hm, $la, $lo] = $a;
    if (count($punten) > 1) { $p = $punten[0]; $q = end($punten); $koers = fmod(rad2deg(atan2(($q[1] - $p[1]) * .61, $q[0] - $p[0])) + 360, 360); }
    $w = hpWeg($weg);
    if (!$w) return null;
    if ($z && $l === '' && $koers !== null) {
        $k = hpKoers($w, [$z, '', $hm, $la, $lo]);
        if ($k !== null && abs(fmod($koers - $k + 540, 360) - 180) > 90) {
            $r = hpPaal($w, $hm, 3 - $z, '');
            if ($r && $r[0] === 3 - $z) [$z, , , $la, $lo] = $r;
        }
    }
    $r = hpPaal($w, $hm, $z, $l);
    $tot = $b && $b[1] === $weg && abs($b[4] - $hm) > 1 ? $b[4] : null;
    return ['weg' => $weg, 'z' => $z, 'l' => $l, 'hm' => $hm, 'tot' => $tot, 'la' => round($la / 1e5, 5), 'lo' => round($lo / 1e5, 5),
        'plaats' => $r ? $w['pl'][$r[5]] : '', 'ri' => $r ? hpRichting($w, $r) : ''];
}

function hpMeldingen(string $tmp): array {
    hpHttp(HP_NDW . 'actueel_beeld.xml.gz', 30, $tmp);
    $nu = time(); $uit = []; $gezien = 0;
    foreach (hpStukken($tmp, '</sit:situation>') as $s) {
        $delen = array_slice(preg_split('~<sit:situationRecord (?=xsi:type)~', $s) ?: [], 1);
        if (!$delen) continue;
        $gezien++;
        $sid = preg_match('/<sit:situation [^>]*id="([^"]+)/', $s, $x) ? substr(md5($x[1]), 0, 12) : null;
        $m = ['p' => 0, 'titel' => '', 'soort' => '', 'extra' => [], 'punten' => [], 'koers' => null, 'van' => null, 'tot' => null];
        foreach ($delen as $r) {
            $van = strtotime((string)hpTag('overallStartTime', $r)) ?: null; $tot = strtotime((string)hpTag('overallEndTime', $r)) ?: null;
            if (($van && $van > $nu) || ($tot && $tot < $nu)) continue;
            preg_match('~xsi:type="sit:(\w+)~', $r, $x); $type = $x[1] ?? '';
            $baan = hpTag('carriageway', preg_replace('~<loc:carriageway>\s*(?=<loc:carriageway>)~', '', $r) ?? $r) ?? '';
            $deel = ['entrySlipRoad' => 'Toerit', 'exitSlipRoad' => 'Afrit', 'slipRoads' => 'Op- en afrit', 'connectingCarriageway' => 'Verbindingsweg', 'parallelCarriageway' => 'Parallelbaan'][$baan] ?? '';
            $werk = hpTag('causeType', $r) === 'roadMaintenance' || $type === 'MaintenanceWorks';
            [$p, $titel, $soort, $extra] = [0, '', '', ''];
            switch ($type) {
                case 'Accident': [$p, $titel, $soort] = [100, 'Ongeval', 'ongeval']; break;
                case 'AbnormalTraffic':
                    $kans = hpTag('probabilityOfOccurrence', $r) !== 'certain';
                    $lang = (float)(hpTag('queueLength', $r) ?? 0); $sec = (float)(hpTag('delayTimeValue', $r) ?? 0);
                    if ($kans) { [$p, $titel, $soort] = [20, 'Kans op file', $werk ? 'werk' : 'file']; break; }
                    [$p, $titel, $soort] = [90, $lang >= 100 ? 'File van ' . str_replace('.', ',', (string)round($lang / 1000, 1)) . ' km' : 'File', 'file'];
                    if ($sec >= 60) $extra = 'Ongeveer ' . round($sec / 60) . ' minuten vertraging.';
                    break;
                case 'VehicleObstruction': [$p, $titel, $soort] = hpTag('vehicleObstructionType', $r) === 'brokenDownVehicle' ? [80, 'Voertuig met pech', 'ongeval'] : [72, 'Stilstaand voertuig', 'ongeval']; break;
                case 'GeneralObstruction': case 'AnimalPresenceObstruction': case 'EnvironmentalObstruction': case 'InfrastructureDamageObstruction':
                    [$p, $titel, $soort] = [85, $type === 'AnimalPresenceObstruction' ? 'Dier op de weg' : 'Voorwerp of obstakel op de weg', 'ongeval']; break;
                case 'RoadOrCarriagewayOrLaneManagement':
                    $q = hpTag('roadOrCarriagewayOrLaneManagementType', $r);
                    $dicht = (int)(hpTag('numberOfLanesRestricted', $r) ?? 0);
                    [$p, $titel] = match ($q) {
                        'roadClosed' => [75, ($deel ?: 'Weg') . ' dicht'],
                        'carriagewayClosures' => [74, ($deel ?: 'Rijbaan') . ' dicht'],
                        'laneClosures' => [60, $deel ? "$deel deels dicht" : ($dicht > 1 ? "$dicht rijstroken dicht" : ($dicht === 1 ? 'Rijstrook dicht' : 'Rijstrook of vluchtstrook dicht'))],
                        'contraflow' => [55, 'Tegenverkeer'],
                        'lanesDeviated' => [50, 'Verlegde rijstroken'],
                        'narrowLanes' => [50, 'Smalle rijstroken'],
                        default => [0, ''], // open spitsstroken en regels voor doelgroepen zijn geen hinder
                    };
                    $soort = $p >= 60 && !$werk ? 'dicht' : ($p >= 74 ? 'dicht' : 'werk');
                    break;
                case 'SpeedManagement':
                    $v = (int)(hpTag('temporarySpeedLimit', $r) ?? 0);
                    if ($v) [$p, $titel, $soort] = [40, "Maximaal $v km/u", 'werk'];
                    break;
                case 'ReroutingManagement': $extra = 'Er is een omleiding.'; break;
                case 'MaintenanceWorks': case 'ConstructionWorks': [$p, $titel, $soort] = [45, 'Werkzaamheden', 'werk']; break;
                case 'GeneralNetworkManagement':
                    if (hpTag('generalNetworkManagementType', $r) === 'bridgeSwingInOperation') [$p, $titel, $soort] = [70, 'Brug open', 'brug'];
                    break;
                case 'WeatherRelatedRoadConditions': case 'NonWeatherRelatedRoadConditions': case 'PoorEnvironmentConditions': [$p, $titel, $soort] = [65, 'Gladheid of slecht weer', 'ongeval']; break;
            }
            if (!$p && $extra === '') continue;
            if ($p > $m['p']) {
                if ($m['titel'] !== '') $m['extra'][] = $m['titel'] . '.';
                $punten = hpPunten($r);
                $k = hpTag('bearing', $r);
                $m = ['p' => $p, 'titel' => $titel, 'soort' => $soort, 'van' => $van, 'tot' => $tot, 'werk' => $werk, 'punten' => $punten ?: $m['punten'], 'koers' => $k !== null ? (float)$k : null] + $m;
            } elseif ($titel !== '' && $titel !== $m['titel']) $m['extra'][] = $titel . '.';
            if ($extra !== '') $m['extra'][] = $extra;
        }
        if (!$m['p']) continue;
        // dichte rijbaan met verlegde rijstroken: het verkeer kan er wel door, over de andere baan
        if (in_array($m['titel'], ['Weg dicht', 'Rijbaan dicht'], true) && in_array('Verlegde rijstroken.', $m['extra'], true)) {
            $m['titel'] = 'Verlegde rijstroken'; $m['soort'] = 'werk'; $m['p'] = 60;
            $m['extra'] = ['Eén rijbaan is dicht, het verkeer rijdt langs.', ...array_diff($m['extra'], ['Verlegde rijstroken.', 'Weg dicht.', 'Rijbaan dicht.'])];
        }
        $k = hpKoppel($m['punten'], $m['koers']);
        if (!$k) continue;
        if (!empty($m['werk']) && $m['titel'] !== 'Werkzaamheden') array_unshift($m['extra'], 'Door werkzaamheden.');
        $uit[] = $k + ($sid ? ['id' => $sid] : []) + ['titel' => $m['titel'], 'soort' => $m['soort'], 'tekst' => implode(' ', array_slice(array_unique($m['extra']), 0, 4)), 'van' => $m['van'], 'eind' => $m['tot'], 'p' => $m['p']];
    }
    if (!$gezien) throw new RuntimeException('Geen meldingen in het bestand');
    // zelfde hinder in meerdere berichten: één keer tonen
    $weg = [];
    foreach ($uit as $u) { $s = "{$u['weg']}|{$u['z']}|{$u['hm']}|{$u['titel']}"; $weg[$s] ??= $u; }
    $uit = array_values($weg);
    usort($uit, fn($a, $b) => [($a['p'] < 70) + ($a['p'] < 74), $a['weg'][0], (int)substr($a['weg'], 1), $a['hm']] <=> [($b['p'] < 70) + ($b['p'] < 74), $b['weg'][0], (int)substr($b['weg'], 1), $b['hm']]);
    return ['t' => $nu, 'aantal' => count($uit), 'lijst' => array_map(function ($u) { unset($u['p']); return $u; }, $uit)];
}

/** Bruggen in een genummerde weg die binnen drie uur opengaan. */
function hpBruggen(string $tmp): array {
    hpHttp(HP_NDW . 'planningsfeed_brugopeningen.xml.gz', 30, $tmp);
    $nu = time(); $uit = []; $gezien = 0;
    foreach (hpStukken($tmp, '</sit:situationRecord>') as $r) {
        if (!str_contains($r, 'bridgeSwingInOperation')) continue;
        $gezien++;
        $van = strtotime((string)hpTag('overallStartTime', $r)) ?: 0; $tot = strtotime((string)hpTag('overallEndTime', $r)) ?: 0;
        if ($van > $nu + 3 * 3600 || $tot < $nu || !$van) continue;
        $k = hpKoppel(hpPunten($r), null, 60);
        if (!$k) continue;
        $uit["{$k['weg']}|{$k['hm']}|$van"] = $k + ['titel' => $van > $nu ? 'Brug gaat open' : 'Brug open', 'soort' => 'brug', 'tekst' => 'Van ' . date('H:i', $van) . ' tot ongeveer ' . date('H:i', $tot) . ' uur.', 'van' => $van, 'eind' => $tot];
    }
    usort($uit, fn($a, $b) => $a['van'] <=> $b['van']);
    return ['t' => $nu, 'aantal' => count($uit), 'gezien' => $gezien, 'lijst' => array_values($uit)];
}
