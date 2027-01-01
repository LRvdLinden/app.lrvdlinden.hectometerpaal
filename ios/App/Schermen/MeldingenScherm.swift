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

struct MeldingenScherm: View {
    @Environment(Staat.self) private var staat
    @Environment(\.scenePhase) private var fase
    @State private var alles = false
    @State private var zoek = ""
    private var lijst: [Melding] {
        let l = staat.meldingen ?? [], q = zoek.trimmingCharacters(in: .whitespaces).lowercased()
        if !q.isEmpty { return l.filter { $0.weg.lowercased() == q || $0.weg.lowercased().hasPrefix(q) || $0.plaats.lowercased().contains(q) } }
        guard !alles else { return l }
        return l.filter { m in staat.regels.contains { r in r.weg == m.weg && (r.zijde == 0 || m.z == 0 || r.zijde == m.z) && (!r.traject || (max(m.hm, m.tot ?? m.hm) >= min(r.van, r.tot) && min(m.hm, m.tot ?? m.hm) <= max(r.van, r.tot))) } }
    }
    var body: some View {
        @Bindable var staat = staat
        NavigationStack {
            List {
                Section {
                    Button { staat.toonRegels = true } label: {
                        HStack(spacing: 14) {
                            Image(systemName: Push.shared.aan ? "bell.badge.fill" : "bell.slash.fill").font(.title2).foregroundStyle(Push.shared.aan ? Theme.accent : Theme.grijs).frame(width: 34)
                            VStack(alignment: .leading, spacing: 3) {
                                Text("Mijn wegen").font(.headline).foregroundStyle(Theme.tekst)
                                Text(staat.regels.isEmpty ? "Kies wegen en krijg een melding bij een ongeval, file of afsluiting." : staat.regels.map(\.titel).joined(separator: ", ")).font(.subheadline).foregroundStyle(Theme.grijs)
                                if !staat.regels.isEmpty, !Push.shared.aan { Text("Pushmeldingen staan uit").font(.subheadline.weight(.semibold)).foregroundStyle(Theme.file) }
                            }
                            Spacer(minLength: 0); Image(systemName: "chevron.right").foregroundStyle(Theme.grijs)
                        }.padding(.vertical, 4)
                    }
                }
                if zoek.isEmpty { Section {
                    Picker("Toon", selection: $alles) { Text("Mijn wegen").tag(false); Text("Heel Nederland").tag(true) }.pickerStyle(.segmented).listRowBackground(Color.clear).listRowInsets(.init(top: 4, leading: 0, bottom: 4, trailing: 0))
                }.listSectionSpacing(10) }
                Section {
                    if let f = staat.meldingenFout { Label(f, systemImage: "wifi.slash").foregroundStyle(Theme.grijs) }
                    if staat.meldingen == nil, staat.meldingenFout == nil { HStack { ProgressView(); Text("Meldingen laden").foregroundStyle(Theme.grijs) } }
                    ForEach(lijst) { m in Button { staat.open = Palen.shared.zoek(m.bord) } label: { MeldingRij(m: m) } }
                    if staat.meldingen != nil, lijst.isEmpty { leeg.listRowBackground(Color.clear) }
                } footer: { if staat.meldingen != nil { Text("Bron: NDW. Ververst elke minuut.") } }
            }
            .scrollContentBackground(.hidden).background(Theme.grond).navigationTitle("Meldingen")
            .searchable(text: $zoek, prompt: "Weg of plaats")
            .refreshable { await staat.laadMeldingen(nu: true) }
            .navigationDestination(isPresented: $staat.toonRegels) { MijnWegen() }
        }
        .task(id: fase) {
            guard fase == .active else { return }
            if staat.regels.isEmpty { alles = true }
            while !Task.isCancelled { await staat.laadMeldingen(); try? await Task.sleep(for: .seconds(60)) }
        }
    }
    private var leeg: some View {
        ContentUnavailableView { Label(zoek.isEmpty ? "Niets aan de hand" : "Niets gevonden", systemImage: zoek.isEmpty ? "checkmark.circle" : "magnifyingglass") } description: {
            Text(!zoek.isEmpty ? "Voor \(zoek) zijn er nu geen meldingen." : staat.regels.isEmpty ? "Je volgt nog geen wegen." : "Op jouw wegen is nu geen hinder bekend.")
        } actions: { if zoek.isEmpty, staat.regels.isEmpty { Button("Kies wegen") { staat.toonRegels = true }.buttonStyle(.borderedProminent) } }
    }
}

