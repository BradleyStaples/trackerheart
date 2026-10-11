//
//  FormTextField.swift
//  TrackerHeart
//

import SwiftUI

/// A labeled text field in the web app's form style: a bold label above a white
/// field with a teal border and blue text.
struct FormTextField: View {
    /// The longest name the Firestore rules accept.
    static let maxNameLength = 100

    private let label: String
    @Binding private var text: String
    private let maxLength: Int

    /// - Parameter maxLength: longer text is cut to this length as it's typed.
    init(_ label: String, text: Binding<String>, maxLength: Int = FormTextField.maxNameLength) {
        self.label = label
        self._text = text
        self.maxLength = maxLength
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text("\(label):")
                .font(Theme.Fonts.fieldLabel)
                .accessibilityHidden(true)
            // No placeholder: the visible label above already names the field.
            TextField("", text: limitedText)
                .accessibilityLabel(label)
                .textInputAutocapitalization(.words)
                .formFieldStyle()
        }
    }

    private var limitedText: Binding<String> {
        Binding(
            get: { text },
            set: { newValue in
                text = newValue.count > maxLength ? String(newValue.prefix(maxLength)) : newValue
            }
        )
    }
}

extension View {
    /// The web app's input style: white, with a teal border and blue text.
    func formFieldStyle() -> some View {
        font(Theme.Fonts.bodyText)
            .foregroundStyle(Theme.Colors.blue)
            .tint(Theme.Colors.blue)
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
        FormTextField("Game name", text: $name)
        FormTextField("GM name", text: $gameMasterName)
    }
    .padding()
    .frame(maxWidth: .infinity, maxHeight: .infinity)
    .foregroundStyle(Theme.Colors.gray)
    .background(Theme.Colors.purple)
    .onAppear { FontRegistration.registerBundledFonts() }
}
