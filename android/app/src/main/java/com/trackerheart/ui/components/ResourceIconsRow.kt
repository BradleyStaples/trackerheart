package com.trackerheart.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isFinite
import com.trackerheart.R
import com.trackerheart.ui.theme.BrandGray
import com.trackerheart.ui.theme.BrandPurple
import com.trackerheart.ui.theme.TrackerHeartTheme

/** Rows of icons wrap after this many, not counting the 0 icon. */
internal const val ICONS_PER_LINE = 6

/** An editable row's columns: the 0 icon, then [ICONS_PER_LINE] more. */
internal const val EDITABLE_COLUMNS = ICONS_PER_LINE + 1

/**
 * The touch target of an editable icon when the width allows it, and always its
 * height, so a narrow cell's target doesn't spill into the line above it.
 */
internal val MaxIconCellSize = 48.dp

/** The drawn size of read-only icons, as on the web (`h-7 w-7`). */
private val ReadOnlyIconSize = 28.dp

/** Space between read-only icons, as on the web (`me-2`). */
private val ReadOnlyIconSpacing = 8.dp

/**
 * The width of each editable icon's touch target: [MaxIconCellSize], or narrower
 * when [EDITABLE_COLUMNS] of those don't fit in [availableWidth]. On a 360dp phone
 * with 16dp padding, that's 328dp / 7 ≈ 46.9dp; at the largest display size, where
 * the screen is 320dp wide, 288dp / 7 ≈ 41.1dp.
 */
internal fun editableCellSize(availableWidth: Dp): Dp =
    if (availableWidth.isFinite) {
        minOf(MaxIconCellSize, availableWidth / EDITABLE_COLUMNS)
    } else {
        MaxIconCellSize
    }

/** An editable icon's drawn size: 28dp in a 48dp cell, as on iOS, scaled with it. */
internal fun editableIconSize(cellSize: Dp): Dp = cellSize * 28 / 48

/**
 * The icon numbers on each line of an editable row: 0 to 6 on the first, and 7 to
 * [slots] on the second, which lines up under 1 to 6.
 */
internal fun editableLines(slots: Int): List<List<Int>> {
    val first = (0..minOf(slots, ICONS_PER_LINE)).toList()
    return if (slots > ICONS_PER_LINE) {
        listOf(first, (ICONS_PER_LINE + 1..slots).toList())
    } else {
        listOf(first)
    }
}

/** The icon numbers on each line of a read-only row, which has no 0 icon. */
internal fun readOnlyLines(slots: Int): List<List<Int>> = (1..slots).chunked(ICONS_PER_LINE)

/**
 * An editable resource: its label and a row of icons where tapping one sets the
 * value to its number. Ported from web/src/components/ResourceIcons.tsx.
 *
 * The row starts with a 0 icon, filled when [value] is 0 and never disabled. Icons
 * up to [value] are filled, icons beyond [max] are disabled, and the rest are
 * empty. Icons are sized from the available width so all seven columns fit.
 *
 * @param accessory shown at the far end of the label's line, such as a Max picker.
 */
