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
import MapKit
import SwiftUI

/// Alles over één paal. Blader per 100 meter en wissel van rijbaan.
struct PaalBlad: View {
    @Environment(Staat.self) private var staat
    @Environment(Hier.self) private var hier
    @Environment(\.dismiss) private var sluit
    @State var paal: Paal
    @State private var verkeer: Verkeer?
    @State private var fout = false
    init(paal: Paal) { _paal = State(initialValue: paal) }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 14) {
                    HStack(spacing: 8) {
                        blader(-1, "chevron.left", "Vorige paal")
                        Bord(bord: paal.bord).frame(maxWidth: 330)
                            .gesture(DragGesture(minimumDistance: 24).onEnded { g in if abs(g.translation.width) > abs(g.translation.height) { ga(Palen.shared.buur(paal, g.translation.width < 0 ? 1 : -1)) } })
                        blader(1, "chevron.right", "Volgende paal")
                    }
                    if let o = Palen.shared.overkant(paal) {
                        Picker("Rijbaan", selection: Binding(get: { paal.bord.zijde }, set: { _ in ga(o) })) { Text("Li, linkerrijbaan").tag(2); Text("Re, rechterrijbaan").tag(1) }.pickerStyle(.segmented).frame(maxWidth: 400)
                    }
                    HStack(spacing: 10) {
                        ShareLink(item: paal.bord.link, message: Text("\(paal.bord.voluit), bij \(paal.plaats)")) { Label("Deel", systemImage: "square.and.arrow.up") }.buttonStyle(GroteKnop())
                        Button { let m = MKMapItem(placemark: .init(coordinate: paal.plek)); m.name = paal.bord.naam; m.openInMaps(launchOptions: [MKLaunchOptionsDirectionsModeKey: MKLaunchOptionsDirectionsModeDriving]) } label: { Label("Route", systemImage: "arrow.triangle.turn.up.right.diamond.fill") }.buttonStyle(GroteKnop(vlak: Theme.accent.opacity(0.16), voor: Theme.accent))
                    }
                    VerkeerKaart(paal: paal, verkeer: verkeer, fout: fout)
                    let l = verkeer?.meldingen.filter { m in let a = min(m.hm, m.tot ?? m.hm), b = max(m.hm, m.tot ?? m.hm); return paal.bord.hm >= a - 5 && paal.bord.hm <= b + 5 && (m.z == 0 || m.z == paal.bord.zijde || paal.bord.zijde == 0) } ?? []
                    if !l.isEmpty { Kaartje { Text("Bij deze paal").font(.kop(20, .title3)); ForEach(l) { Divider(); MeldingRij(m: $0, metWeg: false) } } }
                    Button { staat.tab = .kaart; staat.naar = paal; sluit() } label: {
                        Map(initialPosition: .region(gebied), interactionModes: []) { Marker(paal.bord.km, coordinate: paal.plek).tint(Theme.groen) }.id(paal.id).allowsHitTesting(false).frame(height: 180).clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
                    }.buttonStyle(.plain).accessibilityLabel("Toon op de kaart")
                    Kaartje {
                        InfoRij(naam: "Plaats", waarde: paal.plaats); let r = Palen.shared.richting(paal); if !r.isEmpty { InfoRij(naam: "Rijrichting", waarde: r.replacingOccurrences(of: "Rijrichting ", with: "").replacingOccurrences(of: "Richting ", with: "Naar ")) }
                        InfoRij(naam: "Gemeente", waarde: paal.gemeente); InfoRij(naam: "Wegbeheerder", waarde: paal.beheerder)
                        if paal.dag > 0 { InfoRij(naam: "Maximumsnelheid", waarde: paal.nacht > 0 && paal.nacht != paal.dag ? "\(paal.dag) km/u, van 19 tot 6 uur \(paal.nacht)" : "\(paal.dag) km/u") }
                        InfoRij(naam: "Coördinaten", waarde: String(format: "%.5f, %.5f", paal.lat, paal.lon))
                        if let p = hier.plek { InfoRij(naam: "Afstand", waarde: afstand(Palen.meter(p.latitude, p.longitude, paal.lat, paal.lon))) }
                    }
                    Button {
                        if let i = staat.regels.firstIndex(where: { !$0.traject && $0.weg == paal.bord.weg }) { staat.regels.remove(at: i); Push.shared.gewijzigd() }
                        else { staat.regels.append(Regel(weg: paal.bord.weg)); if Push.shared.aan { Push.shared.gewijzigd() } else { Task { await Push.shared.zetAan() } } }
                    } label: { Label(staat.volgt(paal.bord.weg) ? "Je volgt de \(paal.bord.weg)" : "Meldingen van de \(paal.bord.weg)", systemImage: staat.volgt(paal.bord.weg) ? "bell.badge.fill" : "bell") }.buttonStyle(GroteKnop(vlak: Theme.vlak, voor: Theme.accent)).sensoryFeedback(.success, trigger: staat.regels.count)
                }.padding(16).frame(maxWidth: 620).frame(maxWidth: .infinity)
            }
            .background(Theme.grond.ignoresSafeArea()).navigationTitle(paal.bord.naam).navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) { Button { staat.wissel(paal.bord) } label: { Image(systemName: staat.isBewaard(paal.bord) ? "bookmark.fill" : "bookmark") }.accessibilityLabel(staat.isBewaard(paal.bord) ? "Niet meer bewaren" : "Bewaren").sensoryFeedback(.success, trigger: staat.bewaard.count) }
                ToolbarItem(placement: .confirmationAction) { Button("Sluit") { sluit() } }
            }
            .sensoryFeedback(.selection, trigger: paal.id)
        }
        .task(id: paal.bord.weg) {
            if hier.verkeer?.weg == paal.bord.weg { verkeer = hier.verkeer }
            while !Task.isCancelled {
                do { verkeer = try await Net.verkeer(paal.bord.weg); fout = false } catch { if verkeer == nil { fout = true } }
                try? await Task.sleep(for: .seconds(60))
            }
        }
    }
    private var gebied: MKCoordinateRegion { .init(center: paal.plek, span: .init(latitudeDelta: 0.01, longitudeDelta: 0.01)) }
    private func ga(_ p: Paal?) { if let p { withAnimation(.snappy(duration: 0.25)) { paal = p } } }
    private func blader(_ n: Int, _ i: String, _ t: LocalizedStringKey) -> some View {
        let b = Palen.shared.buur(paal, n)
        return Button { ga(b) } label: { Image(systemName: i).font(.title2.bold()).frame(width: 44, height: 90).contentShape(Rectangle()) }.disabled(b == nil).accessibilityLabel(t)
    }
}
