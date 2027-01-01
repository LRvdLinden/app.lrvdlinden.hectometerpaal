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
// Elke minuut via cPanel-cron: verkeer verversen en meldingen naar de apps sturen. Alleen vanaf de opdrachtregel.
if (PHP_SAPI !== 'cli') { http_response_code(404); exit; }
date_default_timezone_set('Europe/Amsterdam');
foreach (['kern', 'verkeer', 'sleutels', 'app'] as $f) require __DIR__ . "/_lib/$f.php";
try {
    hpKvZet('cron', (string)time());
    // zonder toestellen hoeft er niets opgehaald te worden
    if (hpVraag("SELECT 1 FROM toestel WHERE aan = 1 AND regels <> '[]' LIMIT 1")) { foreach (['meldingen', 'bruggen'] as $n) hpVervers($n); hpKijk(); }
    hpVerstuur(35);
} catch (Throwable $e) { error_log('hectometerpaal cron: ' . $e->getMessage()); exit(1); }
