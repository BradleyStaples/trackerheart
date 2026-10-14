package com.trackerheart.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trackerheart.R
import com.trackerheart.ui.theme.BrandBlueDark
import com.trackerheart.ui.theme.BrandGold
import com.trackerheart.ui.theme.BrandGray

/** The longest name `firebase/firestore.rules` accepts (web: `MAX_NAME_LENGTH`). */
const val MAX_NAME_LENGTH = 100

/**
 * [text] cut to at most [maxLength] UTF-16 units, as the web's `maxLength`
 * counts, without splitting a surrogate pair.
 */
internal fun limitLength(text: String, maxLength: Int = MAX_NAME_LENGTH): String {
    if (text.length <= maxLength) return text
    val end = if (maxLength > 0 && text[maxLength - 1].isHighSurrogate()) maxLength - 1 else maxLength
    return text.substring(0, end)
}

/**
 * A labeled name field in the web app's form style: a bold "Label:" above a
 * white field with a teal border and blue-dark text, and a gold ring while
 * focused. Input, including pasted text, is cut to [maxLength] as it's entered,
 * so a save never fails on length.
 *
 * [required] adds "(required)" after the label. TalkBack has no required state
 * for text fields, so the field's description says it instead ("Game name,
 * required"), as on iOS.
 *
 * Names capitalize each word by default; other fields, such as the Invite
 * Code, pass their own [keyboardOptions].
 */
@Composable
fun NameTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    required: Boolean = true,
    maxLength: Int = MAX_NAME_LENGTH,
    keyboardOptions: KeyboardOptions = NameKeyboardOptions,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val requiredTag = stringResource(R.string.field_required_tag)
    val description = if (required) stringResource(R.string.field_required_label, label) else label
    val shape = RoundedCornerShape(4.dp)

    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = buildAnnotatedString {
                append("$label:")
                if (required) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Normal, fontSize = 13.sp)) {
                        append(" $requiredTag")
                    }
                }
            },
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
            color = BrandGray,
            modifier = Modifier.clearAndSetSemantics {},
        )
        BasicTextField(
            value = value,
            onValueChange = { onValueChange(limitLength(it, maxLength)) },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = BrandBlueDark),
            cursorBrush = SolidColor(BrandBlueDark),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            interactionSource = interactionSource,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = description },
            decorationBox = { innerTextField ->
                Box(
                    Modifier
                        // The web's focus ring, with room kept for it so the
                        // field doesn't move when it appears.
                        .border(3.dp, if (focused) BrandGold else Color.Transparent, RoundedCornerShape(7.dp))
                        .padding(3.dp)
                        .background(Color.White, shape)
                        .border(2.dp, FieldBorder, shape)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    innerTextField()
                }
            },
        )
    }
}

/** Capitalizes each word, as names are written. */
private val NameKeyboardOptions = KeyboardOptions(
    capitalization = KeyboardCapitalization.Words,
    imeAction = ImeAction.Done,
)

// Tailwind's teal-400, the web's field border.
private val FieldBorder = Color(0xFF00D5BE)

@Preview(widthDp = 360)
@Composable
private fun NameTextFieldPreview() {
    PreviewSurface {
        var name by remember { mutableStateOf("The Sablewood") }
        var gameMasterName by remember { mutableStateOf("") }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            NameTextField("Game name", name, onValueChange = { name = it })
            NameTextField("GM name", gameMasterName, onValueChange = { gameMasterName = it })
        }
    }
}
