//
//  TitleWidgets.swift
//  Title Capitalizr Widgets (iOS, macOS)
//
//  Recent Titles: your latest favourite or copied titles (tap one to reopen it).
//  Quick Convert: opens the app on a style guide, ready to paste.
//

import SwiftUI
import TitleCaseKit
import WidgetKit
#if os(iOS)
import UIKit
#else
import AppKit
#endif

struct TitlesEntry: TimelineEntry {
    let date: Date
    let items: [HistoryEntry]
    let guide: StyleGuide
}

struct TitlesProvider: TimelineProvider {
    static let sample = [
        HistoryEntry(input: "the lord of the rings", output: "The Lord of the Rings", guide: .mla, favorite: true),
        HistoryEntry(input: "a war between the worlds", output: "A War Between the Worlds", guide: .apa),
        HistoryEntry(input: "how to log in to your account", output: "How to Log In to Your Account", guide: .chicago),
    ]

    func placeholder(in context: Context) -> TitlesEntry { TitlesEntry(date: .now, items: Self.sample, guide: .mla) }

    func getSnapshot(in context: Context, completion: @escaping (TitlesEntry) -> Void) {
        completion(context.isPreview ? placeholder(in: context) : current())
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<TitlesEntry>) -> Void) {
        completion(Timeline(entries: [current()], policy: .never))
    }

    private func current() -> TitlesEntry {
        let s = SharedVault.load()
        let items = s.favorites + s.recents
        return TitlesEntry(date: .now, items: Array(items.prefix(6)), guide: s.lastGuide)
    }
}

private enum W {
    // Folio paper palette (light / dark).
    static let ink = dyn(0x1E1C18, 0xECE6D8)
    static let ground = dyn(0xFFFDF8, 0x1F1D18)
    static let blue = dyn(0x23407A, 0x9BB6EC)
    static let secondary = dyn(0x5F594E, 0xA59E8F)
    static let rule = dyn(0xDCD4C4, 0x39352C)
    static let onBlue = dyn(0xFFFDF8, 0x15140F)
    static func font(_ size: CGFloat, _ weight: Font.Weight = .regular) -> Font { .system(size: size, weight: weight) }
    static func serif(_ size: CGFloat, _ weight: Font.Weight = .semibold) -> Font { .system(size: size, weight: weight, design: .serif) }

    static func dyn(_ l: UInt32, _ d: UInt32) -> Color {
        func c(_ v: UInt32) -> (Double, Double, Double) { (Double((v >> 16) & 0xFF) / 255, Double((v >> 8) & 0xFF) / 255, Double(v & 0xFF) / 255) }
        let a = c(l), b = c(d)
        #if os(iOS)
        return Color(UIColor { t in t.userInterfaceStyle == .dark ? UIColor(red: b.0, green: b.1, blue: b.2, alpha: 1) : UIColor(red: a.0, green: a.1, blue: a.2, alpha: 1) })
        #else
        return Color(NSColor(name: nil) { ap in ap.bestMatch(from: [.darkAqua, .aqua]) == .darkAqua ? NSColor(srgbRed: b.0, green: b.1, blue: b.2, alpha: 1) : NSColor(srgbRed: a.0, green: a.1, blue: a.2, alpha: 1) })
        #endif
    }

    static var stripe: some View { rule.frame(height: 1) }
}

struct RecentTitlesView: View {
    let entry: TitlesEntry
    @Environment(\.widgetFamily) private var family

    private var count: Int {
        switch family {
        case .systemSmall: return 1
        case .systemMedium: return 3
        default: return 6
        }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack {
                Text("RECENT TITLES").font(W.font(10.5, .semibold)).tracking(1.2).foregroundStyle(W.secondary)
                Spacer()
                Image(systemName: "textformat").font(.system(size: 12)).foregroundStyle(W.blue)
            }
            W.stripe
            if entry.items.isEmpty {
                Text("Copy or favourite a title in Title Capitalizr and it shows up here.")
                    .font(W.font(13)).foregroundStyle(W.secondary)
                Spacer(minLength: 0)
            } else {
                ForEach(entry.items.prefix(count)) { item in
                    Link(destination: TCLink.entry(item.id)) {
                        VStack(alignment: .leading, spacing: 1) {
                            Text(item.output).font(W.serif(family == .systemSmall ? 17 : 15)).lineLimit(family == .systemSmall ? 4 : 2)
                            HStack(spacing: 4) {
                                if item.favorite { Image(systemName: "star.fill").font(.system(size: 9)) }
                                Text(item.guide.shortName.uppercased()).font(W.font(9, .bold)).tracking(1)
                            }
                            .foregroundStyle(W.secondary)
                        }
                    }
                }
                Spacer(minLength: 0)
            }
        }
        .foregroundStyle(W.ink)
        .widgetURL(TCLink.open(mode: "title"))
        .containerBackground(W.ground, for: .widget)
    }
}

struct RecentTitlesWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "RecentTitles", provider: TitlesProvider()) { entry in
            RecentTitlesView(entry: entry)
        }
        .configurationDisplayName("Recent Titles")
        .description("Your favourite and recently copied titles.")
        .supportedFamilies([.systemSmall, .systemMedium, .systemLarge])
    }
}

struct QuickConvertView: View {
    let entry: TitlesEntry

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text("Title").font(W.serif(24))
            Text("Capitalizr").font(W.serif(19)).foregroundStyle(W.blue)
                .lineLimit(1).minimumScaleFactor(0.6)
            W.stripe
            Spacer(minLength: 0)
            HStack(spacing: 6) {
                Image(systemName: "doc.on.clipboard").font(.system(size: 13, weight: .semibold))
                Text("Paste in \(entry.guide.shortName)").font(W.font(12, .semibold))
                    .lineLimit(2).minimumScaleFactor(0.7)
            }
            .foregroundStyle(W.onBlue)
            .padding(.horizontal, 8).padding(.vertical, 7)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(W.blue, in: RoundedRectangle(cornerRadius: 8))
        }
        .foregroundStyle(W.ink)
        .widgetURL(TCLink.open(guide: entry.guide, mode: "paste"))
        .containerBackground(W.ground, for: .widget)
    }
}

struct QuickConvertWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "QuickConvert", provider: TitlesProvider()) { entry in
            QuickConvertView(entry: entry)
        }
        .configurationDisplayName("Quick Convert")
        .description("Opens Title Capitalizr on your style guide and converts what you copied.")
        .supportedFamilies([.systemSmall])
    }
}

@main
struct TitleWidgetsBundle: WidgetBundle {
    var body: some Widget {
        RecentTitlesWidget()
        QuickConvertWidget()
    }
}
