# hectometerpaal.lrvdlinden.app

Vind elke hectometerpaal langs de A- en N-wegen: kaart, verkeersdrukte, matrixborden, maximumsnelheid en "Waar ben ik?".

## Online zetten
1. Upload de **inhoud** van `web/` naar de webmap van hectometerpaal.lrvdlinden.app. Neem de verborgen `.htaccess`-bestanden mee.
   Nodig: PHP 8.1 of nieuwer met curl, openssl, zlib, pdo_sqlite, zip, mbstring en gd. Er is geen database of cronjob nodig.
2. Zet deze map in de repo `LRvdLinden/app.lrvdlinden.hectometerpaal`, branch `main`.
3. Zet `voor-secrets-repo/hectometerpaal-beheer.yml` in `LRvdLinden/app.lrvdlinden.secrets` onder `.github/workflows/`.
   Geef `FINE_GRAINED_PERSONAL_ACCESS_TOKEN` toegang tot de nieuwe repo (Secrets en Actions: Read and write).
4. Start daar **Hectometerpaal beheer**. Die zet de secrets klaar en start **Beheer-config**. Daarna werken Apple Kaarten en `/beheer`.

Tot stap 4 werkt de site al, met de eigen kaart in plaats van Apple Kaarten.

## Hoe het werkt
| Onderdeel | Waar | Bron |
| --- | --- | --- |
| Palen, wegen, maximumsnelheid | `web/data/` (gemaakt door `tools/bouw-data.py`) | Rijkswaterstaat: NWB en Maximumsnelheden |
| Drukte, matrixborden, meldingen, bruggen | `web/_lib/verkeer.php` | NDW open data, hooguit elke minuut en alleen bij bezoek |
| Apple Kaarten-token, instellen, beheer | `web/_lib/sleutels.php` | secrets via GitHub OIDC |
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
