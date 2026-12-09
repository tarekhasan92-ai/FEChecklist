package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.IbmPlexMonoFontFamily
import com.example.ui.theme.LocalFirozaColors
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailyProgressTrackerCard(
    roleTitle: String,
    roleDone: Int,
    roleTotal: Int,
    allRolesDone: Int,
    allRolesTotal: Int,
    modifier: Modifier = Modifier,
) {
    val colors = LocalFirozaColors.current
    val rawProgress = if (roleTotal == 0) 0f else (roleDone.toFloat() / roleTotal.toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "daily_progress_arc",
    )
    val rolePct = (rawProgress * 100f).roundToInt()
    val overallPct = if (allRolesTotal == 0) 0 else ((allRolesDone.toFloat() / allRolesTotal.toFloat()) * 100f).roundToInt()
    val isComplete = roleTotal > 0 && roleDone >= roleTotal

    val containerBg by animateColorAsState(
        targetValue = if (isComplete) colors.emeraldContainer else colors.tealContainer,
        animationSpec = tween(250),
        label = "tracker_bg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isComplete) colors.emeraldBorder else colors.tealBorder,
        animationSpec = tween(250),
        label = "tracker_border",
    )
    val accentColor by animateColorAsState(
        targetValue = if (isComplete) colors.emeraldText else colors.tealPrimary,
        animationSpec = tween(250),
        label = "tracker_accent",
    )
    val trackColor = colors.subtleBackground

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(containerBg)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .padding(14.dp)
            .testTag("daily_progress_tracker"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Circular percentage ring
            Box(
                modifier = Modifier.size(64.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(64.dp)) {
                    val strokeWidth = 6.dp.toPx()
                    drawArc(
                        color = trackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = accentColor,
                        startAngle = -90f,
                        sweepAngle = 360f * animatedProgress,
                        useCenter = false,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    )
                }
                Text(
                    text = "$rolePct%",
                    fontFamily = IbmPlexMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = accentColor,
                    modifier = Modifier.testTag("daily_progress_percentage"),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "$roleTitle — দৈনিক অগ্রগতি",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "$roleDone/$roleTotal টি কাজ শেষ",
                        fontFamily = IbmPlexMonoFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val remaining = (roleTotal - roleDone).coerceAtLeast(0)
                    Text(
                        text = if (remaining == 0 && roleTotal > 0) "সব সম্পন্ন ✓" else "বাকি $remaining টি",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = if (remaining == 0 && roleTotal > 0) colors.emeraldText else colors.mutedText,
                    )
                }

                LinearProgressIndicator(
                    progress = { animatedProgress },
                    color = accentColor,
                    trackColor = trackColor,
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape),
                )
            }
        }

        // Branch-wide daily completion summary strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(colors.cardSurface.copy(alpha = 0.72f))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "শাখার মোট দৈনিক কাজ (৩ ভূমিকা)",
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedText,
            )
            Text(
                text = "$allRolesDone/$allRolesTotal ($overallPct%)",
                fontFamily = IbmPlexMonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
