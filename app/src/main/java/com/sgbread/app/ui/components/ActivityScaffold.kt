package com.sgbread.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sgbread.app.audio.AudioManager
import com.sgbread.app.ui.theme.TextBrown

/**
 * Common shell for every activity screen: farm background, a title bar with
 * back navigation and a "hear it again" speaker button, and a bottom-aligned
 * spot for the reinforcement banner.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityScaffold(
    title: String,
    onBack: () -> Unit,
    onReplayInstructions: (() -> Unit)?,
    feedback: AnswerFeedback = AnswerFeedback.None,
    audio: AudioManager? = null,
    playFeedbackAudio: Boolean = true,
    content: @Composable (PaddingValues) -> Unit
) {
    val isAudioPlaying by audio?.isPlaying?.collectAsStateWithLifecycle()
        ?: androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

    StopAudioOnDispose(audio)

    // FarmBackground fills the true screen edge-to-edge; CenterAlignedTopAppBar already
    // insets its own content from the status bar/cutout by default (TopAppBarDefaults.windowInsets),
    // so padding the whole Box here would just double up and leave a gap above the background.
    Box(modifier = Modifier.fillMaxSize()) {
        FarmBackground()
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                CenterAlignedTopAppBar(
                    title = { AutoSizeText(title, style = MaterialTheme.typography.titleLarge.copy(color = TextBrown)) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextBrown)
                        }
                    },
                    actions = {
                        if (onReplayInstructions != null) {
                            IconButton(
                                onClick = onReplayInstructions,
                                enabled = !isAudioPlaying
                            ) {
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Hear instructions", tint = TextBrown)
                            }
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Color.Transparent)
                )
            }
        ) { padding ->
            BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(padding)) {
                val metrics = activityLayoutMetrics(maxWidth, maxHeight)
                val navPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

                content(PaddingValues(bottom = metrics.feedbackClearance + navPadding))

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = if (metrics.compactHeight) 12.dp else 24.dp + navPadding),
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.Bottom,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ReinforcementBanner(
                        feedback = feedback,
                        audio = audio,
                        playAudio = playFeedbackAudio
                    )
                }

                if (isAudioPlaying) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .semantics { disabled() }
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        awaitPointerEvent().changes.forEach { it.consume() }
                                    }
                                }
                            }
                    )
                }
            }
        }
    }
}
