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

struct NuScherm: View {
    @Environment(Hier.self) private var hier
    @Environment(Staat.self) private var staat
    @Environment(\.horizontalSizeClass) private var breed
    @Environment(\.openURL) private var openURL

    var body: some View {
        ScrollView {
            VStack(spacing: 0) {
                kop
                if let p = hier.paal { Lint(paal: p, verkeer: hier.verkeer) } else { Rectangle().fill(Theme.asfalt).frame(height: 26) }
                Group { if hier.paal != nil { bijWeg } else { nietBij } }.padding(16).frame(maxWidth: 760)
            }
        }
        .background(Theme.grond.ignoresSafeArea())
        .sensoryFeedback(.selection, trigger: hier.paal?.bord.weg)
    }

    /// Het bord op zijn palen in de berm.
    private var kop: some View {
        VStack(spacing: -3) {
            if let p = hier.paal {
                Button { staat.open = p } label: { Bord(bord: p.bord).shadow(color: .black.opacity(0.18), radius: 10, y: 6) }.buttonStyle(.plain).accessibilityHint("Toont meer over deze paal")
            } else { Bord(bord: nil).shadow(color: .black.opacity(0.18), radius: 10, y: 6) }
            HStack(spacing: breed == .regular ? 190 : 150) { ForEach(0..<2, id: \.self) { _ in Rectangle().fill(Color(light: 0xA7B1AB, dark: 0x6D7972)).frame(width: 12, height: 44) } }.accessibilityHidden(true)
        }
        .frame(maxWidth: breed == .regular ? 460 : 340).padding(.horizontal, 24).padding(.top, 14).frame(maxWidth: .infinity)
        // de lucht hangt aan de weg vast: hij stopt er precies boven en loopt bij het trekken mee omhoog
        .background(alignment: .bottom) { Theme.accent.opacity(0.14).frame(height: 1600) }
    }

    @ViewBuilder private var bijWeg: some View {
        if let p = hier.paal {
            VStack(spacing: 12) {
                VStack(spacing: 3) {
                    Text(p.plaats).font(.kop(26, .title2)).multilineTextAlignment(.center)
                    let r = Palen.shared.richting(p); if !r.isEmpty { Text(r).font(.body).foregroundStyle(Theme.grijs) }
                }.frame(maxWidth: .infinity).accessibilityElement(children: .combine).padding(.bottom, 4)
                HStack(spacing: 10) {
                    ShareLink(item: p.bord.link, message: Text("Ik ben op de \(p.bord.voluit), bij \(p.plaats).")) { Label("Deel mijn plek", systemImage: "square.and.arrow.up") }.buttonStyle(GroteKnop())
                    Button { staat.hulp = true } label: { Label("Hulp", systemImage: "phone.fill").padding(.horizontal, 10) }.buttonStyle(GroteKnop(vlak: Theme.rood)).fixedSize(horizontal: true, vertical: false)
                }
                VerkeerKaart(paal: p, verkeer: hier.verkeer, fout: hier.verkeerFout)
                if let l = hier.verkeer?.straks(p.bord), !l.isEmpty {
                    Kaartje {
                        Text("Verderop op de \(p.bord.weg)").font(.kop(20, .title3))
                        ForEach(l.prefix(5), id: \.melding.id) { x in
                            Divider(); Button { staat.open = Palen.shared.zoek(x.melding.bord) } label: { MeldingRij(m: x.melding, afstand: x.hm, metWeg: false) }.buttonStyle(.plain)
                        }
                    }
                } else if hier.verkeer != nil { Kaartje { Label("Geen hinder bekend op de komende 50 kilometer", systemImage: "checkmark.circle.fill").foregroundStyle(Theme.accent).font(.subheadline.weight(.semibold)) } }
                if hier.nauwkeurig > 60 { Text("Je plek is nu op ongeveer \(Int(hier.nauwkeurig)) meter nauwkeurig. Het bord kan er een paar palen naast zitten.").font(.footnote).foregroundStyle(Theme.grijs).frame(maxWidth: .infinity, alignment: .leading) }
            }
        }
    }

