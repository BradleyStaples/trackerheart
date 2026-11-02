//
//  TrackerButtonStyle.swift
//  Trackerheart
//

import SwiftUI

/// The app's button styles, ported from web/src/components/Button.tsx: a
/// left-to-right gradient with a thin border that, while pressed, turns
/// diagonal with a darker border and a gold ring. The text colors meet 4.5:1
/// contrast across the whole gradient.
///
/// Use the shorthands, optionally with a size:
/// `.buttonStyle(.primary)`, `.buttonStyle(.secondary.size(.full))`.
struct TrackerButtonStyle: ButtonStyle {
    enum Variant {
        case primary, secondary, tertiary, destructive
    }

    enum Size {
        case small, medium, large
        /// Fills the available width.
        case full
    }

    var variant: Variant
    var size: Size = .medium

    /// This style at another size.
    func size(_ size: Size) -> TrackerButtonStyle {
        var style = self
        style.size = size
        return style
    }

    func makeBody(configuration: Configuration) -> some View {
        TrackerButton(configuration: configuration, colors: variant.colors, size: size)
    }
}

extension ButtonStyle where Self == TrackerButtonStyle {
    /// Gold, for the main action, such as Save.
    static var primary: TrackerButtonStyle { TrackerButtonStyle(variant: .primary) }
    /// Teal, such as Home.
    static var secondary: TrackerButtonStyle { TrackerButtonStyle(variant: .secondary) }
    /// Blue, for minor actions, such as Clear or Add New Game.
    static var tertiary: TrackerButtonStyle { TrackerButtonStyle(variant: .tertiary) }
    /// Red, for actions that delete, such as Delete and Confirm.
    static var destructive: TrackerButtonStyle { TrackerButtonStyle(variant: .destructive) }
}

private struct TrackerButton: View {
    let configuration: ButtonStyleConfiguration
    let colors: ButtonColors
    let size: TrackerButtonStyle.Size

    @Environment(\.isEnabled) private var isEnabled

    private static let cornerRadius: CGFloat = 6
    private static let ringWidth: CGFloat = 3

    var body: some View {
        let isPressed = configuration.isPressed
        let shape = RoundedRectangle(cornerRadius: Self.cornerRadius)

        configuration.label
            .font(Theme.Fonts.button)
            .multilineTextAlignment(.center)
            .foregroundStyle(isPressed ? colors.pressedText : colors.text)
            .padding(.horizontal, size.horizontalPadding)
            .padding(.vertical, size.verticalPadding)
            .frame(maxWidth: size == .full ? .infinity : nil)
            .background(
                LinearGradient(
                    colors: colors.gradient,
                    startPoint: isPressed ? .topLeading : .leading,
                    endPoint: isPressed ? .bottomTrailing : .trailing
                ),
                in: shape
            )
            .overlay {
                shape.strokeBorder(isPressed ? colors.pressedBorder : colors.border, lineWidth: 1)
            }
            // The gold ring sits just outside the button, like Tailwind's ring.
            .overlay {
                if isPressed {
                    RoundedRectangle(cornerRadius: Self.cornerRadius + Self.ringWidth / 2)
                        .stroke(Theme.Colors.gold, lineWidth: Self.ringWidth)
                        .padding(-Self.ringWidth / 2)
                }
            }
            .contentShape(shape)
            .opacity(isEnabled ? 1 : 0.5)
    }
}

private extension TrackerButtonStyle.Size {
    // Tailwind's px-2 py-1, px-2 py-2.5 and px-4 py-2.5.
    var horizontalPadding: CGFloat {
        switch self {
        case .small, .medium: 8
        case .large, .full: 16
        }
    }

    var verticalPadding: CGFloat {
        switch self {
        case .small: 4
        case .medium, .large, .full: 10
        }
    }
}

private struct ButtonColors {
    let gradient: [Color]
    let text: Color
    let pressedText: Color
    let border: Color
    let pressedBorder: Color
}

// Tailwind 4's palette colors used by Button.tsx, converted from the oklch
// values in tailwindcss/theme.css to sRGB.
private extension Color {
    static let yellow300 = Color(hex: 0xffdf20)
    static let yellow400 = Color(hex: 0xfdc700)
    static let yellow500 = Color(hex: 0xf0b100)
    static let teal300 = Color(hex: 0x46ecd5)
    static let teal400 = Color(hex: 0x00d5be)
    static let teal500 = Color(hex: 0x00bba7)
    static let teal900 = Color(hex: 0x0b4f4a)
    static let purple800 = Color(hex: 0x6e11b0)
    static let purple900 = Color(hex: 0x59168b)
    static let violet900 = Color(hex: 0x4d179a)
    static let blue600 = Color(hex: 0x155dfc)
    static let blue700 = Color(hex: 0x1447e6)
    static let blue800 = Color(hex: 0x193cb8)
    static let blue900 = Color(hex: 0x1c398e)
    static let red500 = Color(hex: 0xfb2c36)
    static let red600 = Color(hex: 0xe7000b)
    static let red700 = Color(hex: 0xc10007)
    static let red800 = Color(hex: 0x9f0712)
    static let red900 = Color(hex: 0x82181a)
}

private extension TrackerButtonStyle.Variant {
    var colors: ButtonColors {
        switch self {
        case .primary:
            ButtonColors(
                gradient: [.yellow300, .yellow400, .yellow500],
                text: .violet900,
                pressedText: .violet900,
                border: .purple800,
                pressedBorder: .purple900
            )
        case .secondary:
            ButtonColors(
                gradient: [.teal300, .teal400, .teal500],
                text: .teal900,
                pressedText: .teal900,
                border: .purple800,
                pressedBorder: .purple900
            )
        case .tertiary:
            ButtonColors(
                gradient: [.blue600, .blue700, .blue800],
                text: Theme.Colors.gray,
                pressedText: .white,
                border: .blue600,
                pressedBorder: .blue900
            )
        case .destructive:
            ButtonColors(
                gradient: [.red500, .red600, .red700],
                text: .white,
                pressedText: .white,
                border: .red800,
                pressedBorder: .red900
            )
        }
    }
}

#Preview {
    VStack(spacing: 16) {
        Button("Save") {}
            .buttonStyle(.primary)
        Button("Home") {}
            .buttonStyle(.secondary.size(.large))
        Button("Add New Game") {}
            .buttonStyle(.tertiary.size(.small))
        Button("Delete") {}
            .buttonStyle(.destructive.size(.full))
        Button("Saving...") {}
            .buttonStyle(.primary.size(.full))
            .disabled(true)
    }
    .padding()
    .frame(maxWidth: .infinity, maxHeight: .infinity)
    .background(Theme.Colors.purple)
    .onAppear { FontRegistration.registerBundledFonts() }
}
