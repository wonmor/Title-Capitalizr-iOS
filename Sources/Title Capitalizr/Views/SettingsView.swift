//
//  SettingsView.swift
//  Title Capitalizr
//
//  Feature switches, Pro status and the privacy note.
//

import SwiftUI
import TitleCaseKit

struct SettingsView: View {
    @ObservedObject var store: ProStore
    @AppStorage(SettingsKeys.aiFeaturesEnabled) private var aiFeaturesEnabled = true
    @AppStorage(SettingsKeys.alternativesEnabled) private var alternativesEnabled = true
    @AppStorage(SettingsKeys.grammarChecksEnabled) private var grammarChecksEnabled = true
    @AppStorage(SettingsKeys.spellingChecksEnabled) private var spellingChecksEnabled = true
    @AppStorage(SettingsKeys.whyPanelEnabled) private var whyEnabled = true

    @AppStorage(AppearanceChoice.key) private var appearance = AppearanceChoice.system.rawValue
    @Environment(\.dismiss) private var dismiss
    @State private var showingPaywall = false
    @ObservedObject private var library = LibraryStore.shared
    @State private var linkCode: OrchestrLink.Code?
    @State private var linkTask: Task<Void, Never>?
    @State private var linkMessage: String?
    @Environment(\.openURL) private var openURL
    private let availability = SmartCapitalizer.systemAvailability()

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Folio.Space.l) {
                #if os(iOS)
                HStack {
                    Text("Settings").font(Folio.Typo.title)
                    Spacer()
                    TagButton(title: "Done", filled: true) { dismiss() }
                }
                #endif

                section("Pro") {
                    HStack(spacing: Folio.Space.m - 4) {
                        GlyphTile(systemImage: store.isPro ? "checkmark" : "lock", fill: store.isPro ? Folio.Palette.blue : Folio.Palette.red)
                        Text(proText)
                            .font(Folio.Typo.body).fixedSize(horizontal: false, vertical: true)
                        Spacer(minLength: 0)
                    }
                    HStack(spacing: Folio.Space.s) {
                        if !store.isPro { TagButton(title: "See plans", systemImage: "lock.open", filled: true) { showingPaywall = true } }
                        TagButton(title: "Restore purchases", systemImage: "arrow.clockwise") { Task { await store.restore() } }
                        Spacer(minLength: 0)
                    }
                    if let m = store.message { Text(m).font(Folio.Typo.caption) }
                }

                section("Appearance") {
                    Segmented(options: AppearanceChoice.allCases.map { ($0.rawValue, $0.name) }, selection: $appearance, identifierPrefix: "appearance")
                    note("Paper in light, night paper in dark. System follows your device.")
                }

                section("Orchestr account") { accountSection }

                section("Custom dictionary") {
                    DictionaryEditor(library: library, store: store)
                }

                section(Platform.isMac ? "Shortcuts and Services" : "Shortcuts and sharing") {
                    note(Platform.isMac
                         ? "Pro adds Title Capitalizr actions to Shortcuts and a Services menu item (select text in any app, then Services, Title Case with Title Capitalizr). Both use the style guide you picked last: \(library.snapshot.lastGuide.displayName)."
                         : "Pro adds Title Capitalizr actions to Shortcuts and Siri. In any app, share selected text to Title Capitalizr to convert it; add the Recent Titles widget to your Home Screen. Actions use the style guide you picked last: \(library.snapshot.lastGuide.displayName).")
                }

                section("Apple Intelligence") {
                    HStack(spacing: 10) {
                        Image(systemName: availability.isAvailable ? "checkmark.seal" : "exclamationmark.triangle")
                            .foregroundStyle(availability.isAvailable ? Folio.Palette.blue : Folio.Palette.redInk)
                        Text(availability.isAvailable ? "Ready on this device" : "Not available").font(Folio.Typo.bodyBold)
                    }
                    Checkbox(label: "Title suggestions and rewrites", systemImage: "sparkles", isOn: $aiFeaturesEnabled)
                    note(availability.isAvailable
                         ? "Suggest uses the on-device Apple Intelligence model to propose titles for the kind of work you pick, and to shorten, clarify or add subtitles. The model only proposes wording: Title Capitalizr's own rules capitalize every suggestion. Free: \(SuggestQuota.freePerDay) suggestions a day. Pro: unlimited, plus headline polish, grammar fix and Smart Capitalize. Nothing is sent off your device."
                         : "Why: \(availability.message) Apple Intelligence needs a supported iPhone, iPad or Mac with iOS 26, iPadOS 26 or macOS 26 or later, the feature turned on in Settings, and a supported language. Until then, Suggest offers rule-based title variants (templates, no AI), and every style guide works as usual.")
                }

                section("Checks") {
                    Checkbox(label: "Spelling", systemImage: "textformat.abc.dottedunderline", isOn: $spellingChecksEnabled)
                    Checkbox(label: "Grammar suggestions", systemImage: "text.book.closed", isOn: $grammarChecksEnabled)
                    Checkbox(label: "Show why each word is cased", systemImage: "questionmark.circle", isOn: $whyEnabled)
                    note("Spelling uses the system dictionary. Grammar looks for a/an mistakes, doubled words, missing apostrophes, first-word capitalization and subject-verb agreement. Nothing changes until you tap Fix.")
                }

                section("Privacy") {
                    HStack(alignment: .top, spacing: Folio.Space.m - 4) {
                        Image(systemName: "lock.shield").font(.system(size: 18, weight: .semibold))
                        Text("Titles and essays are processed on your device and never uploaded. Network requests: downloading a Google Doc when you paste its link, and, only if you link an Orchestr account, checking that link.")
                            .font(Folio.Typo.body).fixedSize(horizontal: false, vertical: true)
                    }
                }

                Text("Developed and designed by John Seong")
                    .font(Folio.Typo.caption).foregroundStyle(Folio.Palette.inkSecondary)
            }
            .padding(Folio.Space.l)
        }
        .folioScreen()
        .sheet(isPresented: $showingPaywall) { PaywallView(store: store).folioSheet() }
        .onDisappear { linkTask?.cancel() }
    }

    private var proText: String {
        guard store.isPro else { return "Free: one title at a time in APA 7 and MLA 9, with every word explained. Pro unlocks all 19 guides, compare, batch and document mode, unlimited suggestions, the exceptions dictionary, export, Shortcuts actions and the essay formatter." }
        switch store.grantedBy {
        case "allaccess": return "Pro is active through Orchestr All Access."
        default: return "Pro is active: every style guide and tool is unlocked."
        }
    }

    @ViewBuilder
    private var accountSection: some View {
        if let claims = store.link.claims {
            note("Linked\(claims.em.map { " as \($0)" } ?? ""). Orchestr All Access bought in any Orchestr app unlocks Pro here.")
            HStack(spacing: Folio.Space.s) {
                TagButton(title: "Unlink", systemImage: "minus.circle") { Task { await store.link.unlink(); await store.refresh() } }
                TagButton(title: "Delete account", systemImage: "person.crop.circle.badge.xmark") { openURL(OrchestrLink.deleteAccountURL) }
                Spacer(minLength: 0)
            }
        } else if let code = linkCode {
            VStack(alignment: .leading, spacing: Folio.Space.s) {
                Text(code.userCode).font(Folio.Typo.font(30, weight: .bold, relativeTo: .title)).tracking(3).textSelection(.enabled)
                note("Approve this code on the page that opened. This screen updates by itself.")
                HStack(spacing: Folio.Space.s) {
                    TagButton(title: "Open page again", systemImage: "safari") { openURL(code.url) }
                    TagButton(title: "Cancel", systemImage: "xmark") { linkTask?.cancel(); linkCode = nil }
                    Spacer(minLength: 0)
                }
            }
        } else {
            note("Optional. Link a free Orchestr account to use Orchestr All Access from your other Orchestr apps here. Not needed to buy or use Pro.")
            TagButton(title: "Link Orchestr account", systemImage: "link") { startLink() }
        }
        if let linkMessage { Text(linkMessage).font(Folio.Typo.caption) }
    }

    private func startLink() {
        linkMessage = nil
        linkTask?.cancel()
        linkTask = Task { @MainActor in
            do {
                let code = try await store.link.start()
                linkCode = code
                openURL(code.url)
                try await store.link.waitForApproval(code)
                linkCode = nil
                await store.restore()
                linkMessage = store.isPro ? "Linked. Pro is active." : "Linked."
            } catch is CancellationError {
                linkCode = nil
            } catch {
                linkCode = nil
                linkMessage = "Linking didn't finish: \(error.localizedDescription)"
            }
        }
    }

    private func section<Content: View>(_ title: String, @ViewBuilder content: () -> Content) -> some View {
        VStack(alignment: .leading, spacing: Folio.Space.s) {
            SectionTitle(title)
            content()
        }
    }

    private func note(_ text: String) -> some View {
        Text(text).font(Folio.Typo.caption).foregroundStyle(Folio.Palette.inkSecondary).fixedSize(horizontal: false, vertical: true)
    }
}
