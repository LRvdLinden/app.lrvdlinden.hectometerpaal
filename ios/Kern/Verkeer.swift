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
import SwiftUI

struct Melding: Codable, Identifiable, Hashable {
    let weg: String, z: Int, l: String, hm: Int, tot: Int?, la: Double, lo: Double
    let plaats, ri, titel, soort, tekst: String
    let van, eind: Double?
    var id: String { "\(weg)|\(z)|\(l)|\(hm)|\(titel)|\(Int(van ?? 0))" }
    var bord: BordTekst { BordTekst(weg: weg, zijde: z, hm: hm, letter: l) }
    var plek: String {
        let paal = [bord.kant, bord.km, l].filter { !$0.isEmpty }.joined(separator: " ")
        return "Bij paal \(paal)" + (tot.map { " tot \(BordTekst.km($0))" } ?? "") + (plaats.isEmpty ? "" : ", \(plaats)")
    }
    var tijd: String? {
        guard let eind, !(soort == "brug" && (van ?? 0) > Date.now.timeIntervalSince1970) else { return nil }
        let d = Date(timeIntervalSince1970: eind), nl = Locale(identifier: "nl_NL")
        return Calendar.current.isDateInToday(d) ? "Tot \(d.formatted(.dateTime.hour().minute().locale(nl)))" : "Tot \(d.formatted(.dateTime.day().month(.wide).locale(nl)))"
    }
    var icoon: String { switch soort { case "ongeval": "exclamationmark.triangle.fill"; case "file": "car.2.fill"; case "dicht": "xmark.octagon.fill"; case "brug": "water.waves"; default: "cone.fill" } }
    var kleur: Color { switch soort { case "ongeval", "file", "dicht": Theme.file; case "brug": Color(vast: 0x1B4F9C); default: Theme.druk } }
}

enum Drukte: Int { case geen, door, druk, file
    var tekst: String { ["Geen meting", "Rijdt door", "Druk", "File"][rawValue] }
    var kleur: Color { [Theme.geen, Theme.door, Theme.druk, Theme.file][rawValue] }
}

/// Wat er op één weg gebeurt: meetlussen, matrixborden en meldingen.
struct Verkeer {
    struct Meting { let hm, snelheid, aantal: Int }
    var weg = "", druk: [String: [Meting]] = [:], borden: [String: [(km: Double, stroken: [String])]] = [:], meldingen: [Melding] = [], op = Date.distantPast

    /// Dichtstbijzijnde meting op dezelfde baan, binnen 800 meter.
    func meting(_ b: BordTekst) -> Meting? {
        druk[b.letter.isEmpty ? String(b.zijde) : b.letter]?.min { abs($0.hm - b.hm) < abs($1.hm - b.hm) }.flatMap { abs($0.hm - b.hm) <= 8 ? $0 : nil }
    }
    /// Afgezet tegen de maximumsnelheid overdag, net als op de site.
    func drukte(_ p: Paal) -> Drukte {
        guard let m = meting(p.bord) else { return .geen }
        let x = Double(min(p.dag == 0 ? 100 : p.dag, 100)) * (p.bord.letter.isEmpty ? 1 : 0.6), v = Double(m.snelheid)
        return v < x * 0.5 ? .file : v < x * 0.78 ? .druk : .door
    }
    /// Het eerstvolgende portaal met een beeld, hooguit een kilometer verder in de rijrichting.
    func matrix(_ b: BordTekst) -> (km: Double, stroken: [String])? {
        let km = Double(b.hm) / 10, voor: Double = b.zijde == 2 ? -1 : 1
        return borden[b.letter.isEmpty ? String(b.zijde) : b.letter]?.filter { let d = ($0.km - km) * voor; return d > -0.1 && d <= 1 && $0.stroken.contains { !$0.isEmpty && $0 != "?" } }
            .min { abs($0.km - km) < abs($1.km - km) }
    }
    /// Meldingen die je nog tegenkomt, dichtstbijzijnde eerst, met de afstand in hectometers.
    func straks(_ b: BordTekst, binnen: Int = 500) -> [(melding: Melding, hm: Int)] {
        meldingen.compactMap { m -> (Melding, Int)? in
            guard m.l.isEmpty, m.z == 0 || b.zijde == 0 || m.z == b.zijde else { return nil }
            let a = (m.hm - b.hm) * (b.zijde == 2 ? -1 : 1), e = ((m.tot ?? m.hm) - b.hm) * (b.zijde == 2 ? -1 : 1)
            if b.zijde == 0 { let d = abs(m.hm - b.hm); return d <= binnen ? (m, d) : nil }
            guard max(a, e) >= 0, min(a, e) <= binnen else { return nil }
            return (m, max(0, min(a, e)))
        }.sorted { $0.1 < $1.1 }.map { (melding: $0.0, hm: $0.1) }
    }
}

