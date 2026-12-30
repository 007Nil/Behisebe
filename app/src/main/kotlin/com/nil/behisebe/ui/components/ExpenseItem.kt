package com.nil.behisebe.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.nil.behisebe.data.model.ExpenseWithCategory

/** Expense row. Tapping edits it; swiping towards the start edge deletes it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseItem(
    item: ExpenseWithCategory,
    shape: Shape,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val currentOnDelete by rememberUpdatedState(onDelete)

    // Not rememberSwipeToDismissBoxState: that one is saved per list key, so an expense brought
    // back by Undo would reappear already swiped away.
    val swipeState = remember {
        SwipeToDismissBoxState(
            initialValue = SwipeToDismissBoxValue.Settled,
            density = density,
            positionalThreshold = { distance -> distance * 0.4f },
        )
    }
    LaunchedEffect(swipeState.currentValue) {
        if (swipeState.currentValue == SwipeToDismissBoxValue.EndToStart) currentOnDelete()
    }

    SwipeToDismissBox(
        state = swipeState,
        enableDismissFromStartToEnd = false,
        modifier = modifier.clip(shape),
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.errorContainer)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = null,
                    tint = colors.onErrorContainer,
                )
            }
        },
    ) {
        ExpenseRow(
            item = item,
            supporting = item.expense.note,
            onClick = onClick,
            modifier = Modifier.semantics {
                customActions = listOf(
                    CustomAccessibilityAction("Delete expense") {
                        currentOnDelete()
                        true
                    }
                )
            },
        )
    }
}

/** The row itself, for lists where swiping does nothing. */
@Composable
fun ExpenseRow(
    item: ExpenseWithCategory,
    supporting: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CategoryAmountRow(
        category = item.category,
        supporting = supporting,
        amountMinor = item.expense.amountMinor,
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClickLabel = "Edit expense", onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    )
}
