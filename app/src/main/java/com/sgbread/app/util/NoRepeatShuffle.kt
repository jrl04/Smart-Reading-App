package com.sgbread.app.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlin.random.Random

/**
 * Shuffles [items] (bounded retries, same rejection-sampling approach used for scatter
 * layouts) until [correct]'s position differs from [avoidIndex] -- normally the previous
 * round's correct-answer slot -- so the right answer doesn't land in the same spot two
 * rounds in a row. Falls back to the last shuffle tried if a differing position never
 * comes up (e.g. only one possible arrangement).
 */
fun <T> shuffleChoicesAvoidingPosition(
    items: List<T>,
    correct: T,
    avoidIndex: Int?,
    random: Random = Random.Default,
    maxAttempts: Int = 8
): List<T> {
    var result = items.shuffled(random)
    var attempts = 0
    while (avoidIndex != null && result.indexOf(correct) == avoidIndex && attempts < maxAttempts) {
        result = items.shuffled(random)
        attempts++
    }
    return result
}

/**
 * Composable convenience around [shuffleChoicesAvoidingPosition]: remembers a shuffled
 * [items] list for the given [roundKey] whose [correct] item lands in a different position
 * than it did last round. Use for any "N choices, 1 correct" screen in place of a plain
 * `remember(roundKey) { items.shuffled() }`.
 */
@Composable
fun <T> rememberChoicesAvoidingRepeat(roundKey: Any?, items: List<T>, correct: T): List<T> {
    var previousCorrectIndex by remember { mutableStateOf<Int?>(null) }
    val choices = remember(roundKey) {
        shuffleChoicesAvoidingPosition(items, correct, previousCorrectIndex)
    }
    LaunchedEffect(roundKey) {
        previousCorrectIndex = choices.indexOf(correct)
    }
    return choices
}
