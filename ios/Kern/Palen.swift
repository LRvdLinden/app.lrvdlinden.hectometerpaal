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
import CoreLocation
import Foundation

struct Paal: Identifiable, Hashable {
    let id: Int
    let bord: BordTekst
    let lat, lon: Double
    let plaats, gemeente, beheerder: String
    /// Maximumsnelheid overdag en in de avond en nacht; 0 is niet bekend.
    let dag, nacht: Int
    var plek: CLLocationCoordinate2D { .init(latitude: lat, longitude: lon) }
}

/// Alle hectometerpalen van Nederland, in de app zelf. Zo werkt "waar ben ik" ook zonder bereik en gaat je plek nergens heen.
final class Palen: @unchecked Sendable {
    struct Weg: Identifiable, Hashable { let naam, gebied: String, begin, aantal: Int, richting: [String]?, lussen: Bool; var id: String { naam } }
    static let shared = Palen()

    let datum: String
    let wegen: [Weg]
    private let plaatsen, gemeenten, beheerders: [String]
    private let lat, lon: [Int32], hm, pl, gm: [UInt16], kant, bh, dag, nacht: [UInt8]
    private let opNaam: [String: Int]

    private struct Kop: Decodable {
        struct W: Decodable {
            let weg: Weg
            init(from d: Decoder) throws {
                var c = try d.unkeyedContainer()
                let naam = try c.decode(String.self), gebied = try c.decode(String.self), begin = try c.decode(Int.self), aantal = try c.decode(Int.self)
                let ri = try c.decodeIfPresent([String].self)
                weg = Weg(naam: naam, gebied: gebied, begin: begin, aantal: aantal, richting: ri, lussen: try c.decode(Int.self) == 1)
            }
        }
        let datum: String, n: Int, wegen: [W], plaatsen, gemeenten, beheerders: [String]
    }

    private init() {
        guard let u = Bundle.main.url(forResource: "palen", withExtension: "bin"), let d = try? Data(contentsOf: u, options: .mappedIfSafe), d.prefix(4) == Data("HMP1".utf8) else { fatalError("palen.bin ontbreekt") }
        let lengte = Int(d.withUnsafeBytes { $0.loadUnaligned(fromByteOffset: 4, as: UInt32.self) })
        guard let k = try? JSONDecoder().decode(Kop.self, from: d.subdata(in: 8..<(8 + lengte))) else { fatalError("palen.bin is niet leesbaar") }
        var op = 8 + lengte
        func kolom<T>(_ t: T.Type) -> [T] {
            defer { op += k.n * MemoryLayout<T>.size }
            return d.withUnsafeBytes { p in [T](unsafeUninitializedCapacity: k.n) { b, n in UnsafeMutableRawBufferPointer(b).copyBytes(from: p[op..<(op + k.n * MemoryLayout<T>.size)]); n = k.n } }
        }
        lat = kolom(Int32.self); lon = kolom(Int32.self); hm = kolom(UInt16.self); pl = kolom(UInt16.self); gm = kolom(UInt16.self)
        kant = kolom(UInt8.self); bh = kolom(UInt8.self); dag = kolom(UInt8.self); nacht = kolom(UInt8.self)
        datum = k.datum; wegen = k.wegen.map(\.weg); plaatsen = k.plaatsen; gemeenten = k.gemeenten; beheerders = k.beheerders
        opNaam = Dictionary(uniqueKeysWithValues: wegen.enumerated().map { ($1.naam, $0) })
    }

