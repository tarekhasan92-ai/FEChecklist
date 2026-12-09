package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.Branch
import com.example.data.ChecklistRepository
import com.example.data.StoreSnapshot
import com.example.data.dayFlow
import com.example.data.getBranchLabel
import com.example.data.monthlyPeriodKey
import com.example.data.monthlyTasks
import com.example.data.redFlags
import com.example.data.responsibilityMatrix
import com.example.data.weeklyPeriodKey
import com.example.data.weeklyTasks
import com.example.ui.theme.IbmPlexMonoFontFamily
import com.example.ui.theme.LocalFirozaColors
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun PeriodicScreen(
    date: LocalDate,
    dateKey: String,
    dateLabel: String,
    branch: Branch,
    snapshot: StoreSnapshot,
    repository: ChecklistRepository,
    headerContent: @Composable () -> Unit,
    onSetRemindersEnabled: (Boolean) -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = LocalFirozaColors.current
    val listState = rememberLazyListState()

    val wKey = remember(branch.id, date) { weeklyPeriodKey(branch.id, date) }
    val mKey = remember(branch.id, date) { monthlyPeriodKey(branch.id, date) }

    val weeklyDone = remember(wKey, snapshot) { snapshot.getPeriodicDone(wKey) }
    val monthlyDone = remember(mKey, snapshot) { snapshot.getPeriodicDone(mKey) }
    val reportedFlags = remember(dateKey, branch.id, snapshot) {
        snapshot.getReportedFlags(dateKey, branch.id)
    }
    val remindersEnabled = snapshot.preferences.remindersEnabled

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onSetRemindersEnabled(true)
            onToast("দৈনিক রিমাইন্ডার চালু হয়েছে।")
        } else {
            onSetRemindersEnabled(false)
            onToast("নোটিফিকেশন অনুমতি না থাকায় রিমাইন্ডার চালু করা যায়নি।")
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

        item(key = "periodic_sub", contentType = "subtitle") {
            Text(
                text = "${getBranchLabel(branch)} • $dateLabel",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.mutedText,
            )
        }

        // Day flow
        item(key = "day_flow_title", contentType = "section_title") {
            Text(
                text = "দিনের প্রবাহ",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 6.dp),
            )
        }

        items(dayFlow, key = { "flow_${it.time}" }, contentType = { "flow" }) { step ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.cardSurface)
                    .border(1.dp, colors.cardBorder, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Schedule,
                    contentDescription = null,
                    tint = colors.mutedText,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(20.dp),
                )
                Column {
                    Text(
                        text = step.description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${step.time} • ${step.responsible}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }

        // Weekly tasks header + progress
        item(key = "weekly_header", contentType = "progress_header") {
            PeriodicSectionHeader(
                title = "সাপ্তাহিক কাজ",
                doneCount = weeklyTasks.count { weeklyDone.contains(it) },
                totalCount = weeklyTasks.size,
            )
        }

        items(weeklyTasks, key = { "weekly_$it" }, contentType = { "periodic_task" }) { task ->
            val isDone = weeklyDone.contains(task)
            PeriodicTaskItemRow(
                task = task,
                isDone = isDone,
                onToggle = { repository.togglePeriodic(wKey, task) },
            )
        }

        // Monthly tasks header + progress
        item(key = "monthly_header", contentType = "progress_header") {
            PeriodicSectionHeader(
                title = "মাসিক কাজ",
                doneCount = monthlyTasks.count { monthlyDone.contains(it) },
                totalCount = monthlyTasks.size,
            )
        }

        items(monthlyTasks, key = { "monthly_$it" }, contentType = { "periodic_task" }) { task ->
            val isDone = monthlyDone.contains(task)
            PeriodicTaskItemRow(
                task = task,
                isDone = isDone,
                onToggle = { repository.togglePeriodic(mKey, task) },
            )
        }

        // Red flags
        item(key = "red_flags_header", contentType = "section_title") {
            Text(
                text = "লাল সংকেত — দেখলেই মালিককে জানান",
                style = MaterialTheme.typography.titleLarge,
                color = colors.redText,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        itemsIndexed(redFlags, key = { _, flag -> "flag_$flag" }, contentType = { _, _ -> "red_flag" }) { idx, flag ->
            val reported = reportedFlags.contains(flag)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.redContainer)
                    .border(1.dp, colors.redBorder, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = colors.redText,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(20.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = flag,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (reported) {
                            Text(
                                text = "জানানো হয়েছে — $dateLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.redText,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    OutlinedButton(
                        onClick = { repository.reportFlag(dateKey, branch.id, flag) },
                        enabled = !reported,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .testTag("report_flag_$idx"),
                    ) {
                        Text(
                            text = if (reported) "জানানো হয়েছে" else "জানান",
                            color = if (reported) colors.mutedText else colors.redText,
                        )
                    }
                }
            }
        }

        if (reportedFlags.isNotEmpty()) {
            item(key = "flags_summary", contentType = "caption") {
                Text(
                    text = "আজ জানানো হয়েছে (${reportedFlags.size}টি) — ক্লোজিং ও ইতিহাসের সারসংক্ষেপেও যাবে।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mutedText,
                )
            }
        }

        // Responsibility matrix
        item(key = "matrix", contentType = "matrix") {
            Column(
                modifier = Modifier.padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "দায়িত্বের সারসংক্ষেপ",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.cardSurface)
                        .border(1.dp, colors.cardBorder, RoundedCornerShape(12.dp))
                        .padding(12.dp)
                        .horizontalScroll(rememberScrollState()),
                ) {
                    Row(
                        modifier = Modifier
                            .border(1.dp, colors.cardBorder)
                            .background(colors.subtleBackground),
                    ) {
                        MatrixCell("কাজ", width = 148.dp, bold = true)
                        MatrixCell("ম্যানেজার", width = 104.dp, bold = true)
                        MatrixCell("অ্যাকাউন্টেন্ট", width = 116.dp, bold = true)
                        MatrixCell("অডিটর", width = 112.dp, bold = true)
                    }
                    responsibilityMatrix.forEach { row ->
                        Row(modifier = Modifier.border(1.dp, colors.cardBorder)) {
                            MatrixCell(row.task, width = 148.dp, bold = false)
                            MatrixCell(row.manager, width = 104.dp, bold = false)
                            MatrixCell(row.accountant, width = 116.dp, bold = false)
                            MatrixCell(row.auditor, width = 112.dp, bold = false)
                        }
                        HorizontalDivider(color = Color.Transparent)
                    }
                }
            }
        }

        // Daily reminder toggle
        item(key = "reminder_card", contentType = "reminder") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.cardSurface)
                    .border(1.dp, colors.cardBorder, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Notifications,
                    contentDescription = null,
                    tint = colors.mutedText,
                    modifier = Modifier.size(22.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "দৈনিক রিমাইন্ডার",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "প্রতিদিন সকাল ৯টায় (দিন শুরু) ও রাত ৮টায় (ক্লোজিং) মনে করিয়ে দেবে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                Switch(
                    checked = remindersEnabled,
                    onCheckedChange = { wantEnabled ->
                        if (!wantEnabled) {
                            onSetRemindersEnabled(false)
                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val hasPermission = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPermission) {
                                onSetRemindersEnabled(true)
                            } else {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        } else {
                            onSetRemindersEnabled(true)
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = colors.tealPrimary,
                    ),
                    modifier = Modifier.testTag("reminders_switch"),
                )
            }
        }

        // Core rule card
        item(key = "core_rule", contentType = "rule") {
            Text(
                text = "মূল নিয়ম: যে ব্যক্তি টাকা/মাল হাতে নেবেন, তিনি একা সেটির এন্ট্রি অনুমোদন করবেন না। এন্ট্রি, অনুমোদন ও যাচাই — এই তিনটি কাজ যতটা সম্ভব আলাদা ব্যক্তি করবেন।",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.cardSurface)
                    .border(1.dp, colors.cardBorder, RoundedCornerShape(12.dp))
                    .padding(14.dp),
            )
        }
    }
}

