package com.example.data

import android.content.Context
import com.example.data.local.AppPreferences
import com.example.data.local.DayRecordEntity
import com.example.data.local.FirozaDao
import com.example.data.local.FirozaDatabase
import com.example.data.local.FlagRecordEntity
import com.example.data.local.PeriodicRecordEntity
import com.example.data.local.PreferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import com.example.widgets.FirozaWidgetStore

data class DayRecordKey(
    val dateKey: String,
    val branchId: String,
    val role: Role,
)

data class FlagRecordKey(
    val dateKey: String,
    val branchId: String,
)

data class StoreSnapshot(
    val days: Map<DayRecordKey, DayState> = emptyMap(),
    val periodics: Map<String, List<String>> = emptyMap(),
    val flags: Map<FlagRecordKey, List<String>> = emptyMap(),
    val preferences: AppPreferences = AppPreferences(
        lastBranchId = branches.first().id,
        lastDateKey = null,
        remindersEnabled = true,
    ),
    val loaded: Boolean = false,
) {
    fun getDay(dateKey: String, branchId: String, role: Role): DayState {
        return days[DayRecordKey(dateKey, branchId, role)] ?: DayState()
    }

    fun getPeriodicDone(periodKey: String): List<String> {
        return periodics[periodKey] ?: emptyList()
    }

    fun getReportedFlags(dateKey: String, branchId: String): List<String> {
        return flags[FlagRecordKey(dateKey, branchId)] ?: emptyList()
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
}

class ChecklistRepository private constructor(
    private val context: Context,
    private val dao: FirozaDao = FirozaDatabase.getInstance(context).firozaDao(),
    val preferencesDataStore: PreferencesDataStore = PreferencesDataStore(context),
) {
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _snapshot = MutableStateFlow(StoreSnapshot())
    val snapshot: StateFlow<StoreSnapshot> = _snapshot.asStateFlow()

    init {
        ioScope.launch {
            migrateLegacySharedPrefsIfNeeded()
            combine(
                dao.observeAllDays(),
                dao.observeAllPeriodics(),
                dao.observeAllFlags(),
                preferencesDataStore.preferencesFlow,
            ) { dayRows, periodicRows, flagRows, prefs ->
                StoreSnapshot(
                    days = dayRows.associate { row ->
                        DayRecordKey(row.dateKey, row.branchId, Role.fromId(row.roleId)) to row.toDayState()
                    },
                    periodics = periodicRows.associate { row ->
                        row.periodKey to parseStringList(row.doneJson)
                    },
                    flags = flagRows.associate { row ->
                        FlagRecordKey(row.dateKey, row.branchId) to parseStringList(row.flagsJson)
                    },
                    preferences = prefs,
                    loaded = true,
                )
            }.collect { next ->
                _snapshot.value = next
            }
        }
    }

    fun saveLastSelection(branchId: String, dateKey: String) {
        _snapshot.update { current ->
            current.copy(
                preferences = current.preferences.copy(
                    lastBranchId = branchId,
                    lastDateKey = dateKey,
                )
            )
        }
        ioScope.launch {
            preferencesDataStore.saveLastSelection(branchId, dateKey)
            FirozaWidgetStore.updateAllWidgets(context)
        }
    }

    fun setRemindersEnabled(enabled: Boolean) {
        _snapshot.update { current ->
            current.copy(
                preferences = current.preferences.copy(remindersEnabled = enabled)
            )
        }
        ioScope.launch {
            preferencesDataStore.setRemindersEnabled(enabled)
            FirozaWidgetStore.updateAllWidgets(context)
        }
    }

    suspend fun toggleTaskAndAwait(dateKey: String, branchId: String, role: Role, itemId: String) {
        withContext(Dispatchers.IO) {
            val key = DayRecordKey(dateKey, branchId, role)
            val fromDb = dao.getDayRecord(dateKey, branchId, role.id)?.toDayState()
            var nextState = DayState()
            _snapshot.update { current ->
                val prev = current.days[key] ?: fromDb ?: DayState()
                val nextDone = if (prev.done.contains(itemId)) {
                    prev.done.filterNot { it == itemId }
                } else {
                    prev.done + itemId
                }
                nextState = prev.copy(done = nextDone)
                current.copy(days = current.days + (key to nextState))
            }
            dao.upsertDay(nextState.toEntity(dateKey, branchId, role.id))
        }
    }

    fun toggleTask(dateKey: String, branchId: String, role: Role, itemId: String) {
        updateDay(dateKey, branchId, role) { state ->
            val nextDone = if (state.done.contains(itemId)) {
                state.done.filterNot { it == itemId }
            } else {
                state.done + itemId
            }
            state.copy(done = nextDone)
        }
    }

    fun setNote(dateKey: String, branchId: String, role: Role, itemId: String, note: String) {
        updateDay(dateKey, branchId, role) { state ->
            val trimmed = note.trim()
            val nextNotes = state.notes.toMutableMap()
            if (trimmed.isEmpty()) nextNotes.remove(itemId) else nextNotes[itemId] = trimmed
            state.copy(notes = nextNotes)
        }
    }

    fun addCustomItem(
        dateKey: String,
        branchId: String,
        role: Role,
        time: String,
        task: String,
    ): String {
        val suffix = ((Math.random() * 1679616).toInt()).toString(36).padStart(4, '0')
        val id = "custom-${System.currentTimeMillis()}-$suffix"
        updateDay(dateKey, branchId, role) { state ->
            val nextCustom = state.customItems + ChecklistItem(
                id = id,
                time = time,
                task = task,
                proof = "নিজের কাজ",
            )
            state.copy(customItems = nextCustom)
        }
        return id
    }

    suspend fun addCustomItemsBulk(
        dateKey: String,
        branchId: String,
        role: Role,
        itemsToAdd: List<Pair<String, String>>,
    ) {
        val valid = itemsToAdd
            .map { (time, text) -> time.trim().ifEmpty { "দিনে" } to text.trim() }
            .filter { (_, text) -> text.isNotEmpty() }
        if (valid.isEmpty()) return

        withContext(Dispatchers.IO) {
            val key = DayRecordKey(dateKey, branchId, role)
            val fromDb = dao.getDayRecord(dateKey, branchId, role.id)?.toDayState()
            val now = System.currentTimeMillis()
            val created = valid.mapIndexed { index, (time, taskText) ->
                val suffix = ((Math.random() * 1679616).toInt()).toString(36).padStart(4, '0')
                ChecklistItem(
                    id = "custom-${now + index}-$suffix",
                    time = time,
                    task = taskText,
                    proof = "নিজের কাজ",
                )
            }
            var nextState = DayState()
            _snapshot.update { current ->
                val prev = current.days[key] ?: fromDb ?: DayState()
                nextState = prev.copy(customItems = prev.customItems + created)
                current.copy(days = current.days + (key to nextState))
            }
            dao.upsertDay(nextState.toEntity(dateKey, branchId, role.id))
            FirozaWidgetStore.updateAllWidgets(context)
        }
    }

    fun removeCustomItem(dateKey: String, branchId: String, role: Role, itemId: String) {
        updateDay(dateKey, branchId, role) { state ->
            val nextCustom = state.customItems.filterNot { it.id == itemId }
            val nextDone = state.done.filterNot { it == itemId }
            val nextNotes = state.notes.toMutableMap().apply { remove(itemId) }
            state.copy(customItems = nextCustom, done = nextDone, notes = nextNotes)
        }
    }

    fun setStaffName(dateKey: String, branchId: String, role: Role, name: String) {
        updateDay(dateKey, branchId, role) { state ->
            state.copy(staffName = name.trim())
        }
    }

    fun setSigned(dateKey: String, branchId: String, role: Role, signed: Boolean) {
        updateDay(dateKey, branchId, role) { state ->
            state.copy(signed = signed)
        }
    }

    fun setSignature(dateKey: String, branchId: String, role: Role, base64Png: String): Boolean {
        val capped = capSignaturePng(base64Png) ?: return false
        updateDay(dateKey, branchId, role) { state ->
            state.copy(signaturePng = capped)
        }
        return true
    }

    fun clearSignature(dateKey: String, branchId: String, role: Role) {
        updateDay(dateKey, branchId, role) { state ->
            state.copy(signaturePng = "")
        }
    }

    fun setClosingValue(
        dateKey: String,
        branchId: String,
        role: Role,
        fieldId: String,
        value: String,
    ) {
        updateDay(dateKey, branchId, role) { state ->
            val trimmed = value.trim()
            val nextClosing = state.closing.toMutableMap()
            if (trimmed.isEmpty()) nextClosing.remove(fieldId) else nextClosing[fieldId] = trimmed
            state.copy(closing = nextClosing)
        }
    }

    fun setClosingNote(dateKey: String, branchId: String, role: Role, note: String) {
        updateDay(dateKey, branchId, role) { state ->
            state.copy(closingNote = note)
        }
    }

    fun resetClosing(dateKey: String, branchId: String, role: Role) {
        updateDay(dateKey, branchId, role) { state ->
            state.copy(closing = emptyMap(), closingNote = "")
        }
    }

    fun resetDay(dateKey: String, branchId: String, role: Role) {
        updateDay(dateKey, branchId, role) { state ->
            DayState(
                done = emptyList(),
                notes = emptyMap(),
                customItems = emptyList(),
                closing = state.closing,
                closingNote = state.closingNote,
                staffName = state.staffName,
                signed = state.signed,
                signaturePng = state.signaturePng,
            )
        }
    }

    suspend fun toggleSignedAndAwait(dateKey: String, branchId: String, role: Role) {
        withContext(Dispatchers.IO) {
            val key = DayRecordKey(dateKey, branchId, role)
            val fromDb = dao.getDayRecord(dateKey, branchId, role.id)?.toDayState()
            var nextState = DayState()
            _snapshot.update { current ->
                val prev = current.days[key] ?: fromDb ?: DayState()
                nextState = prev.copy(signed = !prev.signed)
                current.copy(days = current.days + (key to nextState))
            }
            dao.upsertDay(nextState.toEntity(dateKey, branchId, role.id))
        }
    }

    suspend fun saveClosingBatch(
        dateKey: String,
        branchId: String,
        closingValues: Map<String, String>,
        closingNote: String,
        staffNames: Map<Role, String>,
        signedMap: Map<Role, Boolean>,
    ) {
        withContext(Dispatchers.IO) {
            val cleanedClosing = closingValues
                .mapValues { it.value.trim() }
                .filterValues { it.isNotEmpty() }

            val entities = mutableListOf<DayRecordEntity>()
            for (r in ROLES) {
                val key = DayRecordKey(dateKey, branchId, r)
                val fromDb = dao.getDayRecord(dateKey, branchId, r.id)?.toDayState()
                var nextState = DayState()
                _snapshot.update { current ->
                    val prev = current.days[key] ?: fromDb ?: DayState()
                    nextState = if (r == Role.ACCOUNTANT) {
                        prev.copy(
                            closing = cleanedClosing,
                            closingNote = closingNote,
                            staffName = staffNames[r]?.trim() ?: prev.staffName,
                            signed = signedMap[r] ?: prev.signed,
                        )
                    } else {
                        prev.copy(
                            staffName = staffNames[r]?.trim() ?: prev.staffName,
                            signed = signedMap[r] ?: prev.signed,
                        )
                    }
                    current.copy(days = current.days + (key to nextState))
                }
                entities.add(nextState.toEntity(dateKey, branchId, r.id))
            }
            dao.upsertDays(entities)
            FirozaWidgetStore.updateAllWidgets(context)
        }
    }

    suspend fun togglePeriodicAndAwait(periodKey: String, itemId: String) {
        withContext(Dispatchers.IO) {
            val fromDb = dao.getPeriodicRecord(periodKey)?.let { parseStringList(it.doneJson) }
            var nextList: List<String> = emptyList()
            _snapshot.update { current ->
                val done = current.periodics[periodKey] ?: fromDb ?: emptyList()
                nextList = if (done.contains(itemId)) done.filterNot { it == itemId } else done + itemId
                current.copy(periodics = current.periodics + (periodKey to nextList))
            }
            dao.upsertPeriodic(
                PeriodicRecordEntity(
                    periodKey = periodKey,
                    doneJson = JSONArray(nextList).toString(),
                )
            )
        }
    }

    fun togglePeriodic(periodKey: String, itemId: String) {
        var nextList: List<String> = emptyList()
        _snapshot.update { current ->
            val done = current.periodics[periodKey] ?: emptyList()
            nextList = if (done.contains(itemId)) done.filterNot { it == itemId } else done + itemId
            current.copy(periodics = current.periodics + (periodKey to nextList))
        }
        ioScope.launch {
            dao.upsertPeriodic(
                PeriodicRecordEntity(
                    periodKey = periodKey,
                    doneJson = JSONArray(nextList).toString(),
                )
            )
            FirozaWidgetStore.updateAllWidgets(context)
        }
    }

    suspend fun reportFlagAndAwait(dateKey: String, branchId: String, flag: String) {
        withContext(Dispatchers.IO) {
            val key = FlagRecordKey(dateKey, branchId)
            val fromDb = dao.getFlagRecord(dateKey, branchId)?.let { parseStringList(it.flagsJson) }
            var nextList: List<String>? = null
            _snapshot.update { current ->
                val existing = current.flags[key] ?: fromDb ?: emptyList()
                if (existing.contains(flag)) return@update current
                val next = existing + flag
                nextList = next
                current.copy(flags = current.flags + (key to next))
            }
            val toPersist = nextList ?: return@withContext
            dao.upsertFlag(
                FlagRecordEntity(
                    dateKey = dateKey,
                    branchId = branchId,
                    flagsJson = JSONArray(toPersist).toString(),
                )
            )
        }
    }

    fun reportFlag(dateKey: String, branchId: String, flag: String) {
        val key = FlagRecordKey(dateKey, branchId)
        var updatedList: List<String>? = null
        _snapshot.update { current ->
            val existing = current.flags[key] ?: emptyList()
            if (existing.contains(flag)) return@update current
            val next = existing + flag
            updatedList = next
            current.copy(flags = current.flags + (key to next))
        }
        val toPersist = updatedList ?: return
        ioScope.launch {
            dao.upsertFlag(
                FlagRecordEntity(
                    dateKey = dateKey,
                    branchId = branchId,
                    flagsJson = JSONArray(toPersist).toString(),
                )
            )
            FirozaWidgetStore.updateAllWidgets(context)
        }
    }

    suspend fun exportBackupJson(): String {
        val entriesObj = JSONObject()
        val days = dao.getAllDays()
        for (row in days) {
            val state = row.toDayState()
            val key = "firoza_day_${row.dateKey}_${row.branchId}_${row.roleId}"
            entriesObj.put(key, serializeDayState(state))
        }
        val periodics = dao.getAllPeriodics()
        for (row in periodics) {
            entriesObj.put("firoza_periodic_${row.periodKey}", row.doneJson)
        }
        val flags = dao.getAllFlags()
        for (row in flags) {
            entriesObj.put("firoza_flags_${row.dateKey}_${row.branchId}", row.flagsJson)
        }
        val prefs = preferencesDataStore.getPreferences()
        entriesObj.put("firoza_last_branch", prefs.lastBranchId)
        if (!prefs.lastDateKey.isNullOrEmpty()) {
            entriesObj.put("firoza_last_date", prefs.lastDateKey)
        }
        entriesObj.put("firoza_reminders_enabled", if (prefs.remindersEnabled) "bool:1" else "bool:0")

        val root = JSONObject()
        root.put("version", 1)
        root.put("exportedAt", Instant.now().toString())
        root.put("entries", entriesObj)
        return root.toString(2)
    }

    suspend fun importBackup(entries: Map<String, String>): Int {
        val dayEntities = mutableListOf<DayRecordEntity>()
        val periodicEntities = mutableListOf<PeriodicRecordEntity>()
        val flagEntities = mutableListOf<FlagRecordEntity>()
        var branchId: String? = null
        var dateKey: String? = null
        var count = 0

        for ((key, value) in entries) {
            if (!key.startsWith("firoza_")) continue
            when {
                key == "firoza_last_branch" -> {
                    branchId = value
                    count++
                }
                key == "firoza_last_date" -> {
                    dateKey = value
                    count++
                }
                key == "firoza_reminders_enabled" -> {
                    val enabled = value == "true" || value == "bool:1"
                    preferencesDataStore.setRemindersEnabled(enabled)
                    count++
                }
                key.startsWith("firoza_day_") -> {
                    val parts = key.removePrefix("firoza_day_").split("_")
                    if (parts.size >= 3) {
                        val dKey = parts[0]
                        val roleId = parts.last()
                        val bId = parts.subList(1, parts.size - 1).joinToString("_")
                        val state = parseDayState(value)
                        dayEntities.add(state.toEntity(dKey, bId, roleId))
                        count++
                    }
                }
                key.startsWith("firoza_periodic_") -> {
                    val periodKey = key.removePrefix("firoza_periodic_")
                    periodicEntities.add(PeriodicRecordEntity(periodKey = periodKey, doneJson = value))
                    count++
                }
                key.startsWith("firoza_flags_") -> {
                    val rest = key.removePrefix("firoza_flags_")
                    val firstUnderscore = rest.indexOf('_')
                    if (firstUnderscore > 0) {
                        val dKey = rest.substring(0, firstUnderscore)
                        val bId = rest.substring(firstUnderscore + 1)
                        flagEntities.add(FlagRecordEntity(dateKey = dKey, branchId = bId, flagsJson = value))
                        count++
                    }
                }
            }
        }

        if (branchId != null && dateKey != null) {
            preferencesDataStore.saveLastSelection(branchId, dateKey)
        }
        if (dayEntities.isNotEmpty()) dao.upsertDays(dayEntities)
        if (periodicEntities.isNotEmpty()) dao.upsertPeriodics(periodicEntities)
        if (flagEntities.isNotEmpty()) dao.upsertFlags(flagEntities)
        FirozaWidgetStore.updateAllWidgets(context)
        return count
    }

    private fun updateDay(
        dateKey: String,
        branchId: String,
        role: Role,
        transform: (DayState) -> DayState,
    ) {
        val key = DayRecordKey(dateKey, branchId, role)
        var nextState = DayState()
        _snapshot.update { current ->
            val prev = current.days[key] ?: DayState()
            nextState = transform(prev)
            current.copy(days = current.days + (key to nextState))
        }
        val entity = nextState.toEntity(dateKey, branchId, role.id)
        ioScope.launch {
            dao.upsertDay(entity)
            FirozaWidgetStore.updateAllWidgets(context)
        }
    }

    private suspend fun migrateLegacySharedPrefsIfNeeded() {
        if (preferencesDataStore.isLegacyMigrated()) return
        val legacyPrefs = context.applicationContext.getSharedPreferences(
            LEGACY_PREFS_NAME,
            Context.MODE_PRIVATE,
        )
        val entries = linkedMapOf<String, String>()
        for ((k, v) in legacyPrefs.all) {
            if (k.startsWith("firoza_") && v != null) {
                entries[k] = v.toString()
            }
        }
        if (entries.isNotEmpty()) {
            importBackup(entries)
        }
        preferencesDataStore.markLegacyMigrated()
    }

    companion object {
        private const val LEGACY_PREFS_NAME = "firoza_checklist_prefs"

        @Volatile
        private var INSTANCE: ChecklistRepository? = null

        fun getInstance(context: Context): ChecklistRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: ChecklistRepository(context.applicationContext).also { INSTANCE = it }
            }
        }

        fun entityToDayState(entity: DayRecordEntity): DayState = entity.toDayState()

        fun parseListJson(raw: String): List<String> = parseStringList(raw)
    }
}

