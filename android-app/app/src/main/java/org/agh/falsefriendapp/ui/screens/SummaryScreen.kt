package org.agh.falsefriendapp.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.agh.falsefriendapp.data.model.ExerciseType
import org.agh.falsefriendapp.ui.components.NavigationButton
import org.agh.falsefriendapp.ui.components.ResultEffectHost
import org.agh.falsefriendapp.ui.state.ScoreLevel
import org.agh.falsefriendapp.ui.state.scoreLevel
import org.agh.falsefriendapp.ui.state.scorePercent
import org.agh.falsefriendapp.ui.theme.FalseFriendAppTheme
import org.agh.falsefriendapp.ui.theme.RING_COLOR_MS
import org.agh.falsefriendapp.ui.theme.success
import org.agh.falsefriendapp.ui.theme.warning
import kotlin.math.roundToInt

@Composable
fun SummaryScreen(
    score: Int,
    totalQuestions: Int,
    exerciseType: ExerciseType?,
    onShowAnswers: () -> Unit,
    onNavigateHome: () -> Unit
) {
    val exerciseTypeText = when (exerciseType) {
        ExerciseType.TRANSLATION -> "Wybierz tłumaczenie"
        ExerciseType.DEFINITION -> "Wybierz definicję"
        ExerciseType.MATCH -> "Połącz pary"
        null -> "Nieznany"
    }

    val progress = if (totalQuestions > 0) {
        score.toFloat() / totalQuestions
    }
    else {
        0f
    }

    val percent = scorePercent(score, totalQuestions)
    val level = scoreLevel(percent).takeIf { totalQuestions > 0 }

    ResultEffectHost(level, progress) { anchor, reveal ->
        Column(
            modifier = Modifier.fillMaxSize().systemBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(48.dp))
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                modifier = Modifier.size(80.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "Ćwiczenie ukończone!",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = exerciseTypeText,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(80.dp))

            Card(
                modifier = Modifier.width(320.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(
                    defaultElevation = 4.dp
                )
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "$score / $totalQuestions",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Poprawnych odpowiedzi",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    ScoreRing(progress, percent, reveal, anchor)
                }
            }

            Spacer(modifier = Modifier.weight(1f))
            NavigationButton(text = "Odpowiedzi", onClick = onShowAnswers)
            Spacer(modifier = Modifier.height(16.dp))
            NavigationButton(text = "Menu główne", onClick = onNavigateHome)
            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}

@Composable
private fun ScoreRing(
    progress: Float,
    percent: Int,
    reveal: () -> Float,
    modifier: Modifier = Modifier
) {
    val shownPercent = (percent * reveal()).roundToInt()
    val color by animateColorAsState(
        targetValue = when (scoreLevel(shownPercent)) {
            ScoreLevel.HIGH -> MaterialTheme.colorScheme.success
            ScoreLevel.MEDIUM -> MaterialTheme.colorScheme.warning
            ScoreLevel.LOW -> MaterialTheme.colorScheme.error
        },
        animationSpec = tween(RING_COLOR_MS),
        label = "ring_color"
    )

    Box(
        modifier = modifier.size(120.dp),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(
            progress = { progress * reveal() },
            modifier = Modifier.fillMaxSize(),
            strokeWidth = 12.dp,
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            gapSize = (-12).dp
        )
        Text(
            text = "$shownPercent%",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SummaryScreenBadPreview() {
    FalseFriendAppTheme {
        SummaryScreen(
            3,
            10,
            ExerciseType.MATCH,
            onShowAnswers = {},
            onNavigateHome = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SummaryScreenMediumPreview() {
    FalseFriendAppTheme {
        SummaryScreen(
            5,
            10,
            ExerciseType.MATCH,
            onShowAnswers = {},
            onNavigateHome = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SummaryScreenGoodPreview() {
    FalseFriendAppTheme {
        SummaryScreen(
            8,
            10,
            ExerciseType.MATCH,
            onShowAnswers = {},
            onNavigateHome = {}
        )
    }
}
