package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.example.data.Branch
import com.example.data.ChecklistStore
import com.example.data.DailyReportData
import com.example.data.Role
import com.example.data.branches
import com.example.data.formatDateKey
import com.example.data.formatDateLabel
import com.example.data.parseBackupData
import com.example.data.resolveLaunchDate
import com.example.services.ReminderScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

class ChecklistViewModel(application: Application) : AndroidViewModel(application) {
    val store = ChecklistStore(application)
    val storeRevision: StateFlow<Int> = store.revision

    private val _selectedDate = MutableStateFlow(resolveLaunchDate(store.getLastDateKey()))
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    private val _selectedBranch = MutableStateFlow(
        branches.firstOrNull { it.id == store.getLastBranchId() } ?: branches.first()
    )
    val selectedBranch: StateFlow<Branch> = _selectedBranch.asStateFlow()

    private val _selectedRole = MutableStateFlow(Role.ACCOUNTANT)
    val selectedRole: StateFlow<Role> = _selectedRole.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    init {
        ReminderScheduler.syncReminders(application, store.getRemindersEnabled())
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun selectDate(date: LocalDate) {
        _selectedDate.value = date
        store.saveLastSelection(_selectedBranch.value.id, formatDateKey(date))
    }

    fun goToday() {
        val today = LocalDate.now()
        _selectedDate.value = today
        store.saveLastSelection(_selectedBranch.value.id, formatDateKey(today))
    }

    fun selectBranch(branch: Branch) {
        _selectedBranch.value = branch
        store.saveLastSelection(branch.id, formatDateKey(_selectedDate.value))
    }

    fun openBranchToday(branch: Branch) {
        val today = LocalDate.now()
        _selectedBranch.value = branch
        _selectedDate.value = today
        store.saveLastSelection(branch.id, formatDateKey(today))
    }

    fun selectRole(role: Role) {
        _selectedRole.value = role
    }

    fun setRemindersEnabled(enabled: Boolean) {
        store.setRemindersEnabled(enabled)
        ReminderScheduler.syncReminders(getApplication(), enabled)
    }

    fun buildReport(date: LocalDate, branch: Branch): DailyReportData {
        return store.dailyReportFor(formatDateKey(date), formatDateLabel(date), branch)
    }

    fun parseBackup(text: String): Map<String, String> = parseBackupData(text)
}
