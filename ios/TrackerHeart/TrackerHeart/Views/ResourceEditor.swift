//
//  ResourceEditor.swift
//  TrackerHeart
//

import SwiftUI

/// An editable resource: its icon row, a Clear button, and for resources with
/// a Max, a Max picker. Ported from web/src/components/ResourceIconsManager.tsx.
///
/// Edits only change the bindings; saving them is up to the screen.
struct ResourceEditor: View {
    private let resource: Resource
    @Binding private var value: Int
    /// `nil` when the resource has no Max picker, in which case every slot is
    /// enabled.
    private let max: Binding<Int>?

    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    /// - Parameter max: the resource's Max, shown as a picker from 0 to the
    ///   resource's slot count. Pass `nil` for resources without one, such as
    ///   Fear and Hope.
    init(_ resource: Resource, value: Binding<Int>, max: Binding<Int>? = nil) {
        self.resource = resource
        self._value = value
        self.max = max
    }

    private var currentMax: Int { max?.wrappedValue ?? resource.slots }

    var body: some View {
        // At accessibility text sizes the controls sit above the icons, so the
        // row of six still fits across the screen.
        let layout = dynamicTypeSize.isAccessibilitySize
            ? AnyLayout(VStackLayout(alignment: .leading, spacing: 8))
            : AnyLayout(HStackLayout(alignment: max == nil ? .center : .top, spacing: 8))

        layout {
            VStack(alignment: .leading, spacing: 8) {
                if let max {
                    maxPicker(max)
                }
                clearButton
            }
            .frame(minWidth: 72, alignment: .leading)

            ResourceIconsRow(resource, value: $value, max: currentMax)
        }
    }

    private func maxPicker(_ max: Binding<Int>) -> some View {
        // Lowering Max below the value lowers the value to match.
        let clampingMax = Binding<Int>(
            get: { max.wrappedValue },
            set: { newMax in
                max.wrappedValue = newMax
                if value > newMax {
                    value = newMax
                }
            }
        )

        return VStack(alignment: .leading, spacing: 4) {
            Text("Max")
                .font(Theme.Fonts.fieldLabel)
                .foregroundStyle(Theme.Colors.gray)
            Picker("\(resource.label) Max", selection: clampingMax) {
                ForEach(0...resource.slots, id: \.self) { number in
                    Text("\(number)").tag(number)
                }
            }
            .pickerStyle(.menu)
            .labelsHidden()
            .tint(Theme.Colors.blue)
            .background(.white, in: .rect(cornerRadius: 6))
        }
    }

    // A stand-in for the web app's small tertiary button; the shared button
    // styles come later (docs/ios-tasks.md task 10).
    private var clearButton: some View {
        Button("Clear") {
            value = 0
        }
        .font(Theme.Fonts.fieldLabel)
        .foregroundStyle(Theme.Colors.gray)
        .padding(.horizontal, 8)
        .padding(.vertical, 4)
        .background(Color.purple.opacity(0.6), in: .rect(cornerRadius: 6))
        .accessibilityLabel("Clear \(resource.label)")
    }
}

#Preview("Fear") {
    @Previewable @State var fear = 5
    ResourceEditorPreview { ResourceEditor(.fear, value: $fear) }
}

#Preview("Hope") {
    @Previewable @State var hope = 2
    ResourceEditorPreview { ResourceEditor(.hope, value: $hope) }
}

#Preview("Hit Points") {
    @Previewable @State var hitPoints = 3
    @Previewable @State var maxHitPoints = 8
    ResourceEditorPreview { ResourceEditor(.hitPoints, value: $hitPoints, max: $maxHitPoints) }
}

#Preview("Stress") {
    @Previewable @State var stress = 1
    @Previewable @State var maxStress = 6
    ResourceEditorPreview { ResourceEditor(.stress, value: $stress, max: $maxStress) }
}

#Preview("Armor Slots") {
    @Previewable @State var armorSlots = 0
    @Previewable @State var maxArmorSlots = 3
    ResourceEditorPreview { ResourceEditor(.armorSlots, value: $armorSlots, max: $maxArmorSlots) }
}

/// The app's background and fonts around a preview.
private struct ResourceEditorPreview<Content: View>: View {
    @ViewBuilder let content: Content

    var body: some View {
        content
            .padding()
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            .background(Theme.Colors.purple)
            .onAppear { FontRegistration.registerBundledFonts() }
    }
}
