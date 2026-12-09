package com.example.widgets

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.updateAll
import androidx.glance.material3.ColorProviders
import com.example.data.Branch
import com.example.data.ChecklistItem
import com.example.data.ChecklistRepository
import com.example.data.DayState
import com.example.data.ROLES
import com.example.data.Role
import com.example.data.branches
import com.example.data.cashDifference
import com.example.data.expectedCash
import com.example.data.formatDateKey
import com.example.data.formatDateLabel
import com.example.data.local.FirozaDatabase
import com.example.data.local.PreferencesDataStore
import com.example.data.monthlyPeriodKey
import com.example.data.monthlyTasks
import com.example.data.parseAmount
import com.example.data.roleMeta
import com.example.data.totalCollection
import com.example.data.totalOut
import com.example.data.weeklyPeriodKey
import com.example.data.weeklyTasks
import com.example.services.ReminderScheduler
import com.example.ui.theme.DarkColorScheme
import com.example.ui.theme.LightColorScheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import java.time.LocalDate

val FirozaGlanceColorProviders = ColorProviders(
    light = LightColorScheme,
    dark = DarkColorScheme,
)

enum class WidgetTaskFilter(val id: String, val label: String) {
    ALL("all", "সব"),
    PENDING("pending", "বাকি"),
    CUSTOM("custom", "নিজস্ব");

    companion object {
        fun fromId(id: String?): WidgetTaskFilter =
            entries.firstOrNull { it.id == id } ?: ALL
    }
}

enum class WidgetPeriodicTab(val id: String, val label: String) {
    WEEKLY("weekly", "সাপ্তাহিক"),
    MONTHLY("monthly", "মাসিক"),
    FLAGS("flags", "লাল সংকেত"),
    FLOW("flow", "প্রবাহ");

    companion object {
        fun fromId(id: String?): WidgetPeriodicTab =
            entries.firstOrNull { it.id == id } ?: WEEKLY
    }
}

data class WidgetChecklistItemUi(
    val item: ChecklistItem,
    val isDone: Boolean,
    val isCustom: Boolean,
    val note: String,
)

data class WidgetRoleSignoff(
    val role: Role,
    val title: String,
    val staffName: String,
    val signed: Boolean,
)

data class WidgetClosingSummary(
    val closingValues: Map<String, String>,
    val closingNote: String,
    val totalSale: Double,
    val totalCollection: Double,
    val totalOut: Double,
    val openingCash: Double,
    val expectedCash: Double,
    val cashCounted: Double,
    val cashBook: Double,
    val cashDifference: Double,
    val diffReason: String,
    val roleSignoffs: List<WidgetRoleSignoff>,
) {
    val signedCount: Int get() = roleSignoffs.count { it.signed }
    val isBalanced: Boolean get() = (cashCounted > 0.0 || cashBook > 0.0) && cashDifference == 0.0
    val hasDiff: Boolean get() = cashDifference != 0.0
}

data class WidgetPeriodicSummary(
    val periodicTab: WidgetPeriodicTab,
    val weeklyPeriodKey: String,
    val monthlyPeriodKey: String,
    val weeklyDone: Set<String>,
    val monthlyDone: Set<String>,
    val reportedFlags: Set<String>,
    val remindersEnabled: Boolean,
) {
    val weeklyDoneCount: Int get() = weeklyTasks.count { weeklyDone.contains(it) }
    val weeklyPercent: Int
        get() = if (weeklyTasks.isEmpty()) 0 else ((weeklyDoneCount * 100f) / weeklyTasks.size).toInt()
            .coerceIn(0, 100)

    val monthlyDoneCount: Int get() = monthlyTasks.count { monthlyDone.contains(it) }
    val monthlyPercent: Int
        get() = if (monthlyTasks.isEmpty()) 0 else ((monthlyDoneCount * 100f) / monthlyTasks.size).toInt()
            .coerceIn(0, 100)
}

data class WidgetSnapshot(
    val dateKey: String,
    val dateLabel: String,
    val branch: Branch,
    val role: Role,
    val filter: WidgetTaskFilter,
    val allItems: List<WidgetChecklistItemUi>,
    val customItems: List<WidgetChecklistItemUi>,
    val visibleItems: List<WidgetChecklistItemUi>,
    val doneCount: Int,
    val totalCount: Int,
    val progressPercent: Int,
    val closing: WidgetClosingSummary,
    val periodic: WidgetPeriodicSummary,
)

