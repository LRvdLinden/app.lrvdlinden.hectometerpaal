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
import Observation
import SwiftUI

/// Je plek en de paal waar je bij bent. Het zoeken gebeurt op het toestel; je plek gaat nergens heen.
@MainActor @Observable
final class Hier: NSObject, @preconcurrency CLLocationManagerDelegate {
    static let shared = Hier()
    enum Stand { case uit, geweigerd, zoekt, weg, los }

    private(set) var stand = Stand.uit
    private(set) var paal: Paal?
    private(set) var meter = 0.0
    private(set) var snelheid = 0.0
    private(set) var nauwkeurig = 0.0
    private(set) var plek: CLLocationCoordinate2D?
    private(set) var op = Date.distantPast
    /// Sta je niet bij een genummerde weg, dan de dichtstbijzijnde paal binnen 20 kilometer.
    private(set) var verder: (paal: Paal, meter: Double)?
    private(set) var verkeer: Verkeer?
    private(set) var verkeerFout = false

    @ObservationIgnored private let m = CLLocationManager()
    @ObservationIgnored private var kijkers: Set<String> = []
    @ObservationIgnored private var koers: Double?
    @ObservationIgnored private var taak: Task<Void, Never>?
    @ObservationIgnored private var demo = false

    override private init() { super.init(); m.delegate = self; m.desiredAccuracy = kCLLocationAccuracyBest; m.distanceFilter = 8
        #if os(iOS)
        m.activityType = .automotiveNavigation; m.pausesLocationUpdatesAutomatically = false
        #endif
    }

    var mag: Bool { [.authorizedWhenInUse, .authorizedAlways].contains(m.authorizationStatus) }
    var gevraagd: Bool { m.authorizationStatus != .notDetermined }
    func vraag() { m.requestWhenInUseAuthorization() }

    /// Telefoon en CarPlay kunnen tegelijk kijken; pas als niemand meer kijkt, gaat de gps uit.
    func start(_ wie: String) {
        guard !demo else { return }
        kijkers.insert(wie)
        guard gevraagd else { return }
        guard mag else { stand = .geweigerd; return }
        if stand == .uit || stand == .geweigerd { stand = .zoekt }
        m.startUpdatingLocation(); volg()
    }
    func stop(_ wie: String) {
        kijkers.remove(wie)
        if kijkers.isEmpty, !demo { m.stopUpdatingLocation(); taak?.cancel(); taak = nil; if Date.now.timeIntervalSince(op) > 120 { stand = .uit } }
    }

    func locationManagerDidChangeAuthorization(_ x: CLLocationManager) { guard !demo else { return }; if let w = kijkers.first { start(w) } else if gevraagd, !mag { stand = .geweigerd } }
    func locationManager(_ x: CLLocationManager, didFailWithError e: Error) { if (e as? CLError)?.code == .denied { stand = .geweigerd } }
    func locationManager(_ x: CLLocationManager, didUpdateLocations l: [CLLocation]) {
        guard let p = l.last, p.horizontalAccuracy >= 0, p.horizontalAccuracy < 400, -p.timestamp.timeIntervalSinceNow < 20 else { return }
        zet(p.coordinate, nauwkeurig: p.horizontalAccuracy, snelheid: max(0, p.speed), koers: p.speed > 3 && p.course >= 0 ? p.course : nil)
    }

    private func zet(_ c: CLLocationCoordinate2D, nauwkeurig n: Double, snelheid s: Double, koers k: Double?) {
        plek = c; nauwkeurig = n; snelheid = s; op = .now
        // stilstaan zegt niets over de richting: dan telt waar je het laatst heen reed, zolang je op dezelfde weg staat
        if let k { koers = k }
        let was = paal
        if let b = Palen.shared.bij(c.latitude, c.longitude, nauwkeurig: n, koers: koers, vorige: paal?.bord) {
            if paal != b.paal { withAnimation(.snappy(duration: 0.35)) { paal = b.paal } }
            meter = b.meter; stand = .weg; verder = nil
            LaatstePaal.bewaard = LaatstePaal(bord: b.paal.bord, plaats: b.paal.plaats, op: .now)
        } else {
            koers = nil; if paal != nil { paal = nil }; stand = .los
            verder = Palen.shared.dichtbij(c.latitude, c.longitude, straal: 20_000).first.map { (Palen.shared.paal($0.i), $0.m) }
        }
        if was?.bord.weg != paal?.bord.weg { verkeer = nil; volg() }
    }

    /// Verkeer van de weg waar je rijdt, elke minuut. Alleen het wegnummer gaat naar de server.
    private func volg() {
        taak?.cancel()
        guard let w = paal?.bord.weg, !kijkers.isEmpty else { taak = nil; return }
        taak = Task { [weak self] in
            while !Task.isCancelled {
                do { let v = try await Net.verkeer(w); guard !Task.isCancelled else { return }; withAnimation { self?.verkeer = v; self?.verkeerFout = false } }
                catch { if Task.isCancelled { return }; self?.verkeerFout = true; if let v = self?.verkeer, -v.op.timeIntervalSinceNow > 600 { self?.verkeer = nil } }
                try? await Task.sleep(for: .seconds(60))
            }
        }
    }

    #if DEBUG
    func voorbeeld(_ b: BordTekst, _ v: Verkeer?) { demo = true; paal = Palen.shared.zoek(b); plek = paal?.plek; meter = 12; nauwkeurig = 5; snelheid = 27; stand = .weg; verkeer = v; op = .now }
    func voorbeeldLos() { demo = true; paal = nil; stand = .los; verkeer = nil; verder = Palen.shared.zoek(BordTekst(weg: "A50", zijde: 2, hm: 2096, letter: "")).map { ($0, 1300) } }
    #endif
}
