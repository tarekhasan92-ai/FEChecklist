package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Branch
import com.example.data.ChecklistRepository
import com.example.data.DailyReportData
import com.example.data.Role
import com.example.data.StoreSnapshot
import com.example.data.branches
import com.example.data.formatDateKey
import com.example.data.formatDateLabel
import com.example.data.parseBackupData
import com.example.data.resolveLaunchDate
import com.example.services.ReminderScheduler
import com.example.widgets.FirozaWidgetStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

class ChecklistViewModel(application: Application) : AndroidViewModel(application) {
    val repository = ChecklistRepository.getInstance(application)
    val snapshot: StateFlow<StoreSnapshot> = repository.snapshot

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    private val _selectedBranch = MutableStateFlow(branches.first())
    val selectedBranch: StateFlow<Branch> = _selectedBranch.asStateFlow()

    private val _selectedRole = MutableStateFlow(Role.ACCOUNTANT)
    val selectedRole: StateFlow<Role> = _selectedRole.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    init {
        viewModelScope.launch {
            val loaded = repository.snapshot.first { it.loaded }
            val prefs = loaded.preferences
            _selectedDate.value = resolveLaunchDate(prefs.lastDateKey)
            _selectedBranch.value = branches.firstOrNull { it.id == prefs.lastBranchId } ?: branches.first()
            ReminderScheduler.syncReminders(getApplication(), prefs.remindersEnabled)
            FirozaWidgetStore.triggerAsyncUpdate(getApplication())
        }
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun selectDate(date: LocalDate) {
        _selectedDate.value = date
        repository.saveLastSelection(_selectedBranch.value.id, formatDateKey(date))
    }

    fun goToday() {
        val today = LocalDate.now()
        _selectedDate.value = today
        repository.saveLastSelection(_selectedBranch.value.id, formatDateKey(today))
    }

    fun selectBranch(branch: Branch) {
        _selectedBranch.value = branch
        repository.saveLastSelection(branch.id, formatDateKey(_selectedDate.value))
    }

    fun openBranchToday(branch: Branch) {
        val today = LocalDate.now()
        _selectedBranch.value = branch
        _selectedDate.value = today
        repository.saveLastSelection(branch.id, formatDateKey(today))
    }

    fun selectRole(role: Role) {
        _selectedRole.value = role
    }

    fun setRemindersEnabled(enabled: Boolean) {
        repository.setRemindersEnabled(enabled)
        ReminderScheduler.syncReminders(getApplication(), enabled)
    }

    fun buildReport(date: LocalDate, branch: Branch): DailyReportData {
        return repository.snapshot.value.dailyReportFor(
            dateKey = formatDateKey(date),
            dateLabel = formatDateLabel(date),
            branch = branch,
        )
    }

    fun parseBackup(text: String): Map<String, String> = parseBackupData(text)
}
