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

struct Instellingen: View {
    @Environment(Staat.self) private var staat
    @AppStorage("ui.weergave") private var weergave: AppearanceSetting = .system
    @AppStorage("onboarding.done") private var welkomKlaar = false
    @State private var nieuw = false
    var body: some View {
        NavigationStack {
            List {
                Section { NavigationLink { MijnWegen() } label: { Label("Mijn wegen en meldingen", systemImage: "bell") }; Button { staat.hulp = true } label: { Label("Hulp bij pech", systemImage: "phone") } }
                if !staat.bewaard.isEmpty {
                    Section("Bewaarde palen") { ForEach(staat.bewaard, id: \.self) { b in Button { staat.open = Palen.shared.zoek(b) } label: { HStack(spacing: 12) { Schild(weg: b.weg, maat: 15).frame(minWidth: 52, alignment: .leading); Text([b.kant, b.km, b.letter].filter { !$0.isEmpty }.joined(separator: " ")).foregroundStyle(Theme.tekst) } } }.onDelete { staat.wis($0) } }
                }
                Section("Weergave") { Picker("Weergave", selection: $weergave) { ForEach(AppearanceSetting.allCases) { Text($0.label).tag($0) } }.pickerStyle(.segmented).labelsHidden() }
                Section {
                    Link(destination: Paalvinder.site.appending(path: "privacy")) { Label("Privacyverklaring", systemImage: "hand.raised") }
                    Link(destination: URL(string: "https://lrvdlinden.app/contact")!) { Label("Support en contact", systemImage: "questionmark.circle") }
                    Button { nieuw = true } label: { Label("Wat is nieuw", systemImage: "sparkles") }
                    Link(destination: Paalvinder.site) { Label("Hectometerpaal op het web", systemImage: "globe") }
                    Button { welkomKlaar = false } label: { Label("Toon het welkomstscherm", systemImage: "hand.wave") }
                } footer: { Text("Palen en snelheden: Rijkswaterstaat, stand van \(datum). Verkeer: NDW. Aan de gegevens kun je geen rechten ontlenen.") }
                Section(MoreAppsText.current.section) { MoreAppsCard().listRowInsets(EdgeInsets()).listRowBackground(Color.clear) }
                Section { AppInfoFooter().listRowInsets(EdgeInsets()).listRowBackground(Color.clear) }
            }
            .scrollContentBackground(.hidden).background(Theme.grond).navigationTitle("Instellingen")
            .sheet(isPresented: $nieuw) { WatIsNieuw().presentationDetents([.medium, .large]) }
        }
    }
    private var datum: String { (try? Date(Palen.shared.datum, strategy: .iso8601.year().month().day())).map { $0.formatted(.dateTime.day().month(.wide).year().locale(Locale(identifier: "nl_NL"))) } ?? Palen.shared.datum }
}

struct WatIsNieuw: View {
    @Environment(\.dismiss) private var sluit
    var body: some View {
        NavigationStack {
            List { Section(Paalvinder.versie) {
                Label("Duidelijker app-icoon en een welkomstscherm dat vraagt of je meldingen wilt.", systemImage: "sparkles")
                Label("Zie meteen bij welke hectometerpaal je bent, ook zonder bereik.", systemImage: "signpost.right")
                Label("Verkeersdrukte, matrixborden en hinder op jouw weg.", systemImage: "car.2")
                Label("Meldingen voor je wegen en je vaste traject.", systemImage: "bell")
                Label("Ook op je Apple Watch.", systemImage: "applewatch")
            }.labelStyle(RegelStijl()) }.navigationTitle("Wat is nieuw").navigationBarTitleDisplayMode(.inline).toolbar { ToolbarItem(placement: .confirmationAction) { Button("Klaar") { sluit() } } }
        }
    }
}

struct AppInfoFooter: View {
    @ScaledMetric(relativeTo: .body) private var maat: CGFloat = 64
    private let info = Bundle.main.infoDictionary ?? [:]
    var body: some View {
        VStack(spacing: 10) {
            if let i = UIImage(named: "AppIconDisplay") { Image(uiImage: i).resizable().scaledToFit().frame(width: maat, height: maat).clipShape(RoundedRectangle(cornerRadius: maat * 0.2237, style: .continuous)).accessibilityHidden(true).padding(.bottom, 6) }
            Text(verbatim: "Versie: \(info["CFBundleShortVersionString"] as? String ?? "–") (\(info["CFBundleVersion"] as? String ?? "–"))")
            Text(verbatim: "© \(String(Calendar.current.component(.year, from: .now))) \(info["CFBundleDisplayName"] as? String ?? "Paalvinder")")
        }.font(.subheadline).foregroundStyle(.secondary).multilineTextAlignment(.center).frame(maxWidth: .infinity).padding(.vertical, 24).accessibilityElement(children: .combine)
    }
}