    var aantal: Int { lat.count }
    func weg(_ naam: String) -> Weg? { opNaam[naam.uppercased()].map { wegen[$0] } }
    private func weg(van i: Int) -> Weg {
        var a = 0, b = wegen.count - 1
        while a < b { let m = (a + b + 1) / 2; if wegen[m].begin <= i { a = m } else { b = m - 1 } }
        return wegen[a]
    }
    func paal(_ i: Int) -> Paal {
        let k = Int(kant[i]), l = k / 3
        return Paal(id: i, bord: BordTekst(weg: weg(van: i).naam, zijde: k % 3, hm: Int(hm[i]), letter: l == 0 ? "" : String(UnicodeScalar(UInt8(96 + l)))),
                    lat: Double(lat[i]) / 1e5, lon: Double(lon[i]) / 1e5, plaats: plaatsen[Int(pl[i])], gemeente: gemeenten[Int(gm[i])], beheerder: beheerders[Int(bh[i])], dag: Int(dag[i]), nacht: Int(nacht[i]))
    }
    /// Precies deze paal, of anders dezelfde hectometer op een andere baan.
    func zoek(_ weg: String, _ h: Int, zijde: Int = 0, letter: String = "") -> Paal? {
        guard let w = self.weg(weg) else { return nil }
        let k = UInt8(zijde + 3 * (letter.unicodeScalars.first.map { Int($0.value) - 96 } ?? 0)); var los: Int?
        for i in w.begin..<(w.begin + w.aantal) where Int(hm[i]) == h {
            if kant[i] == k { return paal(i) }
            if los == nil || (kant[i] < 3 && kant[los!] >= 3) { los = i }
        }
        return los.map(paal)
    }
    func zoek(_ b: BordTekst) -> Paal? { zoek(b.weg, b.hm, zijde: b.zijde, letter: b.letter) }
    /// De paal het dichtst bij een ingetikt getal, als precies die paal er niet staat.
    func dichtst(_ weg: String, _ h: Int, zijde: Int) -> Paal? {
        guard let w = self.weg(weg) else { return nil }
        let r = w.begin..<(w.begin + w.aantal)
        return r.min { x, y in
            func s(_ i: Int) -> Int { abs(Int(hm[i]) - h) * 100 + (kant[i] >= 3 ? 50 : 0) + (zijde > 0 && Int(kant[i]) != zijde ? 10 : 0) }
            return s(x) < s(y)
        }.map(paal)
    }
    /// De volgende (+1) of vorige (-1) paal op dezelfde baan.
    func buur(_ p: Paal, _ stap: Int) -> Paal? {
        let i = p.id + stap, w = weg(van: p.id)
        return i >= w.begin && i < w.begin + w.aantal && kant[i] == kant[p.id] ? paal(i) : nil
    }
    func overkant(_ p: Paal) -> Paal? {
        guard p.bord.zijde > 0, p.bord.letter.isEmpty, let q = dichtst(p.bord.weg, p.bord.hm, zijde: 3 - p.bord.zijde), q.bord.zijde == 3 - p.bord.zijde else { return nil }
        return q
    }
    /// Palen op dezelfde baan, voor het lint: hectometer en of er een paal staat.
    func rond(_ p: Paal, _ n: Int) -> [Paal] { (-n...n).compactMap { $0 == 0 ? p : buur(p, $0) } }

    static func meter(_ a: Double, _ b: Double, _ c: Double, _ d: Double) -> Double { hypot((a - c) * 111_250, (b - d) * 111_320 * cos(a * .pi / 180)) }

    /// Richting waarin je rijdt, uit de palen ervoor en erna. Op de linkerrijbaan lopen de kilometers terug.
    func koers(_ i: Int) -> Double? {
        let w = weg(van: i); var a = i, b = i
        while a - 1 >= w.begin, kant[a - 1] == kant[i], hm[i] - hm[a - 1] <= 4 { a -= 1 }
        while b + 1 < w.begin + w.aantal, kant[b + 1] == kant[i], hm[b + 1] - hm[i] <= 4 { b += 1 }
        guard a != b else { return nil }
        let g = atan2(Double(lon[b] - lon[a]) * 0.61, Double(lat[b] - lat[a])) * 180 / .pi
        return (g + (kant[i] % 3 == 2 ? 180 : 0) + 360).truncatingRemainder(dividingBy: 360)
    }
    func richting(_ p: Paal) -> String {
        if p.bord.letter.isEmpty, p.bord.zijde > 0, let r = weg(van: p.id).richting { return "Richting \(r[p.bord.zijde == 1 ? 1 : 0])" }
        guard p.bord.zijde > 0, let k = koers(p.id) else { return "" }
        return "Rijrichting " + ["noord", "noordoost", "oost", "zuidoost", "zuid", "zuidwest", "west", "noordwest"][Int((k / 45).rounded()) % 8]
    }

    /// Dichtstbijzijnde palen met hun afstand in meters.
    func dichtbij(_ la: Double, _ lo: Double, straal: Double) -> [(i: Int, m: Double)] {
        let dLat = Int32(straal / 111_250 * 1e5) + 1, dLon = Int32(straal / (111_320 * cos(la * .pi / 180)) * 1e5) + 1
        let a = Int32((la * 1e5).rounded()), b = Int32((lo * 1e5).rounded()); var uit: [(Int, Double)] = []
        lat.withUnsafeBufferPointer { y in lon.withUnsafeBufferPointer { x in
            for i in 0..<y.count where abs(y[i] - a) <= dLat && abs(x[i] - b) <= dLon {
                let m = Self.meter(la, lo, Double(y[i]) / 1e5, Double(x[i]) / 1e5); if m <= straal { uit.append((i, m)) }
            }
        } }
        return uit.sorted { $0.1 < $1.1 }
    }

