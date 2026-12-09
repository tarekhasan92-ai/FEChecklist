package com.example.widgets

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.CheckBox
import androidx.glance.appwidget.CheckboxDefaults
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import com.example.data.dayFlow
import com.example.data.monthlyTasks
import com.example.data.redFlags
import com.example.data.weeklyTasks

class PeriodicWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initial = FirozaWidgetStore.loadInitialSnapshot(context)
        val stateFlow = FirozaWidgetStore.observeWidgetSnapshot(context)
        provideContent {
            val state by stateFlow.collectAsState(initial = initial)
            GlanceTheme(colors = FirozaGlanceColorProviders) {
                PeriodicWidgetContent(state)
            }
        }
    }
}

@Composable
private fun PeriodicWidgetContent(state: WidgetSnapshot) {
    val periodic = state.periodic

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(GlanceTheme.colors.surface)
            .cornerRadius(20.dp)
            .padding(12.dp),
    ) {
        // Header: Title + Branch (tap to cycle) + Reminder toggle pill
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = "সাপ্তাহিক, মাসিক ও সংকেত",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
                Text(
                    text = "${state.branch.name} • ${state.dateLabel}",
                    style = TextStyle(
                        color = GlanceTheme.colors.primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                    modifier = GlanceModifier
                        .padding(top = 1.dp)
                        .clickable(actionRunCallback<CycleBranchWidgetAction>()),
                )
            }

            Box(
                modifier = GlanceModifier
                    .background(
                        if (periodic.remindersEnabled) GlanceTheme.colors.primaryContainer else GlanceTheme.colors.surfaceVariant
                    )
                    .cornerRadius(10.dp)
                    .padding(horizontal = 8.dp, vertical = 5.dp)
                    .clickable(actionRunCallback<ToggleReminderWidgetAction>()),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (periodic.remindersEnabled) "রিমাইন্ডার ✓" else "রিমাইন্ডার বন্ধ",
                    style = TextStyle(
                        color = if (periodic.remindersEnabled) GlanceTheme.colors.onPrimaryContainer else GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        // 4 Tab chips: সাপ্তাহিক | মাসিক | লাল সংকেত | প্রবাহ
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WidgetPeriodicTab.entries.forEachIndexed { idx, tab ->
                if (idx > 0) Spacer(modifier = GlanceModifier.width(4.dp))
                val selected = tab == periodic.periodicTab
                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .background(
                            if (selected) GlanceTheme.colors.primary else GlanceTheme.colors.surfaceVariant
                        )
                        .cornerRadius(8.dp)
                        .padding(vertical = 5.dp, horizontal = 4.dp)
                        .clickable(
                            actionRunCallback<SwitchPeriodicTabWidgetAction>(
                                actionParametersOf(WidgetActionKeys.KEY_PERIODIC_TAB to tab.id)
                            )
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tab.label,
                        style = TextStyle(
                            color = if (selected) GlanceTheme.colors.onPrimary else GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        when (periodic.periodicTab) {
            WidgetPeriodicTab.WEEKLY -> {
                PeriodicProgressStrip(
                    title = "সাপ্তাহিক অগ্রগতি",
                    done = periodic.weeklyDoneCount,
                    total = weeklyTasks.size,
                    percent = periodic.weeklyPercent,
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
                LazyColumn(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight(),
                ) {
                    items(
                        items = weeklyTasks,
                        itemId = { ("w_$it").hashCode().toLong() },
                    ) { task ->
                        PeriodicCheckRow(
                            task = task,
                            checked = periodic.weeklyDone.contains(task),
                            periodKey = periodic.weeklyPeriodKey,
                        )
                    }
                }
            }

            WidgetPeriodicTab.MONTHLY -> {
                PeriodicProgressStrip(
                    title = "মাসিক অগ্রগতি",
                    done = periodic.monthlyDoneCount,
                    total = monthlyTasks.size,
                    percent = periodic.monthlyPercent,
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
                LazyColumn(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight(),
                ) {
                    items(
                        items = monthlyTasks,
                        itemId = { ("m_$it").hashCode().toLong() },
                    ) { task ->
                        PeriodicCheckRow(
                            task = task,
                            checked = periodic.monthlyDone.contains(task),
                            periodKey = periodic.monthlyPeriodKey,
                        )
                    }
                }
            }

            WidgetPeriodicTab.FLAGS -> {
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .background(GlanceTheme.colors.errorContainer)
                        .cornerRadius(10.dp)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "দেখলেই মালিককে জানান • আজ জানানো হয়েছে: ${periodic.reportedFlags.size}টি",
                        style = TextStyle(
                            color = GlanceTheme.colors.error,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                    )
                }
                Spacer(modifier = GlanceModifier.height(6.dp))
                LazyColumn(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight(),
                ) {
                    items(
                        items = redFlags,
                        itemId = { ("f_$it").hashCode().toLong() },
                    ) { flag ->
                        val reported = periodic.reportedFlags.contains(flag)
                        Column(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .padding(bottom = 5.dp),
                        ) {
                            Row(
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .background(GlanceTheme.colors.errorContainer)
                                    .cornerRadius(10.dp)
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = flag,
                                    style = TextStyle(
                                        color = GlanceTheme.colors.onErrorContainer,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    modifier = GlanceModifier.defaultWeight(),
                                    maxLines = 3,
                                )
                                Spacer(modifier = GlanceModifier.width(6.dp))
                                Box(
                                    modifier = GlanceModifier
                                        .background(
                                            if (reported) GlanceTheme.colors.surface else GlanceTheme.colors.error
                                        )
                                        .cornerRadius(8.dp)
                                        .padding(horizontal = 8.dp, vertical = 5.dp)
                                        .clickable(
                                            actionRunCallback<ReportFlagWidgetAction>(
                                                actionParametersOf(
                                                    WidgetActionKeys.KEY_DATE to state.dateKey,
                                                    WidgetActionKeys.KEY_BRANCH_ID to state.branch.id,
                                                    WidgetActionKeys.KEY_FLAG_TEXT to flag,
                                                )
                                            )
                                        ),
                                ) {
                                    Text(
                                        text = if (reported) "জানানো ✓" else "জানান",
                                        style = TextStyle(
                                            color = if (reported) GlanceTheme.colors.onSurfaceVariant else GlanceTheme.colors.onError,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            WidgetPeriodicTab.FLOW -> {
                LazyColumn(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight(),
                ) {
                    items(
                        items = dayFlow,
                        itemId = { ("flow_${it.time}").hashCode().toLong() },
                    ) { step ->
                        Column(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .padding(bottom = 5.dp),
                        ) {
                            Column(
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .background(GlanceTheme.colors.surfaceVariant)
                                    .cornerRadius(10.dp)
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                            ) {
                                Text(
                                    text = "${step.time} • ${step.responsible}",
                                    style = TextStyle(
                                        color = GlanceTheme.colors.primary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    maxLines = 1,
                                )
                                Text(
                                    text = step.description,
                                    style = TextStyle(
                                        color = GlanceTheme.colors.onSurface,
                                        fontSize = 11.sp,
                                    ),
                                    maxLines = 2,
                                    modifier = GlanceModifier.padding(top = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PeriodicProgressStrip(
    title: String,
    done: Int,
    total: Int,
    percent: Int,
) {
    val progress = if (total == 0) 0f else (done.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    Column(modifier = GlanceModifier.fillMaxWidth()) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                ),
                modifier = GlanceModifier.defaultWeight(),
            )
            Text(
                text = "$done/$total ($percent%)",
                style = TextStyle(
                    color = GlanceTheme.colors.primary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
        Spacer(modifier = GlanceModifier.height(4.dp))
        LinearProgressIndicator(
            progress = progress,
            color = GlanceTheme.colors.primary,
            backgroundColor = GlanceTheme.colors.surfaceVariant,
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(6.dp)
                .cornerRadius(3.dp),
        )
    }
}

@Composable
private fun PeriodicCheckRow(
    task: String,
    checked: Boolean,
    periodKey: String,
) {
    Column(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
    ) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(GlanceTheme.colors.surfaceVariant)
                .cornerRadius(10.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CheckBox(
                checked = checked,
                onCheckedChange = actionRunCallback<TogglePeriodicWidgetAction>(
                    actionParametersOf(
                        WidgetActionKeys.KEY_PERIOD_KEY to periodKey,
                        WidgetActionKeys.KEY_TASK_TEXT to task,
                    )
                ),
                colors = CheckboxDefaults.colors(
                    checkedColor = GlanceTheme.colors.primary,
                    uncheckedColor = GlanceTheme.colors.onSurfaceVariant,
                ),
            )
            Text(
                text = task,
                style = TextStyle(
                    color = if (checked) GlanceTheme.colors.onSurfaceVariant else GlanceTheme.colors.onSurface,
                    fontSize = 12.sp,
                    fontWeight = if (checked) FontWeight.Normal else FontWeight.Medium,
                    textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None,
                ),
                maxLines = 2,
                modifier = GlanceModifier
                    .defaultWeight()
                    .padding(start = 6.dp)
                    .clickable(
                        actionRunCallback<TogglePeriodicWidgetAction>(
                            actionParametersOf(
                                WidgetActionKeys.KEY_PERIOD_KEY to periodKey,
                                WidgetActionKeys.KEY_TASK_TEXT to task,
                            )
                        )
                    ),
            )
        }
    }
}

class PeriodicWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PeriodicWidget()
}
