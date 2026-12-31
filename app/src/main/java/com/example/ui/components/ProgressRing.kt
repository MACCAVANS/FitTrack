package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Flat circular progress ring capped at 100%, while always showing the actual active minutes
 * total even when above the daily goal.
 */
@Composable
fun ActivityProgressRing(
    activeMinutes: Int,
    goalMinutes: Int,
    modifier: Modifier = Modifier,
    ringSize: Dp = 224.dp,
    strokeWidth: Dp = 20.dp,
) {
    val cappedProgress = if (goalMinutes <= 0) {
        0f
    } else {
        (activeMinutes.toFloat() / goalMinutes.toFloat()).coerceIn(0f, 1f)
    }
    val animatedSweep by animateFloatAsState(
        targetValue = cappedProgress * 360f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "active_ring_sweep",
    )

    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val activeColor = MaterialTheme.colorScheme.primaryContainer // Vibrant flat lime
    val goalReached = activeMinutes >= goalMinutes && goalMinutes > 0
    val percent = if (goalMinutes <= 0) 0 else (activeMinutes * 100) / goalMinutes

    val accessibilitySummary = if (goalReached && activeMinutes > goalMinutes) {
        val extra = activeMinutes - goalMinutes
        "$activeMinutes active minutes logged. Goal of $goalMinutes minutes exceeded by $extra minutes. Ring capped at 100 percent."
    } else if (goalReached) {
        "$activeMinutes active minutes logged. Daily goal of $goalMinutes minutes reached."
    } else {
        "$activeMinutes of $goalMinutes active minutes logged. $percent percent of daily goal."
    }

    Box(
        modifier = modifier
            .size(ringSize)
            .semantics(mergeDescendants = true) {
                contentDescription = accessibilitySummary
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = cappedProgress,
                    range = 0f..1f,
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .clearAndSetSemantics {},
        ) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(
                width = (size.width - strokePx).coerceAtLeast(0f),
                height = (size.height - strokePx).coerceAtLeast(0f),
            )
            val topLeft = Offset(inset, inset)

            // Background track
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            // Active progress arc (capped strictly at 360 degrees / 100%)
            if (animatedSweep > 0f) {
                drawArc(
                    color = activeColor,
                    startAngle = -90f,
                    sweepAngle = animatedSweep.coerceAtMost(360f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = activeMinutes.toString(),
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.testTag("today_active_minutes_value"),
            )
            Text(
                text = "min active",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val statusText = when {
                activeMinutes > goalMinutes -> "+${activeMinutes - goalMinutes} over goal"
                goalReached -> "Goal reached"
                else -> "$percent% of goal"
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .testTag("today_goal_status_text"),
            )
        }
    }
}
