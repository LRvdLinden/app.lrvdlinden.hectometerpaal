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
// Deelafbeelding per paal of per weg (1200 x 630), één keer getekend en daarna uit de cache.

function hpOg(string $weg, ?int $hm, int $z, string $l): never {
    $w = hpWeg($weg);
    $r = $w && $hm !== null ? hpPaal($w, $hm, $z, $l) : null;
    if (!$w || ($hm !== null && !$r) || !function_exists('imagettftext')) { header('Location: /og/home.png', true, 302); exit; }
    $dir = hpPrive() . '/og'; if (!is_dir($dir)) @mkdir($dir, 0700);
    $pad = $dir . '/' . strtolower($w['weg']) . ($r ? "-$r[2]-$r[0]-$r[1]" : '') . '.png';
    if (!is_file($pad)) {
        $b = imagecreatetruecolor(1200, 630); imageantialias($b, true);
        $k = fn(string $x) => imagecolorallocate($b, hexdec(substr($x, 0, 2)), hexdec(substr($x, 2, 2)), hexdec(substr($x, 4, 2)));
        [$groen, $wit, $rood, $geel, $zwart, $grond, $asfalt, $paal] = array_map($k, ['00703C', 'FFFFFF', 'C8102E', 'FFC917', '1D2422', 'E3E8E5', '33393B', 'A9B0AD']);
        $vak = function (int $x, int $y, int $x2, int $y2, int $s, int $c) use ($b) {
            imagefilledrectangle($b, $x + $s, $y, $x2 - $s, $y2, $c); imagefilledrectangle($b, $x, $y + $s, $x2, $y2 - $s, $c);
            foreach ([[$x + $s, $y + $s], [$x2 - $s, $y + $s], [$x + $s, $y2 - $s], [$x2 - $s, $y2 - $s]] as [$p, $q]) imagefilledellipse($b, $p, $q, 2 * $s, 2 * $s, $c);
        };
        $vet = __DIR__ . '/overpass-900.ttf'; $half = __DIR__ . '/overpass-700.ttf';
        $breed = function (string $t, float $m, string $f): float { $q = imagettfbbox($m, 0, $f, $t); return $q[2] - $q[0]; };
        imagefill($b, 0, 0, $grond);
        imagefilledrectangle($b, 0, 548, 1200, 630, $asfalt); imagefilledrectangle($b, 0, 556, 1200, 560, $wit);
        for ($i = 0; $i < 9; $i++) imagefilledrectangle($b, $i * 144 + 20, 596, $i * 144 + 76, 602, $wit);
        imagefilledrectangle($b, 190, 400, 208, 548, $paal); imagefilledrectangle($b, 500, 400, 518, 548, $paal);
        $vak(64, 96, 644, 452, 34, $groen); $vak(74, 106, 634, 442, 26, $wit); $vak(81, 113, 627, 435, 20, $groen);
        $A = $w['weg'][0] === 'A';
        $bw = (int)$breed($w['weg'], 50, $vet) + 48;
        $vak(112, 140, 112 + $bw, 232, 16, $wit); $vak(117, 145, 107 + $bw, 227, 12, $A ? $rood : $geel);
        imagettftext($b, 50, 0, 134, 212, $A ? $wit : $zwart, $vet, $w['weg']);
        if ($r) {
            $zl = trim(ucfirst(HP_ZIJDE[$r[0]]) . '  ' . $r[1]);
            if ($zl !== '') imagettftext($b, 54, 0, 112 + $bw + 34, 213, $wit, $vet, $zl);
            $t = hpKm($r[2]); $m = 140; while ($breed($t, $m, $vet) > 480) $m -= 4;
            imagettftext($b, $m, 0, 106, 396, $wit, $vet, $t);
            $kop = 'Bij ' . $w['pl'][$r[5]]; $sub = [hpRichting($w, $r), 'Gemeente ' . $w['gm'][$r[6]]];
        } else {
            $n = count($w['p']); $t = number_format($n, 0, ',', '.') . ' palen'; $m = 120; while ($breed($t, $m, $vet) > 480) $m -= 4;
            imagettftext($b, $m, 0, 106, 388, $wit, $vet, $t);
            $kop = 'Alle palen van de ' . $w['weg']; $sub = ['Kaart, drukte en meldingen'];
        }
        $m = 44; $regels = [];
        foreach (explode(' ', $kop) as $woord) { $q = trim((end($regels) ?: '') . ' ' . $woord); if ($regels && $breed($q, $m, $vet) <= 470) $regels[count($regels) - 1] = $q; else $regels[] = $woord; }
        $y = 190;
        foreach ($regels as $x) { imagettftext($b, $m, 0, 690, $y, $zwart, $vet, $x); $y += 62; }
        $y += 2;
        foreach (array_filter($sub) as $x) { $q = 27; while ($breed($x, $q, $half) > 470) $q--; imagettftext($b, $q, 0, 690, $y, $zwart, $half, $x); $y += 46; }
        imagettftext($b, 22, 0, 690, 508, $groen, $half, 'hectometerpaal.lrvdlinden.app');
        imagepng($b, $pad, 8);
    }
    header('Content-Type: image/png'); header('Cache-Control: public, max-age=604800'); header('Content-Length: ' . filesize($pad));
    readfile($pad); exit;
}