object FirozaWidgetStore {
    private val widgetUpdateScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun observeWidgetSnapshot(context: Context): Flow<WidgetSnapshot> {
        val appContext = context.applicationContext
        val repo = ChecklistRepository.getInstance(appContext)
        return combine(
            repo.snapshot.filter { it.loaded },
            repo.preferencesDataStore.preferencesFlow,
        ) { snap, prefs ->
            val today = LocalDate.now()
            val dateKey = formatDateKey(today)
            val dateLabel = formatDateLabel(today)
            val branch = branches.firstOrNull { it.id == prefs.lastBranchId } ?: branches.first()
            val role = Role.fromId(prefs.widgetRoleId)
            val filter = WidgetTaskFilter.fromId(prefs.widgetFilter)
            val periodicTab = WidgetPeriodicTab.fromId(prefs.widgetPeriodicTab)

            val dayState = snap.getDay(dateKey, branch.id, role)
            val accState = snap.getDay(dateKey, branch.id, Role.ACCOUNTANT)
            val wKey = weeklyPeriodKey(branch.id, today)
            val mKey = monthlyPeriodKey(branch.id, today)

            buildSnapshot(
                dateKey = dateKey,
                dateLabel = dateLabel,
                branch = branch,
                role = role,
                filter = filter,
                dayState = dayState,
                accState = accState,
                roleStates = ROLES.associateWith { snap.getDay(dateKey, branch.id, it) },
                periodicTab = periodicTab,
                weeklyKey = wKey,
                monthlyKey = mKey,
                weeklyDone = snap.getPeriodicDone(wKey),
                monthlyDone = snap.getPeriodicDone(mKey),
                reportedFlags = snap.getReportedFlags(dateKey, branch.id),
                remindersEnabled = prefs.remindersEnabled,
            )
        }
    }

    suspend fun loadInitialSnapshot(context: Context): WidgetSnapshot {
        val appContext = context.applicationContext
        val dao = FirozaDatabase.getInstance(appContext).firozaDao()
        val prefsStore = PreferencesDataStore(appContext)
        val prefs = prefsStore.getPreferences()

        val today = LocalDate.now()
        val dateKey = formatDateKey(today)
        val dateLabel = formatDateLabel(today)
        val branch = branches.firstOrNull { it.id == prefs.lastBranchId } ?: branches.first()
        val role = Role.fromId(prefs.widgetRoleId)
        val filter = WidgetTaskFilter.fromId(prefs.widgetFilter)
        val periodicTab = WidgetPeriodicTab.fromId(prefs.widgetPeriodicTab)

        val roleStates = ROLES.associateWith { r ->
            dao.getDayRecord(dateKey, branch.id, r.id)
                ?.let { ChecklistRepository.entityToDayState(it) }
                ?: DayState()
        }
        val dayState = roleStates.getValue(role)
        val accState = roleStates.getValue(Role.ACCOUNTANT)

        val wKey = weeklyPeriodKey(branch.id, today)
        val mKey = monthlyPeriodKey(branch.id, today)
        val wDone = dao.getPeriodicRecord(wKey)?.let { ChecklistRepository.parseListJson(it.doneJson) }
            ?: emptyList()
        val mDone = dao.getPeriodicRecord(mKey)?.let { ChecklistRepository.parseListJson(it.doneJson) }
            ?: emptyList()
        val flags = dao.getFlagRecord(dateKey, branch.id)
            ?.let { ChecklistRepository.parseListJson(it.flagsJson) }
            ?: emptyList()

        return buildSnapshot(
            dateKey = dateKey,
            dateLabel = dateLabel,
            branch = branch,
            role = role,
            filter = filter,
            dayState = dayState,
            accState = accState,
            roleStates = roleStates,
            periodicTab = periodicTab,
            weeklyKey = wKey,
            monthlyKey = mKey,
            weeklyDone = wDone,
            monthlyDone = mDone,
            reportedFlags = flags,
            remindersEnabled = prefs.remindersEnabled,
        )
    }

