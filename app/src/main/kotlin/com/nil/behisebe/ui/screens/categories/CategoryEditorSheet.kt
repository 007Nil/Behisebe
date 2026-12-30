package com.nil.behisebe.ui.screens.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nil.behisebe.data.model.Category
import com.nil.behisebe.ui.components.CategoryBadge
import com.nil.behisebe.ui.components.DEFAULT_CATEGORY_ICON
import com.nil.behisebe.ui.components.EditorSheet
import com.nil.behisebe.ui.components.SectionTitle
import com.nil.behisebe.ui.components.TonalTextField

private data class Swatch(val name: String, val color: Int)

private val presetSwatches = listOf(
    Swatch("Coral", 0xFFFF6B6B.toInt()),
    Swatch("Orange", 0xFFFB923C.toInt()),
    Swatch("Green", 0xFF34D399.toInt()),
    Swatch("Teal", 0xFF4ECDC4.toInt()),
    Swatch("Blue", 0xFF60A5FA.toInt()),
    Swatch("Purple", 0xFFA78BFA.toInt()),
    Swatch("Pink", 0xFFF472B6.toInt()),
    Swatch("Grey", 0xFF94A3B8.toInt()),
)

private val commonIcons = listOf(
    "🍔", "🛒", "☕", "🍽️", "🚌", "⛽", "🚕", "✈️",
    "🏠", "⚡", "📱", "💊", "🏋️", "🎬", "🎮", "🎵",
    "🛍️", "👕", "🎁", "📚", "🐾", "👶", "💼", DEFAULT_CATEGORY_ICON,
)

// Some emoji are long sequences, e.g. a family is 11 chars and a subdivision flag 14.
private const val MAX_ICON_LENGTH = 16

// All preset colours are light enough for a dark check mark in either theme.
private val CheckColor = Color(0xFF171D1A)

/** Bottom sheet that edits [category], or creates one when it is null. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CategoryEditorSheet(
    category: Category?,
    onSave: (name: String, icon: String, color: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(category?.name.orEmpty()) }
    var icon by rememberSaveable { mutableStateOf(category?.icon ?: DEFAULT_CATEGORY_ICON) }
    var color by rememberSaveable { mutableIntStateOf(category?.color ?: presetSwatches.first().color) }
    val savedIcon = icon.trim().ifEmpty { DEFAULT_CATEGORY_ICON }
    val swatches = remember(category) {
        val current = category?.color
        if (current == null || presetSwatches.any { it.color == current }) {
            presetSwatches
        } else {
            presetSwatches + Swatch("Current colour", current)
        }
    }

    EditorSheet(
        title = if (category == null) "New category" else "Edit category",
        confirmLabel = if (category == null) "Add category" else "Save changes",
        canConfirm = name.isNotBlank(),
        onConfirm = { onSave(name.trim(), savedIcon, color) },
        onDismiss = onDismiss,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            CategoryBadge(icon = savedIcon, color = Color(color), size = 64.dp)
            TonalTextField(
                value = name,
                onValueChange = { name = it },
                label = "Name",
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                ),
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle("Icon")
            FlowRow {
                commonIcons.forEach { option ->
                    IconOption(
                        icon = option,
                        selected = option == savedIcon,
                        onClick = { icon = option },
                    )
                }
            }
            TonalTextField(
                value = icon,
                onValueChange = { if (it.length <= MAX_ICON_LENGTH) icon = it },
                label = "Or type any emoji",
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle("Colour")
            FlowRow {
                swatches.forEach { swatch ->
                    ColorOption(
                        swatch = swatch,
                        selected = swatch.color == color,
                        onClick = { color = swatch.color },
                    )
                }
            }
        }
    }
}

@Composable
private fun IconOption(icon: String, selected: Boolean, onClick: () -> Unit) {
    val background =
        if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(MaterialTheme.shapes.small)
            .background(background)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = icon,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Clip,
        )
    }
}

@Composable
private fun ColorOption(swatch: Swatch, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = swatch.name },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(Color(swatch.color), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = CheckColor)
            }
        }
    }
}
