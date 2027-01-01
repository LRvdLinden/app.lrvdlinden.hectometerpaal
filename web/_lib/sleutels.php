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
// Apple Kaarten-token, palendata via GitHub en de inlog van het beheer.

const HP_OIDC = 'https://token.actions.githubusercontent.com';
const HP_AUDIENCE = HP_SITE . '/beheer';
const HP_REPO = 'LRvdLinden/app.lrvdlinden.hectometerpaal';
const HP_SECRETS_REPO = 'LRvdLinden/app.lrvdlinden.secrets';
const HP_SLEUTELS = ['BEHEER_USER', 'BEHEER_PASSWORD', 'TEAM_ID', 'MAPKITJS_KEY_ID', 'MAPKITJS_P8_CERT', 'APN_KEY_ID', 'APN_P8_CERT'];

function hpB64(string $s): string { return rtrim(strtr(base64_encode($s), '+/', '-_'), '='); }
function hpB64Uit(string $s): string { return (string)base64_decode(strtr($s, '-_', '+/') . str_repeat('=', (4 - strlen($s) % 4) % 4), true); }

/** Een .p8 uit een secret: regeleinden kunnen als \n zijn bewaard, of de kop kan ontbreken. */
function hpP8(string $s): string {
    $s = trim(str_replace(['\\r', '\\n', "\r"], ['', "\n", ''], $s));
    if (!str_contains($s, 'BEGIN') && str_starts_with((string)base64_decode($s, true), '-----BEGIN')) $s = (string)base64_decode($s);
    $kern = preg_replace('/-----[A-Z ]+-----|\s+/', '', $s) ?? '';
    return "-----BEGIN PRIVATE KEY-----\n" . chunk_split($kern, 64, "\n") . "-----END PRIVATE KEY-----\n";
}
/** ES256-handtekening: OpenSSL geeft DER, een JWT wil r en s achter elkaar (elk 32 bytes). */
function hpJwt(array $kop, array $inhoud, string $p8): string {
    $tekst = hpB64(hpJson($kop)) . '.' . hpB64(hpJson($inhoud));
    $sleutel = openssl_pkey_get_private(hpP8($p8));
    if (!$sleutel || !openssl_sign($tekst, $der, $sleutel, OPENSSL_ALGO_SHA256)) throw new HpFout(503, 'De Apple-sleutel is niet leesbaar');
    $i = (ord($der[1]) & 0x80) ? 2 + (ord($der[1]) & 0x7f) : 2;
    $uit = '';
    for ($k = 0; $k < 2; $k++) {
        $n = ord($der[$i + 1]);
        $uit .= str_pad(ltrim(substr($der, $i + 2, $n), "\0"), 32, "\0", STR_PAD_LEFT);
        $i += 2 + $n;
    }
    return $tekst . '.' . hpB64($uit);
}
function hpAppleKlaar(): bool { return hpInstelling('MAPKITJS_KEY_ID') !== '' && hpInstelling('MAPKITJS_P8_CERT') !== '' && hpInstelling('TEAM_ID') !== ''; }
/** Token voor Apple Kaarten: een half uur geldig en alleen op deze site te gebruiken. */
function hpAppleToken(): array {
    if (!hpAppleKlaar()) throw new HpFout(503, 'Apple Kaarten is nog niet ingesteld');
    $nu = time();
    return ['token' => hpJwt(['alg' => 'ES256', 'kid' => hpInstelling('MAPKITJS_KEY_ID'), 'typ' => 'JWT'],
        ['iss' => hpInstelling('TEAM_ID'), 'iat' => $nu - 30, 'exp' => $nu + 1800, 'origin' => HP_SITE], hpInstelling('MAPKITJS_P8_CERT'))];
}

// ---------------------------------------------------------------- instellen en nieuwe palendata via GitHub

