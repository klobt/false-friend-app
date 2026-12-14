package org.agh.falsefriendapp.data.model

data class Word(
    val id: Int,
    val word: String,
    val isFalseFriend: Boolean,
    val score: Float
)
