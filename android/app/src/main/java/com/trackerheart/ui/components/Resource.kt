package com.trackerheart.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import com.trackerheart.R
import com.trackerheart.ui.theme.BrandBlue

/**
 * The icons in res/drawable, converted from web/public/icons. The web app colors
 * one SVG's fill and stroke separately; a drawable tints with only one color, so
 * each icon is two drawables, tinted in code: `icon_<name>_outline` (the SVG's
 * stroke) and `icon_<name>_fill` (its fill).
 */
enum class ResourceIcon(@DrawableRes val fill: Int, @DrawableRes val outline: Int) {
    Skull(R.drawable.icon_skull_fill, R.drawable.icon_skull_outline),
    Heart(R.drawable.icon_heart_fill, R.drawable.icon_heart_outline),
    Cross(R.drawable.icon_cross_fill, R.drawable.icon_cross_outline),
    Star(R.drawable.icon_star_fill, R.drawable.icon_star_outline),
    Shield(R.drawable.icon_shield_fill, R.drawable.icon_shield_outline),

    /** The slashed circle that starts every editable row and sets the value to 0. */
    Zero(R.drawable.icon_zero_fill, R.drawable.icon_zero_outline),
}

/** How an icon is drawn, from "Resource icons" in docs/requirements.md. */
enum class IconState {
    /** Marked: the icon's number is at most the value. */
    Filled,

    /** Available: above the value but within Max. */
    Empty,

    /** Beyond Max. */
    Disabled,
}

/** The colors of the web app's SVGs. */
object ResourceIconColors {
    /** The inside of filled icons (`#467ff7`). */
    val fill = BrandBlue

    /** The outline of filled and empty icons. */
    val outline = Color.White

    /** The outline of disabled icons. */
    val disabledOutline = Color(0xFF999999)
}

/** The state of icon [number] (1-based) in a row showing [value] out of [max]. */
internal fun iconState(number: Int, value: Int, max: Int): IconState = when {
    number > max -> IconState.Disabled
    number <= value -> IconState.Filled
    else -> IconState.Empty
}

/** The 0 icon is filled only when the value is 0, and is never disabled. */
internal fun zeroIconState(value: Int): IconState =
    if (value == 0) IconState.Filled else IconState.Empty

/** An icon drawn in one of its states: the fill layer under the outline layer. */
@Composable
fun ResourceIconImage(icon: ResourceIcon, state: IconState, modifier: Modifier = Modifier) {
    Box(modifier) {
        if (state == IconState.Filled) {
            Image(
                painter = painterResource(icon.fill),
                contentDescription = null,
                colorFilter = ColorFilter.tint(ResourceIconColors.fill),
                modifier = Modifier.fillMaxSize(),
            )
        }
        Image(
            painter = painterResource(icon.outline),
            contentDescription = null,
            colorFilter = ColorFilter.tint(
                if (state == IconState.Disabled) {
                    ResourceIconColors.disabledOutline
                } else {
                    ResourceIconColors.outline
                }
            ),
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/**
 * A resource shown as a row of icons. See the "Resource icons" table in
 * docs/requirements.md.
 *
 * @property label the visible name, also used in TalkBack text.
 * @property count what tapping an icon sets the value to, such as "2 Hit Points".
 * @property slots how many icons the row shows.
 * @property hasMax whether the resource has a user-set Max (0 to [slots]). Without
 *   one, every slot is enabled.
 */
enum class Resource(
    @StringRes val label: Int,
    @PluralsRes val count: Int,
    val icon: ResourceIcon,
    val slots: Int,
    val hasMax: Boolean,
) {
    Fear(R.string.resource_fear, R.plurals.resource_fear_count, ResourceIcon.Skull, 12, false),
    Hope(R.string.resource_hope, R.plurals.resource_hope_count, ResourceIcon.Heart, 6, false),
    HitPoints(
        R.string.resource_hit_points, R.plurals.resource_hit_points_count,
        ResourceIcon.Cross, 12, true,
    ),
    Stress(R.string.resource_stress, R.plurals.resource_stress_count, ResourceIcon.Star, 12, true),
    ArmorSlots(
        R.string.resource_armor_slots, R.plurals.resource_armor_slots_count,
        ResourceIcon.Shield, 12, true,
    ),
}
