package com.example.data

import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlin.math.truncate

data class DayState(
    val done: List<String> = emptyList(),
    val notes: Map<String, String> = emptyMap(),
    val customItems: List<ChecklistItem> = emptyList(),
    val closing: Map<String, String> = emptyMap(),
    val closingNote: String = "",
    val staffName: String = "",
    val signed: Boolean = false,
    val signaturePng: String = "",
)

data class RoleReport(
    val role: Role,
    val name: String,
    val done: Int,
    val total: Int,
    val signed: Boolean,
    val signaturePng: String?,
)

data class DailyReportData(
    val branchLabel: String,
    val dateLabel: String,
    val roles: List<RoleReport>,
    val closing: Map<String, String>,
    val closingNote: String,
    val flags: List<String>,
)

private val DATE_KEY_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)
private val DATE_LABEL_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.US)

fun formatDateKey(date: LocalDate): String = date.format(DATE_KEY_FORMATTER)

fun formatDateLabel(date: LocalDate): String = date.format(DATE_LABEL_FORMATTER)

fun parseDateKey(dateKey: String?): LocalDate? {
    if (dateKey.isNullOrBlank()) return null
    return runCatching { LocalDate.parse(dateKey, DATE_KEY_FORMATTER) }.getOrNull()
}

fun resolveLaunchDate(savedDateKey: String?): LocalDate {
    val now = LocalDate.now()
    val parsed = parseDateKey(savedDateKey) ?: return now
    return if (parsed == now) parsed else now
}

fun timeFilterAfterRoleChange(currentFilter: String, oldRole: Role, newRole: Role): String {
    return if (oldRole == newRole) currentFilter else "সব সময়"
}

fun capSignaturePng(base64Png: String): String? {
    if (base64Png.isEmpty()) return ""
    if (base64Png.length > 120_000) return null
    return base64Png
}

fun parseAmount(raw: String?): Double {
    if (raw.isNullOrBlank()) return 0.0
    var text = raw.trim()
    if (text.isEmpty()) return 0.0
    val bnDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
    for (i in bnDigits.indices) {
        text = text.replace(bnDigits[i], ('0' + i))
    }
    text = text.replace(",", "").replace("৳", "").replace("টাকা", "").trim()
    val num = text.toDoubleOrNull() ?: return 0.0
    return if (num.isFinite()) num else 0.0
}

fun totalCollection(closing: Map<String, String>): Double {
    return parseAmount(closing["cash-collection"]) +
        parseAmount(closing["mobile-bank"]) +
        parseAmount(closing["kisti-collection"]) +
        parseAmount(closing["partner-received"])
}

fun totalOut(closing: Map<String, String>): Double {
    return parseAmount(closing["expense"]) + parseAmount(closing["supplier-payment"])
}

fun expectedCash(closing: Map<String, String>): Double {
    return parseAmount(closing["opening-cash"]) +
        parseAmount(closing["cash-collection"]) -
        parseAmount(closing["expense"]) -
        parseAmount(closing["supplier-payment"])
}

fun cashDifference(closing: Map<String, String>): Double {
    return parseAmount(closing["cash-counted"]) - parseAmount(closing["cash-book"])
}

fun formatTaka(value: Double): String {
    val isNegative = value < 0
    val absVal = abs(value)
    val whole = truncate(absVal).toLong()
    val text = whole.toString()
    var formatted = if (text.length <= 3) {
        text
    } else {
        val lastThree = text.takeLast(3)
        var rest = text.dropLast(3)
        val groups = mutableListOf<String>()
        while (rest.length > 2) {
            groups.add(0, rest.takeLast(2))
            rest = rest.dropLast(2)
        }
        if (rest.isNotEmpty()) groups.add(0, rest)
        "${groups.joinToString(",")},$lastThree"
    }
    val fractionVal = ((absVal - whole) * 100.0).roundToLong()
    if (fractionVal > 0L) {
        formatted += ".${fractionVal.toString().padStart(2, '0')}"
    }
    return "${if (isNegative) "-" else ""}৳$formatted"
}

fun weeklyPeriodKey(branchId: String, date: LocalDate): String {
    val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    return "weekly_${branchId}_${formatDateKey(monday)}"
}

fun monthlyPeriodKey(branchId: String, date: LocalDate): String {
    val year = date.year.toString().padStart(4, '0')
    val month = date.monthValue.toString().padStart(2, '0')
    return "monthly_${branchId}_${year}-${month}"
}

fun parseBackupData(text: String): Map<String, String> {
    val decoded = try {
        JSONObject(text)
    } catch (_: Exception) {
        throw IllegalArgumentException("ব্যাকআপ ফাইলটি ঠিক ধরনের নয়।")
    }
    if (decoded.optInt("version", -1) != 1) {
        throw IllegalArgumentException("এই ব্যাকআপ ফাইলের ভার্সন চেনা যায়নি।")
    }
    val rawEntries = decoded.optJSONObject("entries")
        ?: throw IllegalArgumentException("ব্যাকআপ ফাইলে কোনো তথ্য নেই।")
    val entries = linkedMapOf<String, String>()
    val keys = rawEntries.keys()
    while (keys.hasNext()) {
        val k = keys.next()
        if (!k.startsWith("firoza_")) continue
        val v = rawEntries.opt(k)
        entries[k] = if (v == null || v == JSONObject.NULL) "" else v.toString()
    }
    return entries
}
