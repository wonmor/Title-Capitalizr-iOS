//
//  Folio.swift
//  Title Capitalizr
//
//  "Folio", the 2026-12 design language: a calm, document-first writing tool. A paper canvas in light
//  and dark, serif type for the words being worked on (New York), the system sans for chrome, hairline
//  rules, 12 pt sheets and small-caps labels. Line glyphs (SF Symbols) for every icon, never
//  decorative shapes; the app icon is the only brand mark. Shared with the share extension.
//

import SwiftUI
#if canImport(UIKit)
import UIKit
#elseif canImport(AppKit)
import AppKit
#endif

enum Folio {
    enum Palette {
        /// Page background. Paper #F6F3EC / night #15140F.
        static let ground = Color.dynamic(light: 0xF6F3EC, dark: 0x15140F)
        /// The writing surface. #FFFDF8 / #1F1D18.
        static let card = Color.dynamic(light: 0xFFFDF8, dark: 0x1F1D18)
        /// Sidebar and quiet fields. #EFEADF / #1A1914.
        static let groundSoft = Color.dynamic(light: 0xEFEADF, dark: 0x1A1914)
        static let ink = Color.dynamic(light: 0x1E1C18, dark: 0xECE6D8)
        /// 6.6:1 on paper.
        static let inkSecondary = Color.dynamic(light: 0x5F594E, dark: 0xA59E8F)
        static let inkDisabled = Color.dynamic(light: 0x9A9384, dark: 0x6B655A)
        /// Hairlines and sheet borders.
        static let rule = Color.dynamic(light: 0xDCD4C4, dark: 0x39352C)
        /// Ink blue: actions, selection, links. 9.4:1 on paper.
        static let blue = Color.dynamic(light: 0x23407A, dark: 0x9BB6EC)
        static var accent: Color { blue }
        /// Text on accent and oxblood fills.
        static let onAccent = Color.dynamic(light: 0xFFFDF8, dark: 0x15140F)
        /// Marker wash behind the word being explained.
        static let yellow = Color.dynamic(light: 0xF4E6A8, dark: 0x4A3F17)
        static var highlight: Color { yellow }
        /// Oxblood: Pro marks and destructive actions.
        static let red = Color.dynamic(light: 0x8E2C22, dark: 0xE58A7C)
        static let redInk = Color.dynamic(light: 0x8E2C22, dark: 0xE58A7C)
    }

    enum Typo {
        /// System font scaled with Dynamic Type from a base size at a text style; serif uses New York.
        static func font(_ size: CGFloat, weight: Font.Weight = .regular, relativeTo style: Font.TextStyle = .body, serif: Bool = false) -> Font {
            #if canImport(UIKit)
            var f = UIFont.systemFont(ofSize: size, weight: weight.uiWeight)
            if serif, let d = f.fontDescriptor.withDesign(.serif) { f = UIFont(descriptor: d, size: size) }
            return Font(UIFontMetrics(forTextStyle: style.uiStyle).scaledFont(for: f))
            #else
            return .system(size: size, weight: weight, design: serif ? .serif : .default)
            #endif
        }
        static func serif(_ size: CGFloat, weight: Font.Weight = .regular, relativeTo style: Font.TextStyle = .body) -> Font {
            font(size, weight: weight, relativeTo: style, serif: true)
        }
        static var display: Font { serif(34, weight: .semibold, relativeTo: .largeTitle) }
        static var title: Font { serif(24, weight: .semibold, relativeTo: .title2) }
        static var section: Font { font(11.5, weight: .semibold, relativeTo: .caption) }
        static var body: Font { font(16, relativeTo: .body) }
        static var bodyBold: Font { font(16, weight: .semibold, relativeTo: .body) }
        static var caption: Font { font(13, relativeTo: .footnote) }
        static var button: Font { font(15, weight: .semibold, relativeTo: .callout) }
        /// The capitalized title on the sheet.
        static var result: Font { serif(30, weight: .semibold, relativeTo: .title) }
        static var resultLarge: Font { serif(38, weight: .semibold, relativeTo: .largeTitle) }
        /// What the writer types.
        static var editor: Font { serif(21, relativeTo: .title3) }
        static var prose: Font { serif(16, relativeTo: .body) }
    }

