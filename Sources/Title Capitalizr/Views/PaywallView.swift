//
//  PaywallView.swift
//  Title Capitalizr
//
//  Title Capitalizr Pro in the Folio design: the app's own plans first (yearly with the free trial,
//  monthly, lifetime), then Orchestr All Access for every Orchestr app. Every price, period and trial
//  comes from StoreKit; All Access never shows a trial line. Restore, Terms and Privacy always visible.
//

import SwiftUI
import StoreKit

struct PaywallView: View {
    @ObservedObject var store: ProStore
    @Environment(\.dismiss) private var dismiss
    @State private var selected = ProProductID.yearly

    private var ownRows: [OrchestrAccess.Row] {
        ProProductID.own.compactMap { id in store.rows.first { $0.id == id } }
    }
    private var otherRows: [OrchestrAccess.Row] {
        store.rows.filter { !ProProductID.own.contains($0.id) }
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Folio.Space.l) {
                header
                plans
                if store.isPro {
                    BarButton(title: "Pro is active", systemImage: "checkmark", kind: .action) { dismiss() }
                } else {
                    VStack(spacing: 6) {
                        BarButton(title: buyTitle, systemImage: "lock.open", kind: .primary) {
                            guard let p = store.product(selected) else { return }
                            Task { await store.purchase(p) }
                        }
                        .disabled(store.product(selected) == nil || store.busy != nil)
                        .accessibilityIdentifier("paywall-buy")
                        if let line = renewLine {
                            Text(line).font(Folio.Typo.caption).foregroundStyle(Folio.Palette.inkSecondary)
                                .multilineTextAlignment(.center).frame(maxWidth: .infinity)
                        }
                    }
                }
                if let m = store.message {
                    Text(m).font(Folio.Typo.body).fixedSize(horizontal: false, vertical: true)
                }
                VStack(alignment: .leading, spacing: 0) {
                    SmallCaps("Everything in Pro").padding(.bottom, 8)
                    VStack(spacing: 0) {
                        ForEach(Array(ProFeature.allCases.enumerated()), id: \.element) { i, f in
                            perk(f.systemImage, f.title)
                            if i < ProFeature.allCases.count - 1 { HRule().padding(.leading, 46) }
                        }
                    }
                    .background(Folio.Palette.card).folioBorder()
                }
                HStack(spacing: Folio.Space.m) {
                    Button("Restore Purchases") { Task { await store.restore() } }
                    Link("Terms of Use", destination: URL(string: "https://www.apple.com/legal/internet-services/itunes/dev/stdeula/")!)
                    Link("Privacy Policy", destination: URL(string: "https://www.orchaerospace.com/titlecapitalizr/privacy")!)
                }
                .font(Folio.Typo.font(14, weight: .semibold, relativeTo: .footnote))
                .buttonStyle(.plain)
                .foregroundStyle(Folio.Palette.blue)
                .frame(maxWidth: .infinity)
                Text("Subscriptions renew automatically unless cancelled at least 24 hours before the end of the period; your Apple Account is charged within 24 hours before renewal. Manage or cancel them in your App Store account settings. A free trial converts to the yearly plan when it ends unless you cancel. Lifetime is a one-time purchase. One title at a time in APA 7 and MLA 9, history and the basic tools stay free.")
                    .font(Folio.Typo.caption).foregroundStyle(Folio.Palette.inkSecondary)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .padding(Folio.Space.l)
            .frame(maxWidth: 620)
            .frame(maxWidth: .infinity)
        }
        .folioScreen()
        #if os(macOS)
        .frame(minWidth: 540, minHeight: 720)
        #endif
        .task {
            if store.rows.isEmpty { await store.loadProducts() }
            if store.product(selected) == nil, let first = ownRows.first ?? store.rows.first { selected = first.id }
        }
    }

    private var header: some View {
        HStack(alignment: .top) {
            HStack(spacing: 14) {
                Image("AppIconPreview").resizable().frame(width: 56, height: 56)
                    .clipShape(RoundedRectangle(cornerRadius: 12))
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 2) {
                    SmallCaps("Title Capitalizr")
                    Text("Pro").font(Folio.Typo.serif(44, weight: .semibold, relativeTo: .largeTitle))
                }
            }
            Spacer()
            Button { dismiss() } label: {
                Image(systemName: "xmark").font(.system(size: 15, weight: .semibold))
                    .foregroundStyle(Folio.Palette.inkSecondary)
                    .frame(width: Folio.tapTarget, height: Folio.tapTarget)
            }
            .buttonStyle(.plain)
            .keyboardShortcut(.cancelAction)
            .accessibilityLabel("Close")
        }
    }

    private func perk(_ glyph: String, _ text: String) -> some View {
        HStack(spacing: 12) {
            Image(systemName: glyph).font(.system(size: 17)).foregroundStyle(Folio.Palette.blue).frame(width: 24)
            Text(text).font(Folio.Typo.body).fixedSize(horizontal: false, vertical: true)
            Spacer(minLength: 0)
        }
        .padding(.horizontal, 12).padding(.vertical, 11)
    }

    @ViewBuilder
    private var plans: some View {
        switch store.loadState {
        case .loading, .idle:
            HStack { ProgressView(); Text("Loading plans").font(Folio.Typo.body) }
        case .failed(let message):
            VStack(alignment: .leading, spacing: Folio.Space.s) {
                Text(message).font(Folio.Typo.body)
                TagButton(title: "Try again", systemImage: "arrow.clockwise") { Task { await store.loadProducts() } }
            }
        case .loaded:
            VStack(alignment: .leading, spacing: Folio.Space.m) {
                planList(ownRows)
                if !otherRows.isEmpty {
                    VStack(alignment: .leading, spacing: 8) {
                        SmallCaps("Every Orchestr app")
                        planList(otherRows)
                    }
                }
            }
        }
    }

    private func planList(_ rows: [OrchestrAccess.Row]) -> some View {
        VStack(spacing: 0) {
            ForEach(Array(rows.enumerated()), id: \.element.id) { i, row in
                planRow(row)
                if i < rows.count - 1 { HRule() }
            }
        }
        .background(Folio.Palette.card).folioBorder()
    }

    private func planRow(_ row: OrchestrAccess.Row) -> some View {
        let isSelected = selected == row.id
        let owned = store.access.ownedProductIDs.contains(row.id)
        return Button { selected = row.id } label: {
            HStack(alignment: .center, spacing: 12) {
                Image(systemName: "checkmark")
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundStyle(Folio.Palette.blue)
                    .opacity(isSelected ? 1 : 0)
                    .frame(width: 18)
                VStack(alignment: .leading, spacing: 2) {
                    HStack(spacing: 6) {
                        Text(title(row)).font(Folio.Typo.bodyBold)
                        if row.id == ProProductID.yearly { SmallCaps("Best value", color: Folio.Palette.blue) }
                    }
                    Text(subtitle(row)).font(Folio.Typo.caption).foregroundStyle(Folio.Palette.inkSecondary)
                        .fixedSize(horizontal: false, vertical: true)
                        .multilineTextAlignment(.leading)
                }
                Spacer(minLength: Folio.Space.s)
                VStack(alignment: .trailing, spacing: 0) {
                    Text(row.product.displayPrice).font(Folio.Typo.serif(20, weight: .semibold, relativeTo: .title3))
                    if !row.periodText.isEmpty { Text(row.periodText).font(Folio.Typo.caption).foregroundStyle(Folio.Palette.inkSecondary) }
                }
            }
            .padding(.horizontal, 14).padding(.vertical, 12)
            .background(isSelected ? Folio.Palette.highlight.opacity(0.35) : Color.clear)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .disabled(owned)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
        .accessibilityLabel("\(title(row)), \(row.product.displayPrice) \(row.periodText)")
    }

    private func title(_ row: OrchestrAccess.Row) -> String {
        switch row.kind {
        case .allaccess: return row.title + (row.product.subscription?.subscriptionPeriod.unit == .month ? " Monthly" : " Annual")
        case .own, .bundle:
            switch row.id {
            case ProProductID.lifetime: return "Pro Lifetime"
            case ProProductID.yearly: return "Pro Yearly"
            case ProProductID.monthly: return "Pro Monthly"
            default: return row.title
            }
        }
    }

    private func subtitle(_ row: OrchestrAccess.Row) -> String {
        if row.kind == .allaccess { return row.subtitle ?? "" }
        if let sub = row.product.subscription {
            var s = "\(row.product.displayPrice) per \(sub.subscriptionPeriod.unitText)"
            if store.trialEligible, let offer = sub.introductoryOffer, offer.paymentMode == .freeTrial {
                s = "\(offer.period.lengthText) free trial, then " + s
            }
            return s
        }
        return "One payment, yours to keep"
    }

    private var renewLine: String? {
        guard let row = store.rows.first(where: { $0.id == selected }), let sub = row.product.subscription else { return nil }
        if row.kind == .own, store.trialEligible, let offer = sub.introductoryOffer, offer.paymentMode == .freeTrial {
            return "Free for \(offer.period.lengthText.replacingOccurrences(of: "-", with: " ")), then \(row.product.displayPrice) per \(sub.subscriptionPeriod.unitText). Cancel anytime."
        }
        return "\(row.product.displayPrice) per \(sub.subscriptionPeriod.unitText), renews automatically. Cancel anytime."
    }

    private var buyTitle: String {
        guard let row = store.rows.first(where: { $0.id == selected }) else { return "Choose a plan" }
        let p = row.product
        if row.kind == .own, p.subscription != nil, store.trialEligible, p.subscription?.introductoryOffer?.paymentMode == .freeTrial {
            return "Start free trial"
        }
        return p.subscription == nil ? "Buy for \(p.displayPrice)" : "Subscribe for \(p.displayPrice)"
    }
}
