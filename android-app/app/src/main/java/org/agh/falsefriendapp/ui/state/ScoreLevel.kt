package org.agh.falsefriendapp.ui.state

import kotlin.math.roundToInt

private const val HIGH_PERCENT = 80
private const val MEDIUM_PERCENT = 50

enum class ScoreLevel {
    LOW,
    MEDIUM,
    HIGH
}

fun scorePercent(score: Int, total: Int): Int {
    return if (total > 0) {
        (score * 100f / total).roundToInt()
    } else {
        0
    }
}

fun scoreLevel(percent: Int): ScoreLevel {
    return when {
        percent >= HIGH_PERCENT -> ScoreLevel.HIGH
        percent >= MEDIUM_PERCENT -> ScoreLevel.MEDIUM
        else -> ScoreLevel.LOW
    }
}