    @ViewBuilder private var nietBij: some View {
        VStack(spacing: 14) {
            switch hier.stand {
            case .geweigerd:
                uitleg("Je locatie staat uit", "Zonder locatie weet Paalvinder niet bij welke paal je bent. Je kunt wel zoeken op de kaart.")
                Button("Open Instellingen") { if let u = URL(string: UIApplication.openSettingsURLString) { openURL(u) } }.buttonStyle(GroteKnop())
            case .los:
                uitleg("Je bent niet bij een genummerde weg", "Zodra je op een A- of N-weg rijdt, springt het bord vanzelf op de juiste paal.")
                if let v = hier.verder {
                    Button { staat.open = v.paal } label: { Kaartje { HStack(spacing: 14) { Bord(bord: v.paal.bord).frame(width: 110); VStack(alignment: .leading, spacing: 3) { Text("Dichtstbijzijnde paal").font(.headline); Text("Op \(afstand(v.meter)), \(v.paal.plaats)").font(.subheadline).foregroundStyle(Theme.grijs) }; Spacer(minLength: 0); Image(systemName: "chevron.right").foregroundStyle(Theme.grijs) } } }.buttonStyle(.plain)
                }
            case .uit where !hier.gevraagd:
                uitleg("Waar ben je?", "Geef toestemming voor je locatie. Die blijft op je toestel: alle palen zitten in de app.")
                Button("Gebruik mijn locatie") { hier.vraag(); hier.start("app") }.buttonStyle(GroteKnop())
            default: uitleg("Je plek zoeken", "Buiten of bij een raam gaat dit sneller."); ProgressView()
            }
            Button { staat.hulp = true } label: { Label("Hulp bellen", systemImage: "phone.fill") }.buttonStyle(GroteKnop(vlak: Theme.rood))
        }
    }
    private func uitleg(_ t: LocalizedStringKey, _ o: LocalizedStringKey) -> some View { VStack(spacing: 6) { Text(t).font(.kop(24, .title2)); Text(o).foregroundStyle(Theme.grijs) }.multilineTextAlignment(.center).padding(.vertical, 6) }
}

func afstand(_ m: Double) -> String { m < 950 ? "\(Int((m / 10).rounded()) * 10) meter" : "\((m / 1000).formatted(.number.precision(.fractionLength(m < 9950 ? 1 : 0)).locale(Locale(identifier: "nl_NL")))) kilometer" }

/// Voor wie stilstaat met pech of bij een ongeval: groot, rustig en voor te lezen.
struct HulpScherm: View {
    @Environment(Hier.self) private var hier
    @Environment(\.dismiss) private var sluit
    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 16) {
                    Bord(bord: hier.paal?.bord).frame(maxWidth: 320)
                    Kaartje {
                        Text("Zeg dit aan de telefoon").font(.subheadline.weight(.semibold)).foregroundStyle(Theme.grijs)
                        Text(zin).font(.kop(23, .title2)).fixedSize(horizontal: false, vertical: true)
                        if let p = hier.plek { Text(verbatim: String(format: "%.5f, %.5f", p.latitude, p.longitude)).font(.subheadline).monospacedDigit().foregroundStyle(Theme.grijs).textSelection(.enabled) }
                    }
                    Link(destination: URL(string: "tel:112")!) { Label("Bel 112", systemImage: "phone.fill").font(.kop(24)) }.buttonStyle(GroteKnop(vlak: Theme.rood))
                    Link(destination: URL(string: "tel:08008002")!) { VStack(spacing: 2) { Text("Rijkswaterstaat"); Text("0800-8002, bij een onveilige situatie op de weg").font(.subheadline) } }.buttonStyle(GroteKnop())
                    Kaartje {
                        Text("Sta je met pech?").font(.kop(20, .title3))
                        Label("Zet je alarmlichten aan en draai de voorwielen naar de vangrail.", systemImage: "light.beacon.max")
                        Label("Stap met iedereen rechts uit.", systemImage: "figure.walk")
                        Label("Ga achter de vangrail staan, of zo ver mogelijk in de berm.", systemImage: "shield")
                        Text("Advies van Rijkswaterstaat voor de snelweg.").font(.footnote).foregroundStyle(Theme.grijs)
                    }.labelStyle(RegelStijl())
                }.padding(16).frame(maxWidth: 560).frame(maxWidth: .infinity)
            }
            .background(Theme.grond.ignoresSafeArea()).navigationTitle("Hulp").navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button("Sluit") { sluit() } } }
        }
        .onAppear { hier.start("hulp") }.onDisappear { hier.stop("hulp") }
    }
    private var zin: String {
        if let p = hier.paal { let r = Palen.shared.richting(p); return "Ik ben op de \(p.bord.voluit)" + (r.isEmpty ? "" : ", \(r.lowercased().prefix(1) + r.dropFirst())") + ". Dat is bij \(p.plaats), gemeente \(p.gemeente)." }
        if let v = hier.verder { return "Ik ben niet bij een genummerde weg. De dichtstbijzijnde paal is \(v.paal.bord.voluit), op \(afstand(v.meter))." }
        return hier.stand == .geweigerd ? "Je locatie staat uit. Kijk op het groene bordje langs de weg: daarop staan de weg, Re of Li en het getal." : "Je plek wordt gezocht. Kijk ondertussen op het groene bordje langs de weg."
    }
}
struct RegelStijl: LabelStyle { func makeBody(configuration c: Configuration) -> some View { HStack(alignment: .firstTextBaseline, spacing: 12) { c.icon.foregroundStyle(Theme.accent).frame(width: 26); c.title.fixedSize(horizontal: false, vertical: true) } } }
