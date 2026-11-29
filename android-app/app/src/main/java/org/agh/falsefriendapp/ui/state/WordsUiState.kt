package org.agh.falsefriendapp.ui.state

import org.agh.falsefriendapp.data.model.network.WordDto

data class WordsUiState(
    val isLoading: Boolean = false,
    val loadFailed: Boolean = false,
    val words: List<WordDto> = emptyList()
)
