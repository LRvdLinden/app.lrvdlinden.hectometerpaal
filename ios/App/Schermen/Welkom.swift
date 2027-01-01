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
import SwiftUI

/// Vijf schermen uitleg, met dezelfde weg onderaan waar je in doorrijdt.
struct Welkom: View {
    let klaar: () -> Void
    @State private var nr = Self.begin
    @State private var wegen: Set<String> = []
    @State private var bezig = false
    @Environment(\.accessibilityReduceMotion) private var rustig
    private static var begin: Int {
        #if DEBUG
        return Int(Demo.scherm?.replacingOccurrences(of: "welkom", with: "") ?? "") ?? 0
        #else
        return 0
        #endif
    }

    var body: some View {
        VStack(spacing: 0) {
            TabView(selection: $nr) {
                blad("Weet altijd waar je staat", "Langs elke A- en N-weg staat om de 100 meter een groen bordje. Paalvinder laat zien bij welk bordje je bent, ook zonder bereik.") { Bord(bord: BordTekst(weg: "A1", zijde: 1, hm: 865, letter: "")).frame(maxWidth: 300).shadow(color: .black.opacity(0.2), radius: 12, y: 8) }.tag(0)
                blad("Zie wat er verderop is", "Files, ongevallen, matrixborden en dichte rijstroken op de weg waar je rijdt. Op je iPhone en je Apple Watch.") { verkeer }.tag(1)
                blad("Welke wegen rijd je vaak?", "Kies ze hier. Je kunt later ook een vast traject met dagen en tijden instellen.") { keuze }.tag(2)
                blad("Mogen we je een seintje geven?", wegen.isEmpty ? "Je hoort het als er een nieuwe versie of nieuws over Paalvinder is. Volg je later een weg, dan ook bij een ongeval, file of afsluiting." : "Je hoort het bij een ongeval, file of afsluiting op \(gekozen), en als er een nieuwe versie is.") { seintjes }.tag(3)
                blad("Hulp nodig? Lees het voor", "Bij pech of een ongeval staat klaar wat je tegen 112 of Rijkswaterstaat zegt. Je locatie blijft op je toestel.") { hulp }.tag(4)
            }.tabViewStyle(.page(indexDisplayMode: .never))
            weg
            VStack(spacing: 6) {
                Button { verder() } label: { if bezig { ProgressView().tint(.white) } else { Text(knop) } }.buttonStyle(GroteKnop()).disabled(bezig)
                Button(nr >= 3 ? "Nu niet" : "Sla over") { switch nr { case 3: withAnimation { nr = 4 }; case 4: klaar(); default: withAnimation { nr = 3 } } }.disabled(bezig).font(.body.weight(.semibold)).frame(minHeight: 44).foregroundStyle(Theme.accent)
            }.padding(.horizontal, 20).padding(.top, 14).padding(.bottom, 6).frame(maxWidth: 520)
        }
        .background(Theme.grond.ignoresSafeArea()).sensoryFeedback(.selection, trigger: nr).onDisappear { bewaar() }
    }
    private var knop: LocalizedStringKey { nr == 3 ? "Zet meldingen aan" : nr == 4 ? "Gebruik mijn locatie" : "Verder" }
    private var gekozen: String { let l = wegen.sorted { $0.localizedStandardCompare($1) == .orderedAscending }; return l.count > 3 ? "jouw \(l.count) wegen" : l.count > 1 ? "de \(l.dropLast().joined(separator: ", ")) en \(l.last!)" : "de \(l.first ?? "")" }
    private func verder() {
        switch nr {
        case 3:
            bezig = true
            Task { bewaar(); await Push.shared.zetAan(); bezig = false; withAnimation { nr = 4 } }
        case 4: Hier.shared.vraag(); klaar()
        default: withAnimation { nr += 1 }
        }
    }
    /// De gekozen wegen blijven staan, ook als je nu geen meldingen wilt.
    private func bewaar() {
        let s = Staat.shared, n = wegen.sorted { $0.localizedStandardCompare($1) == .orderedAscending }.filter { !s.volgt($0) }.prefix(max(0, 12 - s.regels.count))
        guard !n.isEmpty else { return }
        s.regels += n.map { Regel(weg: $0) }; Push.shared.gewijzigd()   // staan meldingen al aan, dan weet de server het meteen
    }
    private func blad(_ t: LocalizedStringKey, _ o: LocalizedStringKey, @ViewBuilder beeld: () -> some View) -> some View {
        let plaat = beeld()
        return GeometryReader { g in ScrollView { VStack(spacing: 22) {
            Spacer(minLength: 10); plaat.frame(maxWidth: .infinity); Spacer(minLength: 4)
            VStack(spacing: 10) { Text(t).font(.bord(32, .largeTitle)).accessibilityAddTraits(.isHeader); Text(o).font(.body).foregroundStyle(Theme.grijs) }.multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
            Spacer(minLength: 10)
        }.padding(.horizontal, 24).frame(maxWidth: 560).frame(maxWidth: .infinity, minHeight: g.size.height) }.scrollBounceBehavior(.basedOnSize) }
    }
    /// De streepjes op de weg schuiven mee; het gele streepje is waar je bent.
    private var weg: some View {
        ZStack { Theme.asfalt; HStack(spacing: 22) { ForEach(0..<5, id: \.self) { i in RoundedRectangle(cornerRadius: 2).fill(i == nr ? Theme.geel : .white.opacity(0.75)).frame(width: i == nr ? 54 : 34, height: 6) } }.animation(rustig ? nil : .snappy, value: nr) }.frame(height: 40)
            .overlay(alignment: .top) { Rectangle().fill(.white).frame(height: 3) }.accessibilityElement().accessibilityLabel("Scherm \(nr + 1) van 5")
    }
    private var verkeer: some View {
        VStack(spacing: 12) {
            if let p = Palen.shared.zoek("A1", 865, zijde: 1) { Lint(paal: p, verkeer: Self.voorbeeld).clipShape(RoundedRectangle(cornerRadius: 14)) }
            HStack(spacing: 8) { Matrix(code: "r70"); Matrix(code: "r70"); Matrix(code: "pl") }.accessibilityHidden(true)
            Kaartje { MeldingRij(m: .init(weg: "A1", z: 1, l: "", hm: 883, tot: nil, la: 0, lo: 0, plaats: "Apeldoorn", ri: "Richting Duitsland", titel: "Ongeval", soort: "ongeval", tekst: "", van: nil, eind: nil), afstand: 18, metWeg: false) }
        }.accessibilityHidden(true)
    }
    static let voorbeeld: Verkeer = { var v = Verkeer(weg: "A1", op: .now); v.druk["1"] = (850...885).map { .init(hm: $0, snelheid: $0 < 867 ? 103 : $0 < 868 ? 68 : 30, aantal: 0) }; return v }()
    private var keuze: some View {
        LazyVGrid(columns: [.init(.adaptive(minimum: 84), spacing: 10)], spacing: 10) {
            ForEach(["A1", "A2", "A4", "A6", "A7", "A12", "A15", "A16", "A27", "A28", "A50", "A58"], id: \.self) { w in
                let aan = wegen.contains(w)
                Button { if aan { wegen.remove(w) } else { wegen.insert(w) } } label: {
                    Schild(weg: w, maat: 20).frame(maxWidth: .infinity, minHeight: 62).background(aan ? Theme.groen : Theme.vlak, in: RoundedRectangle(cornerRadius: 14)).overlay(alignment: .topTrailing) { if aan { Image(systemName: "checkmark.circle.fill").foregroundStyle(.white).padding(5) } }
                }.buttonStyle(.plain).accessibilityLabel(w).accessibilityAddTraits(aan ? .isSelected : [])
            }
        }.sensoryFeedback(.selection, trigger: wegen)
    }
    /// Zo zien de berichten eruit: een voorbeeld, geen echte melding.
    private var seintjes: some View {
        VStack(spacing: 10) {
            ForEach(wegen.isEmpty ? [("Paalvinder", "Er staat een nieuwe versie klaar")] : [("\(wegen.sorted().first!): ongeval", "Rijstrook dicht, verderop op je weg"), ("Paalvinder", "Er staat een nieuwe versie klaar")], id: \.1) { t, o in
                HStack(spacing: 12) {
                    Image("AppIconDisplay").resizable().scaledToFit().frame(width: 42, height: 42).clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                    VStack(alignment: .leading, spacing: 2) { Text(t).font(.headline); Text(o).font(.subheadline).foregroundStyle(Theme.grijs) }
                    Spacer(minLength: 0)
                }.padding(14).background(Theme.vlak, in: RoundedRectangle(cornerRadius: 20, style: .continuous)).shadow(color: .black.opacity(0.08), radius: 10, y: 4)
            }
            Image(systemName: "bell.badge.fill").font(.system(size: 54)).foregroundStyle(Theme.rood, Theme.accent).padding(.top, 14)
        }.frame(maxWidth: 400).accessibilityHidden(true)
    }
    private var hulp: some View {
        VStack(spacing: 12) {
            Kaartje { Text("Zeg dit aan de telefoon").font(.subheadline.weight(.semibold)).foregroundStyle(Theme.grijs); Text("Ik ben op de A1, rechterrijbaan, hectometerpaal 86,5, richting Duitsland.").font(.kop(21, .title3)).fixedSize(horizontal: false, vertical: true) }
            HStack(spacing: 10) { Label("112", systemImage: "phone.fill").font(.kop(19)).foregroundStyle(.white).frame(maxWidth: .infinity, minHeight: 50).background(Theme.rood, in: RoundedRectangle(cornerRadius: 14)); Text("Rijkswaterstaat").font(.kop(17)).foregroundStyle(.white).frame(maxWidth: .infinity, minHeight: 50).background(Theme.groen, in: RoundedRectangle(cornerRadius: 14)) }
        }.accessibilityHidden(true)
    }
}
