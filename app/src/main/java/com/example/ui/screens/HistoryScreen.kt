package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Branch
import com.example.data.ChecklistRepository
import com.example.data.ROLES
import com.example.data.Role
import com.example.data.StoreSnapshot
import com.example.data.branches
import com.example.data.cashDifference
import com.example.data.formatDateKey
import com.example.data.formatDateLabel
import com.example.data.formatTaka
import com.example.data.getBranchLabel
import com.example.data.parseBackupData
import com.example.data.roleMeta
import com.example.services.ReportPdfGenerator
import com.example.ui.theme.IbmPlexMonoFontFamily
import com.example.ui.theme.LocalFirozaColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun HistoryScreen(
    anchorDate: LocalDate,
    dateLabel: String,
    branch: Branch,
    snapshot: StoreSnapshot,
    repository: ChecklistRepository,
    headerContent: @Composable () -> Unit,
    onOpenBranch: (Branch) -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = LocalFirozaColors.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var selectedBranch by remember { mutableStateOf(branch) }
    var branchMenuExpanded by remember { mutableStateOf(false) }
    var pendingRestoreEntries by remember { mutableStateOf<Map<String, String>?>(null) }
    var pendingPdfDay by remember { mutableStateOf<LocalDate?>(null) }

    LaunchedEffect(branch) {
        selectedBranch = branch
    }

    val now = LocalDate.now()
    val todayKey = formatDateKey(now)
    val todayLabel = formatDateLabel(now)
    val days = remember(anchorDate) {
        List(7) { offset -> anchorDate.minusDays(offset.toLong()) }
    }

    val backupCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val json = withContext(Dispatchers.IO) {
                    repository.exportBackupJson()
                }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("ফাইল খোলা যায়নি।")
                }
                onToast("ব্যাকআপ সংরক্ষণ হয়েছে।")
            } catch (err: Exception) {
                onToast("ব্যাকআপ নেওয়া যায়নি: ${err.message ?: err}")
            }
        }
    }

    val backupOpenLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.bufferedReader(Charsets.UTF_8).readText()
                    } ?: error("ফাইল পড়া যায়নি।")
                }
                val entries = parseBackupData(text)
                pendingRestoreEntries = entries
            } catch (err: Exception) {
                onToast("ফাইলটি ব্যাকআপ নয়: ${err.message ?: err}")
            }
        }
    }

    val dayPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri ->
        val day = pendingPdfDay
        pendingPdfDay = null
        if (uri == null || day == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val reportData = snapshot.dailyReportFor(formatDateKey(day), formatDateLabel(day), selectedBranch)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        ReportPdfGenerator.writeDailyReportPdf(context, reportData, stream)
                    } ?: error("ফাইল খোলা যায়নি।")
                }
                onToast("PDF তৈরি হয়েছে।")
            } catch (err: Exception) {
                onToast("PDF বানানো যায়নি: ${err.message ?: err}")
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "header", contentType = "header") {
            headerContent()
        }

        // Owner's Today Summary Header
        item(key = "owner_summary_header", contentType = "section_title") {
            Column {
                Text(
                    text = "আজকের মালিকের সারসংক্ষেপ",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "$todayLabel — সব শাখা এক নজরে (শাখা চাপলে আজকের চেকলিস্ট খুলবে)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mutedText,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }

        // 9 Branch Cards
        items(branches, key = { "owner_${it.id}" }, contentType = { "branch_summary" }) { b ->
            val summary = remember(todayKey, b.id, snapshot) {
                var done = 0
                var total = 0
                for (r in ROLES) {
                    val st = snapshot.getDay(todayKey, b.id, r)
                    val all = roleMeta.getValue(r).items + st.customItems
                    done += all.count { st.done.contains(it.id) }
                    total += all.size
                }
                val acc = snapshot.getDay(todayKey, b.id, Role.ACCOUNTANT)
                val hasClosing = acc.closing.isNotEmpty()
                val diff = cashDifference(acc.closing)
                val flags = snapshot.getReportedFlags(todayKey, b.id)
                BranchSummaryInfo(done, total, hasClosing, diff, flags.size)
            }
            val pct = if (summary.total == 0) 0 else ((summary.done.toFloat() / summary.total.toFloat()) * 100f).roundToInt()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.cardSurface)
                    .border(1.dp, colors.cardBorder, RoundedCornerShape(12.dp))
                    .clickable { onOpenBranch(b) }
                    .padding(14.dp)
                    .testTag("owner_branch_card_${b.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = getBranchLabel(b),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Text(
                            text = "$pct%",
                            fontFamily = IbmPlexMonoFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (pct == 100) colors.emeraldText else colors.tealPrimary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (pct == 100) colors.emeraldContainer else colors.tealContainer)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    val detailText = buildString {
                        append("কাজ: ${summary.done}/${summary.total}")
                        if (summary.hasClosing) append(" • ক্যাশ অমিল: ${formatTaka(summary.diff)}")
                        if (summary.flagCount > 0) append(" • লাল সংকেত: ${summary.flagCount}টি")
                    }
                    Text(
                        text = detailText,
                        fontFamily = IbmPlexMonoFontFamily,
                        fontSize = 13.sp,
                        fontWeight = if (summary.hasClosing && summary.diff != 0.0) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (summary.hasClosing && summary.diff != 0.0) colors.redText else colors.mutedText,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "খুলুন",
                    tint = colors.mutedText,
                )
            }
        }

        // Backup / Restore buttons
        item(key = "backup_buttons", contentType = "actions") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        backupCreateLauncher.launch("firoza-checklist-backup-${formatDateKey(LocalDate.now())}.json")
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("export_backup_button"),
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ব্যাকআপ নিন", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = {
                        backupOpenLauncher.launch(arrayOf("application/json", "text/plain"))
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("import_backup_button"),
                ) {
                    Icon(Icons.Outlined.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ব্যাকআপ ফেরান", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // 7-day history header + filter + copy all button
        item(key = "history_controls", contentType = "controls") {
            Column(
                modifier = Modifier.padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column {
                    Text(
                        text = "গত ৭ দিনের ইতিহাস",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "$dateLabel পর্যন্ত — ${getBranchLabel(selectedBranch)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mutedText,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }

                Box {
                    OutlinedButton(
                        onClick = { branchMenuExpanded = true },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("history_branch_select"),
                    ) {
                        Text(
                            text = getBranchLabel(selectedBranch),
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(Icons.Default.ArrowDropDown, contentDescription = "শাখা বাছুন")
                    }
                    DropdownMenu(
                        expanded = branchMenuExpanded,
                        onDismissRequest = { branchMenuExpanded = false },
                    ) {
                        branches.forEach { b ->
                            DropdownMenuItem(
                                text = { Text(getBranchLabel(b)) },
                                onClick = {
                                    selectedBranch = b
                                    branchMenuExpanded = false
                                },
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        val dKey = formatDateKey(anchorDate)
                        val lines = buildList {
                            add("ফিরোজা এন্টারপ্রাইজ — সব শাখার আজকের সারসংক্ষেপ")
                            add(dateLabel)
                            for (b in branches) {
                                add("")
                                add(getBranchLabel(b))
                                for (r in ROLES) {
                                    val st = snapshot.getDay(dKey, b.id, r)
                                    val all = roleMeta.getValue(r).items + st.customItems
                                    val done = all.count { st.done.contains(it.id) }
                                    val name = st.staffName.trim()
                                    val label = if (name.isNotEmpty()) "${roleMeta.getValue(r).title} ($name)" else roleMeta.getValue(r).title
                                    add("- $label: $done/${all.size}")
                                }
                                val acc = snapshot.getDay(dKey, b.id, Role.ACCOUNTANT)
                                if (acc.closing.isNotEmpty()) {
                                    add("  ক্যাশ অমিল: ${formatTaka(cashDifference(acc.closing))}")
                                    val reason = (acc.closing["cash-diff-reason"] ?: "").trim()
                                    if (reason.isNotEmpty()) add("  অমিলের কারণ: $reason")
                                }
                                val fl = snapshot.getReportedFlags(dKey, b.id)
                                if (fl.isNotEmpty()) {
                                    add("  জানানো লাল সংকেত: ${fl.joinToString(" ; ")}")
                                }
                            }
                        }
                        val ok = copyTextToClipboard(context, "All Branches Summary", lines.joinToString("\n"))
                        onToast(if (ok) "সব শাখার সারসংক্ষেপ কপি হয়েছে।" else "কপি করা যায়নি।")
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.tealPrimary,
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("copy_all_branches_summary_button"),
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("সব শাখার আজকের সারসংক্ষেপ")
                }
            }
        }

        // 7-day cards
        items(days, key = { "day_${formatDateKey(it)}" }, contentType = { "day_history" }) { day ->
            val dKey = formatDateKey(day)
            val dayOverview = remember(dKey, selectedBranch.id, snapshot) {
                val roleStats = ROLES.map { r ->
                    val st = snapshot.getDay(dKey, selectedBranch.id, r)
                    val all = roleMeta.getValue(r).items + st.customItems
                    val done = all.count { st.done.contains(it.id) }
                    RoleDayStat(
                        role = r,
                        staffName = st.staffName.trim(),
                        done = done,
                        total = all.size,
                        hasActivity = st.done.isNotEmpty() ||
                            st.notes.isNotEmpty() ||
                            st.customItems.isNotEmpty() ||
                            st.closing.isNotEmpty() ||
                            st.staffName.isNotEmpty() ||
                            st.signed,
                    )
                }
                val acc = snapshot.getDay(dKey, selectedBranch.id, Role.ACCOUNTANT)
                val flags = snapshot.getReportedFlags(dKey, selectedBranch.id)
                val anyData = roleStats.any { it.hasActivity } || flags.isNotEmpty()
                DayHistoryOverview(
                    anyData = anyData,
                    hasClosing = acc.closing.isNotEmpty(),
                    diff = cashDifference(acc.closing),
                    roleStats = roleStats,
                    flags = flags,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.cardSurface)
                    .border(1.dp, colors.cardBorder, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = formatDateLabel(day),
                        fontFamily = IbmPlexMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (dayOverview.hasClosing) {
                            Text(
                                text = "ক্যাশ অমিল: ${formatTaka(dayOverview.diff)}",
                                fontFamily = IbmPlexMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = if (dayOverview.diff == 0.0) colors.emeraldText else colors.redText,
                            )
                        }
                        IconButton(
                            onClick = {
                                pendingPdfDay = day
                                dayPdfLauncher.launch("firoza-closing-$dKey-${selectedBranch.id}.pdf")
                            },
                            modifier = Modifier.testTag("history_pdf_$dKey"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PictureAsPdf,
                                contentDescription = "এই দিনের PDF",
                                tint = colors.mutedText,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                if (!dayOverview.anyData) {
                    Text(
                        text = "এই দিনের কোনো তথ্য নেই।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mutedText,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        dayOverview.roleStats.forEach { stat ->
                            val pct = if (stat.total == 0) 0f else stat.done.toFloat() / stat.total.toFloat()
                            val title = if (stat.staffName.isNotEmpty()) {
                                "${roleMeta.getValue(stat.role).title} (${stat.staffName})"
                            } else {
                                roleMeta.getValue(stat.role).title
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "${stat.done}/${stat.total}",
                                    fontFamily = IbmPlexMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                LinearProgressIndicator(
                                    progress = { pct },
                                    color = colors.tealPrimary,
                                    trackColor = colors.subtleBackground,
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier
                                        .width(84.dp)
                                        .height(8.dp)
                                        .clip(CircleShape),
                                )
                            }
                        }
                    }
                }

                if (dayOverview.flags.isNotEmpty()) {
                    Text(
                        text = "জানানো লাল সংকেত (${dayOverview.flags.size}টি): ${dayOverview.flags.joinToString(" ; ")}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = colors.redText,
                    )
                }
            }
        }
    }

    // Restore confirmation modal
    val entries = pendingRestoreEntries
    if (entries != null) {
        AlertDialog(
            onDismissRequest = { pendingRestoreEntries = null },
            title = { Text("ব্যাকআপ ফেরাবেন?") },
            text = {
                Text("ফাইলে ${entries.size}টি তথ্য আছে — এগুলো ফোনের তথ্যের সঙ্গে মিলিয়ে বসানো হবে। ফাইলে নেই এমন পুরোনো তথ্য মোছা হবে না।")
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreEntries = null }) {
                    Text("বাতিল")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            val count = withContext(Dispatchers.IO) {
                                repository.importBackup(entries)
                            }
                            pendingRestoreEntries = null
                            onToast("ব্যাকআপ ফেরানো হয়েছে — ${count}টি তথ্য বসেছে।")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.tealPrimary),
                    modifier = Modifier.testTag("confirm_restore_button"),
                ) {
                    Text("ফেরান", color = Color.White)
                }
            },
        )
    }
}

private data class BranchSummaryInfo(
    val done: Int,
    val total: Int,
    val hasClosing: Boolean,
    val diff: Double,
    val flagCount: Int,
)

private data class RoleDayStat(
    val role: Role,
    val staffName: String,
    val done: Int,
    val total: Int,
    val hasActivity: Boolean,
)

private data class DayHistoryOverview(
    val anyData: Boolean,
    val hasClosing: Boolean,
    val diff: Double,
    val roleStats: List<RoleDayStat>,
    val flags: List<String>,
)
