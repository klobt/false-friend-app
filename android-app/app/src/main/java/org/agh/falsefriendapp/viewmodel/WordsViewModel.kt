package org.agh.falsefriendapp.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.agh.falsefriendapp.data.repository.StatsRepository
import org.agh.falsefriendapp.ui.state.WordsUiState
import javax.inject.Inject

private const val TAG = "WordsViewModel"

@HiltViewModel
class WordsViewModel @Inject constructor(
    private val statsRepository: StatsRepository
) : ViewModel() {
    private val _state = MutableStateFlow(WordsUiState(isLoading = true))
    val state = _state.asStateFlow()

    init {
        viewModelScope.launch {
            _state.value = try {
                WordsUiState(words = statsRepository.getWords())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load words", e)
                WordsUiState(loadFailed = true)
            }
        }
    }
}
