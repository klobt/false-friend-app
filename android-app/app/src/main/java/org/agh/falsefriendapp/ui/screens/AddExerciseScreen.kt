package org.agh.falsefriendapp.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import org.agh.falsefriendapp.data.model.ExerciseType
import org.agh.falsefriendapp.data.model.NewExercise
import org.agh.falsefriendapp.ui.components.BaseButton
import org.agh.falsefriendapp.ui.components.ScreenHeader
import org.agh.falsefriendapp.ui.components.TwoOptionSelector
import org.agh.falsefriendapp.ui.components.label
import org.agh.falsefriendapp.ui.state.AddExerciseUiState
import org.agh.falsefriendapp.ui.state.MAX_ANSWER_LENGTH
import org.agh.falsefriendapp.ui.state.MAX_WORD_LENGTH
import org.agh.falsefriendapp.ui.theme.FalseFriendAppTheme
import org.agh.falsefriendapp.viewmodel.AddExerciseViewModel

private const val MAX_FIELD_LINES = 3

@Composable
fun AddExerciseScreen(
    viewModel: AddExerciseViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit
) {
    val state by viewModel.state.collectAsState()

    AddExerciseContent(
        state = state,
        onNavigateBack = onNavigateBack,
        onTypeChange = viewModel::onTypeChange,
        onWordChange = viewModel::onWordChange,
        onCorrectAnswerChange = viewModel::onCorrectAnswerChange,
        onWrongAnswerChange = viewModel::onWrongAnswerChange,
        onSave = viewModel::onSave
    )

    if (state.isConfirming) {
        ConfirmExerciseDialog(
            exercise = state.toNewExercise(),
            onConfirm = viewModel::onConfirm,
            onDismiss = viewModel::onDismissConfirmation
        )
    }
}

