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
import Observation
import UIKit
import UserNotifications

/// Meldingen over je wegen. De server kent alleen de wegen en trajecten die je zelf kiest, geen naam en geen plek.
@MainActor @Observable
final class Push {
    static let shared = Push()
    private(set) var aan = Winkel.d.bool(forKey: "push.aan") { didSet { Winkel.d.set(aan, forKey: "push.aan") } }
    var soorten: Set<String> = Set(Winkel.lees("push.soorten", [String].self) ?? ["ongeval", "file", "dicht", "brug"]) { didSet { Winkel.zet("push.soorten", Array(soorten)) } }
    var nieuws = Winkel.d.object(forKey: "push.nieuws") as? Bool ?? true { didSet { Winkel.d.set(nieuws, forKey: "push.nieuws") } }
    private(set) var bezig = false
    var fout: String?
    /// Uitgezet in Instellingen van iOS.
    private(set) var geweigerd = false
    @ObservationIgnored private var token = Winkel.d.string(forKey: "push.token") ?? ""
    @ObservationIgnored private var wacht: Task<Void, Never>?

    static let keuzes: [(id: String, naam: String, icoon: String)] = [("ongeval", "Ongeval of pech", "exclamationmark.triangle"), ("file", "File", "car.2"), ("dicht", "Weg of rijstrook dicht", "xmark.octagon"), ("brug", "Brug open", "water.waves"), ("werk", "Werkzaamheden", "cone")]

    func zetAan() async {
        fout = nil; bezig = true; defer { bezig = false }
        let c = UNUserNotificationCenter.current(), s = await c.notificationSettings().authorizationStatus
        let mag = s == .notDetermined ? (try? await c.requestAuthorization(options: [.alert, .sound, .badge, .carPlay])) == true : s != .denied
        geweigerd = !mag; Winkel.d.set(!mag, forKey: "push.wil"); Winkel.d.removeObject(forKey: "push.afmelden")
        guard mag else { aan = false; return }
        aan = true; UIApplication.shared.registerForRemoteNotifications()
        if !token.isEmpty { await stuur() }
    }
    func zetUit() async {
        aan = false; fout = nil; wacht?.cancel(); Winkel.d.set(false, forKey: "push.wil"); Winkel.d.set(true, forKey: "push.afmelden")
        await meldAf()
        UIApplication.shared.unregisterForRemoteNotifications(); token = ""; Winkel.d.removeObject(forKey: "push.token")
    }
    /// Zonder internet lukt afmelden niet. Dan proberen we het opnieuw bij de volgende keer openen, zodat je wegen echt gewist worden.
    private func meldAf() async {
        guard !aan, Winkel.d.bool(forKey: "push.afmelden") else { return }
        if let i = Winkel.d.string(forKey: "push.id"), let g = Sleutelbos.lees("push.geheim"), (try? await Net.stuur("api/app/weg", ["id": i, "geheim": g])) == nil { return }
        Winkel.d.removeObject(forKey: "push.afmelden")
    }
    /// Bij het openen: kloppen de toestemming en het token nog?
    func bijwerken() async {
        let s = await UNUserNotificationCenter.current().notificationSettings().authorizationStatus
        geweigerd = s == .denied
        await meldAf()
        // wie meldingen wilde maar ze eerst moest toestaan in Instellingen, hoeft hier niet nog eens te tikken
        if !aan, !geweigerd, s != .notDetermined, Winkel.d.bool(forKey: "push.wil") { await zetAan(); return }
        guard aan, !geweigerd else { return }
        UIApplication.shared.registerForRemoteNotifications()
        if Winkel.d.integer(forKey: "push.build") != Paalvinder.build || Date.now.timeIntervalSince1970 - Winkel.d.double(forKey: "push.op") > 86_400 { await stuur() }
    }
    func heeftToken(_ d: Data) { let t = d.map { String(format: "%02x", $0) }.joined(); guard t != token else { return }; token = t; Winkel.d.set(t, forKey: "push.token"); Task { await stuur() } }
    func geenToken(_ e: Error) { if aan, token.isEmpty { fout = "Aanmelden bij Apple lukt niet. Controleer je internet en probeer het opnieuw." } }

    /// Na een wijziging even wachten: wie vijf wegen aantikt, stuurt één keer.
    func gewijzigd() { guard aan else { return }; wacht?.cancel(); wacht = Task { try? await Task.sleep(for: .seconds(1)); if !Task.isCancelled { await stuur() } } }