struct MijnWegen: View {
    @Environment(Staat.self) private var staat
    @Environment(\.openURL) private var openURL
    @State private var push = Push.shared
    @State private var kiest = false
    @State private var bewerkt: Regel?
    @State private var proef: String?
    var body: some View {
        List {
            Section {
                Toggle("Pushmeldingen", isOn: Binding(get: { push.aan }, set: { a in Task { a ? await push.zetAan() : await push.zetUit() } })).disabled(push.bezig)
                if push.geweigerd { Button("Meldingen toestaan in Instellingen") { if let u = URL(string: UIApplication.openNotificationSettingsURLString) { openURL(u) } } }
                if let f = push.fout { Text(f).foregroundStyle(Theme.file) }
            } footer: { Text("Onze server bewaart alleen de wegen hieronder, zonder naam en zonder je locatie. Zet je dit uit, dan wissen we ze.") }
            Section("Wegen en trajecten") {
                ForEach(staat.regels) { r in
                    Button { if r.traject { bewerkt = r } } label: { HStack(spacing: 12) { Schild(weg: r.weg, maat: 16).frame(minWidth: 52, alignment: .leading); VStack(alignment: .leading, spacing: 2) { Text(r.traject ? "\(BordTekst.km(min(r.van, r.tot))) tot \(BordTekst.km(max(r.van, r.tot)))" : "Hele weg").foregroundStyle(Theme.tekst); Text(r.onder).font(.subheadline).foregroundStyle(Theme.grijs) } } }.disabled(!r.traject)
                }.onDelete { staat.regels.remove(atOffsets: $0); push.gewijzigd() }
                Button { kiest = true } label: { Label("Hele weg volgen", systemImage: "plus") }.disabled(vol)
                Button { bewerkt = Regel(traject: true, weg: Hier.shared.paal?.bord.weg ?? staat.regels.first?.weg ?? "A1") } label: { Label("Vast traject toevoegen", systemImage: "point.topleft.down.to.point.bottomright.curvepath") }.disabled(vol)
                if vol { Text("Je kunt 12 wegen en trajecten volgen.").font(.subheadline).foregroundStyle(Theme.grijs) }
            }
            Section("Waarvoor") { ForEach(Push.keuzes, id: \.id) { k in Toggle(isOn: Binding(get: { push.soorten.contains(k.id) }, set: { a in if a { push.soorten.insert(k.id) } else { push.soorten.remove(k.id) }; push.gewijzigd() })) { Label(k.naam, systemImage: k.icoon) } } }
            Section { Toggle("Nieuws over Paalvinder", isOn: Binding(get: { push.nieuws }, set: { push.nieuws = $0; push.gewijzigd() }))
                if push.aan { Button("Stuur een testmelding") { Task { proef = await push.proef() } } }; if let proef { Text(proef).foregroundStyle(Theme.grijs) }
            } footer: { Text("Een melding komt meestal binnen een paar minuten. Vertrouw in het verkeer altijd op wat je ziet.") }
        }
        .scrollContentBackground(.hidden).background(Theme.grond).navigationTitle("Mijn wegen").navigationBarTitleDisplayMode(.inline).toolbar { EditButton() }
        .sheet(isPresented: $kiest) { WegKiezer { w in if !staat.volgt(w) { voegToe(Regel(weg: w)) } } }
        .sheet(item: $bewerkt) { r in TrajectBlad(r: r) { n in if let i = staat.regels.firstIndex(where: { $0.id == n.id }) { staat.regels[i] = n; push.gewijzigd() } else { voegToe(n) } } }
    }
    private var vol: Bool { staat.regels.count >= 12 }
    private func voegToe(_ r: Regel) { staat.regels.append(r); if push.aan { push.gewijzigd() } else { Task { await push.zetAan() } } }
}

struct WegKiezer: View {
    @Environment(\.dismiss) private var sluit
    @State private var zoek = ""
    let klaar: (String) -> Void
    var body: some View {
        NavigationStack {
            List(Palen.shared.wegen.filter { zoek.isEmpty || $0.naam.hasPrefix(zoek.uppercased().replacingOccurrences(of: " ", with: "")) }) { w in
                Button { klaar(w.naam); sluit() } label: { HStack(spacing: 12) { Schild(weg: w.naam, maat: 16).frame(minWidth: 62, alignment: .leading); Text(w.richting.map { "\($0[0]) tot \($0[1])" } ?? w.gebied).foregroundStyle(Theme.tekst) } }
            }
            .searchable(text: $zoek, placement: .navigationBarDrawer(displayMode: .always), prompt: "A1 of N345").autocorrectionDisabled().textInputAutocapitalization(.characters)
            .navigationTitle("Kies een weg").navigationBarTitleDisplayMode(.inline).toolbar { ToolbarItem(placement: .cancellationAction) { Button("Annuleer") { sluit() } } }
        }
    }
}

