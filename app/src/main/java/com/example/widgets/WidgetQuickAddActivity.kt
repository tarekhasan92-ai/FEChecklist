package com.example.widgets

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChecklistRepository
import com.example.data.ROLES
import com.example.data.Role
import com.example.data.branches
import com.example.data.formatDateKey
import com.example.data.getBranchLabel
import com.example.data.roleMeta
import com.example.ui.theme.FirozaChecklistTheme
import com.example.ui.theme.LocalFirozaColors
import kotlinx.coroutines.launch
import java.time.LocalDate

private val QUICK_TIMES = listOf("সকাল", "দিনে", "বিকাল", "বন্ধের আগে", "রাতে")

class WidgetQuickAddActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val extraBranchId = intent.getStringExtra(WidgetActionKeys.KEY_BRANCH_ID.name)
        val extraRoleId = intent.getStringExtra(WidgetActionKeys.KEY_ROLE_ID.name)
        val extraTime = intent.getStringExtra(WidgetActionKeys.KEY_PRESET_TIME.name)
            ?.takeIf { QUICK_TIMES.contains(it) }
            ?: "দিনে"

        setContent {
            FirozaChecklistTheme {
                WidgetQuickAddOverlay(
                    initialBranchId = extraBranchId,
                    initialRoleId = extraRoleId,
                    initialTime = extraTime,
                    onClose = { finish() },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WidgetQuickAddOverlay(
    initialBranchId: String?,
    initialRoleId: String?,
    initialTime: String,
    onClose: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val repository = remember { ChecklistRepository.getInstance(context) }
    val colors = LocalFirozaColors.current
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }

    var selectedBranch by remember {
        mutableStateOf(
            branches.firstOrNull { it.id == initialBranchId } ?: branches.first()
        )
    }
    var selectedRole by remember {
        mutableStateOf(Role.fromId(initialRoleId))
    }
    var selectedTime by remember { mutableStateOf(initialTime) }
    var branchMenuExpanded by remember { mutableStateOf(false) }

    var inputText by remember { mutableStateOf("") }
    val stagedItems = remember { mutableStateListOf<Pair<String, String>>() }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val prefs = repository.preferencesDataStore.getPreferences()
        if (initialBranchId == null) {
            selectedBranch = branches.firstOrNull { it.id == prefs.lastBranchId } ?: branches.first()
        }
        if (initialRoleId == null) {
            selectedRole = Role.fromId(prefs.widgetRoleId)
        }
        runCatching { focusRequester.requestFocus() }
    }

    BackHandler(onBack = onClose)

    val parsedLines = remember(inputText) {
        inputText.lines()
            .map { it.trim().removePrefix("- ").removePrefix("• ").trim() }
            .filter { it.isNotEmpty() }
    }
    val totalPendingCount = stagedItems.size + parsedLines.size

    fun stageCurrentInput() {
        if (parsedLines.isEmpty()) return
        parsedLines.forEach { line ->
            stagedItems.add(selectedTime to line)
        }
        inputText = ""
    }

    fun saveAllAndFinish() {
        if (saving) return
        val combined = buildList {
            addAll(stagedItems)
            parsedLines.forEach { add(selectedTime to it) }
        }
        if (combined.isEmpty()) {
            Toast.makeText(context, "আগে অন্তত একটি কাজ লিখুন।", Toast.LENGTH_SHORT).show()
            return
        }
        saving = true
        scope.launch {
            val todayKey = formatDateKey(LocalDate.now())
            repository.preferencesDataStore.setLastBranchId(selectedBranch.id)
            repository.preferencesDataStore.setWidgetRoleId(selectedRole.id)
            repository.addCustomItemsBulk(
                dateKey = todayKey,
                branchId = selectedBranch.id,
                role = selectedRole,
                itemsToAdd = combined,
            )
            val count = combined.size
            Toast.makeText(
                context,
                if (count == 1) "১টি কাস্টম কাজ যোগ হয়েছে ✓" else "$count টি কাস্টম কাজ তালিকাভুক্ত হয়েছে ✓",
                Toast.LENGTH_SHORT,
            ).show()
            onClose()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .systemBarsPadding()
            .imePadding()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClose,
            )
            .padding(horizontal = 16.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            shadowElevation = 12.dp,
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.PlaylistAdd,
                            contentDescription = null,
                            tint = colors.tealPrimary,
                            modifier = Modifier.size(24.dp),
                        )
                        Column {
                            Text(
                                text = "কাস্টম কাজ ও তালিকা যোগ",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "অ্যাপ না খুলেই সরাসরি আজকের চেকলিস্টে যুক্ত হবে",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText,
                            )
                        }
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("quick_add_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "বন্ধ করুন",
                            tint = colors.mutedText,
                        )
                    }
                }

                // Branch selector
                Box {
                    OutlinedButton(
                        onClick = { branchMenuExpanded = true },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Storefront,
                            contentDescription = null,
                            tint = colors.tealPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = getBranchLabel(selectedBranch),
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = null,
                            tint = colors.mutedText,
                        )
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

                // Role chips
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "ভূমিকা",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.mutedText,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ROLES.forEach { r ->
                            val selected = r == selectedRole
                            FilterChip(
                                selected = selected,
                                onClick = { selectedRole = r },
                                label = {
                                    Text(
                                        text = roleMeta.getValue(r).title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colors.tealContainer,
                                    selectedLabelColor = colors.tealOnContainer,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // Time chips
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "কাজের সময়",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.mutedText,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        QUICK_TIMES.forEach { time ->
                            val selected = time == selectedTime
                            FilterChip(
                                selected = selected,
                                onClick = { selectedTime = time },
                                label = { Text(time) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colors.tealContainer,
                                    selectedLabelColor = colors.tealOnContainer,
                                ),
                            )
                        }
                    }
                }

                // Task or multi-line list input
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        label = { Text("নতুন কাজ বা কাজের তালিকা লিখুন") },
                        placeholder = {
                            Text("একটি কাজ লিখুন — অথবা প্রতি লাইনে একটি করে পুরো তালিকা লিখুন…")
                        },
                        minLines = 3,
                        maxLines = 6,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.tealPrimary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .testTag("widget_quick_add_input"),
                    )
                    Text(
                        text = "টিপস: প্রতিটি নতুন লাইনে আরেকটি কাজ লিখলে একসাথে পুরো তালিকা যুক্ত হবে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText,
                    )
                }

                // Queue another button (for adding mixed-time lists)
                if (parsedLines.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { stageCurrentInput() },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("তালিকায় রাখুন ও ভিন্ন সময়ে আরও লিখুন")
                    }
                }

                // Staged list preview
                if (stagedItems.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.subtleBackground)
                            .border(1.dp, colors.cardBorder, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "যোগের জন্য প্রস্তুত তালিকা (${stagedItems.size}টি)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.tealOnContainer,
                        )
                        stagedItems.forEachIndexed { idx, (time, task) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "[$time] $task",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = { stagedItems.removeAt(idx) },
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "তালিকা থেকে সরান",
                                        tint = colors.redText,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // Action buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onClose,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(0.4f)
                            .heightIn(min = 48.dp),
                    ) {
                        Text("বাতিল")
                    }
                    Button(
                        onClick = { saveAllAndFinish() },
                        enabled = !saving && totalPendingCount > 0,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.tealPrimary,
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(0.6f)
                            .heightIn(min = 48.dp)
                            .testTag("widget_quick_add_save_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (totalPendingCount > 1) {
                                "$totalPendingCount টি কাজ যোগ করুন"
                            } else {
                                "তালিকায় যোগ করুন"
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
