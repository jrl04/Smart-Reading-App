package com.sgbread.app.audio

import android.content.Context
import androidx.annotation.RawRes
import kotlinx.coroutines.flow.StateFlow

/** What the learner is hearing right now, as a single observable snapshot. */
data class AudioUiState(
    val isPlaying: Boolean = false,
    val isBackgroundMusicPlaying: Boolean = false
)

/**
 * A single unit of audio [AudioController.playSound]/[AudioController.playSequence] can
 * play, independent of whether it resolves to a bundled recording or falls back to TTS.
 * Generic entry point for new call sites; existing screens keep using the named
 * convenience methods below ([AudioController.playWord], [AudioController.playLetterSound],
 * etc.), which share the exact same underlying playback engine.
 */
sealed interface AudioItem {
    data class RawResource(@RawRes val resId: Int, val key: String, val rate: Float = 1f) : AudioItem
    data class Word(val text: String, val rate: Float = 1f) : AudioItem
    data class LetterSound(val letter: Char) : AudioItem
    /** The recorded *name* of a letter (e.g. "ay" for A), distinct from [LetterSound]'s
     * phonetic sound -- only for activities that specifically teach letter names. */
    data class LetterName(val letter: Char) : AudioItem
    /** A digraph's blended phoneme (e.g. "ch"), falling back to spelling it letter-by-letter
     * when no dedicated recording exists yet -- same resolution [AudioController.playDigraphSound] uses. */
    data class DigraphSound(val pattern: String) : AudioItem
    data class Tts(val text: String, val rate: Float = 1f) : AudioItem
    data class SoundEffect(val sfx: Sfx) : AudioItem
}

/**
 * The single audio entry point for the whole app: instructions, phonics sounds, whole-word
 * audio, correct/incorrect feedback, celebration SFX, TTS, and (once a track exists)
 * background music. Every screen shares one [AndroidAudioController] instance obtained via
 * `rememberAudioManager()` -- there is no per-screen audio state, and every method here
 * (generic or named) is serialized through the same internal queue, so audio never overlaps.
 */
interface AudioController {

    /** True while anything is actively playing or queued to play. */
    val isPlaying: StateFlow<Boolean>

    /** Richer snapshot of what's currently audible; [isPlaying] is derived from this. */
    val uiState: StateFlow<AudioUiState>

    // -- Generic primitives ---------------------------------------------------------------

    /** Suspends until [sound] finishes playing, or returns immediately if cancelled. */
    suspend fun playSound(sound: AudioItem)

    /** Plays [sounds] back-to-back without overlap; suspends until the last one finishes. */
    suspend fun playSequence(sounds: List<AudioItem>)

    /** Speaks [text] via TTS immediately, bypassing the recorded-audio lookup. */
    fun speak(text: String, rate: Float = 1f)

    /** Cancels only the clip currently playing; anything already queued behind it plays next. */
    fun stopCurrentAudio()

    /** Cancels the active clip and clears everything queued behind it. Same as [stopPlayback]. */
    fun stopAllAudio()

    /** No-op today -- the app has no background music track yet. Safe to call; wired up so a
     * track can be added later without touching any call site. */
    fun pauseBackgroundMusic()

    /** No-op today -- the app has no background music track yet. See [pauseBackgroundMusic]. */
    fun resumeBackgroundMusic()

    /** Releases the TTS engine, speech recognizer, and any active player. Same as [shutdown]. */
    fun release()

    // -- Existing domain-specific convenience API (unchanged signatures) ------------------

    fun playWord(text: String, rate: Float = 1.0f, onComplete: (() -> Unit)? = null)
    fun playRecordedPrompt(text: String, rate: Float = 1.0f, onComplete: (() -> Unit)? = null)
    fun playRawResource(resourceId: Int, key: String, onComplete: (() -> Unit)? = null)
    fun replaceWithRawResource(resourceId: Int, key: String)
    fun replaceWithRecordedPrompt(text: String, rate: Float = 1f)
    fun playRawResourceOnce(resourceId: Int, key: String)
    fun playSfx(sfx: Sfx)
    fun playLetterSound(letter: Char)
    fun playLetterName(letter: Char)
    fun speakLetterThenWord(letter: Char, word: String, rate: Float = 1.0f)
    fun speakLetterNameThenWord(letter: Char, word: String, rate: Float = 1.0f)
    fun speakThenLetterSound(intro: String, letter: Char, rate: Float = 1.0f)
    fun playLettersThenWord(word: String, rate: Float = 1f)
    fun playWordThenRecorded(word: String, recordedPrompt: String, rate: Float = 1f, onComplete: (() -> Unit)? = null)
    fun playPatternSound(pattern: String)
    fun playDigraphSound(pattern: String)
    fun stopPlayback()
    fun analyzeSpokenInput(targetText: String, transcript: String): Boolean
    fun startListening(targetText: String, onResult: (Boolean) -> Unit)
    fun shutdown()

    companion object {
        fun getInstance(context: Context): AudioController = AndroidAudioController.getInstance(context)
    }
}
