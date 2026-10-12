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
///
/// Editable rows also start with a 0 icon, filled when the value is 0 and
/// never disabled, and lay their icons out in seven columns: 0 to 6 on the
/// first line, 7 to 12 under 1 to 6. An optional accessory, such as a Max
/// picker, sits at the far end of the label's line.
struct ResourceIconsRow<Accessory: View>: View {
    private let resource: Resource
    private let value: Int
    private let max: Int
    /// `nil` in read-only mode.
    private let onSelect: ((Int) -> Void)?
    private let accessory: Accessory

    /// Rows wrap after this many icons.
    private static var iconsPerLine: Int { 6 }

    /// Padding around each editable icon, making a 44pt tap target at the
    /// default text size.
    private static var iconPadding: CGFloat { 8 }

    /// The icon's drawn size, scaled with Dynamic Type but capped so a line of
    /// seven tap targets still fits across the screen.
    @ScaledMetric(relativeTo: .body) private var scaledIconSize: CGFloat = 28
    private var iconSize: CGFloat { min(scaledIconSize, 32) }

    /// An editable row. `max` is the highest icon that can be tapped; icons
    /// above it are disabled.
    init(
        _ resource: Resource,
        value: Binding<Int>,
        max: Int,
        @ViewBuilder accessory: () -> Accessory = { EmptyView() }
    ) {
        self.resource = resource
        self.value = value.wrappedValue
        self.max = max
        self.onSelect = { value.wrappedValue = $0 }
        self.accessory = accessory()
    }

    /// A read-only row. VoiceOver reads it as one element, for example
    /// "Fear: 5 of 12".
    init(_ resource: Resource, value: Int, max: Int) where Accessory == EmptyView {
        self.resource = resource
        self.value = value
        self.max = max
        self.onSelect = nil
        self.accessory = EmptyView()
    }

    var body: some View {
        if let onSelect {
            editableBody(onSelect)
        } else {
            readOnlyBody
        }
    }

    // MARK: Read-only

    private var readOnlyBody: some View {
        VStack(alignment: .leading, spacing: 4) {
            label
            VStack(alignment: .leading, spacing: 8) {
                ForEach(readOnlyLines, id: \.self) { line in
                    HStack(spacing: 8) {
                        ForEach(line, id: \.self) { number in
                            ResourceIconImage(icon: resource.icon, state: state(of: number))
                                .frame(width: iconSize, height: iconSize)
                        }
                    }
                }
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(resource.label): \(value) of \(max)")
        .accessibilityAddTraits(.isImage)
    }

    /// The icon numbers (1-based), split into lines of `iconsPerLine`.
    private var readOnlyLines: [[Int]] {
        stride(from: 1, through: resource.slots, by: Self.iconsPerLine).map { start in
            Array(start...Swift.min(start + Self.iconsPerLine - 1, resource.slots))
        }
    }

    // MARK: Editable

    private var cellSize: CGFloat { iconSize + 2 * Self.iconPadding }

    /// The first line's columns: the 0 icon and up to `iconsPerLine` more.
    private var columns: Int { Swift.min(resource.slots, Self.iconsPerLine) + 1 }

    private func editableBody(_ onSelect: @escaping (Int) -> Void) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            // Inset by the icons' padding, so the label and accessory line up
            // with the drawn icons beneath them rather than their tap targets.
            ViewThatFits(in: .horizontal) {
                HStack(spacing: 8) {
                    label
                    Spacer(minLength: 0)
                    accessory
                }
                // At large text sizes the accessory moves under the label.
                VStack(alignment: .leading, spacing: 8) {
                    label
                    accessory
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            .padding(.horizontal, Self.iconPadding)
            .frame(width: CGFloat(columns) * cellSize)

            Grid(horizontalSpacing: 0, verticalSpacing: 0) {
                GridRow {
                    ForEach(0..<columns, id: \.self) { number in
                        editableIcon(number, onSelect: onSelect)
                    }
                }
                if resource.slots > Self.iconsPerLine {
                    GridRow {
                        // Nothing sits under the 0 icon.
                        Color.clear
                            .gridCellUnsizedAxes([.horizontal, .vertical])
                        ForEach(columns...resource.slots, id: \.self) { number in
                            editableIcon(number, onSelect: onSelect)
                        }
                    }
                }
            }
        }
        .accessibilityElement(children: .contain)
        .accessibilityLabel(resource.label)
    }

    @ViewBuilder
    private func editableIcon(_ number: Int, onSelect: @escaping (Int) -> Void) -> some View {
        let isZero = number == 0
        let iconState: ResourceIcon.State = isZero
            ? (value == 0 ? .filled : .empty)
            : state(of: number)
        let isDisabled = iconState == .disabled

        let button = Button {
            onSelect(number)
        } label: {
            ResourceIconImage(icon: isZero ? .zero : resource.icon, state: iconState)
                .frame(width: iconSize, height: iconSize)
                .padding(Self.iconPadding)
                .contentShape(.rect)
        }
        .buttonStyle(IconButtonStyle())
        .disabled(isDisabled)
        // The icons stop growing so seven fit across the screen, so at
        // accessibility text sizes a long press shows what each one sets.
        // Text only: the white icons would vanish on the viewer's light
        // background.
        .accessibilityShowsLargeContentViewer {
            Text(resource.count(number))
        }
        .accessibilityLabel("\(number)")
        .accessibilityAddTraits(number == value ? .isSelected : [])

        // The tooltip and VoiceOver hint say what the value will be set to.
        // Disabled icons have none.
        if isDisabled {
            button
        } else {
            button.help(resource.count(number))
        }
    }

    // MARK: Shared

    private var label: some View {
        Text(resource.label)
            .font(Theme.Fonts.fieldLabel)
            .foregroundStyle(Theme.Colors.gray)
    }

    private func state(of number: Int) -> ResourceIcon.State {
        if number > max { .disabled } else if number <= value { .filled } else { .empty }
    }
}

/// Dims an icon while it's pressed. Unlike `.plain`, it doesn't dim disabled
/// icons, which already have their own gray.
private struct IconButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .opacity(configuration.isPressed ? 0.6 : 1)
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
