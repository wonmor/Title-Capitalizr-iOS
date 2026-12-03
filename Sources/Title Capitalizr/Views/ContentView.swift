//
//  ContentView.swift
//  Title Capitalizr
//
//  Created by John Seong on 2022-05-16.
//  1.7: iPad and Mac split layout (sidebar with workspaces, style guides, favourites and history;
//  editor beside a live preview), iPhone single column, keyboard shortcuts, drag and drop.
//

import SwiftUI
import TitleCaseKit
import UniformTypeIdentifiers
#if os(macOS)
import AppKit
#endif

struct ContentView: View {
    @StateObject private var model = EditorModel()
    @StateObject private var essay = EssayWorkspace()
    @ObservedObject private var store = ProStore.shared
    @ObservedObject private var library = LibraryStore.shared
    @Environment(\.horizontalSizeClass) private var hSize
    @Environment(\.scenePhase) private var phase
    @State private var showingSettings = false
    @State private var columns: NavigationSplitViewVisibility = .all
    @SceneStorage("macSidebar") private var showMacSidebar = true

    private var useSplit: Bool {
        #if os(macOS)
        return true
        #else
        return hSize == .regular
        #endif
    }

    var body: some View {
        Group {
            if useSplit { splitLayout } else { compactLayout }
        }
        .focusedSceneObject(model)
        .folioScreen()
        .sheet(isPresented: $model.showingPaywall) { PaywallView(store: store).folioSheet() }
        .sheet(isPresented: $showingSettings) { SettingsView(store: store).folioSheet() }
        .sheet(isPresented: $model.showingHistory) {
            HistoryView(library: library, onSelect: { model.restore($0); model.showingHistory = false }, showsDone: true)
                .folioScreen()
                .folioSheet()
        }
        .onOpenURL { url in
            if model.handle(url: url) { return }
            model.workspace = .essay
            if url.isFileURL { essay.load(url: url) } else { essay.load(googleDocsLink: url.absoluteString) }
        }
        .onChange(of: store.isPro) { _, _ in model.refreshAll() }
        .onChange(of: library.dictionary) { _, _ in model.refreshAll() }
        .onChange(of: phase) { _, p in
            guard p == .active else { return }
            library.reload()
            if let pending = library.takePendingInput() { model.receive(pending) }
            Task { await store.foreground() }
        }
        .onChange(of: store.paywallRequested) { _, requested in
            if requested { model.showingPaywall = true; store.paywallRequested = false }
        }
        .overlay(alignment: .bottom) { toast }
        #if os(macOS)
        .onReceive(NotificationCenter.default.publisher(for: .tcReceiveText)) { note in
            if let text = note.object as? String { model.receive(text) }
        }
        #endif
        .onAppear(perform: applyDemoEnvironment)
    }

    /// Screenshot runs: TC_DEMO_SCROLL=why|ai|preview scrolls to that panel.
    private func demoScroll(_ proxy: ScrollViewProxy) {
        guard let raw = ProcessInfo.processInfo.environment["TC_DEMO_SCROLL"] else { return }
        let parts = raw.split(separator: "@").map(String.init)
        let unit: UnitPoint = parts.count > 1 && parts[1] == "bottom" ? .bottom : .top
        Task { @MainActor in
            try? await Task.sleep(nanoseconds: 1_500_000_000)
            proxy.scrollTo(parts[0], anchor: unit)
        }
    }

    // MARK: Layouts

    @ViewBuilder
    private var splitLayout: some View {
        #if os(macOS)
        HStack(spacing: 0) {
            if showMacSidebar {
                SidebarView(model: model, library: library, store: store)
                    .frame(width: 270)
                    .transition(.move(edge: .leading))
            }
            detailColumn
        }
        .toolbar {
            ToolbarItem(placement: .navigation) {
                Button { withAnimation(.easeOut(duration: 0.2)) { showMacSidebar.toggle() } } label: {
                    Label("Sidebar", systemImage: "sidebar.left")
                }
                .help("Show or hide the sidebar")
            }
        }
        #else
        NavigationSplitView(columnVisibility: $columns) {
            SidebarView(model: model, library: library, store: store)
                .navigationSplitViewColumnWidth(min: 240, ideal: 280, max: 360)
        } detail: {
            detailColumn
        }
        .navigationSplitViewStyle(.balanced)
        #endif
    }

