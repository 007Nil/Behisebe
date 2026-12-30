package com.nil.behisebe.data.backup

import com.nil.behisebe.data.model.Category
import com.nil.behisebe.data.model.Expense
import com.nil.behisebe.data.model.Investment
import com.nil.behisebe.utils.toIso
import com.nil.behisebe.utils.toLocalDateOrNull
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener
import java.time.DateTimeException
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

/** Everything the app stores, as one consistent snapshot. */
data class BackupData(
    val exportedAt: OffsetDateTime,
    val categories: List<Category>,
    val expenses: List<Expense>,
    val investments: List<Investment>,
) {
    val counts: BackupCounts
        get() = BackupCounts(expenses.size, categories.size, investments.size)
}

data class BackupCounts(val expenses: Int, val categories: Int, val investments: Int)

/** The file is not a backup this version can restore. */
class BackupFormatException(
    message: String,
    /** It is a backup, but from a newer version of the app. */
    val isNewerVersion: Boolean = false,
    cause: Throwable? = null,
) : Exception(message, cause)

/**
 * Converts backups to and from their JSON file format. Decoding checks the whole file, so that
 * whatever it returns can be written to the database as it is.
 */
object BackupCodec {
    private const val FORMAT = "behisebe-backup"
    private const val VERSION = 1L
    private const val MAX_AMOUNT_MINOR = 1_000_000_000_000_000L
    private const val ISO_DATE_LENGTH = 10

    fun encode(data: BackupData): String = JSONObject()
        .put("format", FORMAT)
        .put("version", VERSION)
        .put("exportedAt", data.exportedAt.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME))
        .put("categories", data.categories.toJsonArray {
            put("id", it.id).put("name", it.name).put("icon", it.icon).put("color", it.color)
        })
        .put("expenses", data.expenses.toJsonArray {
            put("id", it.id)
            put("amountMinor", it.amountMinor)
            put("note", it.note)
            put("categoryId", it.categoryId ?: JSONObject.NULL)
            put("date", it.date)
        })
        .put("investments", data.investments.toJsonArray {
            put("id", it.id).put("amountMinor", it.amountMinor).put("name", it.name).put("date", it.date)
        })
        .toString()

    /** @throws BackupFormatException if [text] is not a complete, valid backup. */
    fun decode(text: String): BackupData =
        try {
            decodeRoot(parse(text))
        } catch (e: JSONException) {
            throw BackupFormatException("Not valid JSON", cause = e)
        }

    private fun parse(text: String): JSONObject {
        val tokener = JSONTokener(text)
        val root = tokener.nextValue() as? JSONObject ?: invalid("The file is not a JSON object")
        if (tokener.nextClean() != '\u0000') invalid("Unexpected text after the backup")
        return root
    }

    private fun decodeRoot(root: JSONObject): BackupData {
        if (root.opt("format") != FORMAT) invalid("Not a Behisebe backup")
        val version = root.long("version")
        if (version > VERSION) {
            throw BackupFormatException("Backup version $version", isNewerVersion = true)
        }
        if (version != VERSION) invalid("Unknown version $version")

        val categories = root.list("categories") {
            Category(
                id = id(),
                name = string("name"),
                icon = string("icon"),
                color = long("color").also {
                    if (it !in Int.MIN_VALUE..Int.MAX_VALUE) invalid("Colour out of range")
                }.toInt(),
            )
        }
        val expenses = root.list("expenses") {
            if (!has("categoryId")) invalid("Missing categoryId")
            Expense(
                id = id(),
                amountMinor = amountMinor(),
                note = string("note"),
                categoryId = if (isNull("categoryId")) null else long("categoryId"),
                date = date(),
            )
        }
        val investments = root.list("investments") {
            Investment(id = id(), amountMinor = amountMinor(), name = string("name"), date = date())
        }

        requireUnique(categories.map { it.id })
        requireUnique(expenses.map { it.id })
        requireUnique(investments.map { it.id })
        val categoryIds = categories.mapTo(HashSet()) { it.id }
        if (expenses.any { it.categoryId != null && it.categoryId !in categoryIds }) {
            invalid("An expense has an unknown category")
        }
        return BackupData(root.exportedAt(), categories, expenses, investments)
    }

    private fun JSONObject.exportedAt(): OffsetDateTime =
        try {
            OffsetDateTime.parse(string("exportedAt"))
        } catch (e: DateTimeException) {
            throw BackupFormatException("Invalid exportedAt", cause = e)
        }

    private fun JSONObject.id(): Long =
        long("id").also { if (it <= 0) invalid("Invalid id $it") }

    private fun JSONObject.amountMinor(): Long = long("amountMinor").also {
        if (it !in -MAX_AMOUNT_MINOR..MAX_AMOUNT_MINOR) invalid("Amount out of range")
    }

    /** Formatting it back catches dates like 31 February, which the parser moves to a valid day. */
    private fun JSONObject.date(): String = string("date").also {
        if (it.length != ISO_DATE_LENGTH || it.toLocalDateOrNull()?.toIso() != it) {
            invalid("Invalid date")
        }
    }

    // The typed getters of org.json convert strings and decimals silently, so check the type here.
    private fun JSONObject.long(key: String): Long = when (val value = opt(key)) {
        is Int -> value.toLong()
        is Long -> value
        else -> invalid("$key is not an integer")
    }

    private fun JSONObject.string(key: String): String =
        opt(key) as? String ?: invalid("$key is not text")

    private fun <T> JSONObject.list(key: String, decode: JSONObject.() -> T): List<T> {
        val array = opt(key) as? JSONArray ?: invalid("$key is not a list")
        return List(array.length()) { index ->
            (array.opt(index) as? JSONObject ?: invalid("$key has an invalid entry")).decode()
        }
    }

    private fun <T> List<T>.toJsonArray(encode: JSONObject.(T) -> Unit): JSONArray =
        JSONArray().also { array -> forEach { array.put(JSONObject().apply { encode(it) }) } }

    private fun requireUnique(ids: List<Long>) {
        if (ids.toHashSet().size != ids.size) invalid("Duplicate id")
    }

    private fun invalid(message: String): Nothing = throw BackupFormatException(message)
}
