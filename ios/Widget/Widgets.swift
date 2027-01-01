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
struct PaalvinderWidgets: WidgetBundle { var body: some Widget { PaalWidget(); WegenWidget() } }

/// Wat er op de gevolgde wegen gebeurt.
struct WegenWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "wegen", provider: WegenBron()) { WegenBeeld(s: $0).containerBackground(Color(light: 0xFFFFFF, dark: 0x1C2420), for: .widget).widgetURL(URL(string: "paalvinder://meldingen")) }
            .configurationDisplayName("Mijn wegen").description("Ongevallen, files en afsluitingen op de wegen die je volgt.").supportedFamilies([.systemMedium, .systemLarge])
    }
}
struct WegenStand: TimelineEntry { let date: Date; var wegen: [String] = []; var lijst: [WegenMelding]? }
struct WegenMelding: Decodable, Hashable { let weg, titel, plaats, soort: String; let hm, z: Int }
struct WegenBron: TimelineProvider {
    private struct R: Decodable { let weg: String, zijde: Int }
    private var regels: [R] { Winkel.lees("regels") ?? [] }
    private static let proef = WegenStand(date: .now, wegen: ["A1", "A50"], lijst: [.init(weg: "A1", titel: "File van 1,4 km", plaats: "Apeldoorn", soort: "file", hm: 878, z: 1), .init(weg: "A50", titel: "Voertuig met pech", plaats: "Hoenderloo", soort: "ongeval", hm: 2031, z: 2)])
    func placeholder(in c: Context) -> WegenStand { Self.proef }
    func getSnapshot(in c: Context, completion k: @escaping (WegenStand) -> Void) { if c.isPreview { k(Self.proef) } else { Task { k(await haal()) } } }
    func getTimeline(in c: Context, completion k: @escaping (Timeline<WegenStand>) -> Void) { Task { k(Timeline(entries: [await haal()], policy: .after(.now.addingTimeInterval(15 * 60)))) } }
    private func haal() async -> WegenStand {
        struct U: Decodable { let lijst: [WegenMelding] }
        let r = regels; var s = WegenStand(date: .now, wegen: Array(Set(r.map(\.weg))).sorted())
        guard !r.isEmpty, let (d, a) = try? await URLSession.shared.data(from: Paalvinder.site.appending(path: "api/meldingen")), (a as? HTTPURLResponse)?.statusCode == 200, let u = try? JSONDecoder().decode(U.self, from: d) else { return s }
        s.lijst = u.lijst.filter { m in m.soort != "werk" && r.contains { $0.weg == m.weg && ($0.zijde == 0 || m.z == 0 || $0.zijde == m.z) } }; return s
    }
}
struct WegenBeeld: View {
    @Environment(\.widgetFamily) private var f
    let s: WegenStand
    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 6) { ForEach(s.wegen.prefix(4), id: \.self) { Schild(weg: $0, maat: 13) }; Spacer(); Text(s.date, style: .time).font(.caption).foregroundStyle(.secondary) }
            if s.wegen.isEmpty { midden("Kies je wegen in de app") }
            else if let l = s.lijst {
                if l.isEmpty { midden("Geen hinder op je wegen") }
                ForEach(l.prefix(f == .systemLarge ? 7 : 2), id: \.self) { m in
                    HStack(alignment: .firstTextBaseline) { Text(m.weg).font(.kop(15)).foregroundStyle(Theme.accent).frame(minWidth: 36, alignment: .leading); VStack(alignment: .leading, spacing: 0) { Text(m.titel).font(.subheadline.weight(.semibold)).lineLimit(1); Text("Bij \(BordTekst.km(m.hm)), \(m.plaats)").font(.caption).foregroundStyle(.secondary).lineLimit(1) } }
                }
                let over = l.count - (f == .systemLarge ? 7 : 2); if over > 0 { Text("Nog \(over)").font(.caption).foregroundStyle(.secondary) }
                Spacer(minLength: 0)
            } else { midden("Even geen verbinding") }
        }
    }
    private func midden(_ t: LocalizedStringKey) -> some View { Text(t).font(.headline).frame(maxWidth: .infinity, maxHeight: .infinity) }
}