    private var detailColumn: some View {
            ScrollViewReader { proxy in ScrollView {
                VStack(alignment: .leading, spacing: Folio.Space.l) {
                    detailHeader
                    workspaceContent(wide: true)
                }
                .padding(Folio.Space.l)
                .frame(maxWidth: 1180)
                .frame(maxWidth: .infinity)
            }
            .background(Folio.Palette.ground)
            .onAppear { demoScroll(proxy) }
            }
            #if os(iOS)
            .scrollDismissesKeyboard(.interactively)
            .navigationBarTitleDisplayMode(.inline)
            #endif
            .toolbar { detailToolbar }
    }

    private var compactLayout: some View {
        ScrollViewReader { proxy in ScrollView {
            VStack(alignment: .leading, spacing: Folio.Space.l) {
                Masthead(onHistory: { hideKeyboard(); model.showingHistory = true },
                         onSettings: { hideKeyboard(); showingSettings = true })
                PhoneWorkspaceBar(selection: $model.workspace)
                workspaceContent(wide: false)
                Text("Title Capitalizr | Designed by John Seong")
                    .font(Folio.Typo.caption)
                    .foregroundStyle(Folio.Palette.inkSecondary)
                    .frame(maxWidth: .infinity, alignment: .center)
                    .padding(.top, Folio.Space.m)
            }
            .padding(.horizontal, Folio.Space.m + 4)
            .padding(.top, Folio.Space.m)
            .padding(.bottom, Folio.Space.xl)
            .frame(maxWidth: 720)
            .frame(maxWidth: .infinity)
        }
        .onAppear { demoScroll(proxy) }
        }
        #if os(iOS)
        .scrollDismissesKeyboard(.interactively)
        #endif
    }

    private var detailHeader: some View {
        VStack(alignment: .leading, spacing: 4) {
            SmallCaps(model.workspace.subtitle)
            Text(model.workspace.name).font(Folio.Typo.display)
                .accessibilityAddTraits(.isHeader)
        }
    }

    @ToolbarContentBuilder
    private var detailToolbar: some ToolbarContent {
        ToolbarItemGroup(placement: .primaryAction) {
            Button { model.pasteAndConvert() } label: { Label("Paste and Convert", systemImage: "doc.on.clipboard") }
                .help("Paste and Convert (Shift Command V)")
            Button { model.clear() } label: { Label("Clear", systemImage: "eraser") }
                .help("Clear (Command K)")
            if !store.isPro {
                Button { model.showingPaywall = true } label: { Label("Pro", systemImage: "lock.open") }
                    .help("See Pro plans")
            }
            #if os(iOS)
            Button { showingSettings = true } label: { Label("Settings", systemImage: "gearshape") }
            #endif
        }
    }

    @ViewBuilder
    private func workspaceContent(wide: Bool) -> some View {
        switch model.workspace {
        case .title: TitleWorkspaceView(model: model, store: store, library: library, wide: wide)
        case .suggest: SuggestView(model: model, store: store, library: library, wide: wide)
        case .compare: CompareView(model: model, store: store, library: library, wide: wide)
        case .batch: BatchView(model: model, store: store, wide: wide)
        case .tools: ToolsView(model: model, store: store, wide: wide)
        case .essay: EssayView(workspace: essay, store: store)
        }
    }

    @ViewBuilder
    private var toast: some View {
        if let text = model.flash {
            Label(text, systemImage: "checkmark")
                .font(Folio.Typo.button)
                .foregroundStyle(Folio.Palette.ground)
                .padding(.horizontal, Folio.Space.m).padding(.vertical, Folio.Space.s + 2)
                .background(Folio.Palette.ink, in: RoundedRectangle(cornerRadius: 10))
                .padding(.bottom, Folio.Space.l)
                .transition(.move(edge: .bottom).combined(with: .opacity))
                .accessibilityAddTraits(.updatesFrequently)
        }
    }

