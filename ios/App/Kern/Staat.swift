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
import Observation
import SwiftUI

enum Tab: Hashable { case nu, kaart, meldingen, instellingen }

/// Een weg of vast traject waarvan je meldingen wilt.
struct Regel: Codable, Identifiable, Hashable {
    var id = UUID()
    var traject = false
    var weg = "A1", zijde = 0
    var van = 0, tot = 0
    /// Bit 0 is maandag.
    var dagen = 31
    /// Minuten na middernacht.
    var start = 420, eind = 540

    var titel: String { traject ? "\(weg) \(BordTekst.km(min(van, tot))) tot \(BordTekst.km(max(van, tot)))" : weg }
    var onder: String {
        let w = Palen.shared.weg(weg), ri = zijde == 0 ? "Beide richtingen" : w?.richting.map { "Richting \($0[zijde == 1 ? 1 : 0])" } ?? (zijde == 1 ? "Rechterrijbaan" : "Linkerrijbaan")
        return traject ? "\(ri). \(dagTekst), \(Self.klok(start)) tot \(Self.klok(eind))" : ri
    }
    var dagTekst: String {
        switch dagen { case 127: return "Elke dag"; case 31: return "Werkdagen"; case 96: return "Weekend"; case 0: return "Geen dagen"
        default: return ["ma", "di", "wo", "do", "vr", "za", "zo"].enumerated().filter { dagen >> $0.offset & 1 == 1 }.map(\.element).joined(separator: ", ") }
    }
    static func klok(_ m: Int) -> String { String(format: "%d.%02d uur", m / 60, m % 60) }
    var server: [String: Any] { traject ? ["soort": "traject", "weg": weg, "z": zijde, "van": van, "tot": tot, "dagen": dagen, "start": start, "eind": eind] : ["soort": "weg", "weg": weg, "z": zijde] }
}

@MainActor @Observable
final class Staat {
    static let shared = Staat()
    var tab = Tab.nu
    var open: Paal?
    var hulp = false
    var toonRegels = false
    /// Waar de kaart heen moet, bijvoorbeeld na zoeken.
    var naar: Paal?
    private(set) var bewaard: [BordTekst] = Winkel.lees("bewaard") ?? [] { didSet { Winkel.zet("bewaard", bewaard) } }
    var regels: [Regel] = Winkel.lees("regels") ?? [] { didSet { Winkel.zet("regels", regels) } }
    private(set) var meldingen: [Melding]?
    private(set) var meldingenOp = Date.distantPast
    private(set) var meldingenFout: String?

    func isBewaard(_ b: BordTekst) -> Bool { bewaard.contains(b) }
    func wissel(_ b: BordTekst) { if let i = bewaard.firstIndex(of: b) { bewaard.remove(at: i) } else { bewaard.insert(b, at: 0) } }
    func wis(_ i: IndexSet) { bewaard.remove(atOffsets: i) }
    func volgt(_ weg: String) -> Bool { regels.contains { !$0.traject && $0.weg == weg } }

    func laadMeldingen(nu: Bool = false) async {
        guard nu || -meldingenOp.timeIntervalSinceNow > 55 else { return }
        do { let l = try await Net.meldingen(); meldingen = l; meldingenOp = .now; meldingenFout = nil }
        catch is CancellationError { }
        catch { if (error as? URLError)?.code != .cancelled { meldingenFout = (error as? Net.Fout)?.tekst ?? "Geen verbinding met internet." } }
    }

    /// paalvinder://paal/a1/86,5/re, paalvinder://meldingen, paalvinder://hulp of een adres van de site.
    func link(_ u: URL) {
        var d = u.pathComponents.filter { $0 != "/" }
        if u.scheme == "paalvinder" { if let h = u.host(), h != "paal" { d = [h] } } else if u.host() != Paalvinder.site.host() { return }
        guard let eerste = d.first?.lowercased() else { return }
        switch eerste {
        case "nu" where u.scheme == "paalvinder": tab = .nu; open = nil
        case "open": break
        case "meldingen", "nu": tab = .meldingen; open = nil; hulp = false
        case "hulp", "waar-ben-ik": tab = .nu; open = nil; hulp = eerste == "hulp"
        default:
            guard Palen.shared.weg(eerste) != nil else { return }
            var h: Int?, z = 0, l = ""
            for x in d.dropFirst() { switch x.lowercased() { case "re": z = 1; case "li": z = 2
                case let x where x.count == 1 && x.first!.isLetter: l = x
                default: h = Double(x.replacingOccurrences(of: ",", with: ".")).map { Int(($0 * 10).rounded()) } } }
            hulp = false
            if let h, let p = Palen.shared.zoek(eerste, h, zijde: z, letter: l) ?? Palen.shared.dichtst(eerste, h, zijde: z) { open = p }
        }
    }
    #if DEBUG
    func voorbeeld(_ l: [Melding]) { meldingen = l; meldingenOp = .now.addingTimeInterval(9999) }
    #endif
}
