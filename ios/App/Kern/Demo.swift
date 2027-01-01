/*!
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
#if DEBUG
import Foundation

/// Voorbeeldgegevens voor schermafbeeldingen: start met -scherm <naam>.
@MainActor enum Demo {
    static let scherm = UserDefaults.standard.string(forKey: "scherm")
    static let bord = BordTekst(weg: "A1", zijde: 1, hm: 865, letter: "")
    static var verkeer: Verkeer {
        var v = Verkeer(weg: "A1", op: .now)
        v.druk["1"] = stride(from: 840, to: 905, by: 4).map { .init(hm: $0, snelheid: $0 < 872 ? 104 : $0 < 880 ? 71 : $0 < 892 ? 32 : 96, aantal: 2460) }
        v.druk["2"] = stride(from: 840, to: 905, by: 4).map { .init(hm: $0, snelheid: 101, aantal: 1980) }
        v.borden["1"] = [(86.9, ["r70", "r70", "pl"])]; v.meldingen = meldingen.filter { $0.weg == "A1" }; return v
    }
    static var meldingen: [Melding] {
        func m(_ w: String, _ z: Int, _ h: Int, _ t: Int?, _ p: String, _ r: String, _ ti: String, _ s: String, _ x: String) -> Melding { .init(weg: w, z: z, l: "", hm: h, tot: t, la: 52.2, lo: 6, plaats: p, ri: r, titel: ti, soort: s, tekst: x, van: 1, eind: nil) }
        return [m("A1", 1, 883, nil, "Apeldoorn", "Richting Duitsland", "Ongeval", "ongeval", "Rijstrook dicht."), m("A1", 1, 878, 892, "Apeldoorn", "Richting Duitsland", "File van 1,4 km", "file", "Ongeveer 9 minuten vertraging."),
            m("A50", 2, 2031, nil, "Hoenderloo", "Richting Arnhem", "Voertuig met pech", "ongeval", ""), m("A28", 1, 312, 318, "Harderwijk", "Richting Zwolle", "File van 2,1 km", "file", "Ongeveer 6 minuten vertraging."),
            m("N344", 0, 364, nil, "Apeldoorn", "", "Weg dicht", "dicht", "Door werkzaamheden. Er is een omleiding."), m("N337", 0, 120, nil, "Olst", "", "Brug open", "brug", "")]
    }
    static func start(_ s: Staat) {
        guard let n = scherm else { return }
        Hier.shared.voorbeeld(bord, verkeer); s.voorbeeld(meldingen)
        s.regels = [Regel(weg: "A1"), Regel(weg: "A50"), Regel(traject: true, weg: "A1", zijde: 1, van: 780, tot: 865)]
        if !s.isBewaard(BordTekst(weg: "N345", zijde: 0, hm: 123, letter: "")) { s.wissel(BordTekst(weg: "N345", zijde: 0, hm: 123, letter: "")) }
        if !n.hasPrefix("welkom") { Push.shared.voorbeeld() }
        switch n { case "kaart": s.tab = .kaart; case "meldingen": s.tab = .meldingen; case "regels": s.tab = .meldingen; s.toonRegels = true; case "instellingen": s.tab = .instellingen
        case "los": Hier.shared.voorbeeldLos(); case "paal": s.open = Palen.shared.zoek(bord); case "hulp": s.hulp = true; default: break }
    }
}
#endif