    enum Space {
        static let xs: CGFloat = 4
        static let s: CGFloat = 8
        static let m: CGFloat = 16
        static let l: CGFloat = 24
        static let xl: CGFloat = 32
    }

    enum Rule {
        static let thin: CGFloat = 0.5
        static let regular: CGFloat = 1
        static let thick: CGFloat = 1
        static let heavy: CGFloat = 1
    }

    static let radius: CGFloat = 12
    static let controlRadius: CGFloat = 9
    static let tapTarget: CGFloat = 44

    /// Kept for the share extension and widgets, which still bundle Jost; the app no longer uses it.
    static func registerFonts() {}
}

extension Color {
    static func dynamic(light: UInt32, dark: UInt32) -> Color {
        func comps(_ v: UInt32) -> (CGFloat, CGFloat, CGFloat) {
            (CGFloat((v >> 16) & 0xFF) / 255, CGFloat((v >> 8) & 0xFF) / 255, CGFloat(v & 0xFF) / 255)
        }
        let l = comps(light), d = comps(dark)
        #if canImport(UIKit)
        return Color(UIColor { t in
            let c = t.userInterfaceStyle == .dark ? d : l
            return UIColor(red: c.0, green: c.1, blue: c.2, alpha: 1)
        })
        #else
        return Color(NSColor(name: nil) { a in
            let c = a.bestMatch(from: [.darkAqua, .aqua]) == .darkAqua ? d : l
            return NSColor(srgbRed: c.0, green: c.1, blue: c.2, alpha: 1)
        })
        #endif
    }
}

#if canImport(UIKit)
private extension Font.Weight {
    var uiWeight: UIFont.Weight {
        switch self {
        case .ultraLight: return .ultraLight
        case .thin: return .thin
        case .light: return .light
        case .medium: return .medium
        case .semibold: return .semibold
        case .bold: return .bold
        case .heavy: return .heavy
        case .black: return .black
        default: return .regular
        }
    }
}

private extension Font.TextStyle {
    var uiStyle: UIFont.TextStyle {
        switch self {
        case .largeTitle: return .largeTitle
        case .title: return .title1
        case .title2: return .title2
        case .title3: return .title3
        case .headline: return .headline
        case .subheadline: return .subheadline
        case .callout: return .callout
        case .footnote: return .footnote
        case .caption: return .caption1
        case .caption2: return .caption2
        default: return .body
        }
    }
}
#endif

// MARK: - Primitives

struct HRule: View {
    var thickness: CGFloat = Folio.Rule.regular
    var color: Color = Folio.Palette.rule
    var body: some View { color.frame(height: max(thickness, 0.5)).accessibilityHidden(true) }
}

struct VRule: View {
    var thickness: CGFloat = Folio.Rule.regular
    var body: some View { Folio.Palette.rule.frame(width: max(thickness, 0.5)).accessibilityHidden(true) }
}

/// Small-caps label with a hairline beneath.
struct SectionTitle<Accessory: View>: View {
    let text: String
    let accessory: Accessory

    init(_ text: String, @ViewBuilder accessory: () -> Accessory) {
        self.text = text
        self.accessory = accessory()
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack(alignment: .lastTextBaseline) {
                SmallCaps(text)
                Spacer(minLength: Folio.Space.s)
                accessory
            }
            HRule()
        }
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(.isHeader)
    }
}

extension SectionTitle where Accessory == EmptyView {
    init(_ text: String) { self.init(text) { EmptyView() } }
}

/// Uppercase tracked label in the secondary ink.
struct SmallCaps: View {
    let text: String
    var color: Color = Folio.Palette.inkSecondary
    init(_ text: String, color: Color = Folio.Palette.inkSecondary) { self.text = text; self.color = color }
    var body: some View {
        Text(text.uppercased()).font(Folio.Typo.section).tracking(1.2).foregroundStyle(color).lineLimit(1)
    }
}

