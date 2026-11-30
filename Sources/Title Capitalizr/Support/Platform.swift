//
//  Platform.swift
//  Title Capitalizr
//
//  Small helpers that differ between iOS and macOS.
//

import SwiftUI
#if os(macOS)
import AppKit
#else
import UIKit
#endif

enum Platform {
    static func copyToClipboard(_ string: String) {
        #if os(macOS)
        NSPasteboard.general.clearContents()
        NSPasteboard.general.setString(string, forType: .string)
        #else
        UIPasteboard.general.string = string
        #endif
    }

    static func clipboardString() -> String? {
        #if os(macOS)
        return NSPasteboard.general.string(forType: .string)
        #else
        return UIPasteboard.general.string
        #endif
    }

    static var isPad: Bool {
        #if os(iOS)
        return UIDevice.current.userInterfaceIdiom == .pad
        #else
        return false
        #endif
    }

    static var isMac: Bool {
        #if os(macOS)
        return true
        #else
        return false
        #endif
    }
}

#if os(iOS)
/// iPad Command C: copies the text field's selection when there is one (the normal Edit > Copy),
/// otherwise the converted result. Finds the first responder by sending it an action.
@MainActor
enum KeyboardCopy {
    private static weak var found: UIResponder?

    static var hasTextSelection: Bool {
        found = nil
        UIApplication.shared.sendAction(#selector(UIResponder.tc_captureFirstResponder), to: nil, from: nil, for: nil)
        guard let input = found as? UITextInput, let range = input.selectedTextRange else { return false }
        return !range.isEmpty
    }

    static func capture(_ r: UIResponder) { found = r }

    static func send(_ action: Selector) {
        UIApplication.shared.sendAction(action, to: nil, from: nil, for: nil)
    }
}

extension UIResponder {
    @objc func tc_captureFirstResponder() { MainActor.assumeIsolated { KeyboardCopy.capture(self) } }
}
#endif

extension View {
    func hideKeyboard() {
        #if os(iOS)
        let resign = #selector(UIResponder.resignFirstResponder)
        UIApplication.shared.sendAction(resign, to: nil, from: nil, for: nil)
        #endif
    }
}

/// Keys for the user's preferences.
enum SettingsKeys {
    static let aiFeaturesEnabled = "aiFeaturesEnabled"
    static let alternativesEnabled = "alternativesEnabled"
    static let grammarChecksEnabled = "grammarChecksEnabled"
    static let spellingChecksEnabled = "spellingChecksEnabled"
    static let whyPanelEnabled = "whyPanelEnabled"
}
