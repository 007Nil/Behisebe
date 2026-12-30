package com.nil.behisebe.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nil.behisebe.data.model.Category
import com.nil.behisebe.ui.theme.tabular
import com.nil.behisebe.utils.toCurrency

private const val STACK_AMOUNT_FONT_SCALE = 1.3f

/** Space between the rows of one group. */
val GroupedRowGap = 2.dp

/** Large corners on the outside of a group of rows, small ones between its rows. */
fun groupedRowShape(index: Int, count: Int): Shape {
    val top = if (index == 0) 20.dp else 4.dp
    val bottom = if (index == count - 1) 20.dp else 4.dp
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

/** Badge, category name with an optional second line, and an amount. */
@Composable
fun CategoryAmountRow(
    category: Category?,
    supporting: String,
    amountMinor: Long,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CategoryBadge(category)
        TitleAndAmount(
            title = category.displayName,
            supporting = supporting,
            amount = amountMinor.toCurrency(),
            modifier = Modifier.weight(1f),
        )
    }
}

/** A title with an optional second line, and an optional amount at the end. */
@Composable
fun TitleAndAmount(
    title: String,
    supporting: String,
    amount: String?,
    modifier: Modifier = Modifier,
    supportingMaxLines: Int = 1,
) {
    // With large fonts the amount moves below the title instead of squeezing it out.
    val stackAmount = LocalDensity.current.fontScale >= STACK_AMOUNT_FONT_SCALE
    val amountText = @Composable {
        if (amount != null) {
            Text(
                text = amount,
                style = MaterialTheme.typography.titleMedium.tabular,
                maxLines = 1,
            )
        }
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (supporting.isNotBlank()) {
                Text(
                    text = supporting,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = supportingMaxLines,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (stackAmount) amountText()
        }
        if (!stackAmount) amountText()
    }
}
