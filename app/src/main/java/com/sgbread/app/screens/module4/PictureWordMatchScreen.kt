package com.sgbread.app.screens.module4

import androidx.compose.runtime.Composable
import com.sgbread.app.audio.AudioManager
import com.sgbread.app.data.DIGRAPH_PATTERNS
import com.sgbread.app.data.LettersBank
import com.sgbread.app.screens.shared.MatchWordItem
import com.sgbread.app.screens.shared.PictureWordMatchScreen as SharedPictureWordMatchScreen

/**
 * Match the Picture and Word (Module 4, digraph words): reuses the shared Picture-to-Word
 * Match mechanic with digraph words (chip, ship, thin, ...) -- the shared screen highlights
 * the digraph inside the correct word and sounds it out after a correct answer. The CVC
 * version of this same activity lives in Module 3.
 */
@Composable
fun PictureWordMatchScreen(audio: AudioManager, onComplete: () -> Unit, onBack: () -> Unit) {
    val words = LettersBank.patternWords
        .filter { it.pattern in DIGRAPH_PATTERNS }
        .distinctBy { it.word }
        .map { MatchWordItem(word = it.word, pattern = it.pattern, icon = it.icon, image = it.image) }
    SharedPictureWordMatchScreen(
        title = "Match the Picture and Word",
        words = words,
        audio = audio,
        onComplete = onComplete,
        onBack = onBack
    )
}