    /// Screenshot and UI smoke hooks (environment variables, never set in release use):
    /// TC_DEMO_MODE=title|batch|tools|essay, TC_DEMO_TITLE, TC_DEMO_GUIDE, TC_DEMO_BATCH, TC_DEMO_TOOLS,
    /// TC_DEMO_TOOL, TC_DEMO_SAMPLE=1, TC_DEMO_STYLE (essay), TC_DEMO_SHOW_SETTINGS, TC_DEMO_PAYWALL, TC_DEMO_HISTORY.
    private func applyDemoEnvironment() {
        let env = ProcessInfo.processInfo.environment
        #if os(macOS) && DEBUG
        if let size = env["TC_DEMO_WINDOW"]?.split(separator: "x").compactMap({ Double($0) }), size.count == 2 {
            Task { @MainActor in
                for _ in 0..<40 {
                    try? await Task.sleep(nanoseconds: 250_000_000)
                    if let w = NSApp.windows.first(where: { $0.isVisible && $0.frame.width > 600 }) {
                        w.setContentSize(NSSize(width: size[0], height: size[1]))
                        w.setFrameOrigin(NSPoint(x: 40, y: 40))
                        break
                    }
                }
            }
        }
        #endif
        if let m = env["TC_DEMO_MODE"], let parsed = Workspace(rawValue: m) { model.workspace = parsed }
        if let g = env["TC_DEMO_GUIDE"], let guide = StyleGuide(rawValue: g) { model.guide = guide }
        if let w = env["TC_DEMO_WORK"].flatMap(WorkType.init(rawValue:)) { model.workType = w }
        if let f = env["TC_DEMO_FIELD"].flatMap(Field.init(rawValue:)) { model.field = f }
        if let a = env["TC_DEMO_AUDIENCE"] { model.audience = a }
        if let g = env["TC_DEMO_GUIDE"], let guide = StyleGuide(rawValue: g) { model.guide = guide }
        if let t = env["TC_DEMO_TITLE"], model.input.isEmpty { model.input = t }
        if let c = env["TC_DEMO_COMPARE"] { model.compareGuides = c.split(separator: ",").compactMap { StyleGuide(rawValue: String($0)) } }
        if env["TC_DEMO_PICKER"] == "1" { model.showingGuidePicker = true }
        if let i = env["TC_DEMO_WORD"].flatMap(Int.init) {
            Task { @MainActor in try? await Task.sleep(nanoseconds: 400_000_000); model.selectedWord = i }
        }
        if let b = env["TC_DEMO_BATCH"] { model.batchInput = b.replacingOccurrences(of: "\\n", with: "\n") }
        if env["TC_DEMO_BATCH_DOC"] == "1" { model.batchOptions.mode = .headings }
        if env["TC_DEMO_BATCH_CSV"] == "1" { model.batchOptions.mode = .csvColumn; model.batchOptions.csvColumn = Int(env["TC_DEMO_BATCH_COL"] ?? "0") ?? 0 }
        if let t = env["TC_DEMO_TOOLS"] { model.toolsInput = t.replacingOccurrences(of: "\\n", with: "\n") }
        if let t = env["TC_DEMO_TOOL"], let tool = TextTool(rawValue: t) { model.tool = tool }
        if env["TC_DEMO_SAMPLE"] == "1", !essay.hasDocument { essay.loadSample() }
        if let s = env["TC_DEMO_STYLE"], let style = EssayStyle(rawValue: s) { essay.style = style }
        if env["TC_DEMO_SHOW_SETTINGS"] == "1" { showingSettings = true }
        if env["TC_DEMO_PAYWALL"] == "1" { model.showingPaywall = true }
        if env["TC_DEMO_HISTORY"] == "1" { model.showingHistory = true }
        if let seed = env["TC_DEMO_SEED_HISTORY"] {
            // "guide|input;guide|input*" (a trailing * marks a favourite)
            for item in seed.split(separator: ";").reversed() {
                let parts = item.split(separator: "|", maxSplits: 1).map(String.init)
                guard parts.count == 2, let g = StyleGuide(rawValue: parts[0]) else { continue }
                let fav = parts[1].hasSuffix("*")
                let text = fav ? String(parts[1].dropLast()) : parts[1]
                let out = TitleCaseEngine.apply(text, guide: g)
                library.record(input: text, output: out, guide: g)
                if fav, !library.isFavorite(output: out, guide: g) { library.toggleFavorite(input: text, output: out, guide: g) }
            }
        }
        if let words = env["TC_DEMO_DICTIONARY"] { words.split(separator: ",").forEach { library.addWord(String($0)) } }
    }
}

// MARK: - Masthead (iPhone)

struct Masthead: View {
    var onHistory: () -> Void
    var onSettings: () -> Void

    var body: some View {
        HStack(alignment: .center, spacing: 12) {
            Image("AppIconPreview")
                .resizable()
                .frame(width: 40, height: 40)
                .clipShape(RoundedRectangle(cornerRadius: 9))
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 0) {
                Text("Title Capitalizr").font(Folio.Typo.serif(24, weight: .semibold, relativeTo: .title2))
                SmallCaps("Titles by the book")
            }
            .lineLimit(1)
            .minimumScaleFactor(0.7)
            .accessibilityElement(children: .combine)
            .accessibilityLabel("Title Capitalizr")
            .accessibilityAddTraits(.isHeader)
            Spacer(minLength: 0)
            glyphButton("clock.arrow.circlepath", "History", action: onHistory)
            glyphButton("gearshape", "Settings", action: onSettings)
        }
    }

    private func glyphButton(_ glyph: String, _ label: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: glyph)
                .font(.system(size: 18))
                .foregroundStyle(Folio.Palette.ink)
                .frame(width: Folio.tapTarget, height: Folio.tapTarget)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(label)
    }
}

