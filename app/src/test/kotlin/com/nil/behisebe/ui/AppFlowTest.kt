package com.nil.behisebe.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.lifecycle.ViewModelProvider
import com.nil.behisebe.BehisebeApp
import com.nil.behisebe.MainActivity
import com.nil.behisebe.data.db.DamagedDatabaseNotice
import com.nil.behisebe.data.model.Expense
import com.nil.behisebe.data.model.Investment
import com.nil.behisebe.utils.toCurrency
import com.nil.behisebe.utils.toDisplayMonth
import com.nil.behisebe.utils.toIso
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.time.LocalDate
import java.time.YearMonth
import java.util.concurrent.TimeUnit

/** Drives the real activity, navigation and database through the accessibility semantics. */
@RunWith(RobolectricTestRunner::class)
// Tall enough for lazy lists to compose every row.
@Config(qualifiers = "w411dp-h2400dp")
class AppFlowTest {
    private val app = RuntimeEnvironment.getApplication() as BehisebeApp
    private var controller: ActivityController<MainActivity>? = null

    private val shortcutIntent: Intent
        get() = ShortcutManagerCompat.getDynamicShortcuts(app).single().intent

    /** Lifecycle keeps the first Application it sees in a static field, across tests. */
    @Before
    fun forgetEarlierApplication() {
        ViewModelProvider.AndroidViewModelFactory::class.java.declaredFields
            .single { it.type == ViewModelProvider.AndroidViewModelFactory::class.java }
            .apply { isAccessible = true }
            .set(null, null)
    }

    @After
    fun tearDown() {
        controller?.pause()?.stop()?.destroy()
        // Compose keeps one frame scheduler for all tests in the process: leave none pending,
        // or it would wait forever for a frame that Robolectric drops between tests.
        repeat(12) { pump() }
        app.database.close()
    }

    private fun launch(intent: Intent = Intent(app, MainActivity::class.java)) {
        controller = Robolectric.buildActivity(MainActivity::class.java, intent).setup()
    }

    /** Ends the activity as Android does to an app in the background, then starts it from its state. */
    private fun killAndReturn() {
        val state = Bundle()
        val intent = controller!!.intent
        controller!!.pause().stop().saveInstanceState(state).destroy()
        controller = Robolectric.buildActivity(MainActivity::class.java, intent)
            .create(state).start().restoreInstanceState(state).resume().visible()
    }

    private fun pump() {
        ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
        Thread.sleep(5)
    }

