package com.sgbread.app.screens.module3

import androidx.compose.runtime.Composable
import com.sgbread.app.audio.AudioManager
import com.sgbread.app.data.LettersBank
import com.sgbread.app.screens.shared.MatchWordItem
import com.sgbread.app.screens.shared.PictureWordMatchScreen as SharedPictureWordMatchScreen

/**
 * Match the Picture and Word (Module 3, CVC words): reuses the shared Picture-to-Word
 * Match mechanic with simple three-letter words (cat, pig, sun, ...) and no digraph to
 * highlight -- the digraph-word version of this same activity lives in Module 4.
 */
@Composable
fun PictureWordMatchScreen(audio: AudioManager, onComplete: () -> Unit, onBack: () -> Unit) {
    val words = LettersBank.blendWords.map { MatchWordItem(word = it.word, icon = it.icon, image = it.image) }
    SharedPictureWordMatchScreen(
        title = "Match the Picture and Word",
        words = words,
        audio = audio,
        onComplete = onComplete,
        onBack = onBack
    )
}
