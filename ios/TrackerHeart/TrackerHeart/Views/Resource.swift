//
//  Resource.swift
//  TrackerHeart
//

import SwiftUI

/// The icons in the asset catalog, made from web/public/icons. The web app
/// colors one SVG's fill and stroke separately; a template image takes only one
/// color, so here each icon is two template images, colored in code:
/// `<icon>-outline` (the stroke of `<icon>.svg`) and `<icon>-fill` (its fill).
enum ResourceIcon {
    case skull, heart, cross, star, shield
    /// The slashed circle that starts every editable row and sets the value
    /// to 0.
    case zero

    /// How an icon is drawn, from "Resource icons" in docs/requirements.md.
    enum State {
        /// Marked: the icon's number is at most the value.
        case filled
        /// Available: above the value but within Max.
        case empty
        /// Beyond Max.
        case disabled
    }

    var outline: ImageResource {
        switch self {
        case .skull: .skullOutline
        case .heart: .heartOutline
        case .cross: .crossOutline
        case .star: .starOutline
        case .shield: .shieldOutline
        case .zero: .zeroOutline
        }
    }

    var fill: ImageResource {
        switch self {
        case .skull: .skullFill
        case .heart: .heartFill
        case .cross: .crossFill
        case .star: .starFill
        case .shield: .shieldFill
        case .zero: .zeroFill
        }
    }

    /// The colors of the web app's SVGs.
    enum Colors {
        /// The outline of filled and empty icons.
        static let outline = Color.white
        /// The outline of disabled icons (`#999999`).
        static let disabledOutline = Color(white: 0.6)
        /// The inside of filled icons (`#467ff7`).
        static let fill = Theme.Colors.blue
    }
}

/// An icon drawn in one of its states: the fill layer under the outline layer.
struct ResourceIconImage: View {
    let icon: ResourceIcon
    let state: ResourceIcon.State

    var body: some View {
        ZStack {
            if state == .filled {
                Image(icon.fill)
                    .resizable()
                    .foregroundStyle(ResourceIcon.Colors.fill)
            }
            Image(icon.outline)
                .resizable()
                .foregroundStyle(state == .disabled
                    ? ResourceIcon.Colors.disabledOutline
                    : ResourceIcon.Colors.outline)
        }
    }
}

/// A resource shown as a row of icons. See the "Resource icons" table in
/// docs/requirements.md.
struct Resource {
    /// The visible label, also used in VoiceOver labels.
    let label: String
    let icon: ResourceIcon
    /// How many icons the row shows.
    let slots: Int
    /// Whether the resource has a user-set Max (0 to `slots`). Without one,
    /// every slot is enabled.
    let hasMax: Bool

    static let fear = Resource(label: "Fear", icon: .skull, slots: 12, hasMax: false)
    static let hope = Resource(label: "Hope", icon: .heart, slots: 6, hasMax: false)
    static let hitPoints = Resource(label: "Hit Points", icon: .cross, slots: 12, hasMax: true)
    static let stress = Resource(label: "Stress", icon: .star, slots: 12, hasMax: true)
    static let armorSlots = Resource(label: "Armor Slots", icon: .shield, slots: 12, hasMax: true)

    static let all: [Resource] = [.fear, .hope, .hitPoints, .stress, .armorSlots]

    /// The value with the label, singular for 1: "0 Hit Points", "1 Hit Point",
    /// "3 Stress". Labels ending in a single "s" are plural.
    func count(_ value: Int) -> String {
        let isPlural = label.hasSuffix("s") && !label.hasSuffix("ss")
        let singular = isPlural ? String(label.dropLast()) : label
        return "\(value) \(value == 1 ? singular : label)"
    }
}
