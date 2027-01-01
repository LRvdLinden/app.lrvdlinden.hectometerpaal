# CarPlay

Paalvinder gebruikt CarPlay als **rijtaak** (driving task, `com.apple.developer.carplay-driving-task`). Code: `App/Kern/CarPlay.swift`.

## Aanvragen en aanzetten (Léon)

1. Vraag het recht aan op https://developer.apple.com/contact/carplay/ en kies *Driving task*. De tekst staat in `CarPlay-aanvraag.txt`.
2. Na toekenning: developer.apple.com, Identifiers, `app.lrvdlinden.hectometerpaal`, CarPlay Driving Task App aan, Save.
3. Zet `CARPLAY = True` in `maak_project.py`, draai het script en archiveer.

Tot die tijd staat het recht uit, zodat Xcode gewoon kan ondertekenen. De rest van de app werkt dan al; op het autoscherm verschijnt nog niets.

## Regels van Apple waar de code rekening mee houdt

- Alleen sjablonen, geen eigen kaart en geen routes. Sjablonen hooguit 2 diep.
- Gegevens in beeld niet vaker dan eens per 10 seconden verversen.
- Nooit naar de iPhone verwijzen tijdens het rijden.
