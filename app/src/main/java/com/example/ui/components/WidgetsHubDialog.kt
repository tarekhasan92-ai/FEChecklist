package com.example.ui.components

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.LocalFirozaColors
import com.example.widgets.ChecklistWidgetReceiver
import com.example.widgets.ClosingWidgetReceiver
import com.example.widgets.FirozaWidgetStore
import com.example.widgets.PeriodicWidgetReceiver
import com.example.widgets.QuickAddWidgetReceiver
import com.example.widgets.WidgetActionKeys
import com.example.widgets.WidgetClosingEntryActivity
import com.example.widgets.WidgetQuickAddActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class WidgetCatalogEntry(
    val id: String,
    val titleRes: Int,
    val descriptionRes: Int,
    val icon: ImageVector,
    val receiverClass: Class<*>,
    val openLabel: String,
    val onOpenPreview: (Context) -> Unit,
)

@Composable
fun WidgetsHubDialog(
    branchId: String,
    roleId: String,
    onDismiss: () -> Unit,
    onNavigateChecklist: () -> Unit,
    onNavigatePeriodic: () -> Unit,
    onFeedback: (String) -> Unit,
) {
    val context = LocalContext.current
    val colors = LocalFirozaColors.current
    val scope = rememberCoroutineScope()
    val appWidgetManager = remember(context) { AppWidgetManager.getInstance(context) }

    var refreshTick by remember { mutableIntStateOf(0) }
    var isRefreshing by remember { mutableStateOf(false) }

    val catalog = remember(branchId, roleId) {
        listOf(
            WidgetCatalogEntry(
                id = "quick_add",
                titleRes = R.string.widget_quick_add_label,
                descriptionRes = R.string.widget_quick_add_description,
                icon = Icons.AutoMirrored.Outlined.PlaylistAdd,
                receiverClass = QuickAddWidgetReceiver::class.java,
                openLabel = "কাজ যোগ খুলুন",
                onOpenPreview = { ctx ->
                    val intent = Intent(ctx, WidgetQuickAddActivity::class.java).apply {
                        putExtra(WidgetActionKeys.KEY_BRANCH_ID.name, branchId)
                        putExtra(WidgetActionKeys.KEY_ROLE_ID.name, roleId)
                    }
                    ctx.startActivity(intent)
                },
            ),
            WidgetCatalogEntry(
                id = "checklist",
                titleRes = R.string.widget_checklist_label,
                descriptionRes = R.string.widget_checklist_description,
                icon = Icons.Outlined.CheckBox,
                receiverClass = ChecklistWidgetReceiver::class.java,
                openLabel = "ট্যাব খুলুন",
                onOpenPreview = {
                    onDismiss()
                    onNavigateChecklist()
                },
            ),
            WidgetCatalogEntry(
                id = "closing",
                titleRes = R.string.widget_closing_label,
                descriptionRes = R.string.widget_closing_description,
                icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                receiverClass = ClosingWidgetReceiver::class.java,
                openLabel = "হিসাব লিখুন",
                onOpenPreview = { ctx ->
                    val intent = Intent(ctx, WidgetClosingEntryActivity::class.java).apply {
                        putExtra(WidgetActionKeys.KEY_BRANCH_ID.name, branchId)
                    }
                    ctx.startActivity(intent)
                },
            ),
            WidgetCatalogEntry(
                id = "periodic",
                titleRes = R.string.widget_periodic_label,
                descriptionRes = R.string.widget_periodic_description,
                icon = Icons.Outlined.DateRange,
                receiverClass = PeriodicWidgetReceiver::class.java,
                openLabel = "সাপ্তাহিক দেখুন",
                onOpenPreview = {
                    onDismiss()
                    onNavigatePeriodic()
                },
            ),
        )
    }

    val activeCounts = remember(refreshTick) {
        catalog.associate { entry ->
            val ids = runCatching {
                appWidgetManager.getAppWidgetIds(ComponentName(context, entry.receiverClass))
            }.getOrDefault(IntArray(0))
            entry.id to ids.size
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 560.dp),
            shape = RoundedCornerShape(22.dp),
            color = colors.cardSurface,
            tonalElevation = 4.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.tealContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Widgets,
                            contentDescription = null,
                            tint = colors.tealPrimary,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.widgets_hub_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${activeCounts.values.sum()}টি উইজেট হোম স্ক্রিনে সক্রিয়",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.tealPrimary,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_widgets_hub_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = colors.mutedText,
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.widgets_hub_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText,
                    modifier = Modifier.padding(top = 6.dp, bottom = 12.dp),
                )

                HorizontalDivider(color = colors.cardBorder)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 430.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    catalog.forEach { entry ->
                        val activeCount = activeCounts[entry.id] ?: 0
                        WidgetCatalogCard(
                            entry = entry,
                            activeCount = activeCount,
                            onPinClick = {
                                val provider = ComponentName(context, entry.receiverClass)
                                val supported = runCatching {
                                    appWidgetManager.isRequestPinAppWidgetSupported
                                }.getOrDefault(false)
                                val requested = if (supported) {
                                    runCatching {
                                        appWidgetManager.requestPinAppWidget(provider, null, null)
                                    }.getOrDefault(false)
                                } else {
                                    false
                                }
                                if (requested) {
                                    onFeedback("হোম স্ক্রিনে উইজেট পিন ডায়ালগ খোলা হয়েছে")
                                    scope.launch {
                                        delay(800)
                                        FirozaWidgetStore.updateAllWidgets(context)
                                        refreshTick++
                                    }
                                } else {
                                    onFeedback("হোম স্ক্রিনে দীর্ঘক্ষণ চেপে ধরে Widgets থেকে '${context.getString(entry.titleRes)}' যোগ করুন")
                                }
                            },
                            onOpenClick = { entry.onOpenPreview(context) },
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.tealContainer.copy(alpha = 0.55f))
                            .padding(12.dp),
                    ) {
                        Text(
                            text = "টিপস: সরাসরি পিন কাজ না করলে ফোনের হোম স্ক্রিনে দীর্ঘক্ষণ চেপে ধরে Widgets → 'ফিরোজা দৈনিক চেকলিস্ট' থেকে ৪টি উইজেটের যেকোনোটি টেনে আনুন।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                HorizontalDivider(color = colors.cardBorder)
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        enabled = !isRefreshing,
                        onClick = {
                            scope.launch {
                                isRefreshing = true
                                FirozaWidgetStore.updateAllWidgets(context)
                                refreshTick++
                                isRefreshing = false
                                onFeedback("সব হোম স্ক্রিন উইজেট রিফ্রেশ করা হয়েছে")
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("refresh_all_widgets_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = null,
                            tint = colors.tealPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.widget_refresh_all),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.action_close))
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetCatalogCard(
    entry: WidgetCatalogEntry,
    activeCount: Int,
    onPinClick: () -> Unit,
    onOpenClick: () -> Unit,
) {
    val colors = LocalFirozaColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, colors.cardBorder, RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.tealContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = entry.icon,
                    contentDescription = null,
                    tint = colors.tealPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(entry.titleRes),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (activeCount > 0) "হোম স্ক্রিনে সক্রিয়: ${activeCount}টি" else "হোম স্ক্রিনে যোগ করতে পিন করুন",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (activeCount > 0) colors.tealPrimary else colors.mutedText,
                )
            }
        }

        Text(
            text = stringResource(entry.descriptionRes),
            style = MaterialTheme.typography.bodySmall,
            color = colors.mutedText,
            modifier = Modifier.padding(top = 8.dp, bottom = 10.dp),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onPinClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.tealPrimary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("pin_widget_${entry.id}"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.PushPin,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.widget_pin_button),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            OutlinedButton(
                onClick = onOpenClick,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("open_widget_${entry.id}"),
            ) {
                Text(
                    text = entry.openLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
