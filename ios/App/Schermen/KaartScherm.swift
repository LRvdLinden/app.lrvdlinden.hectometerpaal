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

struct KaartScherm: View {
    @Environment(Staat.self) private var staat
    @Environment(Hier.self) private var hier
    @State private var stand: MapCameraPosition = .region(.init(center: .init(latitude: 52.184, longitude: 6.009), span: .init(latitudeDelta: 0.05, longitudeDelta: 0.05)))
    @State private var palen: [Paal] = []
    @State private var vraag = ""
    @State private var treffers: [Palen.Treffer] = []
    @State private var gebied: MKCoordinateRegion?
    @State private var eerste = true
    @State private var vlak = CGSize(width: 393, height: 852)
    @State private var satelliet = false
    @FocusState private var typt: Bool

    var body: some View {
        Map(position: $stand) {
            UserAnnotation()
            ForEach(palen) { p in
                Annotation(p.bord.naam, coordinate: p.plek, anchor: .center) {
                    Button { staat.open = p } label: { Bordje(b: p.bord, groot: p.id == hier.paal?.id) }.buttonStyle(.plain)
                }.annotationTitles(.hidden)
            }
            if let g = gebied, g.span.latitudeDelta < 1.2 {
                ForEach(staat.meldingen?.filter { abs($0.la - g.center.latitude) < g.span.latitudeDelta && abs($0.lo - g.center.longitude) < g.span.longitudeDelta } ?? []) { m in
                    Annotation(m.titel, coordinate: .init(latitude: m.la, longitude: m.lo), anchor: .bottom) {
                        Button { staat.open = Palen.shared.zoek(m.bord) } label: { Image(systemName: m.icoon).font(.subheadline.bold()).foregroundStyle(.white).padding(8).background(m.kleur, in: Circle()).overlay(Circle().strokeBorder(.white, lineWidth: 2)) }.buttonStyle(.plain).offset(y: -12).accessibilityLabel("\(m.titel), \(m.weg), \(m.plek)")
                    }.annotationTitles(.hidden)
                }
            }
        }
        .mapStyle(satelliet ? .hybrid(elevation: .flat, showsTraffic: true) : .standard(elevation: .flat, pointsOfInterest: .excludingAll, showsTraffic: true))
        .mapControls { MapCompass(); MapScaleView() }
        .onGeometryChange(for: CGSize.self) { $0.size } action: { vlak = $0 }
        .onMapCameraChange(frequency: .onEnd) { c in gebied = c.region; vers(c.region) }
        .safeAreaInset(edge: .top, spacing: 0) { zoekbalk }
        .overlay(alignment: .bottomTrailing) {
            VStack(spacing: 10) {
                knop("Satellietbeeld", satelliet ? "map" : "globe.europe.africa.fill") { satelliet.toggle() }
                knop("Mijn plek", "location.fill") { if hier.mag { withAnimation { stand = .userLocation(fallback: .automatic) } } else { hier.vraag(); hier.start("app") } }
            }.padding(.trailing, 14).padding(.bottom, 26)
        }
        .overlay(alignment: .bottomLeading) { if let g = gebied, g.span.latitudeDelta > 0.5 { Text("Zoom in om palen te zien").font(.subheadline.weight(.semibold)).padding(.horizontal, 14).padding(.vertical, 9).glas(Capsule()).padding(14).padding(.bottom, 14) } }
        .task { if eerste { eerste = false; if let p = hier.plek { ga(p, 0.02) } }; await staat.laadMeldingen() }
        .onChange(of: staat.naar) { if let p = staat.naar { ga(p.plek, 0.012); staat.naar = nil } }
        .onChange(of: vraag) { treffers = Palen.shared.zoek(vraag) }
    }

    private func knop(_ t: LocalizedStringKey, _ i: String, _ f: @escaping () -> Void) -> some View { Button(action: f) { Image(systemName: i).font(.title3).frame(width: 48, height: 48).contentShape(Circle()).glas(Circle(), tikbaar: true) }.accessibilityLabel(t) }
    private func vers(_ r: MKCoordinateRegion) {
        guard r.span.latitudeDelta < 0.5 else { palen = []; return }
        let alle = Palen.shared.inVak(r.center.latitude - r.span.latitudeDelta / 2, r.center.longitude - r.span.longitudeDelta / 2, r.center.latitude + r.span.latitudeDelta / 2, r.center.longitude + r.span.longitudeDelta / 2, max: 500)
        palen = dun(alle, r)
    }
    /// Bordjes mogen elkaar niet raken. Jouw paal gaat voor, dan hele kilometers, dan de hoofdbaan. Zoom je in, dan komen de andere erbij.
    private func dun(_ l: [Paal], _ r: MKCoordinateRegion) -> [Paal] {
        func rang(_ p: Paal) -> Int { p.id == hier.paal?.id ? 0 : (p.bord.letter.isEmpty ? 0 : 4) + (p.bord.hm % 10 == 0 ? 1 : p.bord.hm % 5 == 0 ? 2 : 3) }
        var vak: [SIMD2<Int>: [CGPoint]] = [:], uit: [Paal] = []
        for p in l.sorted(by: { (rang($0), $0.id) < (rang($1), $1.id) }) {
            let x = (p.plek.longitude - r.center.longitude) / r.span.longitudeDelta * vlak.width, y = (r.center.latitude - p.plek.latitude) / r.span.latitudeDelta * vlak.height
            let c = SIMD2(Int((x / 58).rounded(.down)), Int((y / 28).rounded(.down)))
            let raakt = (-1...1).contains { i in (-1...1).contains { j in (vak[SIMD2(c.x + i, c.y + j)] ?? []).contains { abs($0.x - x) < 58 && abs($0.y - y) < 28 } } }
            if !raakt { vak[c, default: []].append(CGPoint(x: x, y: y)); uit.append(p); if uit.count == 60 { break } }
        }
        return uit
    }
    private func ga(_ c: CLLocationCoordinate2D, _ s: Double) { withAnimation { stand = .region(.init(center: c, span: .init(latitudeDelta: s, longitudeDelta: s))) } }