/// Wide button: ink blue (primary/action), outlined (secondary), oxblood (Pro).
struct BarButton: View {
    enum Kind { case primary, action, secondary, pro }
    let title: String
    var systemImage: String? = nil
    var kind: Kind = .primary
    var action: () -> Void
    @Environment(\.isEnabled) private var isEnabled

    var body: some View {
        Button(action: action) {
            FitLabel(title: title, systemImage: systemImage, font: Folio.Typo.button, tracking: 0,
                     glyphSize: 15, spacing: Folio.Space.s)
            .foregroundStyle(foreground)
            .padding(.horizontal, Folio.Space.m)
            .frame(maxWidth: .infinity, minHeight: Folio.tapTarget)
            .background(background, in: RoundedRectangle(cornerRadius: Folio.controlRadius))
            .overlay {
                if kind == .secondary {
                    RoundedRectangle(cornerRadius: Folio.controlRadius).stroke(Folio.Palette.rule, lineWidth: 1)
                }
            }
            .contentShape(RoundedRectangle(cornerRadius: Folio.controlRadius))
        }
        .buttonStyle(.plain)
        .pointerHover()
    }

    private var foreground: Color {
        guard isEnabled else { return Folio.Palette.inkDisabled }
        switch kind {
        case .secondary: return Folio.Palette.ink
        case .primary, .action, .pro: return Folio.Palette.onAccent
        }
    }

    private var background: Color {
        guard isEnabled else { return kind == .secondary ? Folio.Palette.card : Folio.Palette.groundSoft }
        switch kind {
        case .primary, .action: return Folio.Palette.blue
        case .secondary: return Folio.Palette.card
        case .pro: return Folio.Palette.red
        }
    }
}

/// Small rounded button for inline actions.
struct TagButton: View {
    let title: String
    var systemImage: String? = nil
    var filled = false
    var action: () -> Void
    @Environment(\.isEnabled) private var isEnabled

    var body: some View {
        Button(action: action) {
            FitLabel(title: title, systemImage: systemImage, font: Folio.Typo.font(14, weight: .medium, relativeTo: .footnote),
                     tracking: 0, glyphSize: 13, spacing: 6)
            .foregroundStyle(filled ? Folio.Palette.onAccent : (isEnabled ? Folio.Palette.ink : Folio.Palette.inkDisabled))
            .padding(.horizontal, 11)
            .frame(minHeight: 34)
            .background(filled ? Folio.Palette.blue : Folio.Palette.card, in: RoundedRectangle(cornerRadius: 8))
            .overlay { if !filled { RoundedRectangle(cornerRadius: 8).stroke(Folio.Palette.rule, lineWidth: 1) } }
            .contentShape(RoundedRectangle(cornerRadius: 8))
        }
        .buttonStyle(.plain)
        .pointerHover()
    }
}

/// Glyph and title on one line; when the button is too narrow for both it shows the glyph alone
/// instead of truncating. The title stays the accessibility label either way.
struct FitLabel: View {
    let title: String
    var systemImage: String?
    var font: Font
    var tracking: CGFloat = 0
    var glyphSize: CGFloat = 15
    var spacing: CGFloat = 6

