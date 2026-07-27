package com.sgbread.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import com.sgbread.app.audio.AudioController

/**
 * Stops [audio] whenever the calling screen leaves composition -- in-app Back, forward
 * navigation to another route, or `onComplete()` popping back to the module list. Every
 * top-level screen (activities via [ActivityScaffold], plus Home/Module/Profile) calls this
 * once instead of each re-declaring its own identical `DisposableEffect`, so "stop audio on
 * navigate away" has exactly one implementation. Backgrounding the whole app (system Home,
 * app switch) is handled separately in `MainActivity`, since that isn't a composition change.
 */
@Composable
fun StopAudioOnDispose(audio: AudioController?) {
    DisposableEffect(audio) {
        onDispose { audio?.stopPlayback() }
    }
}
