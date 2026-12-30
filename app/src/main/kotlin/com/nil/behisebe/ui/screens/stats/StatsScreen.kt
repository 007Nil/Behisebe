package com.nil.behisebe.ui.screens.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nil.behisebe.data.db.NO_CATEGORY
import com.nil.behisebe.data.model.InvestmentSummary
import com.nil.behisebe.ui.components.CategoryAmountRow
import com.nil.behisebe.ui.components.DonutChart
import com.nil.behisebe.ui.components.DonutSlice
import com.nil.behisebe.ui.components.EmptyMonthMessage
import com.nil.behisebe.ui.components.EmptyState
import com.nil.behisebe.ui.components.GroupedRowGap
import com.nil.behisebe.ui.components.TitleAndAmount
import com.nil.behisebe.ui.components.displayColor
import com.nil.behisebe.ui.components.displayName
import com.nil.behisebe.ui.components.groupedRowShape
import com.nil.behisebe.ui.components.rememberToday
import com.nil.behisebe.utils.toCurrency
import com.nil.behisebe.utils.toDisplayMonth
import com.nil.behisebe.utils.toPercentLabel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    onOpenCategory: (month: String, categoryId: Long) -> Unit,
    onOpenInvestments: () -> Unit,
    viewModel: StatsViewModel = viewModel(),
) {
    val invested by viewModel.invested.collectAsState()
    val state by viewModel.uiState.collectAsState()
    val today = rememberToday()
    LaunchedEffect(today) { viewModel.setToday(today) }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text("Stats") },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        when {
            state.isLoading -> Unit
            !state.hasExpenses -> Column(modifier = Modifier.padding(padding)) {
                EmptyState(
                    icon = Icons.Outlined.PieChart,
                    title = "Nothing to show yet",
                    message = "Add an expense to see where your money goes.",
                    modifier = Modifier.weight(1f),
                )
                InvestedRow(invested, onOpenInvestments, Modifier.padding(16.dp))
            }
            else -> StatsContent(
                state = state,
                invested = invested,
                onSelectMonth = viewModel::selectMonth,
                onOpenCategory = onOpenCategory,
                onOpenInvestments = onOpenInvestments,
                modifier = Modifier.padding(padding),
            )
        }
    }
}

@Composable
private fun StatsContent(
    state: StatsUiState,
    invested: InvestmentSummary?,
    onSelectMonth: (String) -> Unit,
    onOpenCategory: (month: String, categoryId: Long) -> Unit,
    onOpenInvestments: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(GroupedRowGap),
    ) {
        item(key = "week") {
            WeekCard(days = state.week, modifier = Modifier.padding(bottom = 16.dp))
        }
        item(key = "month") {
            MonthSelector(state.months, state.selectedMonth, onSelectMonth)
        }
        if (state.categoryTotals.isEmpty()) {
            item(key = "empty") { EmptyMonthMessage(state.selectedMonth) }
        } else {
            item(key = "chart") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    DonutChart(
                        slices = state.categoryTotals.map {
                            DonutSlice(it.category.displayColor, it.fraction)
                        },
                        centerLabel = state.grandTotal.toCurrency(),
                        description = state.chartDescription(),
                        animationKey = state.selectedMonth,
                    )
                }
            }
            item(key = "breakdown") {
                Text(
                    text = "Breakdown",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier
                        .padding(start = 4.dp, bottom = 8.dp)
                        .semantics { heading() },
                )
            }
            itemsIndexed(state.categoryTotals) { index, item ->
                BreakdownRow(
                    item = item,
                    shape = groupedRowShape(index, state.categoryTotals.size),
                    onClick = {
                        onOpenCategory(state.selectedMonth, item.category?.id ?: NO_CATEGORY)
                    },
                )
            }
        }
        item(key = "invested") {
            InvestedRow(invested, onOpenInvestments, Modifier.padding(top = 24.dp))
        }
    }
}

/** Opens the investments, which are not part of any figure above it. */
@Composable
private fun InvestedRow(
    invested: InvestmentSummary?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasInvestments = invested != null && invested.count > 0
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick)
            .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TitleAndAmount(
            title = "Invested",
            supporting = when {
                invested == null -> ""
                hasInvestments -> "Not counted as spending"
                else -> "Record money you put into savings or funds"
            },
            amount = if (hasInvestments) invested?.netMinor?.toCurrency() else null,
            supportingMaxLines = 2,
            modifier = Modifier.weight(1f),
        )
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun StatsUiState.chartDescription(): String {
    val shares = categoryTotals.joinToString { item ->
        "${item.category.displayName} ${item.fraction.toPercentLabel()}"
    }
    return "${selectedMonth.toDisplayMonth()}, ${grandTotal.toCurrency()} spent. $shares"
}

/** Steps through [months], which are newest first. */
@Composable
private fun MonthSelector(
    months: List<String>,
    selectedMonth: String,
    onSelectMonth: (String) -> Unit,
) {
    val index = months.indexOf(selectedMonth)
    val previous = months.getOrNull(index + 1)
    val next = months.getOrNull(index - 1)
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { previous?.let(onSelectMonth) }, enabled = previous != null) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = "Previous month",
            )
        }
        Text(
            text = selectedMonth.toDisplayMonth(),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = { next?.let(onSelectMonth) }, enabled = next != null) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Next month",
            )
        }
    }
}

@Composable
private fun BreakdownRow(item: CategoryTotal, shape: Shape, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surfaceContainer)
            .clickable(onClickLabel = "Show expenses", onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CategoryAmountRow(
            category = item.category,
            supporting = item.fraction.toPercentLabel(),
            amountMinor = item.total,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(colors.surfaceContainerHighest),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(item.fraction)
                    .fillMaxHeight()
                    .background(item.category.displayColor, CircleShape),
            )
        }
    }
}
