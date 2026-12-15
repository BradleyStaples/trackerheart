//
//  FormTextField.swift
//  Trackerheart
//

import SwiftUI

/// A labeled text field in the web app's form style: a bold label above a white
/// field with a teal border and blue text.
struct FormTextField: View {
    /// The longest name the Firestore rules accept, in UTF-16 units.
    static let maxNameLength = 100

    private let label: String
    @Binding private var text: String
    private let maxLength: Int
    private let isRequired: Bool

    @FocusState private var isFocused: Bool

    /// - Parameters:
    ///   - maxLength: longer text is cut to this many UTF-16 units as it's
    ///     typed.
    ///   - isRequired: marks the field "(required)".
    init(
        _ label: String,
        text: Binding<String>,
        maxLength: Int = FormTextField.maxNameLength,
        isRequired: Bool = false
    ) {
        self.label = label
        self._text = text
        self.maxLength = maxLength
        self.isRequired = isRequired
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            FormFieldLabel(label, isRequired: isRequired)
            // No placeholder: the visible label above already names the field.
            // Vertical, so long names wrap at large text sizes rather than
            // being cut off.
            TextField("", text: limitedText, axis: .vertical)
                .focused($isFocused)
                .submitLabel(.done)
                .accessibilityLabel(FormFieldLabel.accessibilityLabel(label, isRequired: isRequired))
                .textInputAutocapitalization(.words)
                .formFieldStyle()
        }
    }

    private var limitedText: Binding<String> {
        Binding(
            get: { text },
            set: { newValue in
                // A vertical field takes Return as a newline. Names are one
                // line, so Return ends editing instead, and pasted line breaks
                // are dropped.
                var value = newValue
                if value.contains(where: \.isNewline) {
                    value.removeAll(where: \.isNewline)
                    isFocused = false
                }
                text = Self.limitLength(value, to: maxLength)
            }
        )
    }

    /// The text cut to at most `maxLength` UTF-16 units, which is how the
    /// Firestore rules and the web's `maxLength` count, without splitting a
    /// character. Swift's `count` would let through names the rules reject,
    /// since an emoji is one character but two or more units.
    nonisolated static func limitLength(_ text: String, to maxLength: Int) -> String {
        guard text.utf16.count > maxLength else { return text }
        var length = 0
        return String(text.prefix { character in
            length += character.utf16.count
            return length <= maxLength
        })
    }
}

/// The bold "Name:" label above a form field, followed by "(required)" for
/// required fields. Ported from web/src/components/RequiredTag.tsx.
///
/// VoiceOver skips it, so label the field itself with
/// `FormFieldLabel.accessibilityLabel(_:isRequired:)`. iOS has no required
/// trait for text fields, so that label says "required" in place of the web's
/// `required` attribute.
struct FormFieldLabel: View {
    private let label: String
    private let isRequired: Bool

    init(_ label: String, isRequired: Bool = false) {
        self.label = label
        self.isRequired = isRequired
    }

    var body: some View {
        Group {
            if isRequired {
                Text("\(label): \(Text("(required)").font(Theme.Fonts.requiredTag))")
            } else {
                Text("\(label):")
            }
        }
        .font(Theme.Fonts.fieldLabel)
        .accessibilityHidden(true)
    }

    /// The field's VoiceOver label, such as "Game name, required".
    static func accessibilityLabel(_ label: String, isRequired: Bool) -> String {
        isRequired ? "\(label), required" : label
    }
}

extension View {
    /// The web app's input style: white, with a teal border and dark blue text.
    func formFieldStyle() -> some View {
        font(Theme.Fonts.bodyText)
            .foregroundStyle(Theme.Colors.blueDark)
            .tint(Theme.Colors.blueDark)
            .padding(.horizontal, 8)
            .padding(.vertical, 6)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(.white, in: .rect(cornerRadius: 4))
            .overlay {
                RoundedRectangle(cornerRadius: 4)
                    .strokeBorder(Color(hex: 0x00d5be), lineWidth: 2)
            }
    }
}

#Preview {
    @Previewable @State var name = "The Sablewood"
    @Previewable @State var gameMasterName = ""

    VStack(spacing: 12) {
        FormTextField("Game name", text: $name, isRequired: true)
        FormTextField("GM name", text: $gameMasterName, isRequired: true)
    }
    .padding()
    .frame(maxWidth: .infinity, maxHeight: .infinity)
    .foregroundStyle(Theme.Colors.gray)
    .background(Theme.Colors.purple)
    .onAppear { FontRegistration.registerBundledFonts() }
}
