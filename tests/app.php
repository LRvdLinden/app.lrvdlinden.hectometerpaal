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
// Test de serverkant van de apps in een tijdelijke kopie, zonder netwerk.   php tests/app.php
declare(strict_types=1);
date_default_timezone_set('Europe/Amsterdam');
$t = sys_get_temp_dir() . '/hptest' . getmypid(); mkdir($t); exec('cp -r ' . escapeshellarg(dirname(__DIR__) . '/web') . ' ' . escapeshellarg("$t/web"));
foreach (['kern', 'verkeer', 'sleutels', 'app'] as $f) require "$t/web/_lib/$f.php";
$n = 0; $mis = 0;
function ok(bool $b, string $wat): void { global $n, $mis; $n++; if (!$b) { $mis++; echo "MIS: $wat\n"; } }
function fout(callable $f): int { try { $f(); return 0; } catch (HpFout $e) { return $e->status; } }
$_SERVER['REMOTE_ADDR'] = '192.0.2.1';
$id = fn(int $i) => sprintf('00000000-0000-4000-8000-%012d', $i); $g = str_repeat('a', 40);
$a = ['id' => $id(1), 'geheim' => $g, 'pf' => 'android', 'versie' => '1.0.0', 'build' => 1, 'nieuws' => true, 'regels' => [['soort' => 'weg', 'weg' => 'a1'], ['soort' => 'weg', 'weg' => 'ZZ9']]];
ok(hpAanmelden($a)['regels'] === 1, 'onbekende weg telt niet mee');
ok(fout(fn() => hpAanmelden(['geheim' => str_repeat('b', 40)] + $a)) === 403, 'ander geheim geweigerd');
ok(fout(fn() => hpAanmelden(['id' => 'x'] + $a)) === 400, 'ongeldig id');
$m = fn(string $mid, string $weg, int $hm, int $z = 1, string $s = 'ongeval', ?int $tot = null) => ['id' => $mid, 'weg' => $weg, 'z' => $z, 'l' => '', 'hm' => $hm, 'tot' => $tot, 'la' => 0, 'lo' => 0, 'plaats' => 'Lieren', 'ri' => 'Richting Duitsland', 'titel' => 'Ongeval', 'soort' => $s, 'tekst' => '', 'van' => 0, 'eind' => null];
$nu = strtotime('2027-01-04 08:00'); // maandag
hpDoe("UPDATE toestel SET regels = replace(regels, '\"sinds\":' || sinds, '\"sinds\":' || ?)", [$nu - 600]);
ok(hpKijk($nu, [$m('oud', 'A1', 865)]) === 0, 'wat er al was geeft geen melding');
ok(hpKijk($nu + 60, [$m('oud', 'A1', 865), $m('nieuw', 'A1', 865), $m('ander', 'A2', 100), $m('werk', 'A1', 900, 1, 'werk')]) === 1, 'nieuwe melding op eigen weg');
$b = hpBerichten($a)['lijst'];
ok(count($b) === 1 && $b[0]['titel'] === 'A1: Ongeval' && $b[0]['url'] === 'paalvinder://paal/a1/86,5/re' && str_contains($b[0]['tekst'], 'Bij paal Re 86,5, Lieren. Richting Duitsland.'), 'tekst van de melding');
ok(hpBerichten($a)['lijst'] === [], 'bericht komt één keer');
ok(hpKijk($nu + 120, [$m('nieuw', 'A1', 865)]) === 0, 'zelfde melding niet nog eens');
ok(hpKijk($nu + 180, [$m('n2', 'A1', 865), $m('n3', 'A1', 870), $m('n4', 'A1', 871)]) === 1 && hpBerichten($a)['lijst'][0]['titel'] === '3 meldingen op de A1', 'samengevoegd');
// traject: werkdagen 7.00 tot 9.00, paal 80,0 tot 90,0, rechts
$tr = ['soort' => 'traject', 'weg' => 'A1', 'z' => 1, 'van' => 900, 'tot' => 800, 'dagen' => 31, 'start' => 420, 'eind' => 540];
$r = hpRegels([$tr], [])[0];
ok($r['van'] === 800 && $r['tot'] === 900, 'van en tot op volgorde');
ok(hpPast($r, $m('x', 'A1', 865), $nu), 'binnen traject');
ok(!hpPast($r, $m('x', 'A1', 950), $nu), 'buiten traject');
ok(hpPast($r, $m('x', 'A1', 950, 1, 'file', 890), $nu), 'file die het traject raakt');
ok(!hpPast($r, $m('x', 'A1', 865, 2), $nu), 'andere rijbaan');
ok(!hpPast($r, $m('x', 'A1', 865), strtotime('2027-01-04 09:00')), 'na de eindtijd');
ok(!hpPast($r, $m('x', 'A1', 865), strtotime('2027-01-03 08:00')), 'zondag');
$nacht = ['start' => 1380, 'eind' => 120, 'dagen' => 16] + $r; // vrijdag 23.00 tot 2.00
ok(hpPast($nacht, $m('x', 'A1', 865), strtotime('2027-01-09 01:00')) && !hpPast($nacht, $m('x', 'A1', 865), strtotime('2027-01-08 01:00')), 'over middernacht');
hpAanmelden(['id' => $id(2), 'regels' => [$tr]] + $a);
ok(hpKijk($nu + 240, [$m('n2', 'A1', 865)]) === 1, 'traject meldt ook wat er al stond');
// beheer
ok(hpNieuws(['titel' => 'T', 'tekst' => 'x'])['ontvangers'] === 2, 'aantal ontvangers');
ok(fout(fn() => hpNieuws(['titel' => 'T', 'tekst' => 'x', 'url' => 'javascript:1', 'verstuur' => true])) === 400, 'foute link');
ok(hpNieuws(['titel' => 'T', 'tekst' => 'x', 'verstuur' => true])['ontvangers'] === 2 && fout(fn() => hpNieuws(['titel' => 'T', 'tekst' => 'x', 'verstuur' => true])) === 409, 'niet dubbel versturen');
hpKvZet('push_uit', '1'); ok(hpKijk($nu + 300, [$m('n9', 'A1', 865)]) === 0, 'noodrem'); hpKvZet('push_uit', '0');
hpAanmelden(['id' => $id(3), 'pf' => 'ios', 'token' => str_repeat('ab', 32)] + $a); hpAanmelden(['id' => $id(4), 'pf' => 'ios', 'token' => str_repeat('ab', 32)] + $a);
ok((int)hpVraag("SELECT COUNT(*) n FROM toestel WHERE pf = 'ios'")[0]['n'] === 1, 'zelfde iPhone staat er één keer in');
hpActief(['wie' => $id(1), 'pf' => 'android', 'versie' => '1.0.0']); $s = hpAppStand();
ok($s['toestellen'] === ['ios' => 1, 'android' => 2] && $s['actief']['maand'] === 1 && $s['wegen'][0][0] === 'A1', 'cijfers in het beheer');
hpAfmelden($a); ok(!hpVraag('SELECT 1 FROM gestuurd WHERE toestel = ?', [$id(1)]) && fout(fn() => hpBerichten($a)) === 404, 'afmelden wist alles');
ok(hpAanmelden(['id' => $id(5), 'regels' => []] + $a)['regels'] === 0 && hpNieuws(['titel' => 'T', 'tekst' => 'x'])['ontvangers'] === 3, 'aanmelden zonder wegen kan, voor nieuws');
// pushketen
$ios = ['id' => $id(6), 'pf' => 'ios', 'env' => 'production', 'token' => str_repeat('cd', 32), 'versie' => '1.0.0', 'build' => 2, 'regels' => []] + $a;
$w = hpAanmelden($ios); $r6 = fn() => hpVraag('SELECT * FROM toestel WHERE id = ?', [$id(6)])[0];
ok($w['push'] && $w['regels'] === 0 && $r6()['nieuws'] == 1 && $r6()['env'] === 'production' && $r6()['build'] == 2, 'iPhone zonder wegen aangemeld');
ok(hpAanmelden(['regels' => [['soort' => 'weg', 'weg' => 'A50']], 'token' => str_repeat('ef', 32)] + $ios)['regels'] === 1 && $r6()['token'] === str_repeat('ef', 32), 'later een weg erbij en een nieuw token');
ok(fout(fn() => hpProef($ios)) === 503, 'testmelding zegt eerlijk dat de server niet is ingesteld');
hpDoe("UPDATE toestel SET aan = 0, token = '' WHERE id = ?", [$id(6)]); ok(fout(fn() => hpProef($ios)) === 409, 'testmelding zonder geldig token');
hpAanmelden($ios); ok($r6()['aan'] == 1 && $r6()['token'] !== '', 'opnieuw aanmelden zet een afgekeurd toestel weer aan');
ok(hpAfmelden($ios)['token'] === str_repeat('cd', 32) && hpAfmelden($ios)['token'] === '', 'afmelden geeft het token door en kan dubbel');
ok(hpPushUitkomst(200, '') === 'ok' && hpPushUitkomst(400, 'BadDeviceToken') === 'weg' && hpPushUitkomst(410, 'Unregistered') === 'weg' && hpPushUitkomst(0, 'timeout') === 'later' && hpPushUitkomst(503, '') === 'later' && hpPushUitkomst(403, 'ExpiredProviderToken') === 'later' && hpPushUitkomst(403, 'InvalidProviderToken') === 'fout', 'antwoorden van Apple');
ok(!isset(hpPushLading(['titel' => 'T', 'tekst' => 'x', 'url' => '', 'soort' => 'beheer'])['aps']['category']) && hpPushLading(['titel' => 'A1: x', 'tekst' => 'x', 'url' => '', 'soort' => 'verkeer'])['aps']['category'] === 'weg', 'alleen verkeer in de auto');
$x = time(); hpDoe('DELETE FROM wachtrij'); foreach (['beheer', 'verkeer'] as $q) hpZetKlaar(hpRonde($q, $q, ''), [$id(5)], $q, 'x', ''); hpDoe('UPDATE wachtrij SET op = ?', [$x - 7 * 3600]); hpRuimWachtrij($x);
ok(array_column(hpVraag('SELECT titel FROM wachtrij'), 'titel') === ['beheer'], 'verkeer verloopt na 6 uur, nieuws blijft staan'); hpRuimWachtrij($x + 8 * 86400); ok(!hpVraag('SELECT 1 FROM wachtrij'), 'nieuws verloopt na een week');
hpAanmelden(['id' => $id(7), 'regels' => [['soort' => 'weg', 'weg' => 'A2']]] + $a); hpDoe('UPDATE toestel SET regels = replace(regels, \'"sinds":\' || sinds, \'"sinds":1\') WHERE id = ?', [$id(7)]);
ok(hpKijk($nu + 90000, [$m('p1', 'A2', 100)]) === 0 && hpKijk($nu + 90060, [$m('p1', 'A2', 100), $m('p2', 'A2', 120)]) === 1, 'na een pauze geen stapel oude meldingen');
for ($i = 10, $c = 0; $i < 50 && !$c; $i++) $c = fout(fn() => hpAanmelden(['id' => $id($i)] + $a));
ok($c === 429, 'rem op aanmeldingen');
// inlog met token
file_put_contents(hpPrive() . '/config.php', "<?php return ['BEHEER_USER' => 'u', 'BEHEER_PASSWORD' => 'geheim1'];");
exec('php -r ' . escapeshellarg('foreach (["kern","verkeer","sleutels","app"] as $f) require "' . $t . '/web/_lib/$f.php"; $k = hpAppToken(time() + 60); $_SERVER["HTTP_AUTHORIZATION"] = "Bearer $k"; $a = hpAppIngelogd(); $_SERVER["HTTP_AUTHORIZATION"] = "Bearer " . hpAppToken(time() - 1); $b = hpAppIngelogd(); $_SERVER["HTTP_AUTHORIZATION"] = "Bearer " . substr($k, 0, -1) . "0"; $c = hpAppIngelogd() && !str_ends_with($k, "0"); echo json_encode([$a, $b, $c]);'), $u);
ok($u[0] === '[true,false,false]', 'token van LRbeheer: ' . $u[0]);
exec('rm -rf ' . escapeshellarg($t));
echo $mis ? "$mis van $n mis\n" : "$n goed\n"; exit($mis ? 1 : 0);
