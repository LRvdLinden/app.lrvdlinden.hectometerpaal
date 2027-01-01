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
// Alle adressen van de site komen hier binnen (zie .htaccess).
date_default_timezone_set('Europe/Amsterdam');
ini_set('display_errors', '0');
require __DIR__ . '/_lib/kern.php';
require __DIR__ . '/_lib/verkeer.php';
require __DIR__ . '/_lib/sleutels.php';
require __DIR__ . '/_lib/app.php';
require __DIR__ . '/_lib/pagina.php';

$pad = rawurldecode((string)parse_url($_SERVER['REQUEST_URI'] ?? '/', PHP_URL_PATH));
$pad = '/' . trim($pad, '/');
$methode = $_SERVER['REQUEST_METHOD'] ?? 'GET';

try {
    if (str_starts_with($pad, '/beheer/api/') || str_starts_with($pad, '/api/')) { hpApi($methode, $pad); }
    header('X-Content-Type-Options: nosniff');
    header('Referrer-Policy: strict-origin-when-cross-origin');
    header("Content-Security-Policy: frame-ancestors 'self'; object-src 'none'; base-uri 'self'; form-action 'self'");
    header('Permissions-Policy: geolocation=(self), camera=(), microphone=()');
    if ($methode !== 'GET' && $methode !== 'HEAD') throw new HpFout(405, 'Niet toegestaan');

    if (preg_match('~^/og/([a-z]{1,2}\d{1,4}[a-z]?)(?:-(\d+)-([012])-([a-z]?))?\.png$~', $pad, $m)) {
        require __DIR__ . '/_lib/og.php';
        hpOg($m[1], isset($m[2]) ? (int)$m[2] : null, (int)($m[3] ?? 0), $m[4] ?? '');
    }
    switch ($pad) {
        case '/': hpHome(); exit;
        case '/nu': hpNu(); exit;
        case '/wegen': hpWegenPagina(); exit;
        case '/waar-ben-ik': hpWaar(); exit;
        case '/android': hpAndroid(); exit;
        case '/privacy': hpPrivacy(); exit;
        case '/sitemap.xml': hpSitemap(); exit;
        case '/beheer': header('Location: /beheer/'); exit;
    }
    // /a1, /a1/86,5, /a1/86,5/re, /a1/86,5/b, /a1/86,5/re/b
    if (preg_match('~^/([a-z]{1,2}\d{1,4}[a-z]?)(?:/(\d{1,3})(?:[.,](\d))?(?:/(re|li))?(?:/([a-z]))?)?$~i', $pad, $m)) {
        $w = hpWeg($m[1]);
        if ($w) {
            if (!isset($m[2])) {
                if ($pad !== '/' . strtolower($w['weg'])) { header('Location: /' . strtolower($w['weg']), true, 301); exit; }
                hpWegPagina($w); exit;
            }
            $hm = (int)$m[2] * 10 + (int)($m[3] ?? 0);
            $z = ['re' => 1, 'li' => 2][strtolower($m[4] ?? '')] ?? 0; $l = strtolower($m[5] ?? '');
            $r = hpPaal($w, $hm, $z, $l);
            if ($r) {
                $goed = hpPad($w['weg'], $r[2], $r[0], $r[1]);
                if ($pad !== $goed) { header('Location: ' . $goed, true, $z || $l !== '' ? 302 : 301); exit; }
                hpPaalPagina($w, $r); exit;
            }
            hpNietGevonden("Op de {$w['weg']} staat geen paal " . hpKm($hm) . '.', $w); exit;
        }
    }
    hpNietGevonden('Deze pagina bestaat niet.', null);
} catch (HpFout $e) {
    hpAntwoord(['fout' => $e->getMessage()], $e->status);
} catch (Throwable $e) {
    error_log('hectometerpaal: ' . $e->getMessage() . ' in ' . basename($e->getFile()) . ':' . $e->getLine());
    hpAntwoord(['fout' => 'Er ging iets mis op de server.'], 500);
}