    private fun buildSnapshot(
        dateKey: String,
        dateLabel: String,
        branch: Branch,
        role: Role,
        filter: WidgetTaskFilter,
        dayState: DayState,
        accState: DayState,
        roleStates: Map<Role, DayState>,
        periodicTab: WidgetPeriodicTab,
        weeklyKey: String,
        monthlyKey: String,
        weeklyDone: List<String>,
        monthlyDone: List<String>,
        reportedFlags: List<String>,
        remindersEnabled: Boolean,
    ): WidgetSnapshot {
        val standardItems = roleMeta.getValue(role).items
        val doneSet = dayState.done.toSet()

        val standardUi = standardItems.map { item ->
            WidgetChecklistItemUi(
                item = item,
                isDone = doneSet.contains(item.id),
                isCustom = false,
                note = dayState.notes[item.id].orEmpty(),
            )
        }
        val customUi = dayState.customItems.map { item ->
            WidgetChecklistItemUi(
                item = item,
                isDone = doneSet.contains(item.id),
                isCustom = true,
                note = dayState.notes[item.id].orEmpty(),
            )
        }
        val allUi = customUi + standardUi
        val doneCount = allUi.count { it.isDone }
        val totalCount = allUi.size
        val pct = if (totalCount == 0) 0 else ((doneCount * 100f) / totalCount).toInt().coerceIn(0, 100)

        val visibleUi = when (filter) {
            WidgetTaskFilter.ALL -> allUi
            WidgetTaskFilter.PENDING -> allUi.filter { !it.isDone }
            WidgetTaskFilter.CUSTOM -> customUi
        }

        val closing = accState.closing
        val signoffs = ROLES.map { r ->
            val rs = roleStates[r] ?: DayState()
            WidgetRoleSignoff(
                role = r,
                title = roleMeta.getValue(r).title,
                staffName = rs.staffName,
                signed = rs.signed,
            )
        }

        val closingSummary = WidgetClosingSummary(
            closingValues = closing,
            closingNote = accState.closingNote,
            totalSale = parseAmount(closing["total-sale"]),
            totalCollection = totalCollection(closing),
            totalOut = totalOut(closing),
            openingCash = parseAmount(closing["opening-cash"]),
            expectedCash = expectedCash(closing),
            cashCounted = parseAmount(closing["cash-counted"]),
            cashBook = parseAmount(closing["cash-book"]),
            cashDifference = cashDifference(closing),
            diffReason = (closing["cash-diff-reason"] ?: "").trim(),
            roleSignoffs = signoffs,
        )

        val periodicSummary = WidgetPeriodicSummary(
            periodicTab = periodicTab,
            weeklyPeriodKey = weeklyKey,
            monthlyPeriodKey = monthlyKey,
            weeklyDone = weeklyDone.toSet(),
            monthlyDone = monthlyDone.toSet(),
            reportedFlags = reportedFlags.toSet(),
            remindersEnabled = remindersEnabled,
        )

        return WidgetSnapshot(
            dateKey = dateKey,
            dateLabel = dateLabel,
            branch = branch,
            role = role,
            filter = filter,
            allItems = allUi,
            customItems = customUi,
            visibleItems = visibleUi,
            doneCount = doneCount,
            totalCount = totalCount,
            progressPercent = pct,
            closing = closingSummary,
            periodic = periodicSummary,
        )
    }

    suspend fun updateAllWidgets(context: Context) {
        val appContext = context.applicationContext
        runCatching { QuickAddWidget().updateAll(appContext) }
        runCatching { ChecklistWidget().updateAll(appContext) }
        runCatching { ClosingWidget().updateAll(appContext) }
        runCatching { PeriodicWidget().updateAll(appContext) }
    }

    fun triggerAsyncUpdate(context: Context) {
        val appContext = context.applicationContext
        widgetUpdateScope.launch {
            updateAllWidgets(appContext)
        }
    }
}

object WidgetActionKeys {
    val KEY_DATE = ActionParameters.Key<String>("date_key")
    val KEY_BRANCH_ID = ActionParameters.Key<String>("branch_id")
    val KEY_ROLE_ID = ActionParameters.Key<String>("role_id")
    val KEY_ITEM_ID = ActionParameters.Key<String>("item_id")
    val KEY_FILTER_ID = ActionParameters.Key<String>("filter_id")
    val KEY_PRESET_TIME = ActionParameters.Key<String>("preset_time")
    val KEY_PERIOD_KEY = ActionParameters.Key<String>("period_key")
    val KEY_TASK_TEXT = ActionParameters.Key<String>("task_text")
    val KEY_FLAG_TEXT = ActionParameters.Key<String>("flag_text")
    val KEY_PERIODIC_TAB = ActionParameters.Key<String>("periodic_tab")
}

class ToggleTaskWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val dateKey = parameters[WidgetActionKeys.KEY_DATE] ?: formatDateKey(LocalDate.now())
        val branchId = parameters[WidgetActionKeys.KEY_BRANCH_ID] ?: branches.first().id
        val role = Role.fromId(parameters[WidgetActionKeys.KEY_ROLE_ID])
        val itemId = parameters[WidgetActionKeys.KEY_ITEM_ID] ?: return

        ChecklistRepository.getInstance(context).toggleTaskAndAwait(dateKey, branchId, role, itemId)
        FirozaWidgetStore.updateAllWidgets(context)
    }
}

class SwitchRoleWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val roleId = parameters[WidgetActionKeys.KEY_ROLE_ID] ?: Role.ACCOUNTANT.id
        ChecklistRepository.getInstance(context).preferencesDataStore.setWidgetRoleId(roleId)
        FirozaWidgetStore.updateAllWidgets(context)
    }
}

class CycleBranchWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val repo = ChecklistRepository.getInstance(context)
        val currentId = repo.preferencesDataStore.getPreferences().lastBranchId
        val idx = branches.indexOfFirst { it.id == currentId }
        val nextBranch = branches[(idx + 1) % branches.size]
        repo.preferencesDataStore.setLastBranchId(nextBranch.id)
        FirozaWidgetStore.updateAllWidgets(context)
    }
}

class SetFilterWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val filterId = parameters[WidgetActionKeys.KEY_FILTER_ID] ?: WidgetTaskFilter.ALL.id
        ChecklistRepository.getInstance(context).preferencesDataStore.setWidgetFilter(filterId)
        FirozaWidgetStore.updateAllWidgets(context)
    }
}

class ToggleSignoffWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val dateKey = parameters[WidgetActionKeys.KEY_DATE] ?: formatDateKey(LocalDate.now())
        val branchId = parameters[WidgetActionKeys.KEY_BRANCH_ID] ?: branches.first().id
        val role = Role.fromId(parameters[WidgetActionKeys.KEY_ROLE_ID])

        ChecklistRepository.getInstance(context).toggleSignedAndAwait(dateKey, branchId, role)
        FirozaWidgetStore.updateAllWidgets(context)
    }
}

class SwitchPeriodicTabWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val tabId = parameters[WidgetActionKeys.KEY_PERIODIC_TAB] ?: WidgetPeriodicTab.WEEKLY.id
        ChecklistRepository.getInstance(context).preferencesDataStore.setWidgetPeriodicTab(tabId)
        FirozaWidgetStore.updateAllWidgets(context)
    }
}

class TogglePeriodicWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val periodKey = parameters[WidgetActionKeys.KEY_PERIOD_KEY] ?: return
        val taskText = parameters[WidgetActionKeys.KEY_TASK_TEXT] ?: return

        ChecklistRepository.getInstance(context).togglePeriodicAndAwait(periodKey, taskText)
        FirozaWidgetStore.updateAllWidgets(context)
    }
}

class ReportFlagWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val dateKey = parameters[WidgetActionKeys.KEY_DATE] ?: formatDateKey(LocalDate.now())
        val branchId = parameters[WidgetActionKeys.KEY_BRANCH_ID] ?: branches.first().id
        val flag = parameters[WidgetActionKeys.KEY_FLAG_TEXT] ?: return

        ChecklistRepository.getInstance(context).reportFlagAndAwait(dateKey, branchId, flag)
        FirozaWidgetStore.updateAllWidgets(context)
    }
}

class ToggleReminderWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val repo = ChecklistRepository.getInstance(context)
        val currentlyEnabled = repo.preferencesDataStore.getRemindersEnabled()
        val nextEnabled = !currentlyEnabled

        if (nextEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(
                        context.applicationContext,
                        "নোটিফিকেশন অনুমতির জন্য অ্যাপ থেকে রিমাইন্ডার চালু করুন।",
                        Toast.LENGTH_SHORT,
                    ).show()
                }
                return
            }
        }

        repo.setRemindersEnabled(nextEnabled)
        ReminderScheduler.syncReminders(context.applicationContext, nextEnabled)
        FirozaWidgetStore.updateAllWidgets(context)
    }
}

class RefreshWidgetsAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        FirozaWidgetStore.updateAllWidgets(context)
    }
}

fun shortRoleLabel(role: Role): String = when (role) {
    Role.ACCOUNTANT -> "অ্যাকা."
    Role.MANAGER -> "ম্যা."
    Role.AUDITOR -> "অডি."
}

fun roleList(): List<Role> = ROLES
