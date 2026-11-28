package org.agh.falsefriendapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import org.agh.falsefriendapp.data.model.ExerciseType
import org.agh.falsefriendapp.data.model.TypeAccuracy
import org.agh.falsefriendapp.ui.theme.FalseFriendAppTheme

private val BAR_HEIGHT = 24.dp
private val BAR_SHAPE = RoundedCornerShape(percent = 50)
private val LABEL_PADDING = 8.dp
private val LABEL_VERTICAL_PADDING = 4.dp

@Composable
fun TypeAccuracyCard(
    items: List<TypeAccuracy>,
    failed: Boolean
) {
    SectionCard(title = "SKUTECZNOŚĆ WG RODZAJU · OD POCZĄTKU") {
        if (failed) {
            Text(
                text = "Nie udało się wczytać",
                modifier = Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            items.forEachIndexed { index, item ->
                if (index > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                }
                TypeAccuracyRow(item)
            }
        }
    }
}

@Composable
private fun TypeAccuracyRow(item: TypeAccuracy) {
    val foreground = item.type.foregroundColor()
    val background = item.type.backgroundColor()
    val percent = item.percent()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = item.type.icon(),
                contentDescription = null,
                tint = foreground,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = item.type.label(),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = foreground
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        AccuracyBar(percent, foreground, background)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (percent == null) {
                "Brak odpowiedzi"
            } else {
                "${item.correct} / ${answersLabel(item.answers)}"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AccuracyBar(
    percent: Int?,
    foreground: Color,
    background: Color
) {
    val label = percent?.let { "$it%" }
    val labelStyle = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
    val textMeasurer = rememberTextMeasurer()
    val labelSize = remember(label, labelStyle, textMeasurer) {
        label?.let { textMeasurer.measure(it, labelStyle).size }
    }
    val density = LocalDensity.current
    val labelWidth = with(density) { (labelSize?.width ?: 0).toDp() }
    val labelHeight = with(density) { (labelSize?.height ?: 0).toDp() }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(max(BAR_HEIGHT, labelHeight + LABEL_VERTICAL_PADDING))
            .clip(BAR_SHAPE)
            .background(background)
    ) {
        val fillWidth = maxWidth * ((percent ?: 0) / 100f)
        Box(
            modifier = Modifier
                .width(fillWidth)
                .fillMaxHeight()
                .clip(BAR_SHAPE)
                .background(foreground)
        )

        if (label != null) {
            val fitsInside = labelWidth + LABEL_PADDING * 2 <= fillWidth
            val labelOffset = if (fitsInside) {
                fillWidth - labelWidth - LABEL_PADDING
            } else {
                fillWidth + LABEL_PADDING
            }
            Text(
                text = label,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = labelOffset),
                style = labelStyle,
                color = if (fitsInside) background else foreground,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun TypeAccuracyCardPreviewContent(
    items: List<TypeAccuracy>,
    failed: Boolean = false,
    darkTheme: Boolean = false
) {
    FalseFriendAppTheme(darkTheme = darkTheme) {
        Box(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(20.dp)
        ) {
            TypeAccuracyCard(items, failed)
        }
    }
}

private val PREVIEW_MIXED = listOf(
    TypeAccuracy(ExerciseType.TRANSLATION, 40, 52),
    TypeAccuracy(ExerciseType.DEFINITION, 1, 10),
    TypeAccuracy(ExerciseType.MATCH, 0, 0)
)

private val PREVIEW_EDGES = listOf(
    TypeAccuracy(ExerciseType.TRANSLATION, 30, 30),
    TypeAccuracy(ExerciseType.DEFINITION, 0, 8),
    TypeAccuracy(ExerciseType.MATCH, 18, 30)
)

@Preview(showBackground = true)
@Composable
private fun TypeAccuracyCardPreview() {
    TypeAccuracyCardPreviewContent(PREVIEW_MIXED)
}

@Preview(showBackground = true)
@Composable
private fun TypeAccuracyCardDarkPreview() {
    TypeAccuracyCardPreviewContent(PREVIEW_MIXED, darkTheme = true)
}

@Preview(showBackground = true)
@Composable
private fun TypeAccuracyCardEdgesPreview() {
    TypeAccuracyCardPreviewContent(PREVIEW_EDGES)
}

@Preview(showBackground = true)
@Composable
private fun TypeAccuracyCardFailedPreview() {
    TypeAccuracyCardPreviewContent(emptyList(), failed = true)
}
