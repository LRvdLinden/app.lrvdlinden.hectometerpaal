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
#if canImport(UIKit)
import UIKit
#endif

extension Color {
    init(light: UInt32, dark: UInt32) {
        func rgb(_ hex: UInt32) -> (CGFloat, CGFloat, CGFloat) {
            (CGFloat((hex >> 16) & 0xFF) / 255, CGFloat((hex >> 8) & 0xFF) / 255, CGFloat(hex & 0xFF) / 255)
        }
        let (lr, lg, lb) = rgb(light), (dr, dg, db) = rgb(dark)
        #if os(watchOS)
        _ = (lr, lg, lb)   // watchOS is altijd donker
        self.init(red: dr, green: dg, blue: db)
        #else
        self.init(UIColor { $0.userInterfaceStyle == .dark
            ? UIColor(red: dr, green: dg, blue: db, alpha: 1)
            : UIColor(red: lr, green: lg, blue: lb, alpha: 1) })
        #endif
    }
    init(vast hex: UInt32) { self.init(red: Double((hex >> 16) & 0xFF) / 255, green: Double((hex >> 8) & 0xFF) / 255, blue: Double(hex & 0xFF) / 255) }
}

/// De kleuren van de site: verkeersgroen, het rood en geel van de wegnummers en het grijs van asfalt.
enum Theme {
    static let groen = Color(vast: 0x00703C), rood = Color(vast: 0xC8102E), geel = Color(vast: 0xFFC400), asfalt = Color(vast: 0x2E3432), inkt = Color(vast: 0x17201C)
    static let accent = Color(light: 0x00703C, dark: 0x4CC98A)
    static let grond = Color(light: 0xF1F3F0, dark: 0x101512), vlak = Color(light: 0xFFFFFF, dark: 0x1C2420), lijn = Color(light: 0xD5DBD7, dark: 0x35403A)
    static let tekst = Color(light: 0x17201C, dark: 0xF2F5F3), grijs = Color(light: 0x4F5B55, dark: 0xA9B5AE)
    static let door = Color(vast: 0x3DBE76), druk = Color(vast: 0xFFB000), file = Color(vast: 0xE0352B), geen = Color(vast: 0x8B9492)
}

extension Font {
    /// Overpass, de letter van verkeersborden.
    static func bord(_ maat: CGFloat, _ stijl: Font.TextStyle = .title) -> Font { .custom("PaalvinderOverpass-Black", size: maat, relativeTo: stijl) }
    static func bordVast(_ maat: CGFloat) -> Font { .custom("PaalvinderOverpass-Black", fixedSize: maat) }
    static func kop(_ maat: CGFloat, _ stijl: Font.TextStyle = .headline) -> Font { .custom("PaalvinderOverpass-Bold", size: maat, relativeTo: stijl) }
}
