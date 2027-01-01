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
// Gedeelde basis: instellingen, opslag, palen opzoeken en antwoorden.

const HP_SITE = 'https://hectometerpaal.lrvdlinden.app';
const HP_WEB = __DIR__ . '/..';
const HP_ZIJDE = ['', 're', 'li'];

class HpFout extends RuntimeException {
    public function __construct(public int $status, string $tekst) { parent::__construct($tekst); }
}

/** Privémap: liefst naast de webmap, anders web/_prive (afgeschermd met .htaccess). */
function hpPrive(): string {
    static $d = null;
    if ($d !== null) return $d;
    $buiten = dirname((string)realpath(HP_WEB)) . '/hectometerpaal-prive';
    if ((is_dir($buiten) || @mkdir($buiten, 0700, true)) && is_writable($buiten)) {
        if (!is_file("$buiten/.htaccess")) @file_put_contents("$buiten/.htaccess", "Require all denied\n");
        return $d = $buiten;
    }
    return $d = (string)realpath(HP_WEB . '/_prive');
}

function hpInstelling(string $k): string {
    static $c = null;
    if ($c === null) {
        $c = [];
        foreach ([HP_WEB . '/_prive', hpPrive()] as $d) if (is_file("$d/config.php")) { $x = @include "$d/config.php"; if (is_array($x)) $c = $x + $c; }
    }
    return trim((string)($c[$k] ?? ''));
}

function hpJson(mixed $d): string { return (string)json_encode($d, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES); }
function hpAntwoord(mixed $d, int $status = 200, string $cache = 'no-store'): never {
    http_response_code($status);
    header('Content-Type: application/json; charset=utf-8');
    header("Cache-Control: $cache");
    echo hpJson($d);
    exit;
}
function hpLees(string $pad): ?array {
    $j = @file_get_contents($pad);
    $d = $j === false ? null : json_decode($j, true);
    return is_array($d) ? $d : null;
}
function hpSchrijf(string $pad, string $inhoud): bool {
    $t = $pad . '.' . bin2hex(random_bytes(4));
    if (@file_put_contents($t, $inhoud) === false) return false;
    if (@rename($t, $pad)) return true;
    @unlink($t);
    return false;
}
function h(string $s): string { return htmlspecialchars($s, ENT_QUOTES | ENT_SUBSTITUTE, 'UTF-8'); }

// ---------------------------------------------------------------- palen

function hpWegen(): array { static $w = null; return $w ??= hpLees(HP_WEB . '/data/wegen.json') ?? []; }
function hpWeg(string $naam): ?array {
    $n = strtolower($naam);
    return preg_match('/^[a-z]{1,2}\d{1,4}[a-z]?$/', $n) ? hpLees(HP_WEB . "/data/weg/$n.json") : null;
}
function hpKm(int $hm): string { return number_format($hm / 10, 1, ',', ''); }
function hpPad(string $weg, int $hm, int $z, string $l): string {
    return '/' . strtolower($weg) . '/' . hpKm($hm) . ($z ? '/' . HP_ZIJDE[$z] : '') . ($l !== '' ? "/$l" : '');
}
function hpNaam(string $weg, int $hm, int $z, string $l): string {
    return $weg . ($z ? ' ' . ucfirst(HP_ZIJDE[$z]) : '') . ' ' . hpKm($hm) . ($l !== '' ? " $l" : '');
}
/** Rij uit weg/<naam>.json: [zijde, letter, hm, lat, lon, plaats, gemeente, beheerder, dag, nacht]. */
function hpPaal(array $w, int $hm, int $z, string $l): ?array {
    $los = null;
    foreach ($w['p'] as $r) if ($r[2] === $hm) {
        if ($r[0] === $z && $r[1] === $l) return $r;
        if ($los === null || ($r[1] === '' && $los[1] !== '')) $los = $r;
    }
    return $los;
}
/** Windrichting waarin je rijdt, afgeleid uit de palen ervoor en erna (Li rijdt de kilometers terug). */
function hpKoers(array $w, array $r): ?float {
    $voor = $na = null;
    foreach ($w['p'] as $q) if ($q[0] === $r[0] && $q[1] === $r[1]) {
        $d = $q[2] - $r[2];
        if ($d < 0 && $d >= -4 && ($voor === null || $q[2] < $voor[2])) $voor = $q;
        if ($d > 0 && $d <= 4 && ($na === null || $q[2] > $na[2])) $na = $q;
    }
    $a = $voor ?? $r; $b = $na ?? $r;
    if ($a === $b) return null;
    $g = rad2deg(atan2(($b[4] - $a[4]) * .61, $b[3] - $a[3]));
    return fmod($g + ($r[0] === 2 ? 180 : 0) + 360, 360);
}
function hpRichting(array $w, array $r): string {
    if ($r[1] === '' && $r[0] && !empty($w['ri'])) return 'Richting ' . $w['ri'][$r[0] === 1 ? 1 : 0];
    if ($r[0] === 0) return '';
    $k = hpKoers($w, $r);
    return $k === null ? '' : 'Rijrichting ' . ['noord', 'noordoost', 'oost', 'zuidoost', 'zuid', 'zuidwest', 'west', 'noordwest'][(int)round($k / 45) % 8];
}
function hpAfstand(float $la, float $lo, float $lb, float $lp): float {
    return hypot(($la - $lb) * 111250, ($lo - $lp) * 111320 * cos(deg2rad($la)));
}
/** Dichtstbijzijnde paal bij een punt: [meter, weg, zijde, letter, hm, lat, lon]. */
function hpDichtbij(float $lat, float $lon, float $max): ?array {
    static $vak = [];
    $beste = null;
    $i0 = (int)floor($lat * 10); $j0 = (int)floor($lon * 10);
    for ($i = $i0 - 1; $i <= $i0 + 1; $i++) for ($j = $j0 - 1; $j <= $j0 + 1; $j++) {
        // buurvak alleen als het binnen bereik ligt
        if (($i < $i0 && ($lat * 10 - $i0) * 11125 > $max) || ($i > $i0 && ($i0 + 1 - $lat * 10) * 11125 > $max)
            || ($j < $j0 && ($lon * 10 - $j0) * 6800 > $max) || ($j > $j0 && ($j0 + 1 - $lon * 10) * 6800 > $max)) continue;
        $k = "{$i}_{$j}";
        $vak[$k] ??= hpLees(HP_WEB . "/data/vak/$k.json") ?? [];
        foreach ($vak[$k] as $p) {
            $d = hpAfstand($lat, $lon, $p[4] / 1e5, $p[5] / 1e5);
            if ($d <= $max && ($beste === null || $d < $beste[0])) $beste = [$d, ...$p];
        }
    }
    return $beste;
}