enum Net {
    static let sessie: URLSession = { let c = URLSessionConfiguration.ephemeral; c.timeoutIntervalForRequest = 15; c.waitsForConnectivity = false
        c.httpAdditionalHeaders = ["User-Agent": "Paalvinder/\(Paalvinder.versie) (Apple)"]; return URLSession(configuration: c) }()
    struct Fout: LocalizedError { let tekst: String; var errorDescription: String? { tekst } }

    static func haal(_ pad: String, _ q: [URLQueryItem] = []) async throws -> Data {
        let (d, r) = try await sessie.data(from: Paalvinder.site.appending(path: pad).appending(queryItems: q))
        guard (r as? HTTPURLResponse)?.statusCode == 200 else { throw Fout(tekst: "De server geeft nu geen gegevens.") }
        return d
    }
    static func stuur(_ pad: String, _ body: [String: Any]) async throws -> [String: Any] {
        var r = URLRequest(url: Paalvinder.site.appending(path: pad)); r.httpMethod = "POST"; r.setValue("application/json", forHTTPHeaderField: "Content-Type")
        r.httpBody = try JSONSerialization.data(withJSONObject: body)
        let (d, a) = try await sessie.data(for: r); let j = (try? JSONSerialization.jsonObject(with: d)) as? [String: Any] ?? [:]
        guard (a as? HTTPURLResponse)?.statusCode == 200 else { throw Fout(tekst: j["fout"] as? String ?? "De server geeft nu geen antwoord.") }
        return j
    }
    static func meldingen() async throws -> [Melding] { struct U: Decodable { let lijst: [Melding] }; return try JSONDecoder().decode(U.self, from: try await haal("api/meldingen")).lijst }

    static func verkeer(_ weg: String) async throws -> Verkeer { lees(try await haal("api/verkeer", [.init(name: "weg", value: weg)]), weg) }
    static func lees(_ d: Data, _ weg: String) -> Verkeer {
        let j = (try? JSONSerialization.jsonObject(with: d)) as? [String: Any] ?? [:]; var v = Verkeer(weg: weg, op: .now)
        for (k, l) in j["druk"] as? [String: [[Int]]] ?? [:] { v.druk[k] = l.filter { $0.count >= 3 }.map { .init(hm: $0[0], snelheid: $0[1], aantal: $0[2]) } }
        for (k, p) in j["borden"] as? [String: [String: Any]] ?? [:] {
            v.borden[k] = p.compactMap { km, s in
                guard let km = Double(km) else { return nil }
                if let o = s as? [String: String] { return (km, o.sorted { (Int($0.key) ?? 0) < (Int($1.key) ?? 0) }.map(\.value)) }
                return (s as? [String]).map { (km, $0) }
            }
        }
        if let m = j["meldingen"], let x = try? JSONSerialization.data(withJSONObject: m) { v.meldingen = (try? JSONDecoder().decode([Melding].self, from: x)) ?? [] }
        return v
    }
}