/// iPhone: workspaces as a scrolling row of glyph + name tabs with an ink-blue underline.
struct PhoneWorkspaceBar: View {
    @Binding var selection: Workspace

    var body: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 18) {
                ForEach(Workspace.allCases) { w in
                    let on = w == selection
                    Button { selection = w } label: {
                        VStack(spacing: 5) {
                            Label(w.shortName, systemImage: w.systemImage)
                                .font(Folio.Typo.font(15, weight: on ? .semibold : .regular, relativeTo: .callout))
                                .foregroundStyle(on ? Folio.Palette.blue : Folio.Palette.inkSecondary)
                            (on ? Folio.Palette.blue : Color.clear).frame(height: 2)
                        }
                        .fixedSize()
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityIdentifier("mode-\(w.shortName)")
                    .accessibilityAddTraits(on ? .isSelected : [])
                }
            }
            .padding(.horizontal, 2)
        }
        .overlay(alignment: .bottom) { HRule() }
    }
}

// MARK: - Sidebar (iPad, Mac)

struct SidebarView: View {
    @ObservedObject var model: EditorModel
    @ObservedObject var library: LibraryStore
    @ObservedObject var store: ProStore

    var body: some View {
        #if os(macOS)
        macBody
        #else
        listBody
        #endif
    }