    private var toestel: [String: Any] {
        let i = Winkel.d.string(forKey: "push.id") ?? { let n = UUID().uuidString.lowercased(); Winkel.d.set(n, forKey: "push.id"); return n }()
        let g = Sleutelbos.lees("push.geheim") ?? { let n = (UUID().uuidString + UUID().uuidString).replacingOccurrences(of: "-", with: ""); Sleutelbos.zet("push.geheim", n); return n }()
        return ["id": i, "geheim": g]
    }
    func stuur() async {
        guard aan, !token.isEmpty else { return }
        #if DEBUG
        let omgeving = "sandbox"
        #else
        let omgeving = "production"
        #endif
        do {
            _ = try await Net.stuur("api/app/toestel", toestel.merging(["pf": "ios", "token": token, "env": omgeving, "ipad": UIDevice.current.userInterfaceIdiom == .pad, "versie": Paalvinder.versie, "build": Paalvinder.build, "os": UIDevice.current.systemVersion,
                "regels": Staat.shared.regels.map(\.server), "soorten": Array(soorten), "nieuws": nieuws]) { $1 })
            Winkel.d.set(Date.now.timeIntervalSince1970, forKey: "push.op"); Winkel.d.set(Paalvinder.build, forKey: "push.build"); fout = nil
        } catch {
            // na een teruggezette reservekopie kan het geheim ontbreken: dan een nieuw nummer
            if (error as? Net.Fout)?.tekst.contains("niet van jou") == true { Winkel.d.removeObject(forKey: "push.id"); await stuur(); return }
            fout = (error as? Net.Fout)?.tekst ?? "Je wegen konden niet worden doorgegeven. We proberen het later opnieuw."; Winkel.d.set(0, forKey: "push.op")
        }
    }
    func proef() async -> String { do { _ = try await Net.stuur("api/app/test", toestel); return "Verstuurd. Hij komt zo binnen." } catch { return (error as? Net.Fout)?.tekst ?? "Geen verbinding met internet." } }
    #if DEBUG
    func voorbeeld() { aan = true }
    #endif
}

/// Het geheim van dit toestel staat in de sleutelhanger.
enum Sleutelbos {
    private static func vraag(_ k: String) -> [String: Any] { [kSecClass as String: kSecClassGenericPassword, kSecAttrService as String: Paalvinder.bundel, kSecAttrAccount as String: k] }
    static func lees(_ k: String) -> String? {
        var uit: CFTypeRef?; let q = vraag(k).merging([kSecReturnData as String: true]) { $1 }
        return SecItemCopyMatching(q as CFDictionary, &uit) == errSecSuccess ? (uit as? Data).flatMap { String(data: $0, encoding: .utf8) } : nil
    }
    static func zet(_ k: String, _ v: String) { SecItemDelete(vraag(k) as CFDictionary); SecItemAdd(vraag(k).merging([kSecValueData as String: Data(v.utf8), kSecAttrAccessible as String: kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly]) { $1 } as CFDictionary, nil) }
}

final class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    func application(_ a: UIApplication, didFinishLaunchingWithOptions o: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        let c = UNUserNotificationCenter.current(); c.delegate = self
        c.setNotificationCategories([UNNotificationCategory(identifier: "weg", actions: [], intentIdentifiers: [], options: [.allowInCarPlay])])
        return true
    }
    func application(_ a: UIApplication, didRegisterForRemoteNotificationsWithDeviceToken t: Data) { Push.shared.heeftToken(t) }
    func application(_ a: UIApplication, didFailToRegisterForRemoteNotificationsWithError e: Error) { Push.shared.geenToken(e) }
    func userNotificationCenter(_ c: UNUserNotificationCenter, willPresent n: UNNotification) async -> UNNotificationPresentationOptions { [.banner, .sound, .list] }
    func userNotificationCenter(_ c: UNUserNotificationCenter, didReceive r: UNNotificationResponse) async {
        guard let s = r.notification.request.content.userInfo["url"] as? String, let u = URL(string: s) else { return }
        await MainActor.run { if u.scheme == "https", u.host() != Paalvinder.site.host() { UIApplication.shared.open(u) } else { Staat.shared.link(u) } }
    }
}