function hpApi(string $methode, string $pad): never {
    if (str_starts_with($pad, '/beheer/api/')) {
        $route = $methode . ' ' . substr($pad, 11);
        if ($route === 'POST /setup') hpAntwoord(hpSetup(json_decode((string)file_get_contents('php://input'), true) ?: []));
        if ($route === 'POST /data') hpAntwoord(hpData((string)file_get_contents('php://input')));
        hpBeheer($route);
    }
    switch ("$methode $pad") {
        case 'GET /api/kaart': hpAntwoord(hpAppleToken());
        case 'GET /api/meldingen':
            foreach (['meldingen', 'bruggen'] as $n) if (!is_file(hpCache($n))) hpVervers($n);
            $a = hpStand('meldingen'); $b = hpStand('bruggen');
            hpUit(['t' => $a['t'] ?? null, 'lijst' => array_merge($a['lijst'] ?? [], $b['lijst'] ?? [])], ['meldingen', 'bruggen']);
        case 'GET /api/verkeer':
            $n = strtoupper((string)($_GET['weg'] ?? ''));
            $w = null;
            foreach (hpWegen() as $x) if ($x[0] === $n) $w = $x;
            if (!$w) throw new HpFout(404, 'Onbekende weg');
            $nodig = $w[2] ? ['drukte', 'borden', 'meldingen', 'bruggen'] : ['meldingen', 'bruggen'];
            foreach ($nodig as $q) if (!is_file(hpCache($q))) hpVervers($q);
            $d = $w[2] ? hpStand('drukte') : null; $b = $w[2] ? hpStand('borden') : null;
            $m = array_merge(hpStand('meldingen')['lijst'] ?? [], hpStand('bruggen')['lijst'] ?? []);
            hpUit(['weg' => $n, 't' => $d['t'] ?? null, 'druk' => $d ? (object)($d['wegen'][$w[2]] ?? []) : null, 'borden' => $b ? (object)($b['wegen'][$n] ?? []) : null,
                'meldingen' => array_values(array_filter($m, fn($x) => $x['weg'] === $n))], $nodig);
        case 'POST /api/app/toestel': $in = hpBody(); $d = hpAanmelden($in);
            hpDaarna($d, function () use ($in) { if (($in['pf'] ?? '') === 'ios' && !empty($in['token'])) hpNaarStats('/apple/register', ['token' => $in['token'], 'platform' => ($in['ipad'] ?? false) ? 'ipados' : 'ios', 'env' => $in['env'] ?? '', 'version' => $in['versie'] ?? '', 'build' => $in['build'] ?? null, 'locale' => 'nl', 'enabled' => !empty($in['nieuws'])]); });
        case 'POST /api/app/weg': $d = hpAfmelden(hpBody()); $tk = $d['token']; unset($d['token']);
            hpDaarna($d, function () use ($tk) { if ($tk !== '') hpNaarStats('/apple/register', ['token' => $tk, 'platform' => 'ios', 'enabled' => false]); });
        case 'POST /api/app/berichten': hpAntwoord(hpBerichten(hpBody()));
        case 'POST /api/app/test': hpAntwoord(hpProef(hpBody()));
        case 'POST /api/app/actief': $in = hpBody(); $d = hpActief($in);
            hpDaarna($d, function () use ($in) { if (($in['pf'] ?? '') === 'android') hpNaarStats('/ping', ['install' => $in['wie'], 'platform' => 'android', 'versionName' => $in['versie'] ?? '', 'versionCode' => $in['build'] ?? null, 'os' => $in['os'] ?? '', 'locale' => 'nl']); });
        case 'POST /api/tel':
            $in = json_decode((string)file_get_contents('php://input', false, null, 0, 2000), true) ?: [];
            if (preg_match('/bot|crawl|spider|preview|headless/i', $_SERVER['HTTP_USER_AGENT'] ?? 'bot')) hpAntwoord(['ok' => true]);
            try { hpTelBezoek($in); } catch (Throwable) { /* tellen mag nooit een bezoeker hinderen */ }
            hpAntwoord(['ok' => true]);
    }
    throw new HpFout(404, 'Onbekend adres');
}
function hpBody(): array { return json_decode((string)file_get_contents('php://input', false, null, 0, 20000), true) ?: []; }
/** Eerst antwoorden, dan pas het werk dat de app niet hoeft af te wachten. */
function hpDaarna(array $d, callable $f): never {
    header('Content-Type: application/json; charset=utf-8'); header('Cache-Control: no-store');
    echo hpJson($d);
    if (function_exists('fastcgi_finish_request')) fastcgi_finish_request(); elseif (function_exists('litespeed_finish_request')) litespeed_finish_request();
    $f(); exit;
}
/** Antwoordt met wat er is en ververst daarna pas de oude bronnen. */
function hpUit(array $d, array $bronnen): never {
    $kan = function_exists('fastcgi_finish_request') || function_exists('litespeed_finish_request');
    if (!$kan) foreach ($bronnen as $n) hpVervers($n); // de volgende bezoeker krijgt de nieuwe stand
    header('Content-Type: application/json; charset=utf-8');
    header('Cache-Control: no-store');
    echo hpJson($d);
    hpNaAntwoord($bronnen);
    exit;
}
function hpTelBezoek(array $in): void {
    $soort = (string)($in['s'] ?? '');
    if ($soort === 'actie') {
        if (in_array($in['a'] ?? '', ['deel', 'route', 'bewaar', 'gps', 'bel112', 'belrws', 'zoek', 'apple', 'apk'], true)) hpTel('actie', $in['a']);
        return;
    }
    if ($soort !== 'pagina' || !preg_match('~^/[a-z0-9,/-]{0,60}$~', (string)($in['p'] ?? ''))) return;
    $p = $in['p'];
    hpDb()->prepare('INSERT OR IGNORE INTO bezoek VALUES (?,?)')->execute([date('Y-m-d'), hpWie()]);
    if (preg_match('~^/([a-z]{1,2}\d{1,4}[a-z]?)(/.+)?$~', $p, $m) && is_file(HP_WEB . "/data/weg/$m[1].json")) {
        hpTel('weg', strtoupper($m[1]));
        if (isset($m[2])) hpTel('paal', strtoupper($m[1]) . ' ' . str_replace('/', ' ', trim($m[2], '/')));
        $p = isset($m[2]) ? 'Paalpagina' : 'Wegpagina';
    } elseif (!in_array($p, ['/', '/nu', '/wegen', '/waar-ben-ik', '/privacy', '/android'], true)) return;
    hpTel('pagina', $p);
    hpTel('apparaat', preg_match('/iphone|ipad|android|mobile/i', $_SERVER['HTTP_USER_AGENT'] ?? '') ? 'Telefoon of tablet' : 'Computer');
}
