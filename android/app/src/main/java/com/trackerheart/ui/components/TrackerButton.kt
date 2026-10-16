package com.trackerheart.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.trackerheart.ui.theme.BrandGold
import com.trackerheart.ui.theme.BrandGray

enum class ButtonVariant {
    /** Gold, for the main action, such as Save. */
    Primary,

    /** Teal, such as Home on screens when nothing loads. */
    Secondary,

    /** Blue, for minor actions, such as Add New Game or Copy. */
    Tertiary,

    /** Red, for actions that delete, such as Delete. */
    Destructive,
}

enum class ButtonSize(internal val horizontalPadding: Dp, internal val verticalPadding: Dp) {
    // Tailwind's px-2 py-1, px-2 py-2.5 and px-4 py-2.5.
    Small(8.dp, 4.dp),
    Medium(8.dp, 10.dp),
    Large(16.dp, 10.dp),

    /** Fills the available width. */
    Full(16.dp, 10.dp),
}

/**
 * The app's button, ported from web/src/components/Button.tsx: a left-to-right
 * gradient with a thin border that, while pressed, turns diagonal with a darker
 * border and a gold ring. The text colors meet 4.5:1 contrast across the whole
 * gradient, so Secondary and Destructive are darker than on the web, which only
 * meets it at the center. Small buttons keep a 48dp touch target around them.
 *
 * [detail] is read after the label by TalkBack only, to tell apart buttons that
 * share a label, such as each Character's Remove from Game.
 */
@Composable
fun TrackerButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.Primary,
    size: ButtonSize = ButtonSize.Medium,
    enabled: Boolean = true,
    detail: String? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    val active = enabled && pressed
    val colors = variant.colors
    val shape = RoundedCornerShape(ButtonCornerRadius)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .then(if (size == ButtonSize.Full) Modifier.fillMaxWidth() else Modifier)
            .alpha(if (enabled) 1f else 0.5f)
            // The ring sits just outside the button, like Tailwind's ring, so
            // it's drawn before the clip.
            .drawWithContent {
                drawContent()
                if (enabled && (pressed || focused)) {
                    val ring = RingWidth.toPx()
                    val radius = (ButtonCornerRadius + RingWidth / 2).toPx()
                    drawRoundRect(
                        color = BrandGold,
                        topLeft = Offset(-ring / 2, -ring / 2),
                        size = Size(this.size.width + ring, this.size.height + ring),
                        cornerRadius = CornerRadius(radius),
                        style = Stroke(ring),
                    )
                }
            }
            .clip(shape)
            .background(
                if (active) {
                    Brush.linearGradient(colors.gradient)
                } else {
                    Brush.horizontalGradient(colors.gradient)
                },
            )
            .border(1.dp, if (active) colors.pressedBorder else colors.border, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .then(
                if (detail != null) {
                    Modifier.clearAndSetSemantics { contentDescription = "$label ($detail)" }
                } else {
                    Modifier
                },
            )
            .padding(horizontal = size.horizontalPadding, vertical = size.verticalPadding),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (active) colors.pressedText else colors.text,
            textAlign = TextAlign.Center,
        )
    }
}

private val ButtonCornerRadius = 6.dp
private val RingWidth = 3.dp

private class ButtonColors(
    val gradient: List<Color>,
    val text: Color,
    val pressedText: Color,
    val border: Color,
    val pressedBorder: Color,
)

// Tailwind 4's palette colors used by Button.tsx, converted from the oklch
// values in tailwindcss/theme.css to sRGB.
private val Yellow300 = Color(0xFFFFDF20)
private val Yellow400 = Color(0xFFFDC700)
private val Yellow500 = Color(0xFFF0B100)
private val Teal300 = Color(0xFF46ECD5)
private val Teal400 = Color(0xFF00D5BE)
private val Teal500 = Color(0xFF00BBA7)
private val Teal950 = Color(0xFF022F2E)
private val Purple800 = Color(0xFF6E11B0)
private val Purple900 = Color(0xFF59168B)
private val Violet900 = Color(0xFF4D179A)
private val Blue600 = Color(0xFF155DFC)
private val Blue700 = Color(0xFF1447E6)
private val Blue800 = Color(0xFF193CB8)
private val Blue900 = Color(0xFF1C398E)
private val Red600 = Color(0xFFE7000B)
private val Red700 = Color(0xFFC10007)
private val Red800 = Color(0xFF9F0712)
private val Red900 = Color(0xFF82181A)
private val Red950 = Color(0xFF460809)

private val ButtonVariant.colors: ButtonColors
    get() = when (this) {
        ButtonVariant.Primary -> ButtonColors(
            gradient = listOf(Yellow300, Yellow400, Yellow500),
            text = Violet900,
            pressedText = Violet900,
            border = Purple800,
            pressedBorder = Purple900,
        )
        ButtonVariant.Secondary -> ButtonColors(
            gradient = listOf(Teal300, Teal400, Teal500),
            // teal-900, as on the web, is only 3.88:1 against teal-500.
            text = Teal950,
            pressedText = Teal950,
            border = Purple800,
            pressedBorder = Purple900,
        )
        ButtonVariant.Tertiary -> ButtonColors(
            gradient = listOf(Blue600, Blue700, Blue800),
            text = BrandGray,
            pressedText = Color.White,
            border = Blue600,
            pressedBorder = Blue900,
        )
        ButtonVariant.Destructive -> ButtonColors(
            // One step darker than the web's red-500 to red-700, where white
            // is only 3.81:1 against red-500. White on red-600 is 4.77:1.
            gradient = listOf(Red600, Red700, Red800),
            text = Color.White,
            pressedText = Color.White,
            border = Red900,
            pressedBorder = Red950,
        )
    }

@Preview(widthDp = 360)
@Composable
private fun TrackerButtonPreview() {
    PreviewSurface {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 8.dp),
        ) {
            TrackerButton("Save", onClick = {})
            TrackerButton("Join Game", onClick = {}, variant = ButtonVariant.Secondary, size = ButtonSize.Large)
            TrackerButton("Add New Game", onClick = {}, variant = ButtonVariant.Tertiary, size = ButtonSize.Small)
            TrackerButton("Delete", onClick = {}, variant = ButtonVariant.Destructive, size = ButtonSize.Full)
            TrackerButton("Save", onClick = {}, size = ButtonSize.Full, enabled = false)
        }
    }
}
