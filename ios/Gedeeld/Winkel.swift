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
import Foundation

enum Paalvinder {
    static let bundel = "app.lrvdlinden.hectometerpaal", groep = "group.app.lrvdlinden.hectometerpaal"
    static let site = URL(string: "https://hectometerpaal.lrvdlinden.app")!
    static var versie: String { Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "1.0.0" }
    static var build: Int { Int(Bundle.main.infoDictionary?["CFBundleVersion"] as? String ?? "") ?? 1 }
}

/// Opslag op het toestel, gedeeld met de widgets.
enum Winkel {
    static let d = UserDefaults(suiteName: Paalvinder.groep) ?? .standard
    static func lees<T: Decodable>(_ k: String, _ t: T.Type = T.self) -> T? { d.data(forKey: k).flatMap { try? JSONDecoder().decode(T.self, from: $0) } }
    static func zet<T: Encodable>(_ k: String, _ v: T?) { if let v, let x = try? JSONEncoder().encode(v) { d.set(x, forKey: k) } else { d.removeObject(forKey: k) } }
}

/// Alles wat op een bord staat, los van het palenbestand, zodat ook de widgets het kunnen tonen en bewaren.
struct BordTekst: Codable, Hashable {
    var weg: String, zijde: Int, hm: Int, letter: String
    var km: String { Self.km(hm) }
    var kant: String { ["", "Re", "Li"][zijde] }
    var naam: String { [weg, kant, km, letter].filter { !$0.isEmpty }.joined(separator: " ") }
    /// Zelfde adres als op de site: a1/86,5/re/b
    var pad: String { [weg.lowercased(), km, kant.lowercased(), letter].filter { !$0.isEmpty }.joined(separator: "/") }
    var link: URL { Paalvinder.site.appending(path: pad) }
    var appLink: URL { URL(string: "paalvinder://paal/\(pad.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? "")")! }
    /// Voluit, voor de meldkamer en voor wie het laat voorlezen.
    var voluit: String {
        let baan = ["", ", rechterrijbaan", ", linkerrijbaan"][zijde]
        return "\(weg)\(baan), hectometerpaal \(km)" + (letter.isEmpty ? "" : ", letter \(letter)")
    }
    static func km(_ hm: Int) -> String { "\(hm / 10),\(hm % 10)" }
}

struct LaatstePaal: Codable, Hashable {
    var bord: BordTekst, plaats: String, op: Date
    static var bewaard: LaatstePaal? { get { Winkel.lees("laatste") } set { Winkel.zet("laatste", newValue) } }
}
