package com.nil.behisebe.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nil.behisebe.data.model.Category

const val DEFAULT_CATEGORY_ICON = "📦"
private val UncategorisedColor = Color(0xFF94A3B8)

// An expense has no category once its category is deleted, so these accept null.
val Category?.displayName: String get() = this?.name ?: "Uncategorised"
val Category?.displayIcon: String
    get() = this?.icon?.ifBlank { null } ?: DEFAULT_CATEGORY_ICON
val Category?.displayColor: Color get() = this?.let { Color(it.color) } ?: UncategorisedColor

/** Round tinted emoji badge. Decorative: always shown next to the category's name. */
@Composable
fun CategoryBadge(category: Category?, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    CategoryBadge(category.displayIcon, category.displayColor, modifier, size)
}

@Composable
fun CategoryBadge(icon: String, color: Color, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    // Sized from the badge rather than in sp, so a large font scale cannot overflow it.
    val emojiSize = with(LocalDensity.current) { (size * 0.45f).toSp() }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.2f))
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = icon,
            fontSize = emojiSize,
            maxLines = 1,
            overflow = TextOverflow.Clip,
        )
    }
}
