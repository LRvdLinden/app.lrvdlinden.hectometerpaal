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
// Voor de apps (Paalvinder): toestellen, regels voor meldingen, pushberichten en de cijfers daarvan in het beheer.
// Een toestel stuurt alleen wegen en trajecten die iemand zelf koos, nooit een locatie.

const HP_BUNDEL = 'app.lrvdlinden.hectometerpaal';
const HP_STATS = 'https://stats.lrvdlinden.app/api';
const HP_SOORTEN = ['ongeval', 'file', 'dicht', 'brug', 'werk'];
const HP_MAX_REGELS = 12;

function hpAppDb(): PDO {
    static $klaar = false;
    $db = hpDb();
    if (!$klaar) {
        $db->exec('CREATE TABLE IF NOT EXISTS toestel (id TEXT PRIMARY KEY, geheim TEXT, pf TEXT, token TEXT, env TEXT, versie TEXT, build INTEGER, os TEXT, soorten TEXT, regels TEXT, nieuws INTEGER, aan INTEGER, sinds INTEGER, gezien INTEGER, getest INTEGER DEFAULT 0) WITHOUT ROWID;
            CREATE INDEX IF NOT EXISTS toestel_token ON toestel (token);
            CREATE TABLE IF NOT EXISTS gestuurd (toestel TEXT, mid TEXT, op INTEGER, PRIMARY KEY (toestel, mid)) WITHOUT ROWID;
            CREATE TABLE IF NOT EXISTS eerst (mid TEXT PRIMARY KEY, op INTEGER, laatst INTEGER) WITHOUT ROWID;
            CREATE TABLE IF NOT EXISTS wachtrij (id INTEGER PRIMARY KEY AUTOINCREMENT, toestel TEXT, ronde INTEGER, titel TEXT, tekst TEXT, url TEXT, op INTEGER);
            CREATE INDEX IF NOT EXISTS wachtrij_toestel ON wachtrij (toestel);
            CREATE TABLE IF NOT EXISTS ronde (id INTEGER PRIMARY KEY AUTOINCREMENT, op INTEGER, soort TEXT, titel TEXT, tekst TEXT, aantal INTEGER DEFAULT 0, ok INTEGER DEFAULT 0, fout INTEGER DEFAULT 0, reden TEXT);
            CREATE TABLE IF NOT EXISTS actief (dag TEXT, wie TEXT, pf TEXT, versie TEXT, PRIMARY KEY (dag, wie)) WITHOUT ROWID');
        $klaar = true;
    }
    return $db;
}
function hpVraag(string $sql, array $p = []): array { $q = hpAppDb()->prepare($sql); $q->execute($p); return $q->fetchAll(PDO::FETCH_ASSOC); }
function hpDoe(string $sql, array $p = []): int { $q = hpAppDb()->prepare($sql); $q->execute($p); return $q->rowCount(); }
function hpKv(string $k): ?string { $r = hpVraag('SELECT v FROM kv WHERE k = ?', [$k]); return $r ? (string)$r[0]['v'] : null; }
function hpKvZet(string $k, string $v): void { hpDoe('INSERT OR REPLACE INTO kv VALUES (?, ?)', [$k, $v]); }
function hpTekst(mixed $v, int $max): string { return is_string($v) ? mb_substr(trim((string)preg_replace('/[\x00-\x08\x0b-\x1f\x7f]+/u', ' ', $v)), 0, $max) : ''; }

// ---------------------------------------------------------------- toestellen

/** Controleert id en geheim. Geeft het toestel, of null als het nieuw is. */
function hpToestel(array $in): ?array {
    $id = strtolower((string)($in['id'] ?? '')); $g = (string)($in['geheim'] ?? '');
    if (!preg_match('/^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$/', $id) || !preg_match('/^[\w-]{32,100}$/', $g)) throw new HpFout(400, 'Ongeldig toestel');
    $r = hpVraag('SELECT * FROM toestel WHERE id = ?', [$id])[0] ?? null;
    if ($r && !hash_equals($r['geheim'], hash('sha256', $g))) throw new HpFout(403, 'Dit toestel is niet van jou');
    return $r;
}
/** Hooguit 30 nieuwe toestellen per uur vanaf één adres. Het adres wordt alleen als hash en hooguit een uur bewaard. */
function hpRem(): void {
    $ip = 'app' . hash('sha256', $_SERVER['REMOTE_ADDR'] ?? '');
    hpDoe("DELETE FROM poging WHERE ip LIKE 'app%' AND op < ?", [time() - 3600]);
    if ((int)hpVraag('SELECT COUNT(*) n FROM poging WHERE ip = ?', [$ip])[0]['n'] >= 30) throw new HpFout(429, 'Te veel aanmeldingen. Probeer het later opnieuw.');
    hpDoe('INSERT INTO poging VALUES (?, ?)', [$ip, time()]);
}
function hpRegelSleutel(array $r): string { return implode('|', [$r['soort'], $r['weg'], $r['z'], $r['van'] ?? '', $r['tot'] ?? '', $r['dagen'] ?? '', $r['start'] ?? '', $r['eind'] ?? '']); }
/** Alleen bekende wegen en geldige tijden; een bestaande regel houdt zijn begintijd. */
function hpRegels(mixed $in, array $oud): array {
    $wegen = array_column(hpWegen(), 0); $was = []; $uit = [];
    foreach ($oud as $r) $was[hpRegelSleutel($r)] = $r['sinds'] ?? 0;
    foreach (array_slice(is_array($in) ? $in : [], 0, HP_MAX_REGELS) as $r) {
        if (!is_array($r)) continue;
        $weg = strtoupper((string)($r['weg'] ?? ''));
        if (!in_array($weg, $wegen, true)) continue;
        $n = ['soort' => ($r['soort'] ?? '') === 'traject' ? 'traject' : 'weg', 'weg' => $weg, 'z' => max(0, min(2, (int)($r['z'] ?? 0)))];
        if ($n['soort'] === 'traject') {
            $a = max(0, min(9999, (int)($r['van'] ?? 0))); $b = max(0, min(9999, (int)($r['tot'] ?? 9999)));
            $n += ['van' => min($a, $b), 'tot' => max($a, $b), 'dagen' => ((int)($r['dagen'] ?? 127)) & 127, 'start' => max(0, min(1439, (int)($r['start'] ?? 0))), 'eind' => max(0, min(1440, (int)($r['eind'] ?? 1440)))];
        }
        $n['sinds'] = $was[hpRegelSleutel($n)] ?? time();
        $uit[hpRegelSleutel($n)] = $n;
    }
    return array_values($uit);
}
function hpAanmelden(array $in): array {
    $oud = hpToestel($in);
    if (!$oud) hpRem();
    $pf = ($in['pf'] ?? '') === 'ios' ? 'ios' : 'android';
    $token = strtolower((string)($in['token'] ?? ''));
    if (!preg_match('/^[0-9a-f]{64,200}$/', $token)) $token = '';
    $regels = hpRegels($in['regels'] ?? [], json_decode($oud['regels'] ?? '[]', true) ?: []);
    $soorten = array_values(array_intersect(HP_SOORTEN, is_array($in['soorten'] ?? null) ? $in['soorten'] : ['ongeval', 'file', 'dicht', 'brug']));
    $nu = time(); $id = strtolower($in['id']);
    // na opnieuw installeren heeft hetzelfde toestel een nieuw id: het oude gaat weg
    if ($token !== '') hpDoe('DELETE FROM toestel WHERE token = ? AND id <> ?', [$token, $id]);
    hpDoe('INSERT OR REPLACE INTO toestel (id, geheim, pf, token, env, versie, build, os, soorten, regels, nieuws, aan, sinds, gezien, getest) VALUES (?,?,?,?,?,?,?,?,?,?,?,1,?,?,?)', [$id, hash('sha256', $in['geheim']), $pf, $token,
        ($in['env'] ?? '') === 'sandbox' ? 'sandbox' : 'production', hpTekst($in['versie'] ?? '', 20), (int)($in['build'] ?? 0), hpTekst($in['os'] ?? '', 30), hpJson($soorten), hpJson($regels), empty($in['nieuws']) ? 0 : 1, $oud['sinds'] ?? $nu, $nu, $oud['getest'] ?? 0]);
    return ['ok' => true, 'regels' => count($regels), 'push' => $pf === 'android' || $token !== ''];
}
function hpAfmelden(array $in): array {
    $t = hpToestel($in);
    if ($t) foreach (['toestel' => 'id', 'gestuurd' => 'toestel', 'wachtrij' => 'toestel'] as $tabel => $k) hpDoe("DELETE FROM $tabel WHERE $k = ?", [strtolower($in['id'])]);
    return ['ok' => true, 'token' => ($t['pf'] ?? '') === 'ios' ? $t['token'] : ''];
}
/** Android haalt zijn berichten zelf op, zonder Google-diensten. */
function hpBerichten(array $in): array {
    $t = hpToestel($in);
    if (!$t) throw new HpFout(404, 'Toestel niet bekend');
    hpDoe('UPDATE toestel SET gezien = ?, aan = 1 WHERE id = ?', [time(), $t['id']]);
    $l = hpVraag('SELECT id, ronde, titel, tekst, url, op FROM wachtrij WHERE toestel = ? ORDER BY id LIMIT 20', [$t['id']]);
    foreach ($l as $b) { hpDoe('DELETE FROM wachtrij WHERE id = ?', [$b['id']]); hpDoe('UPDATE ronde SET ok = ok + 1 WHERE id = ?', [$b['ronde']]); }
    return ['lijst' => array_map(fn($b) => ['id' => (int)$b['id'], 'titel' => $b['titel'], 'tekst' => $b['tekst'], 'url' => $b['url'], 'op' => (int)$b['op']], $l)];
}
function hpProef(array $in): array {
    $t = hpToestel($in);
    if (!$t) throw new HpFout(404, 'Zet eerst meldingen aan');
    if (time() - (int)$t['getest'] < 30) throw new HpFout(429, 'Wacht even met een nieuwe testmelding.');
    if ($t['pf'] === 'ios' && $t['token'] === '') throw new HpFout(409, 'Zet pushmeldingen uit en weer aan.');
    if ($t['pf'] === 'ios' && !hpPushKlaar()) throw new HpFout(503, 'De server kan nog geen meldingen naar Apple sturen. Probeer het later opnieuw.');
    hpDoe('UPDATE toestel SET getest = ? WHERE id = ?', [time(), $t['id']]);
    $r = hpRonde('test', 'Testmelding', 'Zo ziet een melding van Paalvinder eruit.');
    hpZetKlaar($r, [$t['id']], 'Testmelding', 'Zo ziet een melding van Paalvinder eruit.', 'paalvinder://meldingen');
    hpVerstuur(8);
    // Apple zegt meteen of het toestel bekend is: zeg dan niet dat hij verstuurd is
    if ($t['pf'] === 'ios' && (int)hpVraag('SELECT fout FROM ronde WHERE id = ?', [$r])[0]['fout']) throw new HpFout(502, 'Apple neemt de melding niet aan. Zet pushmeldingen uit en weer aan.');
    return ['ok' => true];
}
/** Hooguit één keer per dag per app: telt actieve installaties per versie, met een nummer dat alleen hiervoor is. */
function hpActief(array $in): array {
    $w = strtolower((string)($in['wie'] ?? ''));
    if (!preg_match('/^[0-9a-f-]{36}$/', $w)) throw new HpFout(400, 'Ongeldig');
    hpDoe('INSERT OR REPLACE INTO actief VALUES (?,?,?,?)', [date('Y-m-d'), substr(hash('sha256', $w), 0, 20), ($in['pf'] ?? '') === 'ios' ? 'ios' : 'android', hpTekst($in['versie'] ?? '', 20)]);
    return ['ok' => true];
}
/** De cijfers van alle apps staan op stats.lrvdlinden.app. Mislukt dit, dan gaat de app gewoon door. */
function hpNaarStats(string $pad, array $d): void {
    try {
        $c = curl_init(HP_STATS . $pad);
        curl_setopt_array($c, [CURLOPT_POST => true, CURLOPT_POSTFIELDS => hpJson(['app' => 'hectometerpaal'] + $d), CURLOPT_HTTPHEADER => ['Content-Type: application/json'], CURLOPT_RETURNTRANSFER => true, CURLOPT_TIMEOUT => 6, CURLOPT_USERAGENT => 'hectometerpaal.lrvdlinden.app']);
        curl_exec($c);
    } catch (Throwable) { }
}

// ---------------------------------------------------------------- wie krijgt wat

/** Past een melding bij een regel? Een traject telt alleen op de gekozen dagen en tijden. */
function hpPast(array $r, array $m, int $nu): bool {
    if ($r['weg'] !== $m['weg'] || ($r['z'] && $m['z'] && $r['z'] !== $m['z'])) return false;
    if ($r['soort'] === 'weg') return true;
    $a = min($m['hm'], $m['tot'] ?? $m['hm']); $b = max($m['hm'], $m['tot'] ?? $m['hm']);
    if ($b < $r['van'] || $a > $r['tot']) return false;
    $min = (int)date('G', $nu) * 60 + (int)date('i', $nu); $dag = (int)date('N', $nu) - 1;
    if ($r['start'] <= $r['eind']) return ($r['dagen'] >> $dag & 1) && $min >= $r['start'] && $min < $r['eind'];
    // over middernacht: na twaalven hoort bij de dag ervoor
    return ($min >= $r['start'] && ($r['dagen'] >> $dag & 1)) || ($min < $r['eind'] && ($r['dagen'] >> (($dag + 6) % 7) & 1));
}
function hpMeldRegel(array $m): string {
    return 'Bij paal ' . ($m['z'] ? ucfirst(HP_ZIJDE[$m['z']]) . ' ' : '') . hpKm($m['hm']) . ($m['l'] !== '' ? " {$m['l']}" : '') . ($m['tot'] ? ' tot ' . hpKm($m['tot']) : '') . ($m['plaats'] !== '' ? ", {$m['plaats']}" : '') . '.';
}
/** Titel, tekst en link voor één of meer meldingen. */
function hpOpmaak(array $l): array {
    if (count($l) === 1) { $m = $l[0]; return ["{$m['weg']}: {$m['titel']}", trim(hpMeldRegel($m) . ($m['ri'] !== '' ? " {$m['ri']}." : '') . ' ' . $m['tekst']), 'paalvinder://paal' . hpPad($m['weg'], $m['hm'], $m['z'], $m['l'])]; }
    $w = array_values(array_unique(array_column($l, 'weg')));
    return [count($l) . ' meldingen op de ' . (count($w) === 1 ? $w[0] : implode(', ', array_slice($w, 0, -1)) . ' en ' . end($w)),
        implode("\n", array_map(fn($m) => "{$m['weg']} " . hpKm($m['hm']) . ": {$m['titel']}", array_slice($l, 0, 4))) . (count($l) > 4 ? "\nEn nog " . (count($l) - 4) . '.' : ''), 'paalvinder://meldingen'];
}
function hpRonde(string $soort, string $titel, string $tekst): int { hpDoe('INSERT INTO ronde (op, soort, titel, tekst) VALUES (?,?,?,?)', [time(), $soort, $titel, $tekst]); return (int)hpAppDb()->lastInsertId(); }
function hpZetKlaar(int $ronde, array $ids, string $titel, string $tekst, string $url): void {
    foreach ($ids as $id) hpDoe('INSERT INTO wachtrij (toestel, ronde, titel, tekst, url, op) VALUES (?,?,?,?,?,?)', [$id, $ronde, $titel, $tekst, $url, time()]);
    hpDoe('UPDATE ronde SET aantal = aantal + ? WHERE id = ?', [count($ids), $ronde]);
}

/** Oud nieuws over verkeer heeft geen zin. Een bericht uit het beheer blijft een week klaarstaan voor een Android-telefoon die uit stond. */
function hpRuimWachtrij(int $nu): void {
    hpDoe("DELETE FROM wachtrij WHERE op < ? OR (op < ? AND ronde NOT IN (SELECT id FROM ronde WHERE soort = 'beheer'))", [$nu - 7 * 86400, $nu - 6 * 3600]);
}

/** Vergelijkt de huidige meldingen met de regels van elk toestel. Draait elke minuut (cron) en na elke verversing. */
function hpKijk(?int $nu = null, ?array $lijst = null): int {
    $nu ??= time();
    if (!hpVraag("SELECT 1 FROM toestel WHERE aan = 1 AND regels <> '[]' LIMIT 1")) return 0;
    if ($lijst === null) {
        $a = hpStand('meldingen');
        if (!$a) return 0;
        $lijst = array_merge($a['lijst'], array_filter(hpStand('bruggen')['lijst'] ?? [], fn($b) => $b['van'] - $nu < 1200));
    }
    $slot = fopen(hpPrive() . '/kijk.slot', 'c');
    if (!$slot || !flock($slot, LOCK_EX | LOCK_NB)) return 0;
    $db = hpAppDb(); $bekend = array_column(hpVraag('SELECT mid, op FROM eerst'), 'op', 'mid');
    // na een pauze (niemand volgde een weg) is onbekend niet hetzelfde als nieuw
    $begin = (int)hpVraag('SELECT MAX(laatst) n FROM eerst')[0]['n'] < $nu - 1800;
    $db->beginTransaction();
    foreach ($lijst as &$m) {
        $m['mid'] = $m['id'] ?? substr(md5("{$m['weg']}|{$m['z']}|{$m['hm']}|{$m['titel']}"), 0, 12);
        $m['eerst'] = (int)($bekend[$m['mid']] ?? ($begin ? 0 : $nu));
        hpDoe('INSERT INTO eerst VALUES (?,?,?) ON CONFLICT (mid) DO UPDATE SET laatst = excluded.laatst', [$m['mid'], $m['eerst'], $nu]);
    }
    unset($m);
    hpDoe('DELETE FROM eerst WHERE laatst < ?', [$nu - 86400]);
    hpDoe('DELETE FROM gestuurd WHERE op < ? AND mid NOT IN (SELECT mid FROM eerst)', [$nu - 86400]);
    hpRuimWachtrij($nu);
    hpDoe('DELETE FROM ronde WHERE op < ?', [$nu - 60 * 86400]);
    hpDoe('DELETE FROM toestel WHERE gezien < ?', [$nu - 200 * 86400]);
    $n = 0; $ronde = 0;
    if (hpKv('push_uit') !== '1') foreach (hpVraag("SELECT id, soorten, regels FROM toestel WHERE aan = 1 AND regels <> '[]'") as $t) {
        $soorten = json_decode($t['soorten'], true) ?: []; $regels = json_decode($t['regels'], true) ?: []; $raak = [];
        foreach ($lijst as $m) {
            if (!in_array($m['soort'], $soorten, true)) continue;
            foreach ($regels as $r) if (($r['soort'] === 'traject' || $m['eerst'] >= ($r['sinds'] ?? 0)) && hpPast($r, $m, $nu)) { $raak[] = $m; break; }
        }
        if (!$raak) continue;
        $nieuw = array_values(array_filter($raak, fn($m) => hpDoe('INSERT OR IGNORE INTO gestuurd VALUES (?,?,?)', [$t['id'], $m['mid'], $nu]) > 0));
        if (!$nieuw) continue;
        [$titel, $tekst, $url] = hpOpmaak($nieuw);
        $ronde = $ronde ?: hpRonde('verkeer', 'Verkeersmeldingen', '');
        hpZetKlaar($ronde, [$t['id']], $titel, $tekst, $url); $n++;
    }
    $db->commit();
    fclose($slot);
    return $n;
}

// ---------------------------------------------------------------- APNs

function hpPushKlaar(): bool { return hpInstelling('APN_KEY_ID') !== '' && hpInstelling('APN_P8_CERT') !== '' && hpInstelling('TEAM_ID') !== ''; }
function hpPushToken(): string {
    $r = json_decode(hpKv('apns') ?? '', true);
    if ($r && time() - $r['op'] < 2700 && $r['kid'] === hpInstelling('APN_KEY_ID')) return $r['t'];
    $t = hpJwt(['alg' => 'ES256', 'kid' => hpInstelling('APN_KEY_ID')], ['iss' => hpInstelling('TEAM_ID'), 'iat' => time()], hpInstelling('APN_P8_CERT'));
    hpKvZet('apns', hpJson(['t' => $t, 'op' => time(), 'kid' => hpInstelling('APN_KEY_ID')]));
    return $t;
}
function hpPushLading(array $b): array {
    $nieuws = ($b['soort'] ?? '') === 'beheer'; // nieuws hoort niet op het scherm van de auto
    return ['aps' => ['alert' => ['title' => $b['titel'], 'body' => $b['tekst']], 'sound' => 'default', 'thread-id' => $nieuws ? 'nieuws' : (string)strtok($b['titel'], ':')] + ($nieuws ? [] : ['category' => 'weg']), 'url' => $b['url']];
}
/** Wat betekent het antwoord van Apple: gelukt, toestel weg, later opnieuw of mislukt. */
function hpPushUitkomst(int $code, string $reden): string {
    if ($code === 200) return 'ok';
    if ($code === 410 || in_array($reden, ['BadDeviceToken', 'Unregistered', 'DeviceTokenNotForTopic'], true)) return 'weg';
    return $code === 0 || $code === 429 || $code >= 500 || $reden === 'ExpiredProviderToken' ? 'later' : 'fout';
}
/** Stuurt de wachtrij voor iPhone en iPad, binnen een tijdsbudget. De rest volgt bij de volgende ronde. */
function hpVerstuur(int $seconden = 20): int {
    if (!hpPushKlaar()) return 0;
    $slot = fopen(hpPrive() . '/push.slot', 'c');
    if (!$slot || !flock($slot, LOCK_EX | LOCK_NB)) return 0;
    hpRuimWachtrij(time());
    $eind = microtime(true) + $seconden; $n = 0; $c = curl_init();
    while (microtime(true) < $eind) {
        $l = hpVraag("SELECT w.*, t.token, t.env, r.soort FROM wachtrij w JOIN toestel t ON t.id = w.toestel LEFT JOIN ronde r ON r.id = w.ronde WHERE t.pf = 'ios' AND t.token <> '' ORDER BY w.id LIMIT 50");
        if (!$l) break;
        foreach ($l as $b) {
            if (microtime(true) >= $eind) break 2;
            hpDoe('DELETE FROM wachtrij WHERE id = ?', [$b['id']]);
            curl_reset($c);
            curl_setopt_array($c, [CURLOPT_URL => 'https://api.' . ($b['env'] === 'sandbox' ? 'sandbox.' : '') . "push.apple.com/3/device/{$b['token']}", CURLOPT_POST => true, CURLOPT_POSTFIELDS => hpJson(hpPushLading($b)),
                CURLOPT_HTTP_VERSION => CURL_HTTP_VERSION_2_0, CURLOPT_RETURNTRANSFER => true, CURLOPT_TIMEOUT => 12, CURLOPT_HTTPHEADER => ['authorization: bearer ' . hpPushToken(), 'apns-topic: ' . HP_BUNDEL,
                    'apns-push-type: alert', 'apns-priority: 10', 'apns-expiration: ' . (time() + ($b['soort'] === 'beheer' ? 3 * 86400 : 3600)), 'content-type: application/json']]);
            $a = curl_exec($c); $code = (int)curl_getinfo($c, CURLINFO_RESPONSE_CODE); $n++;
            $reden = is_string($a) ? (string)(json_decode($a, true)['reason'] ?? "HTTP $code") : curl_error($c); $uitkomst = hpPushUitkomst($code, $reden);
            if ($uitkomst === 'ok') { hpDoe('UPDATE ronde SET ok = ok + 1 WHERE id = ?', [$b['ronde']]); continue; }
            if ($uitkomst === 'later') { // storing bij Apple: bewaren en bij de volgende ronde opnieuw
                if ($reden === 'ExpiredProviderToken') hpDoe("DELETE FROM kv WHERE k = 'apns'");
                hpDoe('INSERT INTO wachtrij (toestel, ronde, titel, tekst, url, op) VALUES (?,?,?,?,?,?)', [$b['toestel'], $b['ronde'], $b['titel'], $b['tekst'], $b['url'], $b['op']]);
                hpDoe('UPDATE ronde SET reden = ? WHERE id = ?', [mb_substr($reden, 0, 80), $b['ronde']]);
                break 2;
            }
            hpDoe('UPDATE ronde SET fout = fout + 1, reden = ? WHERE id = ?', [mb_substr($reden, 0, 80), $b['ronde']]);
            if ($uitkomst === 'weg') hpDoe("UPDATE toestel SET aan = 0, token = '' WHERE id = ?", [$b['toestel']]);
        }
    }
    fclose($slot);
    return $n;
}

// ---------------------------------------------------------------- beheer

function hpAppStand(): array {
    $tel = fn(string $sql, array $p = []): int => (int)hpVraag($sql, $p)[0]['n'];
    $wegen = []; $traject = 0;
    foreach (hpVraag("SELECT regels FROM toestel WHERE aan = 1") as $t) foreach (json_decode($t['regels'], true) ?: [] as $r) { $wegen[$r['weg']] = ($wegen[$r['weg']] ?? 0) + 1; $traject += $r['soort'] === 'traject' ? 1 : 0; }
    arsort($wegen);
    $paar = fn(array $l): array => array_map(fn($r) => [(string)$r['k'], (int)$r['n']], $l);
    return ['toestellen' => ['ios' => $tel("SELECT COUNT(*) n FROM toestel WHERE pf = 'ios' AND aan = 1"), 'android' => $tel("SELECT COUNT(*) n FROM toestel WHERE pf = 'android' AND aan = 1")],
        'actief' => ['dag' => $tel('SELECT COUNT(*) n FROM actief WHERE dag = ?', [date('Y-m-d')]), 'maand' => $tel('SELECT COUNT(DISTINCT wie) n FROM actief WHERE dag >= ?', [date('Y-m-d', time() - 29 * 86400)])],
        'versies' => $paar(hpVraag("SELECT CASE pf WHEN 'ios' THEN 'iPhone en iPad ' ELSE 'Android ' END || versie k, COUNT(DISTINCT wie) n FROM actief WHERE dag >= ? GROUP BY k ORDER BY n DESC LIMIT 12", [date('Y-m-d', time() - 29 * 86400)])),
        'wegen' => array_map(fn($k, $n) => [(string)$k, $n], array_slice(array_keys($wegen), 0, 12), array_slice(array_values($wegen), 0, 12)), 'trajecten' => $traject,
        'push' => ['ingesteld' => hpPushKlaar(), 'aan' => hpKv('push_uit') !== '1', 'wachtrij' => $tel('SELECT COUNT(*) n FROM wachtrij'), 'cron' => (int)(hpKv('cron') ?? 0)],
        'rondes' => array_map(fn($r) => ['op' => (int)$r['op'], 'soort' => $r['soort'], 'titel' => $r['titel'], 'tekst' => $r['tekst'], 'aantal' => (int)$r['aantal'], 'ok' => (int)$r['ok'], 'fout' => (int)$r['fout'], 'reden' => $r['reden']],
            hpVraag('SELECT * FROM ronde ORDER BY id DESC LIMIT 25')), 'android' => hpLees(HP_WEB . '/download/android.json')];
}
/** Bericht vanuit het beheer naar alle toestellen die nieuws willen. Zonder "verstuur" alleen het aantal ontvangers. */
function hpNieuws(array $in): array {
    $titel = hpTekst($in['titel'] ?? '', 60); $tekst = hpTekst($in['tekst'] ?? '', 400); $pf = in_array($in['pf'] ?? '', ['ios', 'android'], true) ? $in['pf'] : '';
    $ids = array_column(hpVraag('SELECT id FROM toestel WHERE aan = 1 AND nieuws = 1' . ($pf ? ' AND pf = ?' : ''), $pf ? [$pf] : []), 'id');
    if (empty($in['verstuur'])) return ['ontvangers' => count($ids)];
    if ($titel === '' || $tekst === '') throw new HpFout(400, 'Vul een titel en een tekst in.');
    $url = (string)($in['url'] ?? '');
    if ($url !== '' && !preg_match('~^(https://[\w.-]+\.[a-z]{2,}(/\S*)?|paalvinder://\S+)$~i', $url)) throw new HpFout(400, 'De link moet met https:// beginnen.');
    // twee keer tikken stuurt niet twee keer
    if (hpVraag("SELECT 1 FROM ronde WHERE soort = 'beheer' AND titel = ? AND tekst = ? AND op > ?", [$titel, $tekst, time() - 300])) throw new HpFout(409, 'Dit bericht is net al verstuurd.');
    $r = hpRonde('beheer', $titel, $tekst);
    hpAppDb()->beginTransaction(); hpZetKlaar($r, $ids, $titel, $tekst, $url !== '' ? $url : 'paalvinder://open'); hpAppDb()->commit();
    hpVerstuur(15);
    return ['ok' => true, 'ontvangers' => count($ids)];
}