    var body: some View {
        ViewThatFits(in: .horizontal) {
            HStack(spacing: spacing) {
                if let systemImage { Image(systemName: systemImage).font(.system(size: glyphSize, weight: .medium)) }
                Text(title).font(font).tracking(tracking).lineLimit(1)
            }
            .fixedSize()
            HStack(spacing: 4) {
                if let systemImage { Image(systemName: systemImage).font(.system(size: glyphSize - 2, weight: .medium)) }
                Text(title).font(Folio.Typo.font(12, weight: .semibold, relativeTo: .caption)).lineLimit(1)
            }
            .fixedSize()
            Text(title).font(Folio.Typo.font(12, weight: .semibold, relativeTo: .caption)).lineLimit(1).fixedSize()
            if let systemImage {
                Image(systemName: systemImage).font(.system(size: glyphSize + 2, weight: .medium))
            } else {
                Text(title).font(font).lineLimit(1).minimumScaleFactor(0.6)
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(title)
    }
}

/// Editor-beside-result layout when the column is at least `minWidth` points wide, otherwise stacked.
struct SideBySide<Wide: View, Narrow: View>: View {
    var minWidth: CGFloat = 600
    @ViewBuilder var wide: Wide
    @ViewBuilder var narrow: Narrow

    var body: some View {
        ViewThatFits(in: .horizontal) {
            wide.frame(minWidth: minWidth, idealWidth: minWidth, maxWidth: .infinity)
            narrow
        }
    }
}

/// Segments in a rounded tray; the selected one is a card with ink-blue text.
struct Segmented<T: Hashable>: View {
    let options: [(T, String)]
    @Binding var selection: T
    var identifierPrefix = "segment"

    var body: some View {
        HStack(spacing: 2) {
            ForEach(Array(options.enumerated()), id: \.offset) { _, option in
                let selected = option.0 == selection
                Button { selection = option.0 } label: {
                    Text(option.1)
                        .font(Folio.Typo.font(14, weight: selected ? .semibold : .regular, relativeTo: .callout))
                        .lineLimit(1).minimumScaleFactor(0.7)
                        .foregroundStyle(selected ? Folio.Palette.blue : Folio.Palette.inkSecondary)
                        .padding(.horizontal, 4)
                        .frame(maxWidth: .infinity, minHeight: 38)
                        .background(selected ? Folio.Palette.card : Color.clear, in: RoundedRectangle(cornerRadius: 7))
                        .overlay { if selected { RoundedRectangle(cornerRadius: 7).stroke(Folio.Palette.rule, lineWidth: 1) } }
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .pointerHover()
                .accessibilityLabel(option.1)
                .accessibilityIdentifier("\(identifierPrefix)-\(option.1)")
                .accessibilityAddTraits(selected ? [.isSelected] : [])
            }
        }
        .padding(3)
        .background(Folio.Palette.groundSoft, in: RoundedRectangle(cornerRadius: Folio.controlRadius))
        .overlay(RoundedRectangle(cornerRadius: Folio.controlRadius).stroke(Folio.Palette.rule, lineWidth: 1))
    }
}

/// Text field on a card with a hairline border.
struct BoxedTextField: View {
    let placeholder: String
    @Binding var text: String
    var font: Font = Folio.Typo.body

    var body: some View {
        TextField(placeholder, text: $text)
            .textFieldStyle(.plain)
            .font(font)
            .foregroundStyle(Folio.Palette.ink)
            .padding(.horizontal, Folio.Space.m - 4)
            .frame(minHeight: 46)
            .background(Folio.Palette.card)
            .folioBorder()
            .autocorrectionDisabled()
    }
}

/// Checkbox drawn with SF Symbols (checkmark.square.fill / square).
struct Checkbox: View {
    let label: String
    var systemImage: String? = nil
    @Binding var isOn: Bool
    @Environment(\.isEnabled) private var isEnabled

    var body: some View {
        Button { isOn.toggle() } label: {
            HStack(spacing: Folio.Space.m - 4) {
                Image(systemName: isOn ? "checkmark.square.fill" : "square")
                    .font(.system(size: 21, weight: .regular))
                    .foregroundStyle(isOn ? Folio.Palette.blue : Folio.Palette.inkSecondary)
                if let systemImage { Image(systemName: systemImage).frame(width: 22).foregroundStyle(Folio.Palette.inkSecondary) }
                Text(label).font(Folio.Typo.body).foregroundStyle(isEnabled ? Folio.Palette.ink : Folio.Palette.inkDisabled)
                Spacer(minLength: 0)
            }
            .frame(minHeight: Folio.tapTarget)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .pointerHover()
        .accessibilityLabel(label)
        .accessibilityValue(isOn ? "On" : "Off")
    }
}

/// A paper sheet: card fill, hairline border, 12 pt corners.
struct Panel<Content: View>: View {
    var fill: Color = Folio.Palette.card
    let content: Content

    init(fill: Color = Folio.Palette.card, @ViewBuilder content: () -> Content) {
        self.fill = fill
        self.content = content()
    }

    var body: some View {
        content
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(fill)
            .folioBorder()
    }
}

/// A line glyph in the accent (or given) colour, used as a row marker. No tile, no shape behind it.
struct GlyphTile: View {
    let systemImage: String
    var fill: Color = Folio.Palette.blue
    var size: CGFloat = 34

    var body: some View {
        Image(systemName: systemImage)
            .font(.system(size: size * 0.56, weight: .regular))
            .foregroundStyle(fill == Folio.Palette.yellow || fill == Folio.Palette.ground ? Folio.Palette.ink : fill)
            .frame(width: size, height: size)
            .accessibilityHidden(true)
    }
}

/// Wraps children onto lines (word chips, guide chips).
struct FlowLayout: Layout {
    var spacing: CGFloat = 6
    var lineSpacing: CGFloat = 6

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let maxW = proposal.width ?? .infinity
        var x: CGFloat = 0, y: CGFloat = 0, lineH: CGFloat = 0, widest: CGFloat = 0
        for v in subviews {
            let s = v.sizeThatFits(.unspecified)
            if x > 0, x + s.width > maxW { x = 0; y += lineH + lineSpacing; lineH = 0 }
            x += s.width + spacing
            lineH = max(lineH, s.height)
            widest = max(widest, x - spacing)
        }
        return CGSize(width: min(widest, maxW), height: y + lineH)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var x = bounds.minX, y = bounds.minY, lineH: CGFloat = 0
        for v in subviews {
            let s = v.sizeThatFits(.unspecified)
            if x > bounds.minX, x + s.width > bounds.maxX { x = bounds.minX; y += lineH + lineSpacing; lineH = 0 }
            v.place(at: CGPoint(x: x, y: y), proposal: ProposedViewSize(s))
            x += s.width + spacing
            lineH = max(lineH, s.height)
        }
    }
}

extension View {
    /// Rounded hairline border, clipping what is beneath it to the same corners.
    func folioBorder(_ color: Color = Folio.Palette.rule, width: CGFloat = 1, radius: CGFloat = Folio.radius) -> some View {
        self.clipShape(RoundedRectangle(cornerRadius: radius))
            .overlay(RoundedRectangle(cornerRadius: radius).stroke(color, lineWidth: width))
    }

    /// A paper sheet with a faint lift.
    func folioSheetCard() -> some View {
        self.background(Folio.Palette.card, in: RoundedRectangle(cornerRadius: Folio.radius))
            .overlay(RoundedRectangle(cornerRadius: Folio.radius).stroke(Folio.Palette.rule, lineWidth: 1))
            .shadow(color: .black.opacity(0.04), radius: 2, y: 1)
    }

    /// Paper ground, ink text, system font; follows the system appearance unless the reader picked one.
    func folioScreen() -> some View {
        self.modifier(FolioScreen())
    }

    @ViewBuilder
    func folioSheet() -> some View {
        #if os(iOS)
        self.presentationBackground(Folio.Palette.ground)
        #else
        self
        #endif
    }
}

/// Appearance choice from Settings: system, light or dark.
enum AppearanceChoice: String, CaseIterable, Identifiable {
    case system, light, dark
    var id: String { rawValue }
    var name: String { rawValue.capitalized }
    var scheme: ColorScheme? { self == .light ? .light : (self == .dark ? .dark : nil) }
    static let key = "appearance"
}

private struct FolioScreen: ViewModifier {
    @AppStorage(AppearanceChoice.key) private var appearance = AppearanceChoice.system.rawValue
    func body(content: Content) -> some View {
        content.font(Folio.Typo.body)
            .foregroundStyle(Folio.Palette.ink)
            .background(Folio.Palette.ground)
            .tint(Folio.Palette.blue)
            .preferredColorScheme((AppearanceChoice(rawValue: appearance) ?? .system).scheme)
    }
}

extension View {
    /// iPad pointer highlight; no-op elsewhere.
    @ViewBuilder
    func pointerHover() -> some View {
        #if os(iOS)
        self.hoverEffect(.highlight)
        #else
        self
        #endif
    }
}
