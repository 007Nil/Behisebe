package com.nil.behisebe.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.nil.behisebe.ui.theme.tabular

private const val RUPEE_PREFIX = "₹ "

/** Large centred amount input. With [requestFocus] it opens the keyboard once, when first shown. */
@Composable
internal fun AmountField(
    value: String,
    onValueChange: (String) -> Unit,
    requestFocus: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var focusPending by rememberSaveable { mutableStateOf(requestFocus) }
    val transformation = remember(colors.onSurfaceVariant) {
        RupeeTransformation(colors.onSurfaceVariant)
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val cursorSpace = with(LocalDensity.current) { 8.dp.roundToPx() }
        val style = rememberFittingStyle(
            text = RUPEE_PREFIX + value,
            style = MaterialTheme.typography.displayLarge.tabular,
            maxWidth = constraints.maxWidth - cursorSpace,
        )
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester),
            textStyle = style.copy(color = colors.onSurface, textAlign = TextAlign.Center),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Done,
            ),
            singleLine = true,
            visualTransformation = transformation,
            cursorBrush = SolidColor(colors.primary),
            decorationBox = { innerTextField ->
                Column(
                    modifier = Modifier.padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "Amount",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onSurfaceVariant,
                    )
                    innerTextField()
                }
            },
        )
        // Inside BoxWithConstraints, whose content is composed late: the field must exist first.
        LaunchedEffect(Unit) {
            if (focusPending) {
                focusPending = false
                focusRequester.requestFocus()
                keyboard?.show()
            }
        }
    }
}

/** Shows "₹ " before the amount, and a muted 0 while it is empty. */
private class RupeeTransformation(private val placeholderColor: Color) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val display = buildAnnotatedString {
            if (text.isEmpty()) {
                withStyle(SpanStyle(color = placeholderColor)) { append(RUPEE_PREFIX + "0") }
            } else {
                append(RUPEE_PREFIX)
                append(text)
            }
        }
        val offsets = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int = offset + RUPEE_PREFIX.length

            override fun transformedToOriginal(offset: Int): Int =
                (offset - RUPEE_PREFIX.length).coerceIn(0, text.length)
        }
        return TransformedText(display, offsets)
    }
}
