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
import androidx.glance.text.TextStyle
import com.example.data.formatTaka

class ClosingWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initial = FirozaWidgetStore.loadInitialSnapshot(context)
        val stateFlow = FirozaWidgetStore.observeWidgetSnapshot(context)
        provideContent {
            val state by stateFlow.collectAsState(initial = initial)
            GlanceTheme(colors = FirozaGlanceColorProviders) {
                ClosingWidgetContent(state)
            }
        }
    }
}

@Composable
private fun ClosingWidgetContent(state: WidgetSnapshot) {
    val closing = state.closing

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(GlanceTheme.colors.surface)
            .cornerRadius(20.dp)
            .padding(12.dp),
    ) {
        // Header: Title + Branch (tap to cycle) + Edit button
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = "দৈনিক ক্লোজিং হিসাব",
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
                    .background(GlanceTheme.colors.primary)
                    .cornerRadius(10.dp)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .clickable(
                        actionStartActivity<WidgetClosingEntryActivity>(
                            actionParametersOf(WidgetActionKeys.KEY_BRANCH_ID to state.branch.id)
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "হিসাব লিখুন",
                    style = TextStyle(
                        color = GlanceTheme.colors.onPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        // Auto-calculation summary card (tapping opens floating closing form)
        Column(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(GlanceTheme.colors.primaryContainer)
                .cornerRadius(12.dp)
                .padding(10.dp)
                .clickable(
                    actionStartActivity<WidgetClosingEntryActivity>(
                        actionParametersOf(WidgetActionKeys.KEY_BRANCH_ID to state.branch.id)
                    )
                ),
        ) {
            Row(modifier = GlanceModifier.fillMaxWidth()) {
                ClosingStatCell("মোট বিক্রি", formatTaka(closing.totalSale), GlanceModifier.defaultWeight())
                Spacer(modifier = GlanceModifier.width(6.dp))
                ClosingStatCell("মোট আদায়", formatTaka(closing.totalCollection), GlanceModifier.defaultWeight())
            }
            Spacer(modifier = GlanceModifier.height(5.dp))
            Row(modifier = GlanceModifier.fillMaxWidth()) {
                ClosingStatCell("মোট খরচ", formatTaka(closing.totalOut), GlanceModifier.defaultWeight())
                Spacer(modifier = GlanceModifier.width(6.dp))
                ClosingStatCell("প্রত্যাশিত ক্যাশ", formatTaka(closing.expectedCash), GlanceModifier.defaultWeight())
            }
            Spacer(modifier = GlanceModifier.height(6.dp))

            // Cash difference / balance status bar
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .background(
                        if (closing.hasDiff) GlanceTheme.colors.errorContainer else GlanceTheme.colors.surface
                    )
                    .cornerRadius(8.dp)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "ক্যাশ অমিল: ${formatTaka(closing.cashDifference)}",
                    style = TextStyle(
                        color = if (closing.hasDiff) GlanceTheme.colors.error else GlanceTheme.colors.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    modifier = GlanceModifier.defaultWeight(),
                    maxLines = 1,
                )
                val statusText = when {
                    closing.isBalanced -> "মিলেছে ✓"
                    closing.hasDiff -> "অমিল!"
                    else -> "হাতে ${formatTaka(closing.cashCounted)}"
                }
                Text(
                    text = statusText,
                    style = TextStyle(
                        color = if (closing.hasDiff) GlanceTheme.colors.error else GlanceTheme.colors.primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
            }

            if (closing.hasDiff && closing.diffReason.isNotEmpty()) {
                Text(
                    text = "কারণ: ${closing.diffReason}",
                    style = TextStyle(
                        color = GlanceTheme.colors.error,
                        fontSize = 10.sp,
                    ),
                    maxLines = 1,
                    modifier = GlanceModifier.padding(top = 4.dp),
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        // Sign-off header + reported flags count
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "দিনের সই (${closing.signedCount}/3)",
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                ),
                modifier = GlanceModifier.defaultWeight(),
            )
            if (state.periodic.reportedFlags.isNotEmpty()) {
                Box(
                    modifier = GlanceModifier
                        .background(GlanceTheme.colors.errorContainer)
                        .cornerRadius(8.dp)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "লাল সংকেত ${state.periodic.reportedFlags.size}টি",
                        style = TextStyle(
                            color = GlanceTheme.colors.error,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
        }

        Spacer(modifier = GlanceModifier.height(5.dp))

        // Scrollable 3-role sign-off checkboxes + optional note
        LazyColumn(
            modifier = GlanceModifier
                .fillMaxWidth()
                .defaultWeight(),
        ) {
            items(
                items = closing.roleSignoffs,
                itemId = { it.role.id.hashCode().toLong() },
            ) { signoff ->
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
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CheckBox(
                            checked = signoff.signed,
                            onCheckedChange = actionRunCallback<ToggleSignoffWidgetAction>(
                                actionParametersOf(
                                    WidgetActionKeys.KEY_DATE to state.dateKey,
                                    WidgetActionKeys.KEY_BRANCH_ID to state.branch.id,
                                    WidgetActionKeys.KEY_ROLE_ID to signoff.role.id,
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
                                    actionRunCallback<ToggleSignoffWidgetAction>(
                                        actionParametersOf(
                                            WidgetActionKeys.KEY_DATE to state.dateKey,
                                            WidgetActionKeys.KEY_BRANCH_ID to state.branch.id,
                                            WidgetActionKeys.KEY_ROLE_ID to signoff.role.id,
                                        )
                                    )
                                ),
                        ) {
                            val namePart = signoff.staffName.ifEmpty { "(নাম নেই)" }
                            Text(
                                text = "${signoff.title} • $namePart",
                                style = TextStyle(
                                    color = GlanceTheme.colors.onSurface,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                                maxLines = 1,
                            )
                            Text(
                                text = if (signoff.signed) "সই হয়েছে ✓" else "সই বাকি — ট্যাপ করুন",
                                style = TextStyle(
                                    color = if (signoff.signed) GlanceTheme.colors.primary else GlanceTheme.colors.onSurfaceVariant,
                                    fontSize = 10.sp,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            if (closing.closingNote.trim().isNotEmpty()) {
                item(itemId = 999L) {
                    Box(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .background(GlanceTheme.colors.surfaceVariant)
                            .cornerRadius(10.dp)
                            .padding(8.dp)
                            .clickable(
                                actionStartActivity<WidgetClosingEntryActivity>(
                                    actionParametersOf(WidgetActionKeys.KEY_BRANCH_ID to state.branch.id)
                                )
                            ),
                    ) {
                        Text(
                            text = "ব্যতিক্রম: ${closing.closingNote.trim()}",
                            style = TextStyle(
                                color = GlanceTheme.colors.onSurfaceVariant,
                                fontSize = 11.sp,
                            ),
                            maxLines = 2,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ClosingStatCell(
    label: String,
    value: String,
    modifier: GlanceModifier = GlanceModifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = TextStyle(
                color = GlanceTheme.colors.onPrimaryContainer,
                fontSize = 10.sp,
            ),
            maxLines = 1,
        )
        Text(
            text = value,
            style = TextStyle(
                color = GlanceTheme.colors.onPrimaryContainer,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
    }
}

class ClosingWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ClosingWidget()
}