@Composable
private fun AddExerciseContent(
    state: AddExerciseUiState,
    onNavigateBack: () -> Unit,
    onTypeChange: (ExerciseType) -> Unit,
    onWordChange: (String) -> Unit,
    onCorrectAnswerChange: (String) -> Unit,
    onWrongAnswerChange: (Int, String) -> Unit,
    onSave: () -> Unit
) {
    val focusManager = LocalFocusManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
    ) {
        ScreenHeader("Dodaj ćwiczenie", onNavigateBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TwoOptionSelector(
                firstLabel = ExerciseType.TRANSLATION.label(),
                secondLabel = ExerciseType.DEFINITION.label(),
                isFirstSelected = state.type == ExerciseType.TRANSLATION,
                onSelectionChanged = { isTranslation ->
                    onTypeChange(
                        if (isTranslation) {
                            ExerciseType.TRANSLATION
                        } else {
                            ExerciseType.DEFINITION
                        }
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )
            ExerciseFields(
                state = state,
                onWordChange = onWordChange,
                onCorrectAnswerChange = onCorrectAnswerChange,
                onWrongAnswerChange = onWrongAnswerChange
            )
            SaveMessage(state)
            Box(
                modifier = Modifier
                    .padding(top = 8.dp)
                    .height(56.dp),
                contentAlignment = Alignment.Center
            ) {
                if (state.isSaving) {
                    CircularProgressIndicator()
                } else {
                    BaseButton(
                        text = "Zapisz",
                        height = 56.dp,
                        enabled = state.canSave(),
                        onClick = {
                            focusManager.clearFocus()
                            onSave()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ExerciseFields(
    state: AddExerciseUiState,
    onWordChange: (String) -> Unit,
    onCorrectAnswerChange: (String) -> Unit,
    onWrongAnswerChange: (Int, String) -> Unit
) {
    val isDefinition = state.type == ExerciseType.DEFINITION
    val wrongAnswers = state.visibleWrongAnswers()

    ExerciseField(
        value = state.word,
        onValueChange = onWordChange,
        label = "Słowo po angielsku",
        maxLength = MAX_WORD_LENGTH,
        enabled = !state.isSaving
    )
    ExerciseField(
        value = state.correctAnswer,
        onValueChange = onCorrectAnswerChange,
        label = if (isDefinition) "Poprawna definicja" else "Poprawne tłumaczenie",
        maxLength = MAX_ANSWER_LENGTH,
        enabled = !state.isSaving
    )
    wrongAnswers.forEachIndexed { index, answer ->
        val number = index + 1
        ExerciseField(
            value = answer,
            onValueChange = { onWrongAnswerChange(index, it) },
            label = if (isDefinition) "Błędna definicja $number" else "Błędne tłumaczenie $number",
            maxLength = MAX_ANSWER_LENGTH,
            enabled = !state.isSaving,
            hint = if (index == 0) falseFriendHint(isDefinition) else null,
            error = if (state.isWrongAnswerRepeated(index)) "Odpowiedzi muszą się różnić" else null,
            imeAction = if (index == wrongAnswers.lastIndex) ImeAction.Done else ImeAction.Next
        )
    }
}

@Composable
private fun ExerciseField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    maxLength: Int,
    enabled: Boolean,
    hint: String? = null,
    error: String? = null,
    imeAction: ImeAction = ImeAction.Next
) {
    val supportingText = when {
        error != null -> error
        value.length >= maxLength -> "Maksymalnie $maxLength znaków"
        else -> hint
    }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        label = { Text(label) },
        maxLines = MAX_FIELD_LINES,
        shape = RoundedCornerShape(12.dp),
        keyboardOptions = KeyboardOptions(imeAction = imeAction),
        isError = error != null,
        supportingText = if (supportingText != null) {
            { Text(supportingText) }
        } else {
            null
        }
    )
}

@Composable
private fun SaveMessage(state: AddExerciseUiState) {
    if (state.saveFailed) {
        Text(
            text = "Nie udało się zapisać ćwiczenia, spróbuj ponownie",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error
        )
    }
    if (state.isSaved) {
        Text(
            text = "Ćwiczenie dodane. Pojawi się w Twoich powtórkach",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun ConfirmExerciseDialog(
    exercise: NewExercise,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Dodać ćwiczenie?") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = exercise.word,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                AnswersPreview("Poprawna odpowiedź", listOf(exercise.correctAnswer))
                AnswersPreview("Błędne odpowiedzi", exercise.wrongAnswers)
                Text("Po dodaniu nie można go zmienić ani usunąć.")
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Dodaj")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Anuluj")
            }
        },
        containerColor = MaterialTheme.colorScheme.surface
    )
}

@Composable
private fun AnswersPreview(title: String, answers: List<String>) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        answers.forEach { answer ->
            Text(
                text = answer,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private fun falseFriendHint(isDefinition: Boolean): String {
    return if (isDefinition) {
        "np. definicja fałszywego przyjaciela"
    } else {
        "np. fałszywy przyjaciel"
    }
}

@Composable
private fun AddExerciseContentPreview(state: AddExerciseUiState) {
    FalseFriendAppTheme {
        AddExerciseContent(
            state = state,
            onNavigateBack = {},
            onTypeChange = {},
            onWordChange = {},
            onCorrectAnswerChange = {},
            onWrongAnswerChange = { _, _ -> },
            onSave = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AddTranslationPreview() {
    AddExerciseContentPreview(
        AddExerciseUiState(
            word = "lecture",
            correctAnswer = "wykład",
            wrongAnswers = listOf("lektura", "lektor", "Wykład")
        )
    )
}

@Preview(showBackground = true)
@Composable
private fun AddDefinitionPreview() {
    AddExerciseContentPreview(AddExerciseUiState(type = ExerciseType.DEFINITION, isSaved = true))
}

@Preview(showBackground = true)
@Composable
private fun ConfirmExerciseDialogPreview() {
    FalseFriendAppTheme {
        ConfirmExerciseDialog(
            exercise = NewExercise(
                type = ExerciseType.TRANSLATION,
                word = "lecture",
                correctAnswer = "wykład",
                wrongAnswers = listOf("lektura", "lektor", "czytanie")
            ),
            onConfirm = {},
            onDismiss = {}
        )
    }
}
