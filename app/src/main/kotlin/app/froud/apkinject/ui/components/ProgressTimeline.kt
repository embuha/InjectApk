package app.froud.apkinject.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.froud.apkinject.domain.model.ProcessStep
import app.froud.apkinject.domain.model.ProcessPipeline
import app.froud.apkinject.ui.theme.Accent
import app.froud.apkinject.ui.theme.Danger
import app.froud.apkinject.ui.theme.Outline
import app.froud.apkinject.ui.theme.SurfaceVariant
import app.froud.apkinject.ui.theme.TextPrimary
import app.froud.apkinject.ui.theme.TextSecondary
import app.froud.apkinject.ui.theme.Warning

/** Vertical step list with a state dot, title and optional detail line. */
@Composable
fun ProgressTimeline(steps: List<ProcessStep>, modifier: Modifier = Modifier) {
    val completed = steps.count { it.state == ProcessStep.State.DONE || it.state == ProcessStep.State.SKIPPED }
    val progress = if (steps.isEmpty()) 0f else completed.toFloat() / steps.size

    Column(modifier = modifier.fillMaxWidth()) {
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = Accent,
            trackColor = SurfaceVariant,
            drawStopIndicator = {},
        )
        Spacer(Modifier.height(14.dp))
        steps.forEach { step ->
            StepRow(step.copy(title = step.title.ifBlank { ProcessPipeline.titleOf(step.id) }))
        }
    }
}

@Composable
private fun StepRow(step: ProcessStep) {
    val color = when (step.state) {
        ProcessStep.State.DONE -> Accent
        ProcessStep.State.RUNNING -> Warning
        ProcessStep.State.FAILED -> Danger
        ProcessStep.State.SKIPPED -> TextSecondary
        ProcessStep.State.PENDING -> Outline
    }
    val alpha by animateFloatAsState(
        targetValue = if (step.state == ProcessStep.State.PENDING) 0.45f else 1f,
        label = "step-alpha",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 5.dp)
                .size(10.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = alpha)),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = step.title,
                    color = TextPrimary.copy(alpha = alpha),
                    fontSize = 14.sp,
                    fontWeight = if (step.state == ProcessStep.State.RUNNING) FontWeight.SemiBold else FontWeight.Normal,
                )
                if (step.state == ProcessStep.State.RUNNING) {
                    Spacer(Modifier.width(8.dp))
                    Text("…", color = Warning, fontSize = 14.sp)
                }
            }
            if (step.detail.isNotBlank()) {
                Text(
                    text = step.detail,
                    color = TextSecondary.copy(alpha = alpha),
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
    }
}