// ---------------------------------------------------------------- opslag (tellingen en inlogpogingen)

function hpDb(): PDO {
    static $db = null;
    if ($db) return $db;
    $db = new PDO('sqlite:' . hpPrive() . '/hectometerpaal.sqlite', null, null, [PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION, PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_NUM]);
    $db->exec('PRAGMA busy_timeout=3000');
    $db->exec('CREATE TABLE IF NOT EXISTS teller (dag TEXT, soort TEXT, sleutel TEXT, n INTEGER, PRIMARY KEY (dag, soort, sleutel)) WITHOUT ROWID');
    $db->exec('CREATE TABLE IF NOT EXISTS bezoek (dag TEXT, wie TEXT, PRIMARY KEY (dag, wie)) WITHOUT ROWID');
    $db->exec('CREATE TABLE IF NOT EXISTS poging (ip TEXT, op INTEGER)');
    $db->exec('CREATE TABLE IF NOT EXISTS kv (k TEXT PRIMARY KEY, v TEXT) WITHOUT ROWID');
    return $db;
}
function hpTel(string $soort, string $sleutel): void {
    hpDb()->prepare('INSERT INTO teller VALUES (?,?,?,1) ON CONFLICT (dag, soort, sleutel) DO UPDATE SET n = n + 1')->execute([date('Y-m-d'), $soort, $sleutel]);
}
/** Unieke bezoeker zonder cookie: hash met een sleutel die elke dag wisselt en daarna weg is. Het IP-adres wordt niet bewaard. */
function hpWie(): string {
    $db = hpDb(); $dag = date('Y-m-d');
    $rij = $db->query("SELECT v FROM kv WHERE k = 'zout'")->fetch();
    [$d, $z] = $rij ? explode('|', $rij[0]) : ['', ''];
    if ($d !== $dag) {
        $z = bin2hex(random_bytes(16));
        $db->prepare("INSERT OR REPLACE INTO kv VALUES ('zout', ?)")->execute(["$dag|$z"]);
        $db->prepare('DELETE FROM bezoek WHERE dag < ?')->execute([date('Y-m-d', time() - 400 * 86400)]);
    }
    return substr(hash_hmac('sha256', ($_SERVER['REMOTE_ADDR'] ?? '') . '|' . ($_SERVER['HTTP_USER_AGENT'] ?? ''), $z), 0, 20);
}

function hpHttp(string $url, int $timeout = 25, ?string $naarBestand = null): string {
    $c = curl_init($url);
    $o = [CURLOPT_FOLLOWLOCATION => true, CURLOPT_MAXREDIRS => 3, CURLOPT_CONNECTTIMEOUT => 8, CURLOPT_TIMEOUT => $timeout, CURLOPT_USERAGENT => 'hectometerpaal.lrvdlinden.app', CURLOPT_FAILONERROR => true];
    $f = $naarBestand ? fopen($naarBestand, 'wb') : null;
    curl_setopt_array($c, $o + ($f ? [CURLOPT_FILE => $f] : [CURLOPT_RETURNTRANSFER => true]));
    $r = curl_exec($c); $fout = curl_error($c);
    if ($f) fclose($f);
    if ($r === false) throw new RuntimeException($fout ?: 'Geen antwoord');
    return $naarBestand ? '' : (string)$r;
}