@Composable
private fun PeriodicSectionHeader(
    title: String,
    doneCount: Int,
    totalCount: Int,
) {
    val colors = LocalFirozaColors.current
    val pctFloat = if (totalCount == 0) 0f else doneCount.toFloat() / totalCount.toFloat()
    val animatedPct by animateFloatAsState(
        targetValue = pctFloat,
        animationSpec = tween(280, easing = FastOutSlowInEasing),
        label = "periodic_progress",
    )
    val pctInt = (pctFloat * 100f).roundToInt()

    Column(
        modifier = Modifier.padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "$doneCount/$totalCount ($pctInt%)",
                fontFamily = IbmPlexMonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        LinearProgressIndicator(
            progress = { animatedPct },
            color = colors.tealPrimary,
            trackColor = colors.subtleBackground,
            strokeCap = StrokeCap.Round,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape),
        )
    }
}

@Composable
private fun PeriodicTaskItemRow(
    task: String,
    isDone: Boolean,
    onToggle: () -> Unit,
) {
    val colors = LocalFirozaColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.cardSurface)
            .border(1.dp, colors.cardBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = isDone,
            onCheckedChange = { onToggle() },
            colors = CheckboxDefaults.colors(
                checkedColor = colors.tealPrimary,
                checkmarkColor = Color.White,
            ),
        )
        Text(
            text = task,
            style = MaterialTheme.typography.bodyLarge,
            textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
            color = if (isDone) colors.mutedText else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(end = 8.dp),
        )
    }
}

@Composable
private fun MatrixCell(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    bold: Boolean,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 8.dp, vertical = 8.dp),
    )
}
