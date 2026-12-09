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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Storefront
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ChecklistRepository
import com.example.data.ROLES
import com.example.data.Role
import com.example.data.branches
import com.example.data.cashDifference
import com.example.data.closingFields
import com.example.data.expectedCash
import com.example.data.formatDateKey
import com.example.data.formatDateLabel
import com.example.data.formatTaka
import com.example.data.getBranchLabel
import com.example.data.parseAmount
import com.example.data.roleMeta
import com.example.data.totalCollection
import com.example.data.totalOut
import com.example.services.ReportPdfGenerator
import com.example.ui.screens.copyTextToClipboard
import com.example.ui.theme.FirozaChecklistTheme
import com.example.ui.theme.IbmPlexMonoFontFamily
import com.example.ui.theme.LocalFirozaColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

class WidgetClosingEntryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val extraBranchId = intent.getStringExtra(WidgetActionKeys.KEY_BRANCH_ID.name)
        setContent {
            FirozaChecklistTheme {
                WidgetClosingEntryOverlay(
                    initialBranchId = extraBranchId,
                    onClose = { finish() },
                )
            }
        }
    }
}

@Composable
private fun WidgetClosingEntryOverlay(
    initialBranchId: String?,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val repository = remember { ChecklistRepository.getInstance(context) }
    val snapshot by repository.snapshot.collectAsStateWithLifecycle()
    val colors = LocalFirozaColors.current
    val scope = rememberCoroutineScope()

    val today = remember { LocalDate.now() }
    val dateKey = remember(today) { formatDateKey(today) }
    val dateLabel = remember(today) { formatDateLabel(today) }

    var selectedBranch by remember {
        mutableStateOf(branches.firstOrNull { it.id == initialBranchId } ?: branches.first())
    }
    var branchMenuExpanded by remember { mutableStateOf(false) }
    var activeSection by remember { mutableIntStateOf(0) } // 0 = হিসাব ঘর, 1 = সই ও নোট

    val fieldsDraft = remember { mutableStateMapOf<String, String>() }
    var noteDraft by remember { mutableStateOf("") }
    val staffNames = remember { mutableStateMapOf<Role, String>() }
    val signedDraft = remember { mutableStateMapOf<Role, Boolean>() }

    var saving by remember { mutableStateOf(false) }
    var pdfBusy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (initialBranchId == null) {
            val prefs = repository.preferencesDataStore.getPreferences()
            selectedBranch = branches.firstOrNull { it.id == prefs.lastBranchId } ?: branches.first()
        }
    }

    LaunchedEffect(selectedBranch.id, snapshot.loaded) {
        val acc = snapshot.getDay(dateKey, selectedBranch.id, Role.ACCOUNTANT)
        closingFields.forEach { f ->
            fieldsDraft[f.id] = acc.closing[f.id].orEmpty()
        }
        noteDraft = acc.closingNote
        ROLES.forEach { r ->
            val rs = snapshot.getDay(dateKey, selectedBranch.id, r)
            staffNames[r] = rs.staffName
            signedDraft[r] = rs.signed
        }
    }

    BackHandler(onBack = onClose)

    val draftMap = fieldsDraft.toMap()
    val totalSale = parseAmount(draftMap["total-sale"])
    val collection = totalCollection(draftMap)
    val out = totalOut(draftMap)
    val expected = expectedCash(draftMap)
    val counted = parseAmount(draftMap["cash-counted"])
    val book = parseAmount(draftMap["cash-book"])
    val difference = cashDifference(draftMap)
    val diffReason = (draftMap["cash-diff-reason"] ?: "").trim()
    val flags = snapshot.getReportedFlags(dateKey, selectedBranch.id)

    fun saveAndFinish() {
        if (saving) return
        saving = true
        scope.launch {
            repository.preferencesDataStore.setLastBranchId(selectedBranch.id)
            repository.saveClosingBatch(
                dateKey = dateKey,
                branchId = selectedBranch.id,
                closingValues = fieldsDraft.toMap(),
                closingNote = noteDraft,
                staffNames = staffNames.toMap(),
                signedMap = signedDraft.toMap(),
            )
            Toast.makeText(context, "ক্লোজিং হিসাব সংরক্ষিত হয়েছে ✓", Toast.LENGTH_SHORT).show()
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
            .padding(horizontal = 14.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            shadowElevation = 12.dp,
            modifier = Modifier
                .widthIn(max = 560.dp)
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
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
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
                            imageVector = Icons.AutoMirrored.Outlined.ReceiptLong,
                            contentDescription = null,
                            tint = colors.tealPrimary,
                            modifier = Modifier.size(22.dp),
                        )
                        Column {
                            Text(
                                text = "দৈনিক ক্লোজিং হিসাব",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "$dateLabel • অ্যাপ না খুলেই সংরক্ষণ",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText,
                            )
                        }
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("widget_closing_close_btn"),
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "বন্ধ করুন", tint = colors.mutedText)
                    }
                }

                // Branch selector
                Box {
                    OutlinedButton(
                        onClick = { branchMenuExpanded = true },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 42.dp),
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
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = colors.mutedText)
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

                // Live auto-calculation card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.tealContainer)
                        .border(1.dp, colors.tealBorder, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    ClosingMetricRow("বিক্রি: ${formatTaka(totalSale)}", "আদায়: ${formatTaka(collection)}")
                    ClosingMetricRow("খরচ: ${formatTaka(out)}", "প্রত্যাশিত: ${formatTaka(expected)}")
                    HorizontalDivider(color = colors.tealBorder, modifier = Modifier.padding(vertical = 2.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "ক্যাশ অমিল: ${formatTaka(difference)}",
                            fontFamily = IbmPlexMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = if (difference != 0.0) colors.redText else MaterialTheme.colorScheme.onSurface,
                        )
                        if ((counted > 0.0 || book > 0.0) && difference == 0.0) {
                            Text(
                                text = "হিসাব মিলেছে ✓",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.emeraldText,
                            )
                        } else if (difference != 0.0) {
                            Text(
                                text = "কারণ লিখুন",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.redText,
                            )
                        }
                    }
                }

                // Section tabs: Fields vs Sign-off & Note
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = activeSection == 0,
                        onClick = { activeSection = 0 },
                        label = { Text("হিসাবের ঘর (${closingFields.size}টি)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.tealContainer,
                            selectedLabelColor = colors.tealOnContainer,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    FilterChip(
                        selected = activeSection == 1,
                        onClick = { activeSection = 1 },
                        label = { Text("নোট ও ৩ জনের সই") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.tealContainer,
                            selectedLabelColor = colors.tealOnContainer,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                }

                // Scrollable body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (activeSection == 0) {
                        closingFields.forEachIndexed { idx, field ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = field.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                OutlinedTextField(
                                    value = fieldsDraft[field.id].orEmpty(),
                                    onValueChange = { fieldsDraft[field.id] = it },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = if (field.isText) KeyboardType.Text else KeyboardType.Decimal,
                                        imeAction = if (idx == closingFields.lastIndex) ImeAction.Done else ImeAction.Next,
                                    ),
                                    prefix = if (field.isMoney) {
                                        { Text("৳ ", color = colors.mutedText, fontFamily = IbmPlexMonoFontFamily) }
                                    } else {
                                        null
                                    },
                                    suffix = if (!field.isMoney && !field.isText) {
                                        { Text("টি", color = colors.mutedText, style = MaterialTheme.typography.labelMedium) }
                                    } else {
                                        null
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = colors.tealPrimary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "আজকের ব্যতিক্রম ও আগামীকালের কাজ",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.mutedText,
                            )
                            OutlinedTextField(
                                value = noteDraft,
                                onValueChange = { noteDraft = it },
                                placeholder = { Text("অমিলের কারণ, বড় বকেয়া বা আগামীকালের পেমেন্ট…") },
                                minLines = 2,
                                maxLines = 4,
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = colors.tealPrimary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        ROLES.forEach { r ->
                            val title = roleMeta.getValue(r).title
                            val checked = signedDraft[r] == true
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.subtleBackground)
                                    .border(1.dp, colors.cardBorder, RoundedCornerShape(10.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                OutlinedTextField(
                                    value = staffNames[r].orEmpty(),
                                    onValueChange = { staffNames[r] = it },
                                    label = { Text("$title — নাম") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { signedDraft[r] = !checked },
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { signedDraft[r] = it },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = colors.tealPrimary,
                                            checkmarkColor = Color.White,
                                        ),
                                    )
                                    Text(
                                        text = if (checked) "সই হয়েছে — $dateLabel ✓" else "সই করলাম",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom action row: Copy, PDF Share, Save
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            val lines = buildList {
                                add("ফিরোজা এন্টারপ্রাইজ — দৈনিক ক্লোজিং")
                                add("${getBranchLabel(selectedBranch)} • $dateLabel")
                                for (field in closingFields) {
                                    val raw = (draftMap[field.id] ?: "").trim()
                                    if (raw.isEmpty()) continue
                                    val shown = if (field.isMoney) formatTaka(parseAmount(raw)) else raw
                                    add("${field.label}: $shown")
                                }
                                add("মোট আদায়: ${formatTaka(collection)}")
                                add("মোট খরচ: ${formatTaka(out)}")
                                add("প্রত্যাশিত হাতে ক্যাশ: ${formatTaka(expected)}")
                                add("ক্যাশ অমিল: ${formatTaka(difference)}")
                                if (difference != 0.0 && diffReason.isNotEmpty()) {
                                    add("অমিলের কারণ: $diffReason")
                                }
                                if (noteDraft.trim().isNotEmpty()) {
                                    add("ব্যতিক্রম/আগামীকাল: ${noteDraft.trim()}")
                                }
                                if (flags.isNotEmpty()) {
                                    add("আজ জানানো লাল সংকেত (${flags.size}টি):")
                                    flags.forEach { add("- $it") }
                                }
                            }
                            val ok = copyTextToClipboard(context, "Closing Summary", lines.joinToString("\n"))
                            Toast.makeText(
                                context,
                                if (ok) "ক্লোজিং সারসংক্ষেপ কপি হয়েছে।" else "কপি করা যায়নি।",
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = "সারসংক্ষেপ কপি", modifier = Modifier.size(18.dp))
                    }

                    OutlinedButton(
                        onClick = {
                            if (!pdfBusy) {
                                pdfBusy = true
                                scope.launch {
                                    try {
                                        repository.saveClosingBatch(
                                            dateKey = dateKey,
                                            branchId = selectedBranch.id,
                                            closingValues = fieldsDraft.toMap(),
                                            closingNote = noteDraft,
                                            staffNames = staffNames.toMap(),
                                            signedMap = signedDraft.toMap(),
                                        )
                                        val reportData = repository.snapshot.value.dailyReportFor(
                                            dateKey = dateKey,
                                            dateLabel = dateLabel,
                                            branch = selectedBranch,
                                        )
                                        val intent = withContext(Dispatchers.IO) {
                                            ReportPdfGenerator.writePdfToCacheAndCreateShareIntent(
                                                context = context,
                                                data = reportData,
                                                fileName = "firoza-closing-$dateKey-${selectedBranch.id}.pdf",
                                            )
                                        }
                                        context.startActivity(intent)
                                    } catch (err: Exception) {
                                        Toast.makeText(
                                            context,
                                            "PDF শেয়ার করা যায়নি: ${err.message ?: err}",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    } finally {
                                        pdfBusy = false
                                    }
                                }
                            }
                        },
                        enabled = !pdfBusy,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("PDF", maxLines = 1)
                    }

                    Button(
                        onClick = { saveAndFinish() },
                        enabled = !saving,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.tealPrimary,
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("widget_closing_save_btn"),
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("সংরক্ষণ করুন", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun ClosingMetricRow(left: String, right: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = left,
            fontFamily = IbmPlexMonoFontFamily,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = right,
            fontFamily = IbmPlexMonoFontFamily,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
