package com.sgbread.app.audio

/**
 * Legacy alias kept so every existing `audio: AudioManager` parameter, import, and
 * `AudioManager.getInstance(context)` call across the app keeps compiling and behaving
 * identically after splitting the engine into [AudioController] (interface) and
 * [AndroidAudioController] (implementation). New code should reference [AudioController]
 * directly; this alias exists purely for call-site compatibility.
 */
typealias AudioManager = AudioController
