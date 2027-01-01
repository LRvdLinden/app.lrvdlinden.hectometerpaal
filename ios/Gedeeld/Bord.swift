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

/// Het wegnummer: rood voor A, geel voor N, blauw voor de rest.
struct Schild: View {
    let weg: String
    var maat: CGFloat = 24
    private var kleuren: (Color, Color) { weg.hasPrefix("A") ? (Theme.rood, .white) : weg.hasPrefix("N") ? (Theme.geel, Theme.inkt) : (Color(vast: 0x1B4F9C), .white) }
    var body: some View {
        Text(weg).font(.bordVast(maat)).foregroundStyle(kleuren.1).lineLimit(1).fixedSize()
            .padding(.horizontal, maat * 0.36).padding(.top, maat * 0.28).padding(.bottom, maat * 0.1)
            .background(kleuren.0, in: RoundedRectangle(cornerRadius: maat * 0.28))
            .overlay(RoundedRectangle(cornerRadius: maat * 0.28).strokeBorder(.white, lineWidth: max(1.5, maat * 0.08)))
    }
}

/// Het hectometerbord, zoals het langs de weg staat. Schaalt met de breedte die het krijgt.
struct Bord: View {
    let bord: BordTekst?
    /// Vervangt het getal, voor het startscherm en zolang er nog geen plek is.
    var getal: String?
    private var toon: String { getal ?? bord?.km ?? "?" }

    var body: some View {
        GeometryReader { g in
            let b = g.size.width, r = b * 0.075
            VStack(alignment: .leading, spacing: 0) {
                HStack(spacing: b * 0.04) {
                    if let w = bord?.weg { Schild(weg: w, maat: b * 0.115) }
                    if let k = bord?.kant, !k.isEmpty { Text(k).font(.bordVast(b * 0.135)).padding(.top, b * 0.03) }
                    Spacer(minLength: 0)
                    if let l = bord?.letter, !l.isEmpty { Text(l).font(.bordVast(b * 0.135)).padding(.top, b * 0.03) }
                }
                Spacer(minLength: 0)
                Text(toon).font(.bordVast(b * (toon.count > 4 ? 0.3 : 0.36))).tracking(-b * 0.008).monospacedDigit().lineLimit(1).minimumScaleFactor(0.5)
                    .contentTransition(.numericText()).frame(maxWidth: .infinity).offset(y: b * (bord == nil ? 0.03 : 0.018))
                if bord == nil { Spacer(minLength: 0) }
            }
            .foregroundStyle(.white)
            .padding(.horizontal, b * 0.06).padding(.top, b * 0.055).padding(.bottom, b * 0.02)
            .frame(width: b, height: g.size.height)
            .overlay(RoundedRectangle(cornerRadius: r * 0.72, style: .continuous).strokeBorder(.white, lineWidth: b * 0.014).padding(b * 0.022))
            .background(Theme.groen, in: RoundedRectangle(cornerRadius: r, style: .continuous))
            .compositingGroup()   // anders krijgen ook de letters de schaduw van het bord
        }
        .aspectRatio(1.6, contentMode: .fit)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(bord?.voluit ?? "Nog geen paal")
    }
}
