# hectometerpaal.lrvdlinden.app

Vind elke hectometerpaal langs de A- en N-wegen: kaart, verkeersdrukte, matrixborden, maximumsnelheid en "Waar ben ik?".

## De apps: Paalvinder
`app.lrvdlinden.hectometerpaal`, alleen Nederlands. De bundel-id nooit wijzigen.

| Map | Wat |
| --- | --- |
| `ios/` | iPhone, iPad, Apple Watch, widgets en CarPlay (rijtaak). Open `Paalvinder.xcodeproj`; het project komt uit `maak_project.py` |
| `android/` | Android 8.0+ en Android Auto, zonder Google-diensten. Versie in `version.properties` |
| `tools/bouw_palen.py` | maakt `palen.bin`, alle palen voor gebruik zonder bereik |

- **Android uitbrengen**: versie ophogen in `android/version.properties` (en `nieuw` daarin), pushen, workflow **Android** met de hand starten.
  Die tekent de APK en maakt een uitgave. Daarna **Hectometerpaal online zetten**, dan staat hij op `/android`.
- **CarPlay** staat uit tot Apple het recht geeft. Zie `ios/CARPLAY.md`.
- **Beelden**: workflows **Schermen** (Apple) en **Schermen Android**.
- **Meldingen**: `web/cron.php` draait elke minuut en vergelijkt het verkeer met de regels per toestel (`web/_lib/app.php`). Apple krijgt ze via APNs,
  Android haalt ze zelf op. Beheer: tabs Apps en Meldingen in `/beheer`, en de omgeving Hectometerpaal in LRbeheer.
- Cijfers en update-meldingen lopen via stats.lrvdlinden.app.
- Server testen: `php tests/app.php`.

## Online zetten
In de repo `LRvdLinden/app.lrvdlinden.a-alerts.api`: Actions, **Hectometerpaal online zetten**, Run workflow. Daar staan de cPanel-secrets.
De workflow pakt `web/` uit deze repo (branch `main`) en zet het op hectometerpaal.lrvdlinden.app. Nodig op de server: PHP 8.1 of nieuwer.

De beheer-inlog en de Apple Kaarten-sleutel komen uit `LRvdLinden/app.lrvdlinden.secrets`: Actions, **Hectometerpaal config**. Alleen nodig na een
wijziging van die secrets. Ze staan op de server in `hectometerpaal-prive/config.php`, naast de webmap.

Met de hand kan ook: upload de inhoud van `web/`, met de verborgen `.htaccess`-bestanden. Zonder `config.php` werkt de site met de eigen kaart.

## Hoe het werkt
| Onderdeel | Waar | Bron |
| --- | --- | --- |
| Palen, wegen, maximumsnelheid | `web/data/` (gemaakt door `tools/bouw-data.py`) | Rijkswaterstaat: NWB en Maximumsnelheden |
| Drukte, matrixborden, meldingen, bruggen | `web/_lib/verkeer.php` | NDW open data, hooguit elke minuut en alleen bij bezoek |
| Apple Kaarten-token, instellen, beheer | `web/_lib/sleutels.php` | `hectometerpaal-prive/config.php` |
| Pagina's | `web/_lib/pagina.php`, `web/assets/` | |
| Deelafbeelding per paal | `web/_lib/og.php` | |

- Instellingen, cache en tellingen staan in `hectometerpaal-prive/` naast de webmap, of anders in `web/_prive/`.
- **Palen bijwerken** draait elke maand op de 8e en zet nieuwe palen zelf op de site.
- Apple Kaarten laadt pas na akkoord in de cookiemelding. Anders tekent de site zelf een kaart en gaat er niets naar derden.
- Na een wijziging in css of js hoeft er niets extra's: de adressen krijgen vanzelf een nieuw versienummer.
- Nieuwe codebestanden: draai `python3 tools/eigendom.py` voor de verklaring van PixelForges.

## Goed om te weten
- Drukte en matrixborden zijn er alleen op rijkswegen. Voor provinciale wegen bestaan geen openbare metingen per paal.
- Afritnummers staan niet in de data van Rijkswaterstaat, dus daarop kun je niet zoeken.
- Het lettertype Overpass staat op de eigen server (licentie: `web/assets/fonts/OFL.txt`).