@Composable
fun ResourceIconsRow(
    resource: Resource,
    value: Int,
    max: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    accessory: @Composable () -> Unit = {},
) {
    BoxWithConstraints(modifier) {
        val cellSize = editableCellSize(maxWidth)
        val iconSize = editableIconSize(cellSize)

        Column(Modifier.width(cellSize * EDITABLE_COLUMNS)) {
            // Inset by the icons' padding, so the label and accessory line up with
            // the drawn icons beneath them rather than their touch targets.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = (cellSize - iconSize) / 2),
            ) {
                ResourceLabel(resource, Modifier.weight(1f))
                accessory()
            }
            // Like the web's radio group: one icon is selected, the value.
            Column(Modifier.selectableGroup()) {
                editableLines(resource.slots).forEachIndexed { index, line ->
                    Row {
                        // Nothing sits under the 0 icon.
                        if (index > 0) Spacer(Modifier.width(cellSize))
                        line.forEach { number ->
                            EditableIcon(
                                resource = resource,
                                number = number,
                                value = value,
                                max = max,
                                cellSize = cellSize,
                                iconSize = iconSize,
                                onClick = { onValueChange(number) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * A read-only resource: its label and its icons, wrapping after the sixth, with no
 * 0 icon. TalkBack reads it as one node, for example "Fear: 5 of 12".
 */
@Composable
fun ResourceIconsRow(
    resource: Resource,
    value: Int,
    max: Int,
    modifier: Modifier = Modifier,
) {
    val description =
        stringResource(R.string.resource_value_of_max, stringResource(resource.label), value, max)

    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier.clearAndSetSemantics {
            contentDescription = description
            role = Role.Image
        },
    ) {
        ResourceLabel(resource)
        Column(verticalArrangement = Arrangement.spacedBy(ReadOnlyIconSpacing)) {
            readOnlyLines(resource.slots).forEach { line ->
                Row(horizontalArrangement = Arrangement.spacedBy(ReadOnlyIconSpacing)) {
                    line.forEach { number ->
                        ResourceIconImage(
                            icon = resource.icon,
                            state = iconState(number, value, max),
                            modifier = Modifier.size(ReadOnlyIconSize),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ResourceLabel(resource: Resource, modifier: Modifier = Modifier) {
    Text(
        text = stringResource(resource.label),
        style = MaterialTheme.typography.labelLarge,
        color = BrandGray,
        modifier = modifier,
    )
}

/**
 * One editable icon. TalkBack reads its number, and its click label and long-press
 * tooltip say what the value will be set to ("2 Hit Points"). Disabled icons have
 * neither.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditableIcon(
    resource: Resource,
    number: Int,
    value: Int,
    max: Int,
    cellSize: Dp,
    iconSize: Dp,
    onClick: () -> Unit,
) {
    val isZero = number == 0
    val state = if (isZero) zeroIconState(value) else iconState(number, value, max)
    val icon = if (isZero) ResourceIcon.Zero else resource.icon

    if (state == IconState.Disabled) {
        IconCell(icon, state, number, value, cellSize, iconSize, clickLabel = null, onClick)
    } else {
        val count = pluralStringResource(resource.count, number, number)
        TooltipBox(
            positionProvider =
                TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
            tooltip = { PlainTooltip { Text(count) } },
            state = rememberTooltipState(),
        ) {
            IconCell(icon, state, number, value, cellSize, iconSize, clickLabel = count, onClick)
        }
    }
}

@Composable
private fun IconCell(
    icon: ResourceIcon,
    state: IconState,
    number: Int,
    value: Int,
    cellSize: Dp,
    iconSize: Dp,
    clickLabel: String?,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = cellSize, height = MaxIconCellSize)
            .clickable(
                interactionSource = null,
                indication = ripple(bounded = false, radius = cellSize / 2),
                enabled = state != IconState.Disabled,
                onClickLabel = clickLabel,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .semantics {
                contentDescription = number.toString()
                selected = number == value
            },
    ) {
        ResourceIconImage(icon, state, Modifier.size(iconSize))
    }
}

@Composable
internal fun ResourcePreviewSurface(content: @Composable () -> Unit) {
    TrackerHeartTheme {
        Box(
            Modifier
                .background(BrandPurple)
                .padding(16.dp)
        ) {
            content()
        }
    }
}

@Preview(name = "Read-only", widthDp = 360)
@Composable
private fun ReadOnlyRowsPreview() {
    ResourcePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            ResourceIconsRow(Resource.Fear, value = 5, max = 12)
            ResourceIconsRow(Resource.Hope, value = 2, max = 6)
            ResourceIconsRow(Resource.HitPoints, value = 3, max = 8)
            ResourceIconsRow(Resource.Stress, value = 0, max = 6)
            ResourceIconsRow(Resource.ArmorSlots, value = 4, max = 4)
        }
    }
}

/** At 320dp the icons shrink so seven still fit. */
@Preview(name = "Editable, narrow phone", widthDp = 320)
@Preview(name = "Editable, 360dp phone", widthDp = 360)
@Preview(name = "Editable, wide phone", widthDp = 412)
@Composable
private fun EditableRowPreview() {
    var value by remember { mutableIntStateOf(3) }
    ResourcePreviewSurface {
        ResourceIconsRow(Resource.HitPoints, value = value, max = 8, onValueChange = { value = it })
    }
}
