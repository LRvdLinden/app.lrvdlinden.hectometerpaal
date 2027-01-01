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
import AppIntents
import CoreLocation

struct WaarBenIk: AppIntent {
    static let title: LocalizedStringResource = "Bij welke paal ben ik?"
    static let description = IntentDescription("Zegt bij welke hectometerpaal je bent.")
    static let openAppWhenRun = true
    @MainActor func perform() async throws -> some IntentResult & ProvidesDialog {
        let h = Hier.shared; Staat.shared.tab = .nu; h.start("siri"); defer { h.stop("siri") }
        for _ in 0..<20 { if h.stand == .weg || h.stand == .los || h.stand == .geweigerd, -h.op.timeIntervalSinceNow < 30 || h.stand == .geweigerd { break }; try? await Task.sleep(for: .milliseconds(400)) }
        guard let p = h.paal else {
            if h.stand == .geweigerd { return .result(dialog: "Paalvinder mag je locatie niet gebruiken.") }
            return .result(dialog: "\(h.verder.map { "Je bent niet bij een genummerde weg. De dichtstbijzijnde paal is \($0.paal.bord.voluit)." } ?? "Ik kan je plek nog niet vinden.")")
        }
        return .result(dialog: "Je bent op de \(p.bord.voluit), bij \(p.plaats).")
    }
}
struct MeldingenTonen: AppIntent {
    static let title: LocalizedStringResource = "Toon verkeersmeldingen"
    static let openAppWhenRun = true
    @MainActor func perform() async throws -> some IntentResult { Staat.shared.tab = .meldingen; return .result() }
}
struct Opdrachten: AppShortcutsProvider {
    static var appShortcuts: [AppShortcut] {
        AppShortcut(intent: WaarBenIk(), phrases: ["Bij welke paal ben ik in \(.applicationName)", "Waar ben ik met \(.applicationName)", "Vraag \(.applicationName) waar ik ben"], shortTitle: "Waar ben ik", systemImageName: "signpost.right")
        AppShortcut(intent: MeldingenTonen(), phrases: ["Toon meldingen in \(.applicationName)"], shortTitle: "Meldingen", systemImageName: "bell")
    }
}
