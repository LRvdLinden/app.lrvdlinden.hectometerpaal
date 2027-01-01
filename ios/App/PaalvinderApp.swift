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
struct PaalvinderApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var delegate
    @AppStorage("ui.weergave") private var weergave: AppearanceSetting = .system
    @State private var staat = Staat.shared
    var body: some Scene {
        WindowGroup { Hoofd().environment(staat).environment(Hier.shared).environment(\.locale, Locale(identifier: "nl_NL")).tint(Theme.accent).preferredColorScheme(weergave.colorScheme) }
    }
}

enum AppearanceSetting: String, CaseIterable, Identifiable {
    case system, light, dark
    var id: String { rawValue }
    var label: LocalizedStringKey { switch self { case .system: "Automatisch"; case .light: "Licht"; case .dark: "Donker" } }
    var colorScheme: ColorScheme? { switch self { case .system: nil; case .light: .light; case .dark: .dark } }
}

struct Hoofd: View {
    @Environment(Staat.self) private var staat
    @Environment(\.scenePhase) private var fase
    @AppStorage("onboarding.done") private var klaar = false
    @State private var splash = true
    #if DEBUG
    private let demo = Demo.scherm
    #else
    private let demo: String? = nil
    #endif
    private var welkom: Bool { demo == nil ? !klaar : demo!.hasPrefix("welkom") }

    var body: some View {
        @Bindable var staat = staat
        ZStack {
            TabView(selection: $staat.tab) {
                NuScherm().tabItem { Label("Nu", systemImage: "signpost.right.fill") }.tag(Tab.nu)
                KaartScherm().tabItem { Label("Kaart", systemImage: "map.fill") }.tag(Tab.kaart)
                MeldingenScherm().tabItem { Label("Meldingen", systemImage: "bell.fill") }.tag(Tab.meldingen)
                Instellingen().tabItem { Label("Instellingen", systemImage: "gearshape.fill") }.tag(Tab.instellingen)
            }
            .glazenBalk()
            .sensoryFeedback(.selection, trigger: staat.tab)
            if welkom { Welkom { withAnimation(.easeOut(duration: 0.35)) { klaar = true }; Hier.shared.start("app") }.transition(.opacity).zIndex(2) }
            if splash { Splash().transition(.opacity).zIndex(3) }
        }
        .sheet(item: $staat.open) { p in PaalBlad(paal: p) }
        .fullScreenCover(isPresented: $staat.hulp) { HulpScherm() }
        .onOpenURL { staat.link($0) }
        .reviewPrompt(isCalm: klaar && !splash && staat.open == nil && !staat.hulp && demo == nil)
        .task {
            #if DEBUG
            Demo.start(staat)
            #endif
            try? await Task.sleep(for: .milliseconds(demo == "splash" ? 30_000 : 1150))
            withAnimation(.easeOut(duration: 0.3)) { splash = false }
        }
        .task(id: fase) {
            guard demo == nil, klaar else { return }
            if fase == .active { Hier.shared.start("app"); await Push.shared.bijwerken() }
            else if fase == .background { Hier.shared.stop("app"); WidgetCenter.shared.reloadAllTimelines() }
        }
    }
}

/// Begint precies als het startscherm (groen vlak): het bord klapt op en telt door tot de paal van het icoon.
struct Splash: View {
    @State private var op = false
    @State private var hm = 845
    @Environment(\.accessibilityReduceMotion) private var rustig
    var body: some View {
        ZStack(alignment: .bottom) {
            Theme.groen
            // de berm en de weg
            VStack(spacing: 0) {
                Rectangle().fill(.white.opacity(0.9)).frame(height: 5)
                ZStack { Theme.asfalt; HStack(spacing: 34) { ForEach(0..<9, id: \.self) { _ in Capsule().fill(.white).frame(width: 46, height: 6) } }.offset(x: op ? -80 : 60) }.frame(height: 150)
            }
            VStack(spacing: -2) {
                Bord(bord: BordTekst(weg: "A1", zijde: 1, hm: hm, letter: "")).frame(width: 270)
                    .overlay(RoundedRectangle(cornerRadius: 20, style: .continuous).stroke(.white.opacity(0.35), lineWidth: 2))
                    .shadow(color: .black.opacity(0.3), radius: 16, y: 10)
                    .rotation3DEffect(.degrees(op || rustig ? 0 : 88), axis: (1, 0, 0), anchor: .bottom, perspective: 0.5)
                HStack(spacing: 130) { ForEach(0..<2, id: \.self) { _ in Rectangle().fill(Color(vast: 0xC7CFCA)).frame(width: 13, height: 190) } }
            }
            .padding(.bottom, 150)
        }
        .ignoresSafeArea().accessibilityHidden(true)
        .task {
            if rustig { hm = 865; op = true; return }
            withAnimation(.spring(duration: 0.5, bounce: 0.35)) { op = true }
            for h in stride(from: 847, through: 865, by: 2) { try? await Task.sleep(for: .milliseconds(55)); hm = h }
        }
    }
}
