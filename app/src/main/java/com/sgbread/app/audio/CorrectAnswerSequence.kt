package com.sgbread.app.audio

import com.sgbread.app.data.Praise
import kotlinx.coroutines.delay

// Recommended timing: target recording -> short pause -> one praise line -> longer pause
// before the caller closes the popup and moves on. Kept as named constants (not magic
// numbers scattered across every screen) so the pacing is identical everywhere.
private const val PRE_PRAISE_PAUSE_MS = 250L
private const val POST_PRAISE_PAUSE_MS = 650L

/**
 * The app-wide correct-answer audio sequence. Suspends until it's entirely done, so callers
 * should show their popup *before* launching this and close it immediately after it returns:
 *
 * ```
 * lockInput = true
 * feedback = AnswerFeedback.Correct(...)   // popup appears immediately
 * scope.launch {
 *     audio.playCorrectAnswerSequence(target = listOf(AudioItem.Word(word)))
 *     feedback = AnswerFeedback.None       // popup closes only once all audio has finished
 *     lockInput = false
 *     advance()
 * }
 * ```
 *
 * [target] is the one recording (or short sequence, e.g. letter name + word) this specific
 * activity teaches -- a phonics sound, a letter name, a whole word, or a digraph sound,
 * whichever is correct for that activity, played exactly once. Any instruction/replay audio
 * still in flight is stopped first so nothing overlaps or gets skipped mid-clip.
 */
suspend fun AudioController.playCorrectAnswerSequence(target: List<AudioItem>) {
    stopCurrentAudio()
    if (target.isNotEmpty()) playSequence(target)
    delay(PRE_PRAISE_PAUSE_MS)
    playSound(AudioItem.Word(Praise.randomCorrect()))
    delay(POST_PRAISE_PAUSE_MS)
}
