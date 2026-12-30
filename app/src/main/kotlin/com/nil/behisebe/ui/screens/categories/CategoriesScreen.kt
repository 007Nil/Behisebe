package com.nil.behisebe.ui.screens.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nil.behisebe.data.model.Category
import com.nil.behisebe.ui.components.CategoryBadge
import com.nil.behisebe.ui.components.ConfirmDialog
import com.nil.behisebe.ui.components.EmptyState
import com.nil.behisebe.ui.components.GroupedRowGap
import com.nil.behisebe.ui.components.groupedRowShape

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(viewModel: CategoriesViewModel = viewModel()) {
    val categories by viewModel.categories.collectAsState()
    // Ids rather than categories, so an open sheet or dialog survives rotation.
    var adding by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<Long?>(null) }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text("Categories") },
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { adding = true },
                // The button hides its text from TalkBack, so the icon carries the label.
                icon = { Icon(Icons.Filled.Add, contentDescription = "Add category") },
                text = { Text("Add category") },
            )
        },
    ) { padding ->
        val items = categories
        when {
            items == null -> Unit
            items.isEmpty() -> EmptyState(
                icon = Icons.Outlined.Category,
                title = "No categories",
                message = "Add one to sort your expenses.",
                modifier = Modifier.padding(padding),
            )
            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                // The bottom space lets the last row scroll clear of the floating button.
                contentPadding = PaddingValues(
                    start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(GroupedRowGap),
            ) {
                itemsIndexed(items, key = { _, category -> category.id }) { index, category ->
                    CategoryRow(
                        category = category,
                        shape = groupedRowShape(index, items.size),
                        onEdit = { editingId = category.id },
                        onDelete = { deletingId = category.id },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }

    if (adding) {
        CategoryEditorSheet(
            category = null,
            onSave = viewModel::addCategory,
            onDismiss = { adding = false },
        )
    }

    categories?.find { it.id == editingId }?.let { category ->
        CategoryEditorSheet(
            category = category,
            onSave = { name, icon, color ->
                viewModel.updateCategory(category.copy(name = name, icon = icon, color = color))
            },
            onDismiss = { editingId = null },
        )
    }

    categories?.find { it.id == deletingId }?.let { category ->
        val count by produceState<Int?>(initialValue = null, category) {
            value = viewModel.countExpenses(category)
        }
        // The count takes a moment to load; the question is only fair with it.
        count?.let { expenseCount ->
            ConfirmDialog(
                title = "Delete ${category.name}?",
                message = deletionMessage(expenseCount),
                confirmLabel = "Delete",
                onConfirm = {
                    viewModel.deleteCategory(category)
                    deletingId = null
                },
                onDismiss = { deletingId = null },
            )
        }
    }
}

private fun deletionMessage(expenseCount: Int): String = when (expenseCount) {
    0 -> "No expenses use it."
    1 -> "Its 1 expense is kept, but it becomes uncategorised. This can't be undone."
    else -> "Its $expenseCount expenses are kept, but they become uncategorised. " +
        "This can't be undone."
}

@Composable
private fun CategoryRow(
    category: Category,
    shape: Shape,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClickLabel = "Edit category", onClick = onEdit)
            .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CategoryBadge(category)
        Text(
            text = category.name,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onDelete) {
            Icon(
                Icons.Outlined.Delete,
                contentDescription = "Delete ${category.name}",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
