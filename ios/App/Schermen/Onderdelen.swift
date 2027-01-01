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

struct Kaartje<I: View>: View {
    var ruimte: CGFloat = 16
    @ViewBuilder let inhoud: I
    var body: some View { VStack(alignment: .leading, spacing: 10) { inhoud }.padding(ruimte).frame(maxWidth: .infinity, alignment: .leading).background(Theme.vlak, in: RoundedRectangle(cornerRadius: 18, style: .continuous)) }
}

struct GroteKnop: ButtonStyle {
    var vlak = Theme.groen, voor = Color.white
    @Environment(\.isEnabled) private var kan
    func makeBody(configuration c: Configuration) -> some View {
        c.label.font(.kop(18)).multilineTextAlignment(.center).frame(maxWidth: .infinity, minHeight: 54).padding(.horizontal, 12)
            .foregroundStyle(voor).background(vlak.opacity(c.isPressed ? 0.8 : 1), in: RoundedRectangle(cornerRadius: 14, style: .continuous)).opacity(kan ? 1 : 0.45)
    }
}

/// Rond verkeersbord met de maximumsnelheid.
struct SnelheidBord: View {
    let v: Int
    @ScaledMetric(relativeTo: .title2) private var m: CGFloat = 50
    var body: some View {
        Text(verbatim: "\(v)").font(.bordVast(m * (v > 99 ? 0.38 : 0.46))).foregroundStyle(Theme.inkt).offset(y: m * 0.05).frame(width: m, height: m)
            .background(.white, in: Circle()).overlay(Circle().strokeBorder(Theme.rood, lineWidth: m * 0.12)).accessibilityLabel("Maximaal \(v) kilometer per uur")
    }
}

/// Eén rijstrook van een matrixbord.
struct Matrix: View {
    let code: String
    @ScaledMetric(relativeTo: .title3) private var m: CGFloat = 40
    private var getal: String { String(code.drop { !$0.isNumber }) }
    var body: some View {
        ZStack {
            RoundedRectangle(cornerRadius: 7).fill(Color(vast: 0x0B0E0C))
            switch code.first {
            case "r": Text(getal).font(.bordVast(m * 0.38)).foregroundStyle(.white).offset(y: m * 0.04); Circle().strokeBorder(Theme.file, lineWidth: m * 0.07).padding(m * 0.07)
            case "s": Text(getal).font(.bordVast(m * 0.42)).foregroundStyle(.white).offset(y: m * 0.04)
            case "x": Image(systemName: "xmark").font(.system(size: m * 0.55, weight: .heavy)).foregroundStyle(Theme.file)
            case "p": Image(systemName: code == "pl" ? "arrow.down.left" : "arrow.down.right").font(.system(size: m * 0.5, weight: .heavy)).foregroundStyle(.white)
            case "o": Image(systemName: "arrow.down").font(.system(size: m * 0.5, weight: .heavy)).foregroundStyle(Theme.door)
            case "e": Image(systemName: "circle.slash").font(.system(size: m * 0.5, weight: .bold)).foregroundStyle(.white)
            default: EmptyView()
            }
        }
        .frame(width: m, height: m).accessibilityElement(children: .ignore).accessibilityLabel(uitleg)
    }
    private var uitleg: String { switch code.first { case "r", "s": "\(getal)"; case "x": "rijstrook dicht"; case "p": code == "pl" ? "ga naar links" : "ga naar rechts"; case "o": "rijstrook open"; case "e": "einde beperkingen"; default: "uit" } }
}

/// De weg als lint: elke 100 meter een streepje, met de drukte als band erboven. Jouw paal staat in het midden.
struct Lint: View {
    let paal: Paal
    var verkeer: Verkeer?
    private let stap: CGFloat = 62
    var body: some View {
        GeometryReader { g in
            let n = Int(g.size.width / stap / 2) + 2
            ZStack(alignment: .topLeading) {
                Theme.asfalt
                ForEach(Palen.shared.rond(paal, n)) { p in
                    // de rijrichting loopt altijd naar rechts
                    let x = g.size.width / 2 + CGFloat(p.bord.hm - paal.bord.hm) * stap * (paal.bord.zijde == 2 ? -1 : 1), heel = p.bord.hm % 10 == 0, ik = p.id == paal.id
                    ZStack(alignment: .top) {
                        Rectangle().fill((verkeer?.drukte(p) ?? .geen).kleur).frame(width: stap + 1, height: 9)
                        Rectangle().fill(.white).frame(width: heel ? 4 : 3, height: heel ? 20 : 12).offset(y: 15)
                        Text(p.bord.km).font(.bordVast(ik ? 19 : heel ? 17 : 14)).foregroundStyle(ik ? Theme.geel : .white).fixedSize().offset(y: 40)
                    }
                    .frame(width: stap, height: g.size.height, alignment: .top).position(x: x, y: g.size.height / 2)
                }
                HStack(spacing: 30) { ForEach(0..<Int(g.size.width / 70) + 2, id: \.self) { _ in Rectangle().fill(.white).frame(width: 40, height: 5) } }.offset(x: -14, y: 78)
            }
            .clipped()
        }
        .frame(height: 92).accessibilityHidden(true)
    }
}

