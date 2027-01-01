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

/// De laatst bekende paal, op het beginscherm, het toegangsscherm en als complicatie op de Watch. Tik om je plek nu te zien.
struct PaalWidget: Widget {
    private var maten: [WidgetFamily] {
        #if os(watchOS)
        [.accessoryCircular, .accessoryRectangular, .accessoryInline, .accessoryCorner]
        #else
        [.systemSmall, .accessoryCircular, .accessoryRectangular, .accessoryInline]
        #endif
    }
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "paal", provider: PaalBron()) { PaalBeeld(s: $0).widgetURL(URL(string: "paalvinder://nu")) }
            .configurationDisplayName("Laatste paal").description("De laatste hectometerpaal waar je was. Tik om te zien waar je nu bent.").supportedFamilies(maten)
    }
}
struct PaalStand: TimelineEntry { let date: Date; let paal: LaatstePaal? }
struct PaalBron: TimelineProvider {
    private static let proef = PaalStand(date: .now, paal: .init(bord: .init(weg: "A1", zijde: 1, hm: 865, letter: ""), plaats: "Lieren", op: .now))
    func placeholder(in c: Context) -> PaalStand { Self.proef }
    func getSnapshot(in c: Context, completion k: @escaping (PaalStand) -> Void) { k(c.isPreview ? Self.proef : .init(date: .now, paal: LaatstePaal.bewaard)) }
    func getTimeline(in c: Context, completion k: @escaping (Timeline<PaalStand>) -> Void) { k(Timeline(entries: [.init(date: .now, paal: LaatstePaal.bewaard)], policy: .never)) }
}
struct PaalBeeld: View {
    @Environment(\.widgetFamily) private var f
    let s: PaalStand
    private var wanneer: Text { s.paal.map { Calendar.current.isDateInToday($0.op) ? Text($0.op, style: .time) : Text($0.op, format: .dateTime.day().month(.abbreviated)) } ?? Text("Tik om te beginnen") }
    var body: some View {
        switch f {
        case .accessoryInline: Label(s.paal?.bord.naam ?? "Paalvinder", systemImage: "signpost.right.fill").containerBackground(.clear, for: .widget)
        case .accessoryCircular:
            ZStack { AccessoryWidgetBackground(); VStack(spacing: -1) { Text(s.paal?.bord.weg ?? "A1").font(.system(size: 12, weight: .bold)); Text(s.paal?.bord.km ?? "–").font(.system(size: 17, weight: .heavy)).minimumScaleFactor(0.5) }.padding(4).widgetAccentable() }.containerBackground(.clear, for: .widget)
        case .accessoryRectangular:
            VStack(alignment: .leading, spacing: 1) { Text(s.paal?.bord.naam ?? "Paalvinder").font(.headline).widgetAccentable(); Text(s.paal?.plaats ?? "Tik om te beginnen").font(.subheadline).lineLimit(1); if s.paal != nil { wanneer.font(.caption).foregroundStyle(.secondary) } }.frame(maxWidth: .infinity, alignment: .leading).containerBackground(.clear, for: .widget)
        #if os(watchOS)
        case .accessoryCorner: Image(systemName: "signpost.right.fill").font(.title3).widgetAccentable().widgetLabel(s.paal?.bord.naam ?? "Paalvinder").containerBackground(.clear, for: .widget)
        #endif
        default:
            VStack(spacing: 6) { Bord(bord: s.paal?.bord); HStack { Text(s.paal?.plaats ?? "").lineLimit(1); Spacer(minLength: 2); wanneer.foregroundStyle(.secondary) }.font(.caption.weight(.semibold)) }.containerBackground(Color(light: 0xE3EFE8, dark: 0x1C2420), for: .widget)
        }
    }
}
