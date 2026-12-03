package org.agh.falsefriendapp.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import org.agh.falsefriendapp.data.model.ExerciseType
import org.agh.falsefriendapp.ui.theme.exerciseColors

fun ExerciseType.label(): String {
    return when (this) {
        ExerciseType.TRANSLATION -> "Tłumaczenie"
        ExerciseType.DEFINITION -> "Definicja"
        ExerciseType.MATCH -> "Połącz pary"
    }
}

fun ExerciseType.icon(): ImageVector {
    return when (this) {
        ExerciseType.TRANSLATION -> Icons.Default.Translate
        ExerciseType.DEFINITION -> Icons.AutoMirrored.Filled.MenuBook
        ExerciseType.MATCH -> Icons.AutoMirrored.Filled.CompareArrows
    }
}

@Composable
fun ExerciseType.foregroundColor(): Color {
    val colors = MaterialTheme.exerciseColors
    return when (this) {
        ExerciseType.TRANSLATION -> colors.translationForeground
        ExerciseType.DEFINITION -> colors.definitionForeground
        ExerciseType.MATCH -> colors.matchForeground
    }
}

@Composable
fun ExerciseType.backgroundColor(): Color {
    val colors = MaterialTheme.exerciseColors
    return when (this) {
        ExerciseType.TRANSLATION -> colors.translationBackground
        ExerciseType.DEFINITION -> colors.definitionBackground
        ExerciseType.MATCH -> colors.matchBackground
    }
}