    private var zoekbalk: some View {
        VStack(spacing: 0) {
            HStack(spacing: 10) {
                Image(systemName: "magnifyingglass").foregroundStyle(Theme.grijs)
                TextField("A1 86,5 of Apeldoorn", text: $vraag, prompt: Text("A1 86,5 of Apeldoorn").foregroundStyle(Theme.grijs)).focused($typt).submitLabel(.search).autocorrectionDisabled().textInputAutocapitalization(.characters)
                    .onSubmit { if let t = treffers.first { kies(t) } }
                if !vraag.isEmpty { Button { vraag = "" } label: { Image(systemName: "xmark.circle.fill").foregroundStyle(Theme.grijs) }.accessibilityLabel("Wis") }
            }.padding(.horizontal, 14).frame(minHeight: 52)
            if typt || !vraag.isEmpty {
                if !vraag.isEmpty, treffers.isEmpty { Divider(); Text("Niets gevonden. Typ een weg en paal, zoals A1 86,5, of een plaats.").font(.subheadline).foregroundStyle(Theme.grijs).padding(14).frame(maxWidth: .infinity, alignment: .leading) }
                else if !treffers.isEmpty { Divider(); ScrollView { LazyVStack(spacing: 0) { ForEach(treffers) { t in Button { kies(t) } label: { rij(t) }.buttonStyle(.plain); Divider().padding(.leading, 14) } } }.frame(maxHeight: 330).fixedSize(horizontal: false, vertical: treffers.count < 5) }
                else if !staat.bewaard.isEmpty { Divider(); ForEach(staat.bewaard.prefix(4), id: \.self) { b in if let p = Palen.shared.zoek(b) { Button { kies(.paal(p)) } label: { rij(.paal(p), bewaard: true) }.buttonStyle(.plain); Divider().padding(.leading, 14) } } }
            }
        }
        .glas(RoundedRectangle(cornerRadius: 24, style: .continuous))
        .padding(.horizontal, 14).padding(.top, 8).frame(maxWidth: 560).frame(maxWidth: .infinity)
    }
    private func rij(_ t: Palen.Treffer, bewaard: Bool = false) -> some View {
        HStack(spacing: 12) {
            switch t {
            case .paal(let p): Schild(weg: p.bord.weg, maat: 15); VStack(alignment: .leading) { Text([p.bord.kant, p.bord.km, p.bord.letter].filter { !$0.isEmpty }.joined(separator: " ")).font(.headline); Text(p.plaats).font(.subheadline).foregroundStyle(Theme.grijs) }
            case .weg(let w): Schild(weg: w.naam, maat: 15); VStack(alignment: .leading) { Text(w.richting.map { "\($0[0]) tot \($0[1])" } ?? w.gebied).font(.headline); Text("\(w.aantal.formatted(.number.locale(Locale(identifier: "nl_NL")))) palen").font(.subheadline).foregroundStyle(Theme.grijs) }
            case .plaats(let n, let p): Schild(weg: p.bord.weg, maat: 15); VStack(alignment: .leading) { Text(n).font(.headline); Text("Bij paal \(p.bord.km)").font(.subheadline).foregroundStyle(Theme.grijs) }
            }
            Spacer(minLength: 0); if bewaard { Image(systemName: "bookmark.fill").foregroundStyle(Theme.accent) }
        }.padding(.horizontal, 14).padding(.vertical, 10).contentShape(Rectangle())
    }
    private func kies(_ t: Palen.Treffer) {
        typt = false; vraag = ""
        switch t {
        case .paal(let p): ga(p.plek, 0.012); staat.open = p
        case .plaats(_, let p): ga(p.plek, 0.03)
        case .weg(let w): if let p = Palen.shared.paal(w.begin + w.aantal / 2) as Paal? { ga(p.plek, 0.06); staat.open = p }
        }
    }
}

/// Klein bordje op de kaart.
struct Bordje: View {
    let b: BordTekst
    var groot = false
    var body: some View {
        Text(b.km + (b.letter.isEmpty ? "" : " \(b.letter)")).font(.bordVast(groot ? 17 : 12)).foregroundStyle(.white).padding(.horizontal, 5).padding(.top, 4).padding(.bottom, 1)
            .background(Theme.groen, in: RoundedRectangle(cornerRadius: 5)).overlay(RoundedRectangle(cornerRadius: 5).strokeBorder(.white, lineWidth: groot ? 2 : 1)).padding(6).contentShape(Rectangle())
    }
}