struct MeldingRij: View {
    let m: Melding
    var afstand: Int?
    var metWeg = true
    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            if metWeg { Schild(weg: m.weg, maat: 17).frame(minWidth: 52, alignment: .leading) } else { Image(systemName: m.icoon).font(.title3).foregroundStyle(m.kleur).frame(minWidth: 30) }
            VStack(alignment: .leading, spacing: 3) {
                HStack(alignment: .firstTextBaseline) {
                    Text(m.titel).font(.headline)
                    if metWeg { Image(systemName: m.icoon).font(.subheadline).foregroundStyle(m.kleur) }
                    Spacer(minLength: 4)
                    if let a = afstand { Text(a == 0 ? "Hier" : "\(BordTekst.km(a)) km").font(.subheadline.weight(.semibold)).monospacedDigit().foregroundStyle(Theme.tekst) }
                }
                Text([m.plek, m.ri].filter { !$0.isEmpty }.joined(separator: ". ") + ".").font(.subheadline)
                if !m.tekst.isEmpty { Text(m.tekst).font(.subheadline) }
                if let t = m.tijd { Text(t).font(.footnote) }
            }.foregroundStyle(Theme.grijs).frame(maxWidth: .infinity, alignment: .leading)
        }
        .foregroundStyle(Theme.tekst).contentShape(Rectangle()).accessibilityElement(children: .combine)
    }
}

struct InfoRij: View {
    let naam: LocalizedStringKey, waarde: String
    var body: some View { ViewThatFits { HStack(alignment: .firstTextBaseline) { Text(naam).foregroundStyle(Theme.grijs); Spacer(); Text(waarde).multilineTextAlignment(.trailing) }; VStack(alignment: .leading) { Text(naam).foregroundStyle(Theme.grijs); Text(waarde) } }.font(.body).accessibilityElement(children: .combine) }
}

struct VerkeerKaart: View {
    let paal: Paal, verkeer: Verkeer?
    var fout = false
    var body: some View {
        Kaartje {
            HStack(spacing: 14) {
                let d = verkeer?.drukte(paal) ?? .geen, m = verkeer?.meting(paal.bord)
                Circle().fill(d.kleur).frame(width: 16, height: 16)
                VStack(alignment: .leading, spacing: 2) {
                    Text(verkeer == nil ? (fout ? "Geen verkeersinformatie" : "Verkeer laden") : d.tekst).font(.headline)
                    if let m { Text("Gemiddeld \(m.snelheid) km/u" + (m.aantal > 0 ? ", \(m.aantal.formatted(.number.locale(Locale(identifier: "nl_NL")))) voertuigen per uur" : "")).font(.subheadline).foregroundStyle(Theme.grijs) }
                    else if verkeer == nil, fout { Text("De paal werkt ook zonder internet.").font(.subheadline).foregroundStyle(Theme.grijs) }
                    else if verkeer != nil { Text("Hier liggen geen meetlussen.").font(.subheadline).foregroundStyle(Theme.grijs) }
                }
                Spacer(minLength: 0)
                if let v = Snelheid.nu(paal) { SnelheidBord(v: v) }
            }
            if let x = verkeer?.matrix(paal.bord) {
                Divider()
                HStack(spacing: 6) {
                    ForEach(Array(x.stroken.enumerated()), id: \.offset) { Matrix(code: $0.element) }
                    Spacer(minLength: 6)
                    Text("Boven de weg bij \(x.km.formatted(.number.precision(.fractionLength(1)).locale(Locale(identifier: "nl_NL"))))").font(.subheadline).foregroundStyle(Theme.grijs)
                }
            }
        }
    }
}

extension View {
    /// De tabbalk van Apple is vanaf iOS 26 van Liquid Glass. Bij het scrollen klapt hij in, zodat er meer in beeld past.
    @ViewBuilder func glazenBalk() -> some View { if #available(iOS 26.0, *) { tabBarMinimizeBehavior(.onScrollDown) } else { self } }
    /// Zwevende onderdelen boven de kaart: echt glas vanaf iOS 26, matglas daarvoor.
    @ViewBuilder func glas(_ vorm: some Shape, tikbaar: Bool = false) -> some View {
        if #available(iOS 26.0, *) { glassEffect(tikbaar ? .regular.interactive() : .regular, in: vorm) }
        else { background(.regularMaterial, in: vorm).overlay(vorm.stroke(.primary.opacity(0.1), lineWidth: 1)).shadow(color: .black.opacity(0.14), radius: 10, y: 3) }
    }
}