struct TrajectBlad: View {
    @Environment(\.dismiss) private var sluit
    @State var r: Regel
    @State private var van = ""
    @State private var tot = ""
    @State private var kiest = false
    let klaar: (Regel) -> Void
    init(r: Regel, klaar: @escaping (Regel) -> Void) { _r = State(initialValue: r); self.klaar = klaar }
    private func hm(_ s: String) -> Int? { Double(s.replacingOccurrences(of: ",", with: ".")).flatMap { $0 >= 0 && $0 < 1000 ? Int(($0 * 10).rounded()) : nil } }
    private var goed: Bool { if let a = hm(van), let b = hm(tot) { return a != b && r.dagen > 0 && r.start != r.eind }; return false }
    var body: some View {
        NavigationStack {
            Form {
                Section("Weg") {
                    Button { kiest = true } label: { HStack { Text("Weg").foregroundStyle(Theme.tekst); Spacer(); Schild(weg: r.weg, maat: 16) } }
                    Picker("Richting", selection: $r.zijde) { let w = Palen.shared.weg(r.weg)?.richting; Text("Beide").tag(0); Text(w.map { "Naar \($0[1])" } ?? "Re, oplopend").tag(1); Text(w.map { "Naar \($0[0])" } ?? "Li, aflopend").tag(2) }
                }
                Section { veld("Van paal", $van); veld("Tot paal", $tot) } header: { Text("Palen") } footer: { Text(plaatsen) }
                Section("Wanneer") {
                    HStack(spacing: 4) { ForEach(Array(["ma", "di", "wo", "do", "vr", "za", "zo"].enumerated()), id: \.offset) { i, d in
                        let aan = r.dagen >> i & 1 == 1
                        Button { r.dagen ^= 1 << i } label: { Text(d).font(.subheadline.weight(.semibold)).frame(maxWidth: .infinity, minHeight: 40).foregroundStyle(aan ? .white : Theme.tekst).background(aan ? Theme.groen : Theme.lijn.opacity(0.6), in: RoundedRectangle(cornerRadius: 9)) }.buttonStyle(.plain).accessibilityAddTraits(aan ? .isSelected : [])
                    } }
                    tijd("Vanaf", $r.start); tijd("Tot", $r.eind)
                }
            }
            .navigationTitle("Vast traject").navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Annuleer") { sluit() } }; ToolbarItem(placement: .confirmationAction) { Button("Bewaar") { r.van = hm(van) ?? 0; r.tot = hm(tot) ?? 0; klaar(r); sluit() }.disabled(!goed) } }
            .sheet(isPresented: $kiest) { WegKiezer { r.weg = $0 } }
            .onAppear { if r.tot > 0 { van = BordTekst.km(r.van); tot = BordTekst.km(r.tot) } }
        }
    }
    private func veld(_ t: LocalizedStringKey, _ b: Binding<String>) -> some View { HStack { Text(t); TextField("86,5", text: b).keyboardType(.decimalPad).multilineTextAlignment(.trailing) } }
    private var plaatsen: String {
        let n = [van, tot].compactMap(hm).compactMap { Palen.shared.dichtst(r.weg, $0, zijde: max(r.zijde, 1))?.plaats }
        return n.count == 2 ? "Van \(n[0]) naar \(n[1])." : "Je vindt de nummers op de kaart of op de bordjes langs de weg."
    }
    private func tijd(_ t: LocalizedStringKey, _ m: Binding<Int>) -> some View {
        DatePicker(t, selection: Binding(get: { Calendar.current.date(bySettingHour: m.wrappedValue / 60 % 24, minute: m.wrappedValue % 60, second: 0, of: .now) ?? .now }, set: { let c = Calendar.current.dateComponents([.hour, .minute], from: $0); m.wrappedValue = (c.hour ?? 0) * 60 + (c.minute ?? 0) }), displayedComponents: .hourAndMinute)
    }
}
