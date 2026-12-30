package com.nil.behisebe.data.backup

import com.nil.behisebe.data.model.Category
import com.nil.behisebe.data.model.Expense
import com.nil.behisebe.data.model.Investment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.OffsetDateTime

/** Uses Robolectric only for Android's own org.json. */
@RunWith(RobolectricTestRunner::class)
class BackupCodecTest {
    private val valid = """
        {"format":"behisebe-backup","version":1,"exportedAt":"2026-12-30T21:15:00+05:30",
        "categories":[{"id":1,"name":"Food","icon":"🍔","color":-38037},{"id":2,"name":"Bills","icon":"⚡","color":-1}],
        "expenses":[{"id":1,"amountMinor":25050,"note":"Lunch","categoryId":1,"date":"2026-12-30"},{"id":2,"amountMinor":100,"note":"","categoryId":null,"date":"2026-12-29"}],
        "investments":[{"id":1,"amountMinor":500000,"name":"Index fund","date":"2026-12-05"},{"id":2,"amountMinor":-100,"name":"","date":"2026-12-06"}]}
    """.trimIndent()

    private val decoded = BackupData(
        exportedAt = OffsetDateTime.parse("2026-12-30T21:15:00+05:30"),
        categories = listOf(Category(1, "Food", "🍔", -38037), Category(2, "Bills", "⚡", -1)),
        expenses = listOf(
            Expense(1, 25050, "Lunch", 1, "2026-12-30"),
            Expense(2, 100, "", null, "2026-12-29"),
        ),
        investments = listOf(
            Investment(1, 500000, "Index fund", "2026-12-05"),
            Investment(2, -100, "", "2026-12-06"),
        ),
    )

    private fun assertRejected(text: String): BackupFormatException =
        assertThrows(text, BackupFormatException::class.java) { BackupCodec.decode(text) }

    /** Replaces the first [old] in the valid file and expects the result to be rejected. */
    private fun assertRejected(old: String, new: String): BackupFormatException {
        assertTrue("$old is not in the valid file", old in valid)
        return assertRejected(valid.replaceFirst(old, new))
    }

    @Test
    fun `reads the documented format`() = assertEquals(decoded, BackupCodec.decode(valid))

    @Test
    fun `writes what it reads`() =
        assertEquals(decoded, BackupCodec.decode(BackupCodec.encode(decoded)))

    @Test
    fun `ignores unknown keys`() {
        assertEquals(decoded, BackupCodec.decode(valid.replaceFirst("{", """{"extra":[1],""")))
    }

    @Test
    fun `rejects text that is not one complete JSON object`() {
        listOf("", "hello", "[]", "null", valid.dropLast(1), valid.take(valid.length / 2), "$valid x")
            .forEach { assertRejected(it) }
    }

    @Test
    fun `rejects another format`() {
        assertRejected("behisebe-backup", "other")
        assertRejected("""{"version":1}""")
    }

    @Test
    fun `tells a newer version apart from an invalid one`() {
        assertTrue(assertRejected("\"version\":1", "\"version\":2").isNewerVersion)
        assertFalse(assertRejected("\"version\":1", "\"version\":0").isNewerVersion)
        assertFalse(assertRejected("\"version\":1", "\"version\":\"1\"").isNewerVersion)
    }

    @Test
    fun `rejects an unreadable export time`() {
        assertRejected("2026-12-30T21:15:00+05:30", "yesterday")
    }

    @Test
    fun `rejects a missing or mistyped list`() {
        listOf("categories", "expenses", "investments").forEach {
            assertRejected("\"$it\"", "\"renamed\"")
            assertRejected("\"$it\":[", "\"$it\":[5,")
        }
    }

    @Test
    fun `rejects numbers that are not JSON integers`() {
        listOf("\"25050\"", "250.5", "25050.0", "2.505e4", "null", "true", "99999999999999999999")
            .forEach { assertRejected("\"amountMinor\":25050", "\"amountMinor\":$it") }
        assertRejected("\"color\":-38037", "\"color\":\"red\"")
        assertRejected("\"color\":-38037", "\"color\":4294967296")
        assertRejected("\"categoryId\":1", "\"categoryId\":\"1\"")
    }

    @Test
    fun `rejects ids that are not positive or not unique`() {
        assertRejected("\"id\":1,\"name\"", "\"id\":0,\"name\"")
        assertRejected("\"id\":1,\"amountMinor\"", "\"id\":-1,\"amountMinor\"")
        assertRejected("\"id\":2,\"name\"", "\"id\":1,\"name\"")
        assertRejected("\"id\":2,\"amountMinor\":100", "\"id\":1,\"amountMinor\":100")
        assertRejected("\"id\":2,\"amountMinor\":-100", "\"id\":1,\"amountMinor\":-100")
    }

    @Test
    fun `rejects an expense whose category is unknown or missing`() {
        assertRejected("\"categoryId\":1", "\"categoryId\":7")
        assertRejected("\"categoryId\":1,", "")
    }

    @Test
    fun `rejects dates that do not exist or are written differently`() {
        listOf("2026-02-31", "2026-13-01", "2026-1-5", "30-12-2026", "", "+12026-01-01").forEach {
            assertRejected("2026-12-30\"}", "$it\"}")
        }
        assertRejected("2026-12-05", "2026-02-30")
    }

    @Test
    fun `rejects amounts beyond the limit and accepts the limit itself`() {
        assertRejected("25050", "1000000000000001")
        assertRejected("25050", "-1000000000000001")
        listOf(1_000_000_000_000_000, -1_000_000_000_000_000, 0, -500).forEach {
            val data = BackupCodec.decode(valid.replaceFirst("25050", "$it"))
            assertEquals(it, data.expenses.first().amountMinor)
        }
    }

    @Test
    fun `rejects text fields of another type`() {
        assertRejected("\"note\":\"Lunch\"", "\"note\":5")
        assertRejected("\"name\":\"Food\"", "\"name\":null")
        assertRejected("\"icon\":\"🍔\",", "")
        assertRejected("\"name\":\"Index fund\"", "\"name\":[]")
    }
}
