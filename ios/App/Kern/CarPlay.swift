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
import CarPlay
import UIKit

/// CarPlay als rijtaak: de paal waar je rijdt en wat er verderop op jouw weg is. Alles met sjablonen van Apple, geen kaart en geen routes.
/// Apple staat voor dit soort apps hooguit één verversing per 10 seconden toe.
final class CarPlayScene: UIResponder, CPTemplateApplicationSceneDelegate {
    private var baas: CPInterfaceController?
    private var klok: Task<Void, Never>?
    private let paal = CPListTemplate(title: "Waar ben ik", sections: []), straks = CPListTemplate(title: "Op je weg", sections: [])

    func templateApplicationScene(_ s: CPTemplateApplicationScene, didConnect c: CPInterfaceController) {
        baas = c
        paal.tabTitle = "Waar ben ik"; paal.tabImage = UIImage(systemName: "signpost.right.fill")
        straks.tabTitle = "Op je weg"; straks.tabImage = UIImage(systemName: "exclamationmark.triangle.fill")
        straks.emptyViewTitleVariants = ["Geen meldingen"]; straks.emptyViewSubtitleVariants = ["Op je weg is nu geen hinder bekend."]
        c.setRootTemplate(CPTabBarTemplate(templates: [paal, straks]), animated: false, completion: nil)
        Hier.shared.start("auto")
        klok = Task { @MainActor [weak self] in
            var vorige: Hier.Stand?
            while !Task.isCancelled {
                self?.teken()
                // de eerste plek meteen tonen, daarna rustig aan
                let nu = Hier.shared.stand; let wacht: Duration = nu == vorige && nu != .zoekt ? .seconds(10) : .seconds(3); vorige = nu
                try? await Task.sleep(for: wacht)
            }
        }
    }
    func templateApplicationScene(_ s: CPTemplateApplicationScene, didDisconnectInterfaceController c: CPInterfaceController) { klok?.cancel(); klok = nil; baas = nil; Hier.shared.stop("auto") }

    private func regel(_ t: String, _ d: String?, _ i: UIImage? = nil) -> CPListItem { let r = CPListItem(text: t, detailText: d, image: i); r.handler = { _, klaar in klaar() }; return r }
    private func icoon(_ n: String, _ k: UIColor) -> UIImage? { UIImage(systemName: n)?.withTintColor(k, renderingMode: .alwaysOriginal) }

    private func teken() {
        let h = Hier.shared
        guard let p = h.paal else {
            let (t, d): (String, String) = switch h.stand {
            case .geweigerd: ("Locatie staat uit", "Zet locatie aan voor Paalvinder als je stilstaat.")
            case .los: ("Niet bij een genummerde weg", h.verder.map { "Dichtstbijzijnde paal: \($0.paal.bord.naam)" } ?? "")
            default: h.gevraagd ? ("Je plek zoeken", "Even geduld") : ("Nog niet ingesteld", "Open Paalvinder een keer als je stilstaat.")
            }
            paal.updateSections([CPListSection(items: [regel(t, d, icoon("location.slash.fill", .systemGray))])]); straks.updateSections([]); return
        }
        var r = [regel(p.bord.naam, [p.plaats, Palen.shared.richting(p)].filter { !$0.isEmpty }.joined(separator: ", "), BordPlaatje.maak(p.bord))]
        if let v = h.verkeer {
            let d = v.drukte(p), m = v.meting(p.bord)
            r.append(regel(d.tekst, m.map { "Gemiddeld \($0.snelheid) km/u" }, icoon("car.2.fill", UIColor(d.kleur))))
        }
        if let s = Snelheid.nu(p) { r.append(regel("Maximaal \(s) km/u", nil, icoon("speedometer", .label))) }
        r.append(regel("Gemeente \(p.gemeente)", "Beheerder: \(p.beheerder)", icoon("building.2.fill", .label)))
        paal.updateSections([CPListSection(items: r)])
        let l = h.verkeer?.straks(p.bord).prefix(CPListTemplate.maximumItemCount > 12 ? 12 : 6).map { x in
            regel(x.melding.titel, (x.hm == 0 ? "Hier" : "Over \(BordTekst.km(x.hm)) km") + ", \(x.melding.plek.prefix(1).lowercased() + x.melding.plek.dropFirst())", icoon(x.melding.icoon, UIColor(x.melding.kleur)))
        } ?? []
        straks.updateSections(l.isEmpty ? [] : [CPListSection(items: l, header: "\(p.bord.weg) \(Palen.shared.richting(p).lowercased())", sectionIndexTitle: nil)])
    }
}

enum Snelheid {
    /// Overdag is van 6 tot 19 uur.
    static func nu(_ p: Paal, _ d: Date = .now) -> Int? { let u = Calendar.current.component(.hour, from: d); let v = (6..<19).contains(u) || p.nacht == 0 ? p.dag : p.nacht; return v > 0 ? v : nil }
}

/// Klein groen bordje voor in een lijst.
enum BordPlaatje {
    static func maak(_ b: BordTekst) -> UIImage {
        let m = CPListItem.maximumImageSize, z = CGSize(width: max(m.width, 44), height: max(m.height, 44))
        return UIGraphicsImageRenderer(size: z).image { _ in
            let r = CGRect(origin: .zero, size: z); UIColor(Theme.groen).setFill(); UIBezierPath(roundedRect: r, cornerRadius: z.width * 0.18).fill()
            UIColor.white.setStroke(); let p = UIBezierPath(roundedRect: r.insetBy(dx: z.width * 0.06, dy: z.width * 0.06), cornerRadius: z.width * 0.13); p.lineWidth = z.width * 0.035; p.stroke()
            func zet(_ t: String, _ y: CGFloat, _ h: CGFloat) {
                var g = h, f = UIFont(name: "PaalvinderOverpass-Black", size: g) ?? .boldSystemFont(ofSize: g); var s = (t as NSString).size(withAttributes: [.font: f])
                while s.width > z.width * 0.78, g > 6 { g -= 1; f = f.withSize(g); s = (t as NSString).size(withAttributes: [.font: f]) }
                (t as NSString).draw(at: CGPoint(x: (z.width - s.width) / 2, y: y - s.height / 2), withAttributes: [.font: f, .foregroundColor: UIColor.white])
            }
            zet("\(b.weg) \(b.kant)", z.height * 0.36, z.height * 0.26); zet(b.km, z.height * 0.68, z.height * 0.36)
        }
    }
}
