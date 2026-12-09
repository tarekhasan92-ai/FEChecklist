package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.util.Base64
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.Branch
import com.example.data.ChecklistRepository
import com.example.data.Role
import com.example.data.StoreSnapshot
import com.example.ui.theme.LocalFirozaColors
import java.io.ByteArrayOutputStream
import kotlin.math.max

private data class StrokeSegment(
    val points: List<Offset>,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SignaturePadField(
    dateKey: String,
    branch: Branch,
    role: Role,
    snapshot: StoreSnapshot,
    repository: ChecklistRepository,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalFirozaColors.current
    val dayState = snapshot.getDay(dateKey, branch.id, role)
    val savedPng = dayState.signaturePng

    var drawingMode by remember(dateKey, branch.id, role) { mutableStateOf(false) }
    val completedStrokes = remember(dateKey, branch.id, role) { mutableStateListOf<StrokeSegment>() }
    var activePoints by remember(dateKey, branch.id, role) { mutableStateOf<List<Offset>>(emptyList()) }
    var strokeVersion by remember(dateKey, branch.id, role) { mutableIntStateOf(0) }
    var canvasSize by remember { mutableStateOf(IntSize(600, 320)) }

    LaunchedEffect(savedPng) {
        if (savedPng.isEmpty()) {
            completedStrokes.clear()
            activePoints = emptyList()
        }
    }

    val decodedBitmap = remember(savedPng) {
        if (savedPng.isBlank()) {
            null
        } else {
            try {
                val clean = savedPng.removePrefix("data:image/png;base64,")
                val bytes = Base64.decode(clean, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            } catch (_: Exception) {
                null
            }
        }
    }

    if (decodedBitmap != null && !drawingMode) {
        Column(modifier = modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = decodedBitmap,
                    contentDescription = "সংরক্ষিত সই",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp),
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TextButton(
                    onClick = {
                        completedStrokes.clear()
                        activePoints = emptyList()
                        drawingMode = true
                    },
                    modifier = Modifier.testTag("redraw_signature_${role.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = colors.tealPrimary,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("নতুন করে আঁকুন", color = colors.tealPrimary)
                }
                TextButton(
                    onClick = { repository.clearSignature(dateKey, branch.id, role) },
                    modifier = Modifier.testTag("delete_signature_${role.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("সই মুছুন", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        return
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp)),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { canvasSize = it }
                    .pointerInput(dateKey, branch.id, role) {
                        detectTapGestures { offset ->
                            completedStrokes.add(
                                StrokeSegment(listOf(offset, Offset(offset.x + 0.5f, offset.y + 0.5f)))
                            )
                            strokeVersion++
                        }
                    }
                    .pointerInput(dateKey, branch.id, role) {
                        detectDragGestures(
                            onDragStart = { start ->
                                activePoints = listOf(start)
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                activePoints = activePoints + change.position
                            },
                            onDragEnd = {
                                if (activePoints.isNotEmpty()) {
                                    completedStrokes.add(StrokeSegment(activePoints))
                                    activePoints = emptyList()
                                    strokeVersion++
                                }
                            },
                            onDragCancel = {
                                if (activePoints.isNotEmpty()) {
                                    completedStrokes.add(StrokeSegment(activePoints))
                                    activePoints = emptyList()
                                    strokeVersion++
                                }
                            },
                        )
                    }
                    .testTag("signature_canvas_${role.id}"),
            ) {
                val unused = strokeVersion
                if (unused >= 0) {
                    val strokeStyle = Stroke(
                        width = 6f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    )
                    for (seg in completedStrokes) {
                        if (seg.points.size >= 2) {
                            val path = Path().apply {
                                moveTo(seg.points.first().x, seg.points.first().y)
                                for (i in 1 until seg.points.size) {
                                    lineTo(seg.points[i].x, seg.points[i].y)
                                }
                            }
                            drawPath(path = path, color = Color.Black, style = strokeStyle)
                        }
                    }
                    if (activePoints.size >= 2) {
                        val path = Path().apply {
                            moveTo(activePoints.first().x, activePoints.first().y)
                            for (i in 1 until activePoints.size) {
                                lineTo(activePoints[i].x, activePoints[i].y)
                            }
                        }
                        drawPath(path = path, color = Color.Black, style = strokeStyle)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    val allStrokes = completedStrokes.toList()
                    if (allStrokes.isEmpty()) {
                        onToast("আগে সই আঁকুন।")
                        return@Button
                    }
                    val base64 = renderStrokesToBase64Png(
                        strokes = allStrokes,
                        srcW = max(canvasSize.width, 1),
                        srcH = max(canvasSize.height, 1),
                    )
                    val ok = repository.setSignature(dateKey, branch.id, role, base64)
                    if (!ok) {
                        onToast("সইটি বড় হয়েছে — ছোট করে আবার আঁকুন।")
                        return@Button
                    }
                    drawingMode = false
                    onToast("সই সংরক্ষণ হয়েছে।")
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.tealPrimary,
                    contentColor = Color.White,
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.testTag("save_signature_${role.id}"),
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("সই সংরক্ষণ")
            }

            OutlinedButton(
                onClick = {
                    completedStrokes.clear()
                    activePoints = emptyList()
                    strokeVersion++
                    drawingMode = false
                },
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.testTag("clear_signature_${role.id}"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.CleaningServices,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("মুছে আবার আঁকুন")
            }
        }
    }
}

private fun renderStrokesToBase64Png(
    strokes: List<StrokeSegment>,
    srcW: Int,
    srcH: Int,
): String {
    val targetW = 480
    val targetH = 240
    val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    canvas.drawColor(android.graphics.Color.WHITE)

    val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.BLACK
        style = AndroidPaint.Style.STROKE
        strokeWidth = 5.5f
        strokeCap = AndroidPaint.Cap.ROUND
        strokeJoin = AndroidPaint.Join.ROUND
    }

    val scaleX = targetW.toFloat() / srcW.toFloat()
    val scaleY = targetH.toFloat() / srcH.toFloat()

    for (seg in strokes) {
        if (seg.points.isEmpty()) continue
        val path = AndroidPath()
        val first = seg.points.first()
        path.moveTo(first.x * scaleX, first.y * scaleY)
        if (seg.points.size == 1) {
            path.lineTo(first.x * scaleX + 0.5f, first.y * scaleY + 0.5f)
        } else {
            for (i in 1 until seg.points.size) {
                val p = seg.points[i]
                path.lineTo(p.x * scaleX, p.y * scaleY)
            }
        }
        canvas.drawPath(path, paint)
    }

    val out = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
    return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
}