    /// De paal waar je bij bent. Naast de afstand tellen je rijrichting en de weg waar je al op reed, zodat het bord niet verspringt bij een viaduct of parallelbaan.
    func bij(_ la: Double, _ lo: Double, nauwkeurig: Double = 10, koers k: Double? = nil, vorige: BordTekst? = nil) -> (paal: Paal, meter: Double)? {
        let max = min(Swift.max(120, 60 + nauwkeurig * 1.5), 300); var beste: (i: Int, m: Double, s: Double)?
        for (i, m) in dichtbij(la, lo, straal: max) {
            var s = m; let z = kant[i] % 3, l = kant[i] / 3
            if let k, z > 0 || l > 0, let q = koers(i) {
                let d = abs((k - q + 540).truncatingRemainder(dividingBy: 360) - 180)
                // zonder zijde kun je beide kanten op rijden
                let schuin = z == 0 ? Swift.min(d, 180 - d) : d
                if schuin > 50 { s += schuin > 120 ? 80 : 45 }
            }
            if l > 0 { s += 12 }
            if let v = vorige { if wegen[opNaam[v.weg] ?? 0].begin != weg(van: i).begin { s += 30 } else if Int(z) != v.zijde || (l > 0) != !v.letter.isEmpty { s += 8 } }
            if beste == nil || s < beste!.s { beste = (i, m, s) }
        }
        return beste.map { (paal($0.i), $0.m) }
    }

    /// Palen in een stuk kaart. Bij uitzoomen alleen de hele kilometers, en dan alleen van de hoofdbanen.
    func inVak(_ zuid: Double, _ west: Double, _ noord: Double, _ oost: Double, max: Int = 90) -> [Paal] {
        let a = Int32(zuid * 1e5), b = Int32(noord * 1e5), c = Int32(west * 1e5), d = Int32(oost * 1e5); var r: [Int] = []
        for i in 0..<lat.count where lat[i] >= a && lat[i] <= b && lon[i] >= c && lon[i] <= d { r.append(i) }
        for stap in [1, 2, 5, 10, 50, 100] {
            let s = r.filter { Int(hm[$0]) % stap == 0 && (stap == 1 || kant[$0] < 3) && (stap < 5 || kant[$0] != 2) }
            if s.count <= max { return s.map(paal) }
        }
        return []
    }

    // MARK: zoeken

    enum Treffer: Identifiable, Hashable {
        case paal(Paal), weg(Weg), plaats(String, Paal)
        var id: String { switch self { case .paal(let p): "p\(p.id)"; case .weg(let w): "w\(w.naam)"; case .plaats(let n, let p): "l\(n)\(p.bord.weg)" } }
    }
    /// "A1 86,5", "a50 re 203.1 b", "N345" of "Apeldoorn".
    func zoek(_ vraag: String) -> [Treffer] {
        let q = vraag.trimmingCharacters(in: .whitespaces).lowercased()
        guard !q.isEmpty else { return [] }
        if let m = q.wholeMatch(of: #/([a-z]{1,2})\s?(\d{1,4}[a-z]?)(?:[\s,]+(re|li)\b)?(?:[\s,]+(?:hmp?|paal)?\s*(\d{1,3})(?:[.,](\d))?)?(?:\s*(re|li)\b)?(?:\s*([a-z]))?/#) {
            let naam = (String(m.1) + String(m.2)).uppercased()
            if let w = weg(naam), let km = m.4.flatMap({ Int($0) }) {
                let z = ["re": 1, "li": 2][String(m.3 ?? m.6 ?? "")] ?? 0, h = km * 10 + (m.5.flatMap { Int($0) } ?? 0)
                let p = zoek(naam, h, zijde: z == 0 ? 1 : z, letter: m.7.map(String.init) ?? "") ?? dichtst(naam, h, zijde: z)
                return (p.map { q in [Treffer.paal(q)] + (z == 0 ? overkant(q).map { [Treffer.paal($0)] } ?? [] : []) } ?? []) + [.weg(w)]
            }
            let begint = wegen.filter { $0.naam.hasPrefix(naam) }.sorted { ($0.naam.count, $0.naam) < ($1.naam.count, $1.naam) }.prefix(8)
            if !begint.isEmpty { return begint.map { .weg($0) } }
        }
        guard q.count >= 2 else { return [] }
        func plat(_ s: String) -> String { s.folding(options: [.diacriticInsensitive, .caseInsensitive], locale: nil).replacingOccurrences(of: "'s-", with: "").replacingOccurrences(of: "-", with: " ") }
        let z = plat(q), raak = Set(plaatsen.indices.filter { plat(plaatsen[$0]).hasPrefix(z) }.sorted { plaatsen[$0].count < plaatsen[$1].count }.prefix(5).map { UInt16($0) })
        guard !raak.isEmpty else { return [] }
        // per plaats en weg de middelste paal
        var per: [UInt32: [Int]] = [:]
        for i in pl.indices where raak.contains(pl[i]) && kant[i] < 3 { per[UInt32(pl[i]) << 16 | UInt32(opNaam[weg(van: i).naam]!), default: []].append(i) }
        return per.sorted { (plaatsen[Int($0.key >> 16)].count, $0.key & 0xFFFF) < (plaatsen[Int($1.key >> 16)].count, $1.key & 0xFFFF) }.prefix(14).map { k, v in .plaats(plaatsen[Int(k >> 16)], paal(v[v.count / 2])) }
    }
}
