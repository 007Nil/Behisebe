package com.nil.behisebe.ui.screens.investments

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nil.behisebe.data.model.Investment
import com.nil.behisebe.ui.components.EmptyState
import com.nil.behisebe.ui.components.FittingText
import com.nil.behisebe.ui.components.GroupedRowGap
import com.nil.behisebe.ui.components.TitleAndAmount
import com.nil.behisebe.ui.components.groupedRowShape
import com.nil.behisebe.ui.components.rememberToday
import com.nil.behisebe.ui.theme.tabular
import com.nil.behisebe.utils.toCurrency
import com.nil.behisebe.utils.toDisplayDate
import kotlinx.coroutines.launch

/** Keeps the whole record, not only its id, so a save can tell whether it is still the same one. */
private val InvestmentSaver = Saver<Investment?, List<Any>>(
    save = { it?.let { i -> listOf(i.id, i.amountMinor, i.name, i.date) } ?: emptyList() },
    restore = {
        if (it.isEmpty()) null else Investment(it[0] as Long, it[1] as Long, it[2] as String, it[3] as String)
    },
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvestmentsScreen(onBack: () -> Unit, viewModel: InvestmentsViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
    val today = rememberToday()
    LaunchedEffect(today) { viewModel.setToday(today) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable(stateSaver = InvestmentSaver) { mutableStateOf<Investment?>(null) }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    state.message?.let { message ->
        LaunchedEffect(message) {
            viewModel.onMessageShown()
            scope.launch { snackbarHostState.showSnackbar(message) }
        }
    }

    fun deleteWithUndo(investment: Investment) {
        val undo = viewModel.delete(investment)
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = "Investment deleted",
                actionLabel = "Undo",
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) undo()
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text("Investments") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { adding = true },
                // The button hides its text from TalkBack, so the icon carries the label.
                icon = { Icon(Icons.Filled.Add, contentDescription = "Add investment") },
                text = { Text("Add investment") },
            )
        },
    ) { padding ->
        when {
            state.isLoading -> Unit
            state.investments.isEmpty() -> EmptyState(
                icon = Icons.Outlined.Savings,
                title = "No investments recorded",
                message = "Add money you put into savings, funds or shares. " +
                    "It stays separate from your spending.",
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
                item(key = "totals") {
                    TotalsCard(state.totals, Modifier.padding(bottom = 16.dp))
                }
                itemsIndexed(state.investments, key = { _, item -> item.id }) { index, item ->
                    InvestmentRow(
                        investment = item,
                        shape = groupedRowShape(index, state.investments.size),
                        onClick = { editing = item },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }

    if (adding) {
        InvestmentEditorSheet(
            investment = null,
            nameSuggestions = state.nameSuggestions,
            onSave = { viewModel.save(original = null, it) },
            onDelete = {},
            onDismiss = { adding = false },
        )
    }
    editing?.let { original ->
        InvestmentEditorSheet(
            investment = original,
            nameSuggestions = state.nameSuggestions,
            onSave = { viewModel.save(original, it) },
            onDelete = { deleteWithUndo(original) },
            onDismiss = { editing = null },
        )
    }
}

/** Deliberately not in the emerald of the spending total. */
@Composable
private fun TotalsCard(totals: InvestmentTotals, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surfaceContainer, MaterialTheme.shapes.large)
            .semantics(mergeDescendants = true) {}
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = "Invested",
            style = MaterialTheme.typography.titleSmall,
            color = colors.onSurfaceVariant,
        )
        FittingText(
            text = totals.net.toCurrency(),
            style = MaterialTheme.typography.headlineLarge.tabular,
        )
        listOfNotNull(
            "You have taken out more than you put in.".takeIf { totals.net < 0 },
            "${totals.putIn.toCurrency()} put in, ${totals.takenOut.toCurrency()} taken out"
                .takeIf { totals.takenOut > 0 },
            "${totals.addedThisMonth.toCurrency()} added this month"
                .takeIf { totals.addedThisMonth > 0 },
        ).forEach { line ->
            Text(
                text = line,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun InvestmentRow(
    investment: Investment,
    shape: Shape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val date = investment.date.toDisplayDate()
    TitleAndAmount(
        title = investment.name.ifBlank { "Investment" },
        supporting = if (investment.amountMinor < 0) "Taken out · $date" else date,
        amount = investment.amountMinor.toCurrency(),
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClickLabel = "Edit investment", onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    )
}
