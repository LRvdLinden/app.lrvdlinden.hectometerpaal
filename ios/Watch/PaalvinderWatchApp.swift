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
import WidgetKit

@main
struct PaalvinderWatchApp: App {
    @Environment(\.scenePhase) private var fase
    var body: some Scene {
        WindowGroup { WatchHoofd().environment(Hier.shared).environment(\.locale, Locale(identifier: "nl_NL")).tint(Theme.accent) }
            .onChange(of: fase) { _, f in
                if f == .active { Hier.shared.start("watch") } else if f == .background { Hier.shared.stop("watch"); WidgetCenter.shared.reloadAllTimelines() }
            }
    }
}

struct WatchHoofd: View {
    @Environment(Hier.self) private var hier
    @State private var blad = 0
    @State private var splash = true
    var body: some View {
        ZStack {
            TabView(selection: $blad) { NuBlad().tag(0); StraksBlad().tag(1); HulpBlad().tag(2) }.tabViewStyle(.verticalPage)
            if splash { ZStack { Theme.groen; Bord(bord: BordTekst(weg: "A1", zijde: 1, hm: 865, letter: "")).padding(.horizontal, 10) }.ignoresSafeArea().transition(.opacity).accessibilityHidden(true) }
        }
        .task {
            #if DEBUG
            if let s = UserDefaults.standard.string(forKey: "scherm") { var v = Verkeer(weg: "A1", op: .now); v.druk["1"] = [.init(hm: 866, snelheid: 104, aantal: 2460)]
                v.meldingen = [.init(weg: "A1", z: 1, l: "", hm: 878, tot: 892, la: 0, lo: 0, plaats: "Apeldoorn", ri: "Richting Duitsland", titel: "File van 1,4 km", soort: "file", tekst: "", van: 1, eind: nil), .init(weg: "A1", z: 1, l: "", hm: 883, tot: nil, la: 0, lo: 0, plaats: "Apeldoorn", ri: "Richting Duitsland", titel: "Ongeval", soort: "ongeval", tekst: "", van: 1, eind: nil)]
                hier.voorbeeld(.init(weg: "A1", zijde: 1, hm: 865, letter: ""), v); blad = ["straks": 1, "hulp": 2][s] ?? 0; if s == "los" { hier.voorbeeldLos() } }
            #endif
            try? await Task.sleep(for: .milliseconds(900)); withAnimation { splash = false }
        }
        .sensoryFeedback(.success, trigger: hier.paal?.bord.weg)
    }
}

private struct NuBlad: View {
    @Environment(Hier.self) private var hier
    var body: some View {
        if let p = hier.paal {
            ScrollView { VStack(spacing: 6) {
                Bord(bord: p.bord)
                Text(p.plaats).font(.headline).lineLimit(1).minimumScaleFactor(0.7)
                if let v = hier.verkeer { let d = v.drukte(p); HStack(spacing: 6) { Circle().fill(d.kleur).frame(width: 11, height: 11); Text(d.tekst); if let m = v.meting(p.bord) { Text("\(m.snelheid) km/u").foregroundStyle(.secondary) } }.font(.subheadline) }
                let r = Palen.shared.richting(p); if !r.isEmpty { Text(r).font(.footnote).foregroundStyle(.secondary).multilineTextAlignment(.center) }
            }.padding(.horizontal, 4) }
        } else {
            VStack(spacing: 8) {
                switch hier.stand {
                case .geweigerd: Text("Locatie staat uit").font(.headline); Text("Zet hem aan bij Instellingen, Privacy.").font(.footnote)
                case .los: Text("Niet bij een genummerde weg").font(.headline); if let v = hier.verder { Text("\(v.paal.bord.naam)\nop \(v.meter < 950 ? "\(Int(v.meter / 10) * 10) m" : "\((v.meter / 1000).formatted(.number.precision(.fractionLength(1)))) km")").font(.footnote) }
                case .uit where !hier.gevraagd: Text("Waar ben je?").font(.headline); Text("Je plek blijft op je Watch.").font(.footnote); Button("Toestaan") { hier.vraag() }
                default: ProgressView(); Text("Je plek zoeken").font(.headline)
                }
            }.multilineTextAlignment(.center).padding()
        }
    }
}
private struct StraksBlad: View {
    @Environment(Hier.self) private var hier
    var body: some View {
        let l = hier.paal.flatMap { p in hier.verkeer?.straks(p.bord) } ?? []
        if l.isEmpty { VStack(spacing: 6) { Image(systemName: hier.verkeer == nil ? "wifi.slash" : "checkmark.circle.fill").font(.title2).foregroundStyle(hier.verkeer == nil ? Color.secondary : Theme.accent); Text(hier.verkeer == nil ? "Geen verkeersinformatie" : "Geen hinder bekend op je weg").font(.headline).multilineTextAlignment(.center) }.padding() }
        else { List(l.prefix(8), id: \.melding.id) { x in
            VStack(alignment: .leading, spacing: 2) { HStack { Image(systemName: x.melding.icoon).foregroundStyle(x.melding.kleur); Text(x.hm == 0 ? "Hier" : "Over \(BordTekst.km(x.hm)) km").font(.footnote).foregroundStyle(.secondary) }; Text(x.melding.titel).font(.headline); Text(x.melding.plek).font(.footnote).foregroundStyle(.secondary) }.accessibilityElement(children: .combine)
        } }
    }
}
private struct HulpBlad: View {
    @Environment(Hier.self) private var hier
    var body: some View {
        ScrollView { VStack(alignment: .leading, spacing: 10) {
            if let p = hier.paal { Text("Zeg dit").font(.footnote).foregroundStyle(.secondary); Text("Ik ben op de \(p.bord.voluit). Dat is bij \(p.plaats).").font(.headline) }
            Link(destination: URL(string: "tel:112")!) { Text("Bel 112").font(.headline).frame(maxWidth: .infinity, minHeight: 44) }.buttonStyle(.plain).background(Theme.rood, in: RoundedRectangle(cornerRadius: 12))
            Link(destination: URL(string: "tel:08008002")!) { Text("Rijkswaterstaat").font(.headline).frame(maxWidth: .infinity, minHeight: 44) }.buttonStyle(.plain).background(Theme.groen, in: RoundedRectangle(cornerRadius: 12))
        }.padding(.horizontal, 6) }
    }
}
