package org.agh.falsefriendapp.ui.state

import org.agh.falsefriendapp.data.model.Word

data class WordsUiState(
    val isLoading: Boolean = false,
    val loadFailed: Boolean = false,
    val words: List<Word> = emptyList()
)
