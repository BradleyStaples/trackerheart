//
//  ResourceIconsRow.swift
//  TrackerHeart
//

import SwiftUI

/// A resource's label and its row of icons, ported from
/// web/src/components/ResourceIcons.tsx.
///
/// Icons up to the value are filled, icons beyond `max` are disabled, and the
/// rest are empty. Rows of more than six icons wrap after the sixth. Tapping an
/// enabled icon sets the value to that icon's number.
struct ResourceIconsRow: View {
    private let resource: Resource
    private let value: Int
    private let max: Int
    /// `nil` in read-only mode.
    private let onSelect: ((Int) -> Void)?

    /// Rows wrap after this many icons.
    private static let iconsPerLine = 6

    /// The icon's drawn size, scaled with Dynamic Type but capped so a line of
    /// six still fits beside the editor's controls.
    @ScaledMetric(relativeTo: .body) private var scaledIconSize: CGFloat = 24
    private var iconSize: CGFloat { min(scaledIconSize, 32) }

    /// An editable row. `max` is the highest icon that can be tapped; icons
    /// above it are disabled.
    init(_ resource: Resource, value: Binding<Int>, max: Int) {
        self.resource = resource
        self.value = value.wrappedValue
        self.max = max
        self.onSelect = { value.wrappedValue = $0 }
    }

    /// A read-only row. VoiceOver reads it as one element, for example
    /// "Fear: 5 of 12".
    init(_ resource: Resource, value: Int, max: Int) {
        self.resource = resource
        self.value = value
        self.max = max
        self.onSelect = nil
    }

    private var isReadOnly: Bool { onSelect == nil }

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text("\(resource.label):")
                .font(Theme.Fonts.fieldLabel)
                .foregroundStyle(Theme.Colors.gray)
            VStack(alignment: .leading, spacing: isReadOnly ? 8 : 0) {
                ForEach(lines, id: \.self) { line in
                    HStack(spacing: isReadOnly ? 8 : 0) {
                        ForEach(line, id: \.self) { number in
                            icon(number)
                        }
                    }
                }
            }
        }
        .accessibilityElement(children: .ignore)
        .modifier(RowAccessibility(
            label: resource.label,
            value: value,
            max: max,
            onSelect: onSelect
        ))
    }

    /// The icon numbers (1-based), split into lines of `iconsPerLine`.
    private var lines: [[Int]] {
        stride(from: 1, through: resource.slots, by: Self.iconsPerLine).map { start in
            Array(start...Swift.min(start + Self.iconsPerLine - 1, resource.slots))
        }
    }

    private func state(of number: Int) -> ResourceIcon.State {
        if number > max { .disabled } else if number <= value { .filled } else { .empty }
    }

    @ViewBuilder
    private func icon(_ number: Int) -> some View {
        let image = ResourceIconImage(icon: resource.icon, state: state(of: number))
            .frame(width: iconSize, height: iconSize)

        if let onSelect {
            Button {
                onSelect(number)
            } label: {
                image
                    // Pad to a 44pt tap target at the default text size.
                    .padding(10)
                    .contentShape(.rect)
            }
            .buttonStyle(.plain)
            // Not `.disabled`, which would dim the icon on top of its
            // disabled gray.
            .allowsHitTesting(number <= max)
        } else {
            image
        }
    }
}

/// VoiceOver for the whole row as a single element. Read-only rows announce
/// "<Label>: <value> of <max>", as docs/requirements.md asks; editable rows are
/// adjustable, so swiping up or down changes the value within 0 to `max`.
private struct RowAccessibility: ViewModifier {
    let label: String
    let value: Int
    let max: Int
    let onSelect: ((Int) -> Void)?

    func body(content: Content) -> some View {
        if let onSelect {
            content
                .accessibilityLabel(label)
                .accessibilityValue("\(value) of \(max)")
                .accessibilityAdjustableAction { direction in
                    switch direction {
                    case .increment: onSelect(Swift.min(value + 1, max))
                    case .decrement: onSelect(Swift.max(value - 1, 0))
                    @unknown default: break
                    }
                }
        } else {
            content
                .accessibilityLabel("\(label): \(value) of \(max)")
                .accessibilityAddTraits(.isImage)
        }
    }
}

#Preview("Read-only") {
    VStack(alignment: .leading, spacing: 16) {
        ResourceIconsRow(.fear, value: 5, max: 12)
        ResourceIconsRow(.hope, value: 2, max: 6)
        ResourceIconsRow(.hitPoints, value: 3, max: 8)
        ResourceIconsRow(.stress, value: 0, max: 6)
        ResourceIconsRow(.armorSlots, value: 4, max: 4)
    }
    .padding()
    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
    .background(Theme.Colors.purple)
    .onAppear { FontRegistration.registerBundledFonts() }
}
