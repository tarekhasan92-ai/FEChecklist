package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.example.data.Branch
import com.example.data.ChecklistRepository
import com.example.data.ClosingField
import com.example.data.ROLES
import com.example.data.Role
import com.example.data.StoreSnapshot
import com.example.data.cashDifference
import com.example.data.closingFields
import com.example.data.expectedCash
import com.example.data.formatTaka
import com.example.data.getBranchLabel
import com.example.data.parseAmount
import com.example.data.roleMeta
import com.example.data.totalCollection
import com.example.data.totalOut
import com.example.services.ReportPdfGenerator
import com.example.ui.components.SignaturePadField
import com.example.ui.theme.IbmPlexMonoFontFamily
import com.example.ui.theme.LocalFirozaColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ClosingScreen(
    dateKey: String,
    dateLabel: String,
    branch: Branch,
    snapshot: StoreSnapshot,
    repository: ChecklistRepository,
    headerContent: @Composable () -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = LocalFirozaColors.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val fieldsDraft = remember(dateKey, branch.id) { mutableStateMapOf<String, String>() }
    var noteDraft by remember(dateKey, branch.id) { mutableStateOf("") }
    val signoffNames = remember(dateKey, branch.id) { mutableStateMapOf<Role, String>() }

    var resetModalOpen by remember { mutableStateOf(false) }
    var pdfBusy by remember { mutableStateOf(false) }

    fun syncFromSnapshot(snap: StoreSnapshot) {
        val acc = snap.getDay(dateKey, branch.id, Role.ACCOUNTANT)
        closingFields.forEach { f ->
            fieldsDraft[f.id] = acc.closing[f.id].orEmpty()
        }
        noteDraft = acc.closingNote
        ROLES.forEach { r ->
            signoffNames[r] = snap.getDay(dateKey, branch.id, r).staffName
        }
    }

    LaunchedEffect(dateKey, branch.id, snapshot.loaded) {
        syncFromSnapshot(snapshot)
    }

    val accState = remember(dateKey, branch.id, snapshot) {
        snapshot.getDay(dateKey, branch.id, Role.ACCOUNTANT)
    }
    val counted = parseAmount(accState.closing["cash-counted"])
    val book = parseAmount(accState.closing["cash-book"])
    val difference = cashDifference(accState.closing)
    val totalSale = parseAmount(accState.closing["total-sale"])
    val collection = totalCollection(accState.closing)
    val out = totalOut(accState.closing)
    val opening = parseAmount(accState.closing["opening-cash"])
    val expected = expectedCash(accState.closing)
    val diffReason = (accState.closing["cash-diff-reason"] ?: "").trim()
    val flags = remember(dateKey, branch.id, snapshot) {
        snapshot.getReportedFlags(dateKey, branch.id)
    }

    val pdfCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri ->
        if (uri == null) {
            pdfBusy = false
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            try {
                val reportData = snapshot.dailyReportFor(dateKey, dateLabel, branch)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        ReportPdfGenerator.writeDailyReportPdf(context, reportData, stream)
                    } ?: error("ফাইল খোলা যায়নি।")
                }
                onToast("PDF তৈরি হয়েছে।")
            } catch (err: Exception) {
                onToast("PDF বানানো যায়নি: ${err.message ?: err}")
            } finally {
                pdfBusy = false
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "header", contentType = "header") {
            headerContent()
        }

        item(key = "closing_title", contentType = "title") {
            Column {
                Text(
                    text = "আজকের দিনের হিসাব এক পৃষ্ঠায়",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${getBranchLabel(branch)} • $dateLabel",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mutedText,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }

        // Auto-calculation summary card
        item(key = "closing_summary_card", contentType = "summary") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.tealContainer)
                    .border(1.dp, colors.tealBorder, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SummaryRow("মোট বিক্রি", formatTaka(totalSale))
                SummaryRow("মোট আদায় (নগদ + মোবাইল ব্যাংক + কিস্তি + পার্টনার)", formatTaka(collection))
                SummaryRow("মোট খরচ (খরচ + সাপ্লায়ার পেমেন্ট)", formatTaka(out))
                SummaryRow("ওপেনিং ক্যাশ", formatTaka(opening))
                SummaryRow("প্রত্যাশিত হাতে ক্যাশ", formatTaka(expected))
                SummaryRow("হাতে ক্যাশ (গুনে)", formatTaka(counted))
                SummaryRow("ক্যাশ বই অনুযায়ী", formatTaka(book))
                HorizontalDivider(
                    color = colors.tealBorder,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
                SummaryRow("ক্যাশ অমিল", formatTaka(difference), highlight = difference != 0.0)

                if ((counted > 0.0 || book > 0.0) && difference == 0.0) {
                    Text(
                        text = "হিসাব মিলেছে ✓",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.emeraldText,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }

                if (difference != 0.0) {
                    Column(
                        modifier = Modifier.padding(top = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "অমিল থাকলে কারণ লিখে মালিককে জানান — পরের দিনের জন্য ফেলে রাখবেন না।",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.redText,
                        )
                        if (diffReason.isNotEmpty()) {
                            Text(
                                text = "অমিলের কারণ: $diffReason",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.redText,
                            )
                        }
                    }
                }

                if (flags.isNotEmpty()) {
                    Text(
                        text = "আজ জানানো লাল সংকেত (${flags.size}টি): ${flags.joinToString(" ; ")}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.redText,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }

        // 14 closing fields
        item(key = "closing_fields", contentType = "fields") {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isWide = maxWidth >= 560.dp
                if (!isWide) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        closingFields.forEachIndexed { idx, field ->
                            ClosingInputField(
                                field = field,
                                value = fieldsDraft[field.id].orEmpty(),
                                imeAction = if (idx == closingFields.lastIndex) ImeAction.Done else ImeAction.Next,
                                onValueChange = { nextVal ->
                                    fieldsDraft[field.id] = nextVal
                                    repository.setClosingValue(dateKey, branch.id, Role.ACCOUNTANT, field.id, nextVal)
                                },
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        var idx = 0
                        while (idx < closingFields.size) {
                            val first = closingFields[idx]
                            if (first.isText) {
                                ClosingInputField(
                                    field = first,
                                    value = fieldsDraft[first.id].orEmpty(),
                                    imeAction = ImeAction.Next,
                                    onValueChange = { nextVal ->
                                        fieldsDraft[first.id] = nextVal
                                        repository.setClosingValue(dateKey, branch.id, Role.ACCOUNTANT, first.id, nextVal)
                                    },
                                )
                                idx += 1
                            } else {
                                val second = closingFields.getOrNull(idx + 1)?.takeUnless { it.isText }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    ClosingInputField(
                                        field = first,
                                        value = fieldsDraft[first.id].orEmpty(),
                                        imeAction = ImeAction.Next,
                                        onValueChange = { nextVal ->
                                            fieldsDraft[first.id] = nextVal
                                            repository.setClosingValue(dateKey, branch.id, Role.ACCOUNTANT, first.id, nextVal)
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (second != null) {
                                        ClosingInputField(
                                            field = second,
                                            value = fieldsDraft[second.id].orEmpty(),
                                            imeAction = if (idx + 1 == closingFields.lastIndex) ImeAction.Done else ImeAction.Next,
                                            onValueChange = { nextVal ->
                                                fieldsDraft[second.id] = nextVal
                                                repository.setClosingValue(dateKey, branch.id, Role.ACCOUNTANT, second.id, nextVal)
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                        idx += 2
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                        idx += 1
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Closing note
        item(key = "closing_note", contentType = "note") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "আজকের ব্যতিক্রম ও আগামীকালের কাজ",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.mutedText,
                )
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { nextVal ->
                        noteDraft = nextVal
                        repository.setClosingNote(dateKey, branch.id, Role.ACCOUNTANT, nextVal)
                    },
                    placeholder = { Text("যেমন: অমিলের কারণ, বড় বকেয়া, আগামীকালের পেমেন্ট…", color = colors.mutedText) },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.tealPrimary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedContainerColor = colors.cardSurface,
                        unfocusedContainerColor = colors.cardSurface,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("closing_note_input"),
                )
            }
        }

        // Action buttons
        item(key = "closing_actions", contentType = "actions") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { resetModalOpen = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("reset_closing_button"),
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ফরম মুছুন", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    Button(
                        onClick = {
                            val lines = buildList {
                                add("ফিরোজা এন্টারপ্রাইজ — দৈনিক ক্লোজিং")
                                add("${getBranchLabel(branch)} • $dateLabel")
                                for (field in closingFields) {
                                    val raw = (accState.closing[field.id] ?: "").trim()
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
                                if (accState.closingNote.trim().isNotEmpty()) {
                                    add("ব্যতিক্রম/আগামীকাল: ${accState.closingNote.trim()}")
                                }
                                if (flags.isNotEmpty()) {
                                    add("আজ জানানো লাল সংকেত:")
                                    flags.forEach { add("- $it") }
                                }
                                add("সই:")
                                ROLES.forEach { r ->
                                    val rs = snapshot.getDay(dateKey, branch.id, r)
                                    val name = rs.staffName.trim().ifEmpty { "(নাম নেই)" }
                                    val mark = if (rs.signed) "✓ $dateLabel" else "(সই হয়নি)"
                                    add("- ${roleMeta.getValue(r).title}: $name $mark")
                                }
                            }
                            val ok = copyTextToClipboard(context, "Closing Summary", lines.joinToString("\n"))
                            onToast(if (ok) "ক্লোজিং সারসংক্ষেপ কপি হয়েছে।" else "কপি করা যায়নি।")
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.tealPrimary,
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("copy_closing_summary_button"),
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("সারসংক্ষেপ কপি", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            if (!pdfBusy) {
                                pdfBusy = true
                                pdfCreateLauncher.launch("firoza-closing-$dateKey-${branch.id}.pdf")
                            }
                        },
                        enabled = !pdfBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.tealPrimary,
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("download_closing_pdf_button"),
                    ) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (pdfBusy) "তৈরি হচ্ছে…" else "PDF ডাউনলোড",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            if (!pdfBusy) {
                                pdfBusy = true
                                scope.launch {
                                    try {
                                        val reportData = snapshot.dailyReportFor(dateKey, dateLabel, branch)
                                        val shareIntent = withContext(Dispatchers.IO) {
                                            ReportPdfGenerator.writePdfToCacheAndCreateShareIntent(
                                                context = context,
                                                data = reportData,
                                                fileName = "firoza-closing-$dateKey-${branch.id}.pdf",
                                            )
                                        }
                                        context.startActivity(shareIntent)
                                    } catch (err: Exception) {
                                        onToast("PDF শেয়ার করা যায়নি: ${err.message ?: err}")
                                    } finally {
                                        pdfBusy = false
                                    }
                                }
                            }
                        },
                        enabled = !pdfBusy,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("share_closing_pdf_button"),
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("PDF শেয়ার", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        item(key = "sign_header", contentType = "title") {
            Text(
                text = "সই",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        items(
            items = ROLES,
            key = { "sign_${it.id}" },
            contentType = { "signature_card" },
        ) { r ->
            val roleState = remember(dateKey, branch.id, r, snapshot) {
                snapshot.getDay(dateKey, branch.id, r)
            }
            LaunchedEffect(roleState.staffName, dateKey, branch.id, r) {
                if (signoffNames[r] != roleState.staffName) {
                    signoffNames[r] = roleState.staffName
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.cardSurface)
                    .border(1.dp, colors.cardBorder, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = roleMeta.getValue(r).title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "নাম",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.mutedText,
                    )
                    OutlinedTextField(
                        value = signoffNames[r].orEmpty(),
                        onValueChange = { valStr ->
                            signoffNames[r] = valStr
                            repository.setStaffName(dateKey, branch.id, r, valStr)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.tealPrimary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("signoff_name_${r.id}"),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            repository.setSigned(dateKey, branch.id, r, !roleState.signed)
                        }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = roleState.signed,
                        onCheckedChange = { checked ->
                            repository.setSigned(dateKey, branch.id, r, checked)
                        },
                        colors = CheckboxDefaults.colors(
                            checkedColor = colors.tealPrimary,
                            checkmarkColor = Color.White,
                        ),
                    )
                    Text(
                        text = if (roleState.signed) "সই হয়েছে — $dateLabel" else "সই করলাম",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Text(
                    text = "সই আঁকুন (আঙুল দিয়ে):",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.mutedText,
                )
                SignaturePadField(
                    dateKey = dateKey,
                    branch = branch,
                    role = r,
                    snapshot = snapshot,
                    repository = repository,
                    onToast = onToast,
                )
            }
        }
    }

    if (resetModalOpen) {
        AlertDialog(
            onDismissRequest = { resetModalOpen = false },
            title = { Text("ফরম মুছবেন?") },
            text = {
                Text("এই তারিখ ও শাখার ক্লোজিং ফরমের সব ঘর মুছে যাবে। চেকলিস্টের টিকগুলো থাকবে।")
            },
            dismissButton = {
                TextButton(onClick = { resetModalOpen = false }) {
                    Text("বাতিল")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        repository.resetClosing(dateKey, branch.id, Role.ACCOUNTANT)
                        closingFields.forEach { fieldsDraft[it.id] = "" }
                        noteDraft = ""
                        resetModalOpen = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.redText),
                    modifier = Modifier.testTag("confirm_reset_closing_button"),
                ) {
                    Text("মুছে ফেলুন", color = Color.White)
                }
            },
        )
    }
}

@Composable
private fun ClosingInputField(
    field: ClosingField,
    value: String,
    imeAction: ImeAction,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalFirozaColors.current
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = field.label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = if (field.isText) KeyboardType.Text else KeyboardType.Decimal,
                imeAction = imeAction,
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
                focusedContainerColor = colors.cardSurface,
                unfocusedContainerColor = colors.cardSurface,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("closing_field_${field.id}"),
        )
    }
}

@Composable
private fun SummaryRow(
    label: String,
    value: String,
    highlight: Boolean = false,
) {
    val colors = LocalFirozaColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
        )
        Text(
            text = value,
            fontFamily = IbmPlexMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            color = if (highlight) colors.redText else MaterialTheme.colorScheme.onSurface,
        )
    }
}