    #if os(macOS)
    /// Mac: a plain Bauhaus column (no vibrancy material), same sections as the iPad list.
    private var macBody: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Folio.Space.l) {
                macSection("Workspaces") {
                    ForEach(Workspace.allCases) { w in
                        macRow(selected: model.workspace == w) { model.workspace = w } label: {
                            Label(w.name, systemImage: w.systemImage).font(Folio.Typo.bodyBold)
                        }
                    }
                }
                ForEach(GuideFamily.allCases) { fam in
                macSection(fam.displayName) {
                    ForEach(StyleGuide.pickerOrder.filter { $0.family == fam }) { g in
                        macRow(selected: false) { model.workspace = .title; model.choose(g) } label: {
                            HStack(spacing: 6) {
                                Image(systemName: "checkmark").font(.system(size: 11, weight: .bold))
                                    .foregroundStyle(Folio.Palette.blue).opacity(g == model.guide ? 1 : 0).frame(width: 14)
                                Text(g.displayName).font(Folio.Typo.body)
                                Spacer(minLength: 0)
                                if !store.isUnlocked(g) { Image(systemName: "lock").font(.system(size: 11)).foregroundStyle(Folio.Palette.redInk) }
                            }
                        }
                        .accessibilityLabel(g.displayName + (store.isUnlocked(g) ? "" : ", Pro"))
                    }
                }
                }
                if !library.favorites.isEmpty {
                    macSection("Favourites") { ForEach(library.favorites) { e in macEntry(e) } }
                }
                macSection("History") {
                    if library.recents.isEmpty {
                        Text("Copied titles appear here.").font(Folio.Typo.caption).foregroundStyle(Folio.Palette.inkSecondary)
                    }
                    ForEach(library.recents.prefix(40)) { e in macEntry(e) }
                }
            }
            .padding(.horizontal, Folio.Space.m)
            .padding(.vertical, Folio.Space.m)
        }
        .background(Folio.Palette.groundSoft)
        .overlay(alignment: .trailing) { VRule(thickness: Folio.Rule.regular) }
    }

    private func macSection<C: View>(_ title: String, @ViewBuilder content: () -> C) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            header(title)
            HRule().padding(.bottom, 4)
            content()
        }
    }

    private func macRow<L: View>(selected: Bool, action: @escaping () -> Void, @ViewBuilder label: () -> L) -> some View {
        Button(action: action) {
            label()
                .foregroundStyle(selected ? Folio.Palette.ground : Folio.Palette.ink)
                .padding(.horizontal, 8).padding(.vertical, 5)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(selected ? Folio.Palette.blue : Color.clear)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }

    private func macEntry(_ e: HistoryEntry) -> some View {
        macRow(selected: false) { model.restore(e) } label: {
            VStack(alignment: .leading, spacing: 1) {
                Text(e.output).font(Folio.Typo.prose).lineLimit(2)
                Text(e.guide.shortName.uppercased()).font(Folio.Typo.section).tracking(1).foregroundStyle(Folio.Palette.inkSecondary)
            }
        }
        .draggable(e.output)
        .contextMenu {
            Button { Platform.copyToClipboard(e.output) } label: { Label("Copy", systemImage: "doc.on.doc") }
            Button { library.toggleFavorite(e) } label: {
                Label(e.favorite ? "Remove from Favourites" : "Add to Favourites", systemImage: e.favorite ? "star.slash" : "star")
            }
            Button(role: .destructive) { library.delete(e) } label: { Label("Delete", systemImage: "trash") }
        }
    }
    #endif

    /// iPad: a sidebar list with square Bauhaus rows (blue field for the current workspace, no
    /// rounded system capsule), pointer hover on every row, drag out and context menus on entries.
    private var listBody: some View {
        List {
            Section {
                ForEach(Workspace.allCases) { w in
                    padRow(selected: model.workspace == w) { model.workspace = w } label: {
                        Label(w.name, systemImage: w.systemImage).font(Folio.Typo.bodyBold)
                    }
                    .accessibilityIdentifier("sidebar-\(w.rawValue)")
                    .accessibilityAddTraits(model.workspace == w ? .isSelected : [])
                }
            } header: { header("Workspaces") }

            ForEach(GuideFamily.allCases) { fam in
            Section {
                ForEach(StyleGuide.pickerOrder.filter { $0.family == fam }) { g in
                    padRow(selected: false) { model.workspace = .title; model.choose(g) } label: {
                        HStack {
                            Image(systemName: "checkmark")
                                .font(.system(size: 13, weight: .bold))
                                .foregroundStyle(Folio.Palette.blue)
                                .opacity(g == model.guide ? 1 : 0)
                                .frame(width: 18)
                            Text(g.displayName).font(Folio.Typo.body)
                            Spacer()
                            if !store.isUnlocked(g) { Image(systemName: "lock").font(.caption).foregroundStyle(Folio.Palette.redInk) }
                        }
                    }
                    .accessibilityLabel(g.displayName + (store.isUnlocked(g) ? "" : ", Pro"))
                    .accessibilityAddTraits(g == model.guide ? .isSelected : [])
                }
            } header: { header(fam.displayName) }
            }

            if !library.favorites.isEmpty {
                Section {
                    ForEach(library.favorites) { e in entryRow(e) }
                } header: { header("Favourites") }
            }

            Section {
                if library.recents.isEmpty {
                    Text("Copied titles appear here.").font(Folio.Typo.caption).foregroundStyle(Folio.Palette.inkSecondary)
                        .listRowBackground(Color.clear)
                }
                ForEach(library.recents.prefix(40)) { e in entryRow(e) }
            } header: { header("History") }
        }
        .listStyle(.sidebar)
        .scrollContentBackground(.hidden)
        .background(Folio.Palette.groundSoft)
        .navigationTitle("Title Capitalizr")
    }

    private func padRow<L: View>(selected: Bool, action: @escaping () -> Void, @ViewBuilder label: () -> L) -> some View {
        Button(action: action) {
            label()
                .foregroundStyle(selected ? Folio.Palette.ground : Folio.Palette.ink)
                .frame(maxWidth: .infinity, minHeight: 30, alignment: .leading)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .pointerHover()
        .listRowBackground(RoundedRectangle(cornerRadius: 9).fill(selected ? Folio.Palette.blue : Color.clear).padding(.horizontal, 10))
    }

    private func header(_ text: String) -> some View {
        SmallCaps(text)
    }

    private func entryRow(_ e: HistoryEntry) -> some View {
        padRow(selected: false) { model.restore(e) } label: {
            VStack(alignment: .leading, spacing: 2) {
                Text(e.output).font(Folio.Typo.prose).lineLimit(2)
                Text(e.guide.shortName.uppercased()).font(Folio.Typo.section).tracking(1).foregroundStyle(Folio.Palette.inkSecondary)
            }
        }
        .draggable(e.output)
        .contextMenu {
            Button { Platform.copyToClipboard(e.output) } label: { Label("Copy", systemImage: "doc.on.doc") }
            Button { library.toggleFavorite(e) } label: {
                Label(e.favorite ? "Remove from Favourites" : "Add to Favourites", systemImage: e.favorite ? "star.slash" : "star")
            }
            Button(role: .destructive) { library.delete(e) } label: { Label("Delete", systemImage: "trash") }
        }
        .swipeActions {
            Button(role: .destructive) { library.delete(e) } label: { Label("Delete", systemImage: "trash") }
            Button { library.toggleFavorite(e) } label: { Label("Favourite", systemImage: e.favorite ? "star.slash" : "star") }
                .tint(Folio.Palette.yellow)
        }
    }
}