function hpJwkPem(string $n, string $e): string {
    $len = static function (int $l): string { if ($l < 128) return chr($l); $b = ltrim(pack('N', $l), "\0"); return chr(0x80 | strlen($b)) . $b; };
    $int = static function (string $x) use ($len): string { if (ord($x[0]) > 0x7f) $x = "\0" . $x; return "\x02" . $len(strlen($x)) . $x; };
    $rsa = $int(hpB64Uit($n)) . $int(hpB64Uit($e)); $rsa = "\x30" . $len(strlen($rsa)) . $rsa;
    $bits = "\x03" . $len(strlen($rsa) + 1) . "\0" . $rsa;
    $alg = "\x30\x0d\x06\x09\x2a\x86\x48\x86\xf7\x0d\x01\x01\x01\x05\x00";
    return "-----BEGIN PUBLIC KEY-----\n" . chunk_split(base64_encode("\x30" . $len(strlen($alg . $bits)) . $alg . $bits), 64, "\n") . "-----END PUBLIC KEY-----\n";
}
/** Alleen de genoemde workflow, op main van deze repo, komt hierdoor. GitHub ondertekent het token, wij bewaren geen wachtwoord. */
function hpGithub(string $workflow, string $repo = HP_REPO): void {
    $auth = (string)($_SERVER['HTTP_AUTHORIZATION'] ?? $_SERVER['REDIRECT_HTTP_AUTHORIZATION'] ?? '');
    if (!preg_match('/^Bearer\s+([\w-]+)\.([\w-]+)\.([\w-]+)$/i', $auth, $m)) throw new HpFout(401, 'Token ontbreekt');
    $kop = json_decode(hpB64Uit($m[1]), true); $c = json_decode(hpB64Uit($m[2]), true);
    if (!is_array($kop) || !is_array($c) || ($kop['alg'] ?? '') !== 'RS256') throw new HpFout(403, 'Geen geldig token');
    $sleutel = null;
    foreach (json_decode(hpHttp(HP_OIDC . '/.well-known/jwks'), true)['keys'] ?? [] as $k) if (($k['kid'] ?? '') === ($kop['kid'] ?? null)) $sleutel = $k;
    if (!$sleutel || openssl_verify("$m[1].$m[2]", hpB64Uit($m[3]), hpJwkPem($sleutel['n'], $sleutel['e']), OPENSSL_ALGO_SHA256) !== 1) throw new HpFout(403, 'Handtekening klopt niet');
    $nu = time();
    if (($c['iss'] ?? '') !== HP_OIDC || !in_array(HP_AUDIENCE, (array)($c['aud'] ?? []), true) || ($c['exp'] ?? 0) < $nu - 30 || ($c['nbf'] ?? $nu) > $nu + 60) throw new HpFout(403, 'Token verlopen of niet voor deze site');
    if (($c['repository'] ?? '') !== $repo || ($c['ref'] ?? '') !== 'refs/heads/main' || !str_starts_with((string)($c['workflow_ref'] ?? ''), "$repo/.github/workflows/$workflow@")) throw new HpFout(403, "Alleen $workflow op main mag dit");
}
/** Zet de beheer-inlog en de Apple-sleutel. Alleen de workflow Hectometerpaal config in de secrets-repo mag dit. */
function hpSetup(array $in): array {
    hpGithub('hectometerpaal-config.yml', HP_SECRETS_REPO);
    $c = [];
    foreach (HP_SLEUTELS as $k) if (is_string($in[$k] ?? null) && trim($in[$k]) !== '') $c[$k] = trim($in[$k]);
    if (($c['BEHEER_USER'] ?? '') === '' || strlen($c['BEHEER_PASSWORD'] ?? '') < 6) throw new HpFout(400, 'BEHEER_USER of BEHEER_PASSWORD ontbreekt');
    $d = hpPrive();
    if (!hpSchrijf("$d/config.php", "<?php\n// Gemaakt door de workflow Hectometerpaal config. Nooit in de repo of een ZIP.\nreturn " . var_export($c, true) . ";\n")) throw new HpFout(500, 'Kan config.php niet schrijven');
    @chmod("$d/config.php", 0600);
    if (function_exists('opcache_invalidate')) @opcache_invalidate("$d/config.php", true);
    return ['ok' => true, 'sleutels' => array_keys($c)];
}
/** Nieuwe palendata (ZIP-delen) van de workflow Palen bijwerken. Alleen bekende bestandsnamen met geldige JSON. */
function hpData(string $zip): array {
    hpGithub('palen-bijwerken.yml');
    $t = tempnam(sys_get_temp_dir(), 'hp'); file_put_contents($t, $zip);
    $z = new ZipArchive();
    if ($z->open($t) !== true) { unlink($t); throw new HpFout(400, 'Geen geldige ZIP'); }
    $n = 0;
    for ($i = 0; $i < $z->numFiles; $i++) {
        $naam = (string)$z->getNameIndex($i);
        if (!preg_match('~^(weg/[a-z]{1,2}\d{1,4}[a-z]?|vak/\d+_\d+|wegen|plaatsen|lussen|versie)\.json$~', $naam)) continue;
        $inhoud = (string)$z->getFromIndex($i);
        if (!is_array(json_decode($inhoud, true))) continue;
        if (hpSchrijf(HP_WEB . "/data/$naam", $inhoud)) $n++;
    }
    $z->close(); unlink($t);
    return ['ok' => true, 'bestanden' => $n];
}

// ---------------------------------------------------------------- beheer