    private fun nodes(): List<SemanticsNode> =
        WindowInspector.getGlobalWindowViews() // Dialogs and sheets have windows of their own.
            .flatMap(::roots)
            .flatMap { it.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true) }

    private fun roots(view: View): List<RootForTest> = when (view) {
        is RootForTest -> listOf(view)
        is ViewGroup -> (0 until view.childCount).flatMap { roots(view.getChildAt(it)) }
        else -> emptyList()
    }

    private fun SemanticsNode.words(): List<String> =
        config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
            config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
            listOfNotNull(config.getOrNull(SemanticsProperties.EditableText)?.text)

    private fun isShown(text: String) = nodes().any { text in it.words() }

    private fun waitFor(what: String, condition: () -> Boolean) {
        repeat(400) {
            if (condition()) return
            pump()
        }
        throw AssertionError("Timed out waiting for $what in ${nodes().map { it.words() }}")
    }

    private fun waitForText(text: String) = waitFor("\"$text\"") { isShown(text) }

    private fun click(text: String) {
        waitForText(text)
        val node = nodes().last {
            text in it.words() && it.config.getOrNull(SemanticsActions.OnClick) != null
        }
        node.config[SemanticsActions.OnClick].action!!.invoke()
        repeat(12) { pump() }
    }

    private fun type(field: String, text: String) {
        waitForText(field)
        val node = nodes().last {
            field in it.words() && it.config.getOrNull(SemanticsActions.SetText) != null
        }
        node.config[SemanticsActions.SetText].action!!.invoke(AnnotatedString(text))
        repeat(4) { pump() }
    }

    private fun back() {
        controller!!.get().onBackPressedDispatcher.onBackPressed()
        repeat(12) { pump() }
    }

    private fun expenses() = runBlocking { app.database.expenseDao().getAllOnce() }

    private fun addExpense(expense: Expense) = runBlocking { app.database.expenseDao().insert(expense) }

    @Test
    fun `the shortcut opens the form on a cold start, once, and Back leads home`() {
        launch(shortcutIntent)
        waitForText("New expense")

        controller!!.recreate()
        waitForText("New expense")
        back()
        waitForText("No expenses yet")

        controller!!.recreate()
        repeat(12) { pump() }
        assertFalse(isShown("New expense"))
    }

    @Test
    fun `the shortcut opens the form while the app is running`() {
        launch()
        waitForText("No expenses yet")
        controller!!.newIntent(shortcutIntent)
        waitForText("New expense")
        back()
        waitForText("No expenses yet")
    }

    @Test
    fun `the shortcut keeps a form in progress and does not add a second one`() {
        launch()
        click("Add expense")
        type("Note (optional)", "half filled")
        controller!!.newIntent(shortcutIntent)
        repeat(12) { pump() }
        waitForText("half filled")
        back()
        waitForText("No expenses yet")
    }

    @Test
    fun `a new expense typed before Android closed the app is still there and is saved once`() {
        launch()
        click("Add expense")
        type("Note (optional)", "Lunch")
        type("Amount", "250.50")
        killAndReturn()
        waitForText("Lunch")
        waitForText("₹ 250.50")
        click("Save expense")
        waitForText("Spent in ${YearMonth.now().toString().toDisplayMonth()}")
        assertEquals(listOf(25050L to "Lunch"), expenses().map { it.amountMinor to it.note })
    }

    @Test
    fun `edits survive Android closing the app and update the same expense`() {
        val today = LocalDate.now().toIso()
        val id = addExpense(Expense(amountMinor = 100, note = "Tea", categoryId = null, date = today))
        launch()
        waitFor("the expense") { nodes().any { "Tea" in it.words() } }
        click("Tea")
        type("Note (optional)", "Coffee")
        killAndReturn()
        waitForText("Coffee")
        click("Save changes")
        waitForText("Coffee")
        assertEquals(listOf(Expense(id, 100, "Coffee", null, today)), expenses())
    }

    @Test
    fun `a form kept from before never overwrites another expense with the same id`() {
        val today = LocalDate.now().toIso()
        val id = addExpense(Expense(amountMinor = 100, note = "Tea", categoryId = null, date = today))
        launch()
        click("Tea")
        type("Note (optional)", "Coffee")
        val replacement = Expense(id, 999, "Rent", null, today)
        runBlocking { app.database.expenseDao().update(replacement) }
        killAndReturn()
        waitForText("Expense not found")
        assertEquals(listOf(replacement), expenses())
    }

    @Test
    fun `saving shows the month of the expense`() {
        val lastMonth = LocalDate.now().minusMonths(1)
        addExpense(Expense(amountMinor = 100, note = "Old", categoryId = null, date = lastMonth.toIso()))
        launch()
        val month = YearMonth.from(lastMonth).toString().toDisplayMonth()
        val current = YearMonth.now().toString().toDisplayMonth()
        waitForText("No expenses in $current yet.")
        click(month)
        click("Old")
        type("Note (optional)", "Older")
        click("Save changes")
        waitForText("Spent in $month")
        waitForText("Older")
        // The current month stays the default until the user picks another one.
        click(current)
        waitForText("Spent in $current")
    }

    @Test
    fun `search finds an expense, keeps the query, and opens the expense`() {
        val today = LocalDate.now().toIso()
        addExpense(Expense(amountMinor = 25000, note = "Lunch", categoryId = null, date = today))
        addExpense(Expense(amountMinor = 9900, note = "Bus", categoryId = null, date = today))
        launch()
        click("Search expenses")
        waitForText("Search notes, categories or amounts")
        type("Search expenses", "250")
        waitForText("1 expense, ${25000L.toCurrency()}")
        killAndReturn()
        waitForText("1 expense, ${25000L.toCurrency()}")
        type("Search expenses", "xyz")
        waitForText("No matching expenses")
    }

    @Test
    fun `a breakdown row in Stats lists the expenses behind it`() {
        val today = LocalDate.now()
        addExpense(Expense(amountMinor = 25000, note = "Lunch", categoryId = null, date = today.toIso()))
        addExpense(Expense(amountMinor = 100, note = "Old", categoryId = null, date = today.minusMonths(2).toIso()))
        launch()
        click("Stats")
        click("Uncategorised")
        waitForText("1 expense, ${25000L.toCurrency()}")
        click("Remove filter ${YearMonth.from(today).toString().toDisplayMonth()}")
        waitForText("2 expenses, ${25100L.toCurrency()}")
        click("Remove filter Uncategorised")
        waitForText("Search notes, categories or amounts")
    }

    @Test
    fun `investments are reachable without expenses and do not count as spending`() {
        runBlocking {
            app.database.investmentDao().insert(
                Investment(amountMinor = 777700, name = "PPF", date = LocalDate.now().toIso())
            )
        }
        launch()
        waitForText("No expenses yet")
        click("Stats")
        waitForText("Nothing to show yet")
        click("Invested")
        waitForText("Investments")
        waitForText("PPF")
        assertTrue(isShown("${777700L.toCurrency()} added this month"))
        back()
        addExpense(Expense(amountMinor = 100, note = "Tea", categoryId = null, date = LocalDate.now().toIso()))
        click("Home")
        waitForText("Spent in ${YearMonth.now().toString().toDisplayMonth()}")
        waitFor("only the expense in the total") {
            nodes().any { n ->
                n.words().any { it.startsWith("Spent in") } && 100L.toCurrency() in n.words()
            }
        }
    }

    @Test
    fun `an investment can be added, edited, deleted and put back`() {
        val today = LocalDate.now().toIso()
        val expense = Expense(id = 1, amountMinor = 100, note = "Tea", categoryId = null, date = today)
        addExpense(expense)
        fun investments() = runBlocking { app.database.investmentDao().getAllOnce() }
        launch()
        click("Stats")
        click("Invested")
        waitForText("No investments recorded")

        click("Add investment")
        waitForText("New investment")
        click("Taken out")
        type("Amount", "500")
        type("Name (optional)", " PPF ")
        // The sheet's button has the same name as the one behind it; click takes the last.
        click("Add investment")
        waitFor("the new row") { investments().isNotEmpty() && isShown("PPF") }
        val added = investments().single()
        assertEquals(Investment(added.id, -50000, "PPF", today), added)
        waitForText("You have taken out more than you put in.")

        click("PPF")
        waitForText("Edit investment")
        type("Amount", "600")
        killAndReturn()
        waitForText("₹ 600")
        click("Save changes")
        waitFor("the change") { investments().single().amountMinor == -60000L }

        click("PPF")
        click("Delete")
        waitForText("Investment deleted")
        assertEquals(emptyList<Investment>(), investments())
        click("Undo")
        waitFor("the row again") { investments() == listOf(added.copy(amountMinor = -60000)) }
        assertEquals(listOf(expense), expenses())
    }

    @Test
    fun `deleting a category says how many expenses use it`() {
        val food = runBlocking { app.database.categoryDao().getAllOnce().single { it.name == "Food" } }
        val today = LocalDate.now().toIso()
        addExpense(Expense(amountMinor = 100, categoryId = food.id, date = today))
        launch()
        click("Categories")
        click("Delete Food")
        waitForText("Its 1 expense is kept, but it becomes uncategorised. This can't be undone.")
        click("Delete")
        waitFor("the deletion") { expenses().single().categoryId == null }
    }

    @Test
    fun `a damaged data file is reported once`() {
        val file = app.getDatabasePath("behisebe.db")
        file.parentFile!!.mkdirs()
        file.writeBytes(ByteArray(20_000) { 7 })
        launch()
        waitForText("Your data file was damaged")
        assertTrue(DamagedDatabaseNotice(app).isPending)
        click("OK")
        waitForText("No expenses yet")
        assertFalse(isShown("Your data file was damaged"))

        killAndReturn()
        waitForText("No expenses yet")
        assertFalse(isShown("Your data file was damaged"))
    }
}
