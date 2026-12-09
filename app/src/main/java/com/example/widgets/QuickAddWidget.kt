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

class QuickAddWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initial = FirozaWidgetStore.loadInitialSnapshot(context)
        val stateFlow = FirozaWidgetStore.observeWidgetSnapshot(context)
        provideContent {
            val state by stateFlow.collectAsState(initial = initial)
            GlanceTheme(colors = FirozaGlanceColorProviders) {
                QuickAddWidgetContent(state)
            }
        }
    }
}

@Composable
private fun QuickAddWidgetContent(state: WidgetSnapshot) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(GlanceTheme.colors.surface)
            .cornerRadius(20.dp)
            .padding(12.dp),
    ) {
        // Header row: Title + Branch switcher + Custom count badge
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = "কাস্টম কাজ ও তালিকা যোগ",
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
                        .padding(top = 2.dp)
                        .clickable(actionRunCallback<CycleBranchWidgetAction>()),
                )
            }

            Box(
                modifier = GlanceModifier
                    .background(GlanceTheme.colors.primaryContainer)
                    .cornerRadius(10.dp)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "নিজস্ব ${state.customItems.size}টি",
                    style = TextStyle(
                        color = GlanceTheme.colors.onPrimaryContainer,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        // Role selector strip
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            roleList().forEachIndexed { idx, r ->
                if (idx > 0) Spacer(modifier = GlanceModifier.width(6.dp))
                val selected = r == state.role
                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .background(
                            if (selected) GlanceTheme.colors.primary else GlanceTheme.colors.surfaceVariant
                        )
                        .cornerRadius(8.dp)
                        .padding(vertical = 5.dp, horizontal = 6.dp)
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
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        // Quick-add input trigger bar (opens translucent home-screen Quick-Add dialog)
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(GlanceTheme.colors.primaryContainer)
                .cornerRadius(12.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .clickable(
                    actionStartActivity<WidgetQuickAddActivity>(
                        actionParametersOf(
                            WidgetActionKeys.KEY_BRANCH_ID to state.branch.id,
                            WidgetActionKeys.KEY_ROLE_ID to state.role.id,
                            WidgetActionKeys.KEY_PRESET_TIME to "দিনে",
                        )
                    )
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "+ কাস্টম কাজ বা তালিকা লিখুন…",
                style = TextStyle(
                    color = GlanceTheme.colors.onPrimaryContainer,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight(),
            )
            Box(
                modifier = GlanceModifier
                    .background(GlanceTheme.colors.primary)
                    .cornerRadius(8.dp)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "যুক্ত করুন",
                    style = TextStyle(
                        color = GlanceTheme.colors.onPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        // Quick preset time chips (1 tap opens dialog with that time pre-selected)
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf("সকাল", "দিনে", "বিকাল", "রাতে").forEachIndexed { idx, preset ->
                if (idx > 0) Spacer(modifier = GlanceModifier.width(5.dp))
                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .background(GlanceTheme.colors.surfaceVariant)
                        .cornerRadius(8.dp)
                        .padding(vertical = 5.dp, horizontal = 4.dp)
                        .clickable(
                            actionStartActivity<WidgetQuickAddActivity>(
                                actionParametersOf(
                                    WidgetActionKeys.KEY_BRANCH_ID to state.branch.id,
                                    WidgetActionKeys.KEY_ROLE_ID to state.role.id,
                                    WidgetActionKeys.KEY_PRESET_TIME to preset,
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "+ $preset",
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        // Today's custom task list preview with direct checkboxes
        if (state.customItems.isEmpty()) {
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight()
                    .background(GlanceTheme.colors.surfaceVariant)
                    .cornerRadius(12.dp)
                    .padding(10.dp)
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
                    text = "আজ কোনো নিজস্ব কাজ যোগ করা হয়নি। উপরে ট্যাপ করে একটি কাজ বা পুরো তালিকা যুক্ত করুন।",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 11.sp,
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
                    items = state.customItems,
                    itemId = { it.item.id.hashCode().toLong() },
                ) { entry ->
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
                                        fontWeight = FontWeight.Medium,
                                        textDecoration = if (entry.isDone) TextDecoration.LineThrough else TextDecoration.None,
                                    ),
                                    maxLines = 2,
                                )
                                Text(
                                    text = entry.item.time,
                                    style = TextStyle(
                                        color = GlanceTheme.colors.primary,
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

class QuickAddWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickAddWidget()
}
