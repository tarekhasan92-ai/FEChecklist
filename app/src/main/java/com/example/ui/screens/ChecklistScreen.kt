package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Branch
import com.example.data.ChecklistItem
import com.example.data.ChecklistRepository
import com.example.data.ROLES
import com.example.data.Role
import com.example.data.StoreSnapshot
import com.example.data.formatDateKey
import com.example.data.getBranchLabel
import com.example.data.parseDateKey
import com.example.data.roleMeta
import com.example.data.timeFilterAfterRoleChange
import com.example.ui.components.DailyProgressTrackerCard
import com.example.ui.theme.LocalFirozaColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChecklistScreen(
    dateKey: String,
    dateLabel: String,
    branch: Branch,
    role: Role,
    snapshot: StoreSnapshot,
    repository: ChecklistRepository,
    headerContent: @Composable () -> Unit,
    onRoleChanged: (Role) -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = LocalFirozaColors.current
    val listState = rememberLazyListState()

    var query by remember { mutableStateOf("") }
    var timeFilter by remember { mutableStateOf("সব সময়") }
    var prevRole by remember { mutableStateOf(role) }

    var noteModalItem by remember { mutableStateOf<ChecklistItem?>(null) }
    var noteDraft by remember { mutableStateOf("") }

    var addModalOpen by remember { mutableStateOf(false) }
    var newTaskText by remember { mutableStateOf("") }
    var newTaskTime by remember { mutableStateOf("দিনে") }
    var newTaskTimeExpanded by remember { mutableStateOf(false) }

    var resetModalOpen by remember { mutableStateOf(false) }

    LaunchedEffect(role) {
        if (prevRole != role) {
            timeFilter = timeFilterAfterRoleChange(timeFilter, prevRole, role)
            prevRole = role
        }
    }

    val state = remember(dateKey, branch.id, role, snapshot) {
        snapshot.getDay(dateKey, branch.id, role)
    }

    var staffNameInput by remember(dateKey, branch.id, role) { mutableStateOf(state.staffName) }
    LaunchedEffect(state.staffName, dateKey, branch.id, role) {
        if (staffNameInput != state.staffName) {
            staffNameInput = state.staffName
        }
    }

    val meta = roleMeta.getValue(role)
    val allItems = remember(role, state.customItems) { meta.items + state.customItems }
    val timeOptions = remember(allItems) {
        listOf("সব সময়") + allItems.map { it.time }.distinct()
    }
    val activeTimeFilter = if (timeOptions.contains(timeFilter)) timeFilter else "সব সময়"

    val doneCount = remember(allItems, state.done) {
        allItems.count { state.done.contains(it.id) }
    }

    val branchTotals = remember(dateKey, branch.id, snapshot) {
        var bDone = 0
        var bTotal = 0
        for (r in ROLES) {
            val st = snapshot.getDay(dateKey, branch.id, r)
            val items = roleMeta.getValue(r).items + st.customItems
            bDone += items.count { st.done.contains(it.id) }
            bTotal += items.size
        }
        bDone to bTotal
    }

    val filtered = remember(allItems, activeTimeFilter, query) {
        val q = query.trim().lowercase()
        allItems.filter { item ->
            if (activeTimeFilter != "সব সময়" && item.time != activeTimeFilter) return@filter false
            if (q.isEmpty()) return@filter true
            item.task.lowercase().contains(q) || item.proof.lowercase().contains(q)
        }
    }

    val yesterdayKey = remember(dateKey) {
        parseDateKey(dateKey)?.minusDays(1)?.let(::formatDateKey).orEmpty()
    }
    val yesterdayState = remember(yesterdayKey, branch.id, role, snapshot) {
        if (yesterdayKey.isEmpty()) null else snapshot.getDay(yesterdayKey, branch.id, role)
    }
    val yesterdayLeft = remember(role, yesterdayState) {
        if (yesterdayState == null) {
            emptyList()
        } else {
            (meta.items + yesterdayState.customItems).filterNot { yesterdayState.done.contains(it.id) }
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "header", contentType = "header") {
            headerContent()
        }

        // Visual daily percentage progress tracker at the top of the checklist
        item(key = "progress_tracker", contentType = "tracker") {
            DailyProgressTrackerCard(
                roleTitle = meta.title,
                roleDone = doneCount,
                roleTotal = allItems.size,
                allRolesDone = branchTotals.first,
                allRolesTotal = branchTotals.second,
            )
        }

        // Role segmented tabs + subtitle
        item(key = "role_tabs", contentType = "role_tabs") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.subtleBackground)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ROLES.forEach { r ->
                        val active = r == role
                        val title = roleMeta.getValue(r).title
                        Surface(
                            onClick = { onRoleChanged(r) },
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) colors.cardSurface else Color.Transparent,
                            shadowElevation = if (active) 1.dp else 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 42.dp)
                                .testTag("role_tab_${r.id}"),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) MaterialTheme.colorScheme.onSurface else colors.mutedText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                Text(
                    text = meta.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mutedText,
                )
            }
        }

        // Staff name input
        item(key = "staff_name", contentType = "staff_name") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "আপনার নাম",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.mutedText,
                )
                OutlinedTextField(
                    value = staffNameInput,
                    onValueChange = { valStr ->
                        staffNameInput = valStr
                        repository.setStaffName(dateKey, branch.id, role, valStr)
                    },
                    placeholder = { Text("যেমন: রহিম উদ্দিন", color = colors.mutedText) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Person,
                            contentDescription = null,
                            tint = colors.mutedText,
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.tealPrimary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedContainerColor = colors.cardSurface,
                        unfocusedContainerColor = colors.cardSurface,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_name_input"),
                )
            }
        }

        // Completion banner
        item(key = "completion_banner", contentType = "banner") {
            AnimatedVisibility(visible = doneCount == allItems.size && allItems.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.emeraldContainer)
                        .border(1.dp, colors.emeraldBorder, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = colors.emeraldText,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "সব কাজ শেষ — দিনের হিসাব বন্ধ করার সময় হয়েছে।",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = colors.emeraldText,
                    )
                }
            }
        }

        // Search + 1-tap horizontal Time Filter chips
        item(key = "search_and_filter", contentType = "search") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("কাজ খুঁজুন…", color = colors.mutedText) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = colors.mutedText,
                        )
                    },
                    trailingIcon = if (query.isNotEmpty()) {
                        {
                            IconButton(onClick = { query = "" }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "খোঁজা মুছুন",
                                    tint = colors.mutedText,
                                )
                            }
                        }
                    } else {
                        null
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.tealPrimary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedContainerColor = colors.cardSurface,
                        unfocusedContainerColor = colors.cardSurface,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_tasks_input"),
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(timeOptions, key = { it }) { option ->
                        val selected = option == activeTimeFilter
                        FilterChip(
                            selected = selected,
                            onClick = { timeFilter = option },
                            label = {
                                Text(
                                    text = option,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.tealContainer,
                                selectedLabelColor = colors.tealOnContainer,
                            ),
                            modifier = Modifier.testTag("time_filter_chip_$option"),
                        )
                    }
                }
            }
        }

        // Yesterday's remaining tasks
        if (yesterdayLeft.isNotEmpty()) {
            item(key = "yesterday_left", contentType = "yesterday") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.amberContainer)
                        .border(1.dp, colors.amberBorder, RoundedCornerShape(12.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "গতকালের বাকি কাজ (${yesterdayLeft.size}টি)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "এগুলোতে টিক দেওয়া হয়নি — দরকার হলে আজকের তালিকায় যোগ করুন।",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText,
                    )

                    yesterdayLeft.forEach { item ->
                        val note = yesterdayState?.notes?.get(item.id).orEmpty()
                        val alreadyAdded = state.customItems.any { it.task == item.task }
                        HorizontalDivider(color = colors.amberBorder.copy(alpha = 0.7f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.task,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (note.isNotEmpty()) {
                                    Text(
                                        text = "নোট: $note",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.mutedText,
                                        modifier = Modifier.padding(top = 2.dp),
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    val newId = repository.addCustomItem(
                                        dateKey, branch.id, role, item.time, item.task
                                    )
                                    if (note.isNotEmpty()) {
                                        repository.setNote(dateKey, branch.id, role, newId, note)
                                    }
                                    onToast("আজকের তালিকায় যোগ করা হয়েছে।")
                                },
                                enabled = !alreadyAdded,
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.heightIn(min = 40.dp),
                            ) {
                                Text(
                                    text = if (alreadyAdded) "যোগ করা হয়েছে" else "আজকে যোগ করুন",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Empty state or checklist items
        if (filtered.isEmpty()) {
            item(key = "empty_tasks", contentType = "empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.cardSurface)
                        .border(1.dp, colors.cardBorder, RoundedCornerShape(12.dp))
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "কোনো কাজ মিলল না।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mutedText,
                    )
                }
            }
        } else {
            items(
                items = filtered,
                key = { it.id },
                contentType = { "checklist_item" },
            ) { item ->
                val isDone = state.done.contains(item.id)
                val note = state.notes[item.id].orEmpty()
                val isCustom = item.id.startsWith("custom-")

                val cardBg by animateColorAsState(
                    targetValue = if (isDone) colors.cardSurface.copy(alpha = 0.7f) else colors.cardSurface,
                    animationSpec = tween(180),
                    label = "item_bg",
                )
                val cardBorder by animateColorAsState(
                    targetValue = if (isDone) colors.tealBorder.copy(alpha = 0.6f) else colors.cardBorder,
                    animationSpec = tween(180),
                    label = "item_border",
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                        .clickable { repository.toggleTask(dateKey, branch.id, role, item.id) }
                        .padding(horizontal = 10.dp, vertical = 10.dp)
                        .testTag("checklist_item_${item.id}"),
                    verticalAlignment = Alignment.Top,
                ) {
                    Checkbox(
                        checked = isDone,
                        onCheckedChange = { repository.toggleTask(dateKey, branch.id, role, item.id) },
                        colors = CheckboxDefaults.colors(
                            checkedColor = colors.tealPrimary,
                            checkmarkColor = Color.White,
                        ),
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(top = 8.dp, end = 4.dp),
                    ) {
                        Text(
                            text = item.task,
                            style = MaterialTheme.typography.bodyLarge,
                            textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                            color = if (isDone) colors.mutedText else MaterialTheme.colorScheme.onSurface,
                        )
                        FlowRow(
                            modifier = Modifier.padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = item.time,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.tealOnContainer,
                            )
                            Text(
                                text = "·",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText,
                            )
                            Text(
                                text = "প্রমাণ: ${item.proof}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText,
                            )
                        }
                        if (note.isNotEmpty()) {
                            Text(
                                text = "নোট: $note",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                noteDraft = note
                                noteModalItem = item
                            },
                            modifier = Modifier.testTag("note_btn_${item.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.NoteAdd,
                                contentDescription = "নোট লিখুন",
                                tint = if (note.isNotEmpty()) colors.tealPrimary else colors.mutedText,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        if (isCustom) {
                            IconButton(
                                onClick = { repository.removeCustomItem(dateKey, branch.id, role, item.id) },
                                modifier = Modifier.testTag("delete_custom_${item.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "এই কাজটি মুছুন",
                                    tint = colors.redText,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom actions
        item(key = "bottom_actions", contentType = "actions") {
            Column(
                modifier = Modifier.padding(top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { addModalOpen = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("add_custom_task_button"),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("নিজের কাজ যোগ করুন", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    Button(
                        onClick = {
                            val lines = buildList {
                                add("ফিরোজা এন্টারপ্রাইজ — ${meta.title}")
                                add("${getBranchLabel(branch)} • $dateLabel")
                                if (state.staffName.trim().isNotEmpty()) {
                                    add("নাম: ${state.staffName.trim()}")
                                }
                                add("অগ্রগতি: $doneCount/${allItems.size}")
                                for (item in allItems) {
                                    val mark = if (state.done.contains(item.id)) "✓" else "☐"
                                    add("$mark [${item.time}] ${item.task}")
                                    val n = state.notes[item.id]
                                    if (!n.isNullOrEmpty()) add("    নোট: $n")
                                }
                            }
                            val ok = copyTextToClipboard(context, "Checklist Summary", lines.joinToString("\n"))
                            onToast(
                                if (ok) "সারসংক্ষেপ কপি হয়েছে — WhatsApp-এ পাঠাতে পারবেন।"
                                else "কপি করা যায়নি।"
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.tealPrimary,
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("copy_checklist_summary_button"),
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("সারসংক্ষেপ কপি", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                OutlinedButton(
                    onClick = { resetModalOpen = true },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("reset_day_button"),
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("দিনের টিক মুছুন")
                }
            }
        }
    }

    // Note edit modal
    val editingItem = noteModalItem
    if (editingItem != null) {
        AlertDialog(
            onDismissRequest = { noteModalItem = null },
            title = { Text("নোট লিখুন") },
            text = {
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it },
                    placeholder = { Text("যেমন: অমিলের কারণ, ফলো-আপের অবস্থা…") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("note_dialog_input"),
                )
            },
            dismissButton = {
                TextButton(onClick = { noteModalItem = null }) {
                    Text("বাতিল")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        repository.setNote(dateKey, branch.id, role, editingItem.id, noteDraft)
                        noteModalItem = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.tealPrimary),
                    modifier = Modifier.testTag("note_dialog_save"),
                ) {
                    Text("সংরক্ষণ", color = Color.White)
                }
            },
        )
    }

    // Add custom task modal
    if (addModalOpen) {
        AlertDialog(
            onDismissRequest = { addModalOpen = false },
            title = { Text("নিজের কাজ যোগ করুন") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("কাজটি কী?", style = MaterialTheme.typography.labelMedium)
                        OutlinedTextField(
                            value = newTaskText,
                            onValueChange = { newTaskText = it },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("custom_task_input"),
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("কখন", style = MaterialTheme.typography.labelMedium)
                        Box {
                            OutlinedButton(
                                onClick = { newTaskTimeExpanded = true },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(newTaskTime, modifier = Modifier.weight(1f))
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                            }
                            DropdownMenu(
                                expanded = newTaskTimeExpanded,
                                onDismissRequest = { newTaskTimeExpanded = false },
                            ) {
                                listOf("সকাল", "দিনে", "বিকাল", "বন্ধের আগে", "রাতে").forEach { t ->
                                    DropdownMenuItem(
                                        text = { Text(t) },
                                        onClick = {
                                            newTaskTime = t
                                            newTaskTimeExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { addModalOpen = false }) {
                    Text("বাতিল")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = newTaskText.trim()
                        if (trimmed.isNotEmpty()) {
                            repository.addCustomItem(dateKey, branch.id, role, newTaskTime, trimmed)
                            newTaskText = ""
                            newTaskTime = "দিনে"
                            addModalOpen = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.tealPrimary),
                    modifier = Modifier.testTag("custom_task_confirm"),
                ) {
                    Text("যোগ করুন", color = Color.White)
                }
            },
        )
    }

    // Reset day confirmation modal
    if (resetModalOpen) {
        AlertDialog(
            onDismissRequest = { resetModalOpen = false },
            title = { Text("দিনের টিক মুছবেন?") },
            text = {
                Text("এই তারিখ, শাখা ও ভূমিকার সব টিক, নোট ও নিজের যোগ করা কাজ মুছে যাবে। ক্লোজিং ফরম, নাম ও সই থাকবে।")
            },
            dismissButton = {
                TextButton(onClick = { resetModalOpen = false }) {
                    Text("বাতিল")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        repository.resetDay(dateKey, branch.id, role)
                        resetModalOpen = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.redText),
                    modifier = Modifier.testTag("confirm_reset_day_button"),
                ) {
                    Text("মুছে ফেলুন", color = Color.White)
                }
            },
        )
    }
}

fun copyTextToClipboard(context: Context, label: String, text: String): Boolean {
    return try {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        manager.setPrimaryClip(ClipData.newPlainText(label, text))
        true
    } catch (_: Exception) {
        false
    }
}
