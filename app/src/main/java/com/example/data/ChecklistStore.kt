package com.example.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.Instant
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

class ChecklistStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision.asStateFlow()

    private fun bumpRevision() {
        _revision.value = _revision.value + 1
    }

    fun getLastBranchId(): String = prefs.getString(LAST_BRANCH_KEY, null) ?: branches.first().id

    fun getLastDateKey(): String? = prefs.getString(LAST_DATE_KEY, null)

    fun saveLastSelection(branchId: String, dateKey: String) {
        prefs.edit()
            .putString(LAST_BRANCH_KEY, branchId)
            .putString(LAST_DATE_KEY, dateKey)
            .apply()
        bumpRevision()
    }

    fun getDay(dateKey: String, branchId: String, role: Role): DayState {
        return parseDayState(prefs.getString(dayStorageKey(dateKey, branchId, role), null))
    }

    private fun saveDay(dateKey: String, branchId: String, role: Role, state: DayState) {
        prefs.edit()
            .putString(dayStorageKey(dateKey, branchId, role), serializeDayState(state))
            .apply()
        bumpRevision()
    }

    fun toggleTask(dateKey: String, branchId: String, role: Role, itemId: String) {
        val state = getDay(dateKey, branchId, role)
        val nextDone = if (state.done.contains(itemId)) {
            state.done.filterNot { it == itemId }
        } else {
            state.done + itemId
        }
        saveDay(dateKey, branchId, role, state.copy(done = nextDone))
    }

    fun setNote(dateKey: String, branchId: String, role: Role, itemId: String, note: String) {
        val state = getDay(dateKey, branchId, role)
        val trimmed = note.trim()
        val nextNotes = state.notes.toMutableMap()
        if (trimmed.isEmpty()) {
            nextNotes.remove(itemId)
        } else {
            nextNotes[itemId] = trimmed
        }
        saveDay(dateKey, branchId, role, state.copy(notes = nextNotes))
    }

    fun addCustomItem(
        dateKey: String,
        branchId: String,
        role: Role,
        time: String,
        task: String,
    ): String {
        val state = getDay(dateKey, branchId, role)
        val suffix = ((Math.random() * 1679616).toInt()).toString(36).padStart(4, '0')
        val id = "custom-${System.currentTimeMillis()}-$suffix"
        val nextCustom = state.customItems + ChecklistItem(
            id = id,
            time = time,
            task = task,
            proof = "নিজের কাজ",
        )
        saveDay(dateKey, branchId, role, state.copy(customItems = nextCustom))
        return id
    }

    fun removeCustomItem(dateKey: String, branchId: String, role: Role, itemId: String) {
        val state = getDay(dateKey, branchId, role)
        val nextCustom = state.customItems.filterNot { it.id == itemId }
        val nextDone = state.done.filterNot { it == itemId }
        val nextNotes = state.notes.toMutableMap().apply { remove(itemId) }
        saveDay(
            dateKey,
            branchId,
            role,
            state.copy(customItems = nextCustom, done = nextDone, notes = nextNotes),
        )
    }

    fun setStaffName(dateKey: String, branchId: String, role: Role, name: String) {
        val state = getDay(dateKey, branchId, role)
        saveDay(dateKey, branchId, role, state.copy(staffName = name.trim()))
    }

    fun setSigned(dateKey: String, branchId: String, role: Role, signed: Boolean) {
        val state = getDay(dateKey, branchId, role)
        saveDay(dateKey, branchId, role, state.copy(signed = signed))
    }

    fun setSignature(dateKey: String, branchId: String, role: Role, base64Png: String): Boolean {
        val capped = capSignaturePng(base64Png) ?: return false
        val state = getDay(dateKey, branchId, role)
        saveDay(dateKey, branchId, role, state.copy(signaturePng = capped))
        return true
    }

    fun clearSignature(dateKey: String, branchId: String, role: Role) {
        val state = getDay(dateKey, branchId, role)
        saveDay(dateKey, branchId, role, state.copy(signaturePng = ""))
    }

    fun setClosingValue(
        dateKey: String,
        branchId: String,
        role: Role,
        fieldId: String,
        value: String,
    ) {
        val state = getDay(dateKey, branchId, role)
        val trimmed = value.trim()
        val nextClosing = state.closing.toMutableMap()
        if (trimmed.isEmpty()) {
            nextClosing.remove(fieldId)
        } else {
            nextClosing[fieldId] = trimmed
        }
        saveDay(dateKey, branchId, role, state.copy(closing = nextClosing))
    }

    fun setClosingNote(dateKey: String, branchId: String, role: Role, note: String) {
        val state = getDay(dateKey, branchId, role)
        saveDay(dateKey, branchId, role, state.copy(closingNote = note))
    }

    fun resetClosing(dateKey: String, branchId: String, role: Role) {
        val state = getDay(dateKey, branchId, role)
        saveDay(dateKey, branchId, role, state.copy(closing = emptyMap(), closingNote = ""))
    }

    fun resetDay(dateKey: String, branchId: String, role: Role) {
        val state = getDay(dateKey, branchId, role)
        val kept = DayState(
            done = emptyList(),
            notes = emptyMap(),
            customItems = emptyList(),
            closing = state.closing,
            closingNote = state.closingNote,
            staffName = state.staffName,
            signed = state.signed,
            signaturePng = state.signaturePng,
        )
        saveDay(dateKey, branchId, role, kept)
    }

    fun getPeriodicDone(periodKey: String): List<String> {
        val raw = prefs.getString(periodicStorageKey(periodKey), null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { idx -> arr.optString(idx) }.filter { it.isNotEmpty() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun togglePeriodic(periodKey: String, itemId: String) {
        val done = getPeriodicDone(periodKey)
        val next = if (done.contains(itemId)) done.filterNot { it == itemId } else done + itemId
        val arr = JSONArray(next)
        prefs.edit().putString(periodicStorageKey(periodKey), arr.toString()).apply()
        bumpRevision()
    }

    fun getReportedFlags(dateKey: String, branchId: String): List<String> {
        val raw = prefs.getString(flagStorageKey(dateKey, branchId), null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { idx -> arr.optString(idx) }.filter { it.isNotEmpty() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun reportFlag(dateKey: String, branchId: String, flag: String) {
        val flags = getReportedFlags(dateKey, branchId)
        if (flags.contains(flag)) return
        val arr = JSONArray(flags + flag)
        prefs.edit().putString(flagStorageKey(dateKey, branchId), arr.toString()).apply()
        bumpRevision()
    }

    fun getRemindersEnabled(): Boolean {
        val raw = prefs.getString(REMINDERS_KEY, null) ?: return true
        return raw == "true" || raw == "bool:1"
    }

    fun setRemindersEnabled(enabled: Boolean) {
        prefs.edit().putString(REMINDERS_KEY, if (enabled) "true" else "false").apply()
        bumpRevision()
    }

    fun dailyReportFor(dateKey: String, dateLabel: String, branch: Branch): DailyReportData {
        val roles = ROLES.map { role ->
            val st = getDay(dateKey, branch.id, role)
            val all = (roleMeta[role]?.items ?: emptyList()) + st.customItems
            val done = all.count { st.done.contains(it.id) }
            RoleReport(
                role = role,
                name = st.staffName,
                done = done,
                total = all.size,
                signed = st.signed,
                signaturePng = st.signaturePng.ifEmpty { null },
            )
        }
        val accState = getDay(dateKey, branch.id, Role.ACCOUNTANT)
        return DailyReportData(
            branchLabel = getBranchLabel(branch),
            dateLabel = dateLabel,
            roles = roles,
            closing = accState.closing,
            closingNote = accState.closingNote,
            flags = getReportedFlags(dateKey, branch.id),
        )
    }

    fun exportBackupJson(): String {
        val entriesObj = JSONObject()
        for ((key, value) in prefs.all) {
            if (!key.startsWith("firoza_") || value == null) continue
            val strVal = value.toString()
            if (key == REMINDERS_KEY) {
                entriesObj.put(key, if (strVal == "true" || strVal == "bool:1") "bool:1" else "bool:0")
            } else {
                entriesObj.put(key, strVal)
            }
        }
        val root = JSONObject()
        root.put("version", 1)
        root.put("exportedAt", Instant.now().toString())
        root.put("entries", entriesObj)
        return root.toString(2)
    }

    fun importBackup(entries: Map<String, String>): Int {
        val editor = prefs.edit()
        var count = 0
        for ((key, value) in entries) {
            if (!key.startsWith("firoza_")) continue
            if (value.startsWith("bool:")) {
                editor.putString(key, if (value == "bool:1") "true" else "false")
            } else {
                editor.putString(key, value)
            }
            count++
        }
        editor.apply()
        bumpRevision()
        return count
    }

    private fun parseDayState(raw: String?): DayState {
        if (raw.isNullOrBlank()) return DayState()
        return try {
            val obj = JSONObject(raw)
            val doneArr = obj.optJSONArray("done")
            val done = if (doneArr != null) {
                List(doneArr.length()) { doneArr.optString(it) }.filter { it.isNotEmpty() }
            } else {
                emptyList()
            }

            val notesObj = obj.optJSONObject("notes")
            val notes = linkedMapOf<String, String>()
            if (notesObj != null) {
                val keys = notesObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    notes[k] = notesObj.optString(k, "")
                }
            }

            val customArr = obj.optJSONArray("custom")
            val customItems = if (customArr != null) {
                buildList {
                    for (i in 0 until customArr.length()) {
                        val itemObj = customArr.optJSONObject(i) ?: continue
                        add(
                            ChecklistItem(
                                id = itemObj.optString("id", ""),
                                time = itemObj.optString("time", ""),
                                task = itemObj.optString("task", ""),
                                proof = itemObj.optString("proof", ""),
                            )
                        )
                    }
                }
            } else {
                emptyList()
            }

            val closingObj = obj.optJSONObject("closing")
            val closing = linkedMapOf<String, String>()
            if (closingObj != null) {
                val keys = closingObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    closing[k] = closingObj.optString(k, "")
                }
            }

            DayState(
                done = done,
                notes = notes,
                customItems = customItems,
                closing = closing,
                closingNote = obj.optString("closingNote", ""),
                staffName = obj.optString("staffName", ""),
                signed = obj.optBoolean("signed", false),
                signaturePng = obj.optString("signaturePng", ""),
            )
        } catch (_: Exception) {
            DayState()
        }
    }

    private fun serializeDayState(state: DayState): String {
        val obj = JSONObject()
        obj.put("done", JSONArray(state.done))

        val notesObj = JSONObject()
        state.notes.forEach { (k, v) -> notesObj.put(k, v) }
        obj.put("notes", notesObj)

        val customArr = JSONArray()
        state.customItems.forEach { item ->
            val itemObj = JSONObject()
            itemObj.put("id", item.id)
            itemObj.put("time", item.time)
            itemObj.put("task", item.task)
            itemObj.put("proof", item.proof)
            customArr.put(itemObj)
        }
        obj.put("custom", customArr)

        val closingObj = JSONObject()
        state.closing.forEach { (k, v) -> closingObj.put(k, v) }
        obj.put("closing", closingObj)

        obj.put("closingNote", state.closingNote)
        obj.put("staffName", state.staffName)
        obj.put("signed", state.signed)
        obj.put("signaturePng", state.signaturePng)
        return obj.toString()
    }

    companion object {
        private const val PREFS_NAME = "firoza_checklist_prefs"
        private const val LAST_BRANCH_KEY = "firoza_last_branch"
        private const val LAST_DATE_KEY = "firoza_last_date"
        private const val REMINDERS_KEY = "firoza_reminders_enabled"

        private fun dayStorageKey(dateKey: String, branchId: String, role: Role): String =
            "firoza_day_${dateKey}_${branchId}_${role.id}"

        private fun periodicStorageKey(periodKey: String): String =
            "firoza_periodic_$periodKey"

        private fun flagStorageKey(dateKey: String, branchId: String): String =
            "firoza_flags_${dateKey}_$branchId"
    }
}