function hpSessie(): void {
    $veilig = ($_SERVER['HTTPS'] ?? '') !== '' && $_SERVER['HTTPS'] !== 'off';
    session_name('hpbeheer');
    session_set_cookie_params(['lifetime' => 0, 'path' => '/beheer', 'secure' => $veilig, 'httponly' => true, 'samesite' => 'Strict']);
    session_start();
}
function hpAppToken(int $eind): string { return "hp.$eind." . hash_hmac('sha256', "beheer|$eind", hash('sha256', hpInstelling('BEHEER_USER') . '|' . hpInstelling('BEHEER_PASSWORD'))); }
function hpAppIngelogd(): bool {
    $a = (string)($_SERVER['HTTP_AUTHORIZATION'] ?? $_SERVER['REDIRECT_HTTP_AUTHORIZATION'] ?? '');
    return preg_match('/^Bearer (hp\.(\d{10})\.[0-9a-f]{64})$/', $a, $m) && (int)$m[2] > time() && hpInstelling('BEHEER_PASSWORD') !== '' && hash_equals(hpAppToken((int)$m[2]), $m[1]);
}
function hpBeheer(string $route): never {
    hpSessie();
    $in = json_decode((string)file_get_contents('php://input'), true) ?: [];
    if ($route === 'POST /login') {
        $ip = hash('sha256', $_SERVER['REMOTE_ADDR'] ?? ''); $db = hpDb();
        $db->prepare('DELETE FROM poging WHERE op < ?')->execute([time() - 900]);
        $q = $db->prepare('SELECT COUNT(*) FROM poging WHERE ip = ?'); $q->execute([$ip]);
        if ((int)$q->fetchColumn() >= 8) throw new HpFout(429, 'Te vaak geprobeerd. Wacht een kwartier.');
        $u = hpInstelling('BEHEER_USER'); $p = hpInstelling('BEHEER_PASSWORD');
        if ($u === '' || $p === '') throw new HpFout(503, 'Het beheer is nog niet ingesteld.');
        if (!(hash_equals($u, (string)($in['user'] ?? '')) & (int)hash_equals($p, (string)($in['password'] ?? '')))) {
            $db->prepare('INSERT INTO poging VALUES (?,?)')->execute([$ip, time()]);
            throw new HpFout(401, 'Gebruikersnaam of wachtwoord klopt niet.');
        }
        // LRbeheer krijgt een token van 30 dagen; het vervalt ook als het wachtwoord wijzigt
        if (!empty($in['app'])) { $eind = time() + 30 * 86400; session_destroy(); hpAntwoord(['ok' => true, 'token' => hpAppToken($eind), 'verloopt' => $eind]); }
        session_regenerate_id(true); $_SESSION['ok'] = true;
        hpAntwoord(['ok' => true]);
    }
    if (empty($_SESSION['ok']) && !hpAppIngelogd()) throw new HpFout(401, 'Niet ingelogd');
    if ($route === 'POST /logout') { $_SESSION = []; session_destroy(); hpAntwoord(['ok' => true]); }
    session_write_close();
    if ($route === 'POST /nieuws') hpAntwoord(hpNieuws($in));
    if ($route === 'POST /push') { hpKvZet('push_uit', empty($in['aan']) ? '1' : '0'); $route = 'GET /stand'; }
    if ($route === 'POST /ververs') { foreach (array_keys(HP_BRON) as $n) hpVervers($n, true); $route = 'GET /stand'; }
    if ($route !== 'GET /stand') throw new HpFout(404, 'Onbekend');
    $dagen = max(7, min(365, (int)($_GET['dagen'] ?? 30)));
    $van = date('Y-m-d', time() - ($dagen - 1) * 86400);
    $db = hpDb();
    $lijst = function (string $soort, int $max = 12) use ($db, $van): array {
        $q = $db->prepare('SELECT sleutel, SUM(n) s FROM teller WHERE soort = ? AND dag >= ? GROUP BY sleutel ORDER BY s DESC LIMIT ' . $max);
        $q->execute([$soort, $van]);
        return $q->fetchAll();
    };
    $per = [];
    for ($i = $dagen - 1; $i >= 0; $i--) $per[date('Y-m-d', time() - $i * 86400)] = [0, 0];
    $q = $db->prepare('SELECT dag, COUNT(*) FROM bezoek WHERE dag >= ? GROUP BY dag'); $q->execute([$van]);
    foreach ($q as [$d, $n]) if (isset($per[$d])) $per[$d][0] = (int)$n;
    $q = $db->prepare("SELECT dag, SUM(n) FROM teller WHERE soort = 'pagina' AND dag >= ? GROUP BY dag"); $q->execute([$van]);
    foreach ($q as [$d, $n]) if (isset($per[$d])) $per[$d][1] = (int)$n;
    $bron = [];
    foreach (HP_BRON as $n => $sec) $bron[$n] = hpLees(hpCache('status-' . $n));
    hpAntwoord(['dagen' => $per, 'paginas' => $lijst('pagina'), 'wegen' => $lijst('weg'), 'palen' => $lijst('paal'), 'acties' => $lijst('actie'), 'apparaat' => $lijst('apparaat'),
        'bronnen' => $bron, 'data' => hpLees(HP_WEB . '/data/versie.json'), 'apple' => hpAppleKlaar(), 'nu' => time(), 'app' => hpAppStand()]);
}