private fun parseStringList(raw: String): List<String> {
    if (raw.isBlank()) return emptyList()
    return try {
        val arr = JSONArray(raw)
        List(arr.length()) { arr.optString(it) }.filter { it.isNotEmpty() }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun DayRecordEntity.toDayState(): DayState {
    val notesMap = linkedMapOf<String, String>()
    runCatching {
        val notesObj = JSONObject(notesJson)
        val keys = notesObj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            notesMap[k] = notesObj.optString(k, "")
        }
    }

    val customList = runCatching {
        val customArr = JSONArray(customItemsJson)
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
    }.getOrDefault(emptyList())

    val closingMap = linkedMapOf<String, String>()
    runCatching {
        val closingObj = JSONObject(closingJson)
        val keys = closingObj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            closingMap[k] = closingObj.optString(k, "")
        }
    }

    return DayState(
        done = parseStringList(doneJson),
        notes = notesMap,
        customItems = customList,
        closing = closingMap,
        closingNote = closingNote,
        staffName = staffName,
        signed = signed,
        signaturePng = signaturePng,
    )
}

private fun DayState.toEntity(dateKey: String, branchId: String, roleId: String): DayRecordEntity {
    val notesObj = JSONObject()
    notes.forEach { (k, v) -> notesObj.put(k, v) }

    val customArr = JSONArray()
    customItems.forEach { item ->
        val itemObj = JSONObject()
        itemObj.put("id", item.id)
        itemObj.put("time", item.time)
        itemObj.put("task", item.task)
        itemObj.put("proof", item.proof)
        customArr.put(itemObj)
    }

    val closingObj = JSONObject()
    closing.forEach { (k, v) -> closingObj.put(k, v) }

    return DayRecordEntity(
        dateKey = dateKey,
        branchId = branchId,
        roleId = roleId,
        doneJson = JSONArray(done).toString(),
        notesJson = notesObj.toString(),
        customItemsJson = customArr.toString(),
        closingJson = closingObj.toString(),
        closingNote = closingNote,
        staffName = staffName,
        signed = signed,
        signaturePng = signaturePng,
    )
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
