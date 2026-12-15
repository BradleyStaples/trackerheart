package com.trackerheart.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import com.trackerheart.R
import com.trackerheart.ui.theme.BrandBlueDark
import com.trackerheart.ui.theme.BrandGoldLight
import com.trackerheart.ui.theme.BrandGray
import com.trackerheart.ui.theme.BrandTeal

/**
 * An editable resource without a Max, such as Fear or Hope: every slot is enabled.
 * The row's 0 icon clears the value. Ported from
 * web/src/components/ResourceIconsManager.tsx.
 *
 * Edits only call [onValueChange]; saving them is up to the screen.
 */
@Composable
fun ResourceEditor(
    resource: Resource,
    value: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    ResourceIconsRow(resource, value, max = resource.slots, onValueChange, modifier)
}

/**
 * An editable resource with a Max picker (0 to the resource's slots) at the far end
 * of the label's line. Icons beyond [max] are disabled, and lowering Max below the
 * value lowers the value to match, in the same [onChange] call.
 */
@Composable
fun ResourceEditor(
    resource: Resource,
    value: Int,
    max: Int,
    onChange: (value: Int, max: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    ResourceIconsRow(
        resource = resource,
        value = value,
        max = max,
        onValueChange = { onChange(it, max) },
        modifier = modifier,
    ) {
        MaxPicker(resource, max, onMaxChange = { newMax -> onChange(valueForMax(value, newMax), newMax) })
    }
}

/** The value after Max changes to [max]: lowered to match if it was above it. */
internal fun valueForMax(value: Int, max: Int): Int = minOf(value, max)

/**
 * "Max" and a small white menu button, like the web's `<select>`. TalkBack reads
 * the button as "Max Hit Points", since every Max picker shares the visible text.
 */
@Composable
private fun MaxPicker(resource: Resource, max: Int, onMaxChange: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val label = stringResource(R.string.resource_max_label, stringResource(resource.label))
    val shape = RoundedCornerShape(6.dp)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.resource_max),
            style = MaterialTheme.typography.bodyLarge,
            color = BrandGray,
            modifier = Modifier.clearAndSetSemantics {},
        )
        Box {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(shape)
                    .background(Color.White)
                    .clickable(role = Role.DropdownList) { expanded = true }
                    .semantics {
                        contentDescription = label
                        stateDescription = max.toString()
                    }
                    .padding(start = 10.dp, top = 2.dp, bottom = 2.dp),
            ) {
                Text(
                    text = max.toString(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = BrandBlueDark,
                )
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_drop_down),
                    contentDescription = null,
                    tint = BrandBlueDark,
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = Color.White,
            ) {
                for (number in 0..resource.slots) {
                    DropdownMenuItem(
                        text = { Text(number.toString()) },
                        onClick = {
                            expanded = false
                            onMaxChange(number)
                        },
                        colors = MenuDefaults.itemColors(textColor = BrandBlueDark),
                        modifier = Modifier.semantics { selected = number == max },
                    )
                }
            }
        }
    }
}

private class ResourcePreviewProvider : PreviewParameterProvider<Resource> {
    override val values = Resource.entries.asSequence()
}

/**
 * Each resource, editable and read-only, at 0, partly filled and full; resources
 * with a Max also with some icons disabled and with Max 0. The editors respond to
 * taps in interactive mode.
 */
@Preview(widthDp = 360)
@Composable
private fun ResourceStatesPreview(@PreviewParameter(ResourcePreviewProvider::class) resource: Resource) {
    val slots = resource.slots
    // (value, max) pairs.
    val states = buildList {
        add(0 to slots)
        add(slots / 2 to slots)
        add(slots to slots)
        if (resource.hasMax) {
            add(3 to 8)
            add(0 to 0)
        }
    }

    ResourcePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Editable", color = BrandGoldLight, style = MaterialTheme.typography.titleMedium)
            states.forEach { (initialValue, initialMax) ->
                var value by remember { mutableIntStateOf(initialValue) }
                var max by remember { mutableIntStateOf(initialMax) }
                if (resource.hasMax) {
                    ResourceEditor(resource, value, max, onChange = { v, m -> value = v; max = m })
                } else {
                    ResourceEditor(resource, value, onValueChange = { value = it })
                }
            }
            HorizontalDivider(color = BrandTeal)
            Text("Read-only", color = BrandGoldLight, style = MaterialTheme.typography.titleMedium)
            states.forEach { (value, max) ->
                ResourceIconsRow(resource, value, max)
            }
        }
    }
}
