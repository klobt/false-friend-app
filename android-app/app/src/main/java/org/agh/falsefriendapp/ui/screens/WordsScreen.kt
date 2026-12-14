package org.agh.falsefriendapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.TheaterComedy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import org.agh.falsefriendapp.data.model.Word
import org.agh.falsefriendapp.ui.components.ScreenHeader
import org.agh.falsefriendapp.viewmodel.WordsViewModel

private const val HALF = 0.5f
private const val CHAR_WIDTH_EM = 0.55f
private const val MIN_FONT_SP = 10f
private const val MAX_FONT_SP = 22f

@Composable
fun WordsScreen(
    viewModel: WordsViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit
) {
    val state by viewModel.state.collectAsState()

    when {
        state.isLoading -> LoadingScreen()
        state.loadFailed -> ErrorScreen("Nie udało się pobrać słów", onNavigateBack)
        else -> Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
            ScreenHeader("Znajomość słówek", onNavigateBack)
            Legend()
            LazyVerticalGrid(
                columns = GridCells.Adaptive(88.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.words, key = { it.id }) { WordSquare(it) }
            }
        }
    }
}

@Composable
private fun Legend() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Nieznane", style = MaterialTheme.typography.labelMedium)
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(12.dp)
                    .background(
                        Brush.horizontalGradient(listOf(scoreColor(0f), scoreColor(1f))),
                        RoundedCornerShape(6.dp)
                    )
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Opanowane", style = MaterialTheme.typography.labelMedium)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.TheaterComedy,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Fałszywy przyjaciel", style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun scoreColor(score: Float) = lerp(
    MaterialTheme.colorScheme.surfaceVariant,
    MaterialTheme.colorScheme.primary,
    score
)

@Composable
private fun WordSquare(word: Word) {
    val foreground = if (word.score > HALF) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    BoxWithConstraints(
        modifier = Modifier
            .aspectRatio(1f)
            .background(scoreColor(word.score), RoundedCornerShape(12.dp))
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        val fittingSize = with(LocalDensity.current) {
            (maxWidth / (word.word.length * CHAR_WIDTH_EM)).toSp()
        }
        val fontSize = fittingSize.value.coerceIn(MIN_FONT_SP, MAX_FONT_SP)
        Text(
            text = word.word,
            fontSize = fontSize.sp,
            color = foreground,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false
        )
        if (word.isFalseFriend) {
            Icon(
                imageVector = Icons.Default.TheaterComedy,
                contentDescription = "Fałszywy przyjaciel",
                modifier = Modifier.size(22.dp).align(Alignment.TopEnd),
                tint = foreground
            )
        }
    }
}
