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
import androidx.glance.action.actionStartActivity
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
import com.example.MainActivity
import com.example.data.roleMeta

class ChecklistWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initial = FirozaWidgetStore.loadInitialSnapshot(context)
        val stateFlow = FirozaWidgetStore.observeWidgetSnapshot(context)
        provideContent {
            val state by stateFlow.collectAsState(initial = initial)
            GlanceTheme(colors = FirozaGlanceColorProviders) {
                ChecklistWidgetContent(state)
            }
        }
    }
}

@Composable
private fun ChecklistWidgetContent(state: WidgetSnapshot) {
    val progress = if (state.totalCount == 0) 0f else (state.doneCount.toFloat() / state.totalCount.toFloat()).coerceIn(0f, 1f)
    val roleTitle = roleMeta.getValue(state.role).title

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(GlanceTheme.colors.surface)
            .cornerRadius(20.dp)
            .padding(12.dp),
    ) {
        // Header: Title + Branch (tap to cycle) + % badge + Quick Add (+)
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(actionStartActivity<MainActivity>()),
            ) {
                Text(
                    text = "কাজের চেকলিস্ট • $roleTitle",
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

            // Completion percentage pill
            Box(
                modifier = GlanceModifier
                    .background(GlanceTheme.colors.primaryContainer)
                    .cornerRadius(10.dp)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "${state.doneCount}/${state.totalCount} (${state.progressPercent}%)",
                    style = TextStyle(
                        color = GlanceTheme.colors.onPrimaryContainer,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
            }

            Spacer(modifier = GlanceModifier.width(6.dp))

            // Quick "+" button to add custom task right over the home screen
            Box(
                modifier = GlanceModifier
                    .background(GlanceTheme.colors.primary)
                    .cornerRadius(10.dp)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .clickable(
                        actionStartActivity<WidgetQuickAddActivity>(
                            actionParametersOf(
                                WidgetActionKeys.KEY_BRANCH_ID to state.branch.id,
                                WidgetActionKeys.KEY_ROLE_ID to state.role.id,
                                WidgetActionKeys.KEY_PRESET_TIME to "দিনে",
                            )
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "+",
                    style = TextStyle(
                        color = GlanceTheme.colors.onPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        // Linear progress bar
        LinearProgressIndicator(
            progress = progress,
            color = GlanceTheme.colors.primary,
            backgroundColor = GlanceTheme.colors.surfaceVariant,
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(6.dp)
                .cornerRadius(3.dp),
        )

        Spacer(modifier = GlanceModifier.height(8.dp))

        // Role + Filter tabs
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            roleList().forEachIndexed { idx, r ->
                if (idx > 0) Spacer(modifier = GlanceModifier.width(4.dp))
                val selected = r == state.role
                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .background(
                            if (selected) GlanceTheme.colors.primary else GlanceTheme.colors.surfaceVariant
                        )
                        .cornerRadius(8.dp)
                        .padding(vertical = 4.dp, horizontal = 4.dp)
                        .clickable(
                            actionRunCallback<SwitchRoleWidgetAction>(
                                actionParametersOf(WidgetActionKeys.KEY_ROLE_ID to r.id)
                            )
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = shortRoleLabel(r),
                        style = TextStyle(
                            color = if (selected) GlanceTheme.colors.onPrimary else GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        maxLines = 1,
                    )
                }
            }

            Spacer(modifier = GlanceModifier.width(8.dp))

            WidgetTaskFilter.entries.forEachIndexed { idx, f ->
                if (idx > 0) Spacer(modifier = GlanceModifier.width(4.dp))
                val selected = f == state.filter
                Box(
                    modifier = GlanceModifier
                        .background(
                            if (selected) GlanceTheme.colors.primaryContainer else GlanceTheme.colors.surfaceVariant
                        )
                        .cornerRadius(8.dp)
                        .padding(vertical = 4.dp, horizontal = 7.dp)
                        .clickable(
                            actionRunCallback<SetFilterWidgetAction>(
                                actionParametersOf(WidgetActionKeys.KEY_FILTER_ID to f.id)
                            )
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = f.label,
                        style = TextStyle(
                            color = if (selected) GlanceTheme.colors.onPrimaryContainer else GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        // Scrollable checkbox task list
        if (state.visibleItems.isEmpty()) {
            val emptyMessage = when (state.filter) {
                WidgetTaskFilter.PENDING -> "আজকের সব কাজ সম্পন্ন হয়েছে ✓"
                WidgetTaskFilter.CUSTOM -> "কোনো নিজস্ব কাজ নেই — উপরে '+' চাপুন।"
                WidgetTaskFilter.ALL -> "কোনো কাজ পাওয়া যায়নি।"
            }
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight()
                    .background(GlanceTheme.colors.surfaceVariant)
                    .cornerRadius(12.dp)
                    .padding(12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = emptyMessage,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
            }
        } else {
            LazyColumn(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight(),
            ) {
                items(
                    items = state.visibleItems,
                    itemId = { it.item.id.hashCode().toLong() },
                ) { entry ->
                    Column(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .padding(bottom = 5.dp),
                    ) {
                        Row(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .background(
                                    if (entry.isDone) {
                                        GlanceTheme.colors.surfaceVariant
                                    } else {
                                        GlanceTheme.colors.background
                                    }
                                )
                                .cornerRadius(10.dp)
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CheckBox(
                                checked = entry.isDone,
                                onCheckedChange = actionRunCallback<ToggleTaskWidgetAction>(
                                    actionParametersOf(
                                        WidgetActionKeys.KEY_DATE to state.dateKey,
                                        WidgetActionKeys.KEY_BRANCH_ID to state.branch.id,
                                        WidgetActionKeys.KEY_ROLE_ID to state.role.id,
                                        WidgetActionKeys.KEY_ITEM_ID to entry.item.id,
                                    )
                                ),
                                colors = CheckboxDefaults.colors(
                                    checkedColor = GlanceTheme.colors.primary,
                                    uncheckedColor = GlanceTheme.colors.onSurfaceVariant,
                                ),
                            )
                            Column(
                                modifier = GlanceModifier
                                    .defaultWeight()
                                    .padding(start = 6.dp)
                                    .clickable(
                                        actionRunCallback<ToggleTaskWidgetAction>(
                                            actionParametersOf(
                                                WidgetActionKeys.KEY_DATE to state.dateKey,
                                                WidgetActionKeys.KEY_BRANCH_ID to state.branch.id,
                                                WidgetActionKeys.KEY_ROLE_ID to state.role.id,
                                                WidgetActionKeys.KEY_ITEM_ID to entry.item.id,
                                            )
                                        )
                                    ),
                            ) {
                                Text(
                                    text = entry.item.task,
                                    style = TextStyle(
                                        color = if (entry.isDone) GlanceTheme.colors.onSurfaceVariant else GlanceTheme.colors.onSurface,
                                        fontSize = 12.sp,
                                        fontWeight = if (entry.isDone) FontWeight.Normal else FontWeight.Medium,
                                        textDecoration = if (entry.isDone) TextDecoration.LineThrough else TextDecoration.None,
                                    ),
                                    maxLines = 2,
                                )
                                Text(
                                    text = if (entry.isCustom) {
                                        "${entry.item.time} • নিজস্ব কাজ"
                                    } else {
                                        "${entry.item.time} • ${entry.item.proof}"
                                    },
                                    style = TextStyle(
                                        color = if (entry.isCustom) GlanceTheme.colors.primary else GlanceTheme.colors.onSurfaceVariant,
                                        fontSize = 10.sp,
                                    ),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

class ChecklistWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ChecklistWidget()
}
