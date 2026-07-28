package com.sgbread.app.screens.module4

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sgbread.app.audio.AudioItem
import com.sgbread.app.audio.AudioManager
import com.sgbread.app.audio.Sfx
import com.sgbread.app.audio.playCorrectAnswerSequence
import com.sgbread.app.data.DIGRAPH_PATTERNS
import com.sgbread.app.data.Praise
import com.sgbread.app.ui.components.ActivityCompleteOverlay
import com.sgbread.app.ui.components.ActivityScaffold
import com.sgbread.app.ui.components.AnswerFeedback
import com.sgbread.app.ui.components.ChoiceState
import com.sgbread.app.ui.components.PatternChip
import com.sgbread.app.ui.components.ResponsiveColumn
import com.sgbread.app.ui.components.activityLayoutMetrics
import com.sgbread.app.ui.theme.CreamWhite
import com.sgbread.app.ui.theme.RiceGreenDark
import com.sgbread.app.ui.theme.SgbReadTheme
import com.sgbread.app.util.rememberChoicesAvoidingRepeat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Listen and Match the Digraph (Digraph Sounds): a digraph sound plays and the child taps
 * the matching digraph out of two or three choices -- the same listen-then-pick pattern as
 * Module 2's Phonics Sounds activity, applied to two-letter-one-sound digraphs.
 */
@Composable
fun DigraphSoundsScreen(audio: AudioManager, onComplete: () -> Unit, onBack: () -> Unit) {
    // Freshly shuffled each time the screen is entered, not just once per app launch.
    val rounds = remember { DIGRAPH_PATTERNS.shuffled().take(8) }
    var roundIndex by remember { mutableStateOf(0) }
    var feedback by remember { mutableStateOf<AnswerFeedback>(AnswerFeedback.None) }
    var wrongPattern by remember { mutableStateOf<String?>(null) }
    var finished by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val target = rounds[roundIndex]
    val roundChoiceOptions = remember(roundIndex) {
        val distractors = DIGRAPH_PATTERNS.filter { it != target }.shuffled().take(2)
        listOf(target) + distractors
    }
    val choices = rememberChoicesAvoidingRepeat(roundIndex, roundChoiceOptions, target)

    fun speakPrompt() = audio.playDigraphSound(target)
    LaunchedEffect(roundIndex) {
        wrongPattern = null
        speakPrompt()
    }

    fun onPick(pattern: String) {
        if (feedback !is AnswerFeedback.None) return
        if (pattern == target) {
            feedback = AnswerFeedback.Correct(Praise.randomCorrect())
            scope.launch {
                audio.playCorrectAnswerSequence(target = listOf(AudioItem.DigraphSound(target)))
                feedback = AnswerFeedback.None
                if (roundIndex == rounds.lastIndex) {
                    audio.playSfx(Sfx.HARVEST)
                    finished = true
                } else {
                    roundIndex += 1
                }
            }
        } else {
            audio.playSfx(Sfx.INCORRECT)
            wrongPattern = pattern
            feedback = AnswerFeedback.Incorrect(Praise.randomEncouragement())
        }
    }

    LaunchedEffect(feedback) {
        if (feedback is AnswerFeedback.Incorrect) {
            delay(900)
            feedback = AnswerFeedback.None
        }
    }

    ActivityScaffold(
        title = "Listen and Match the Digraph",
        onBack = onBack,
        onReplayInstructions = { speakPrompt() },
        feedback = feedback,
        audio = audio
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val metrics = activityLayoutMetrics(maxWidth, maxHeight)
            ResponsiveColumn(metrics = metrics, modifier = Modifier.padding(padding)) {
                Text(
                    "Round ${roundIndex + 1} of ${rounds.size}",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    "Listen to the sound and tap the matching digraph",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = metrics.spacing)
                )

                Box(
                    modifier = Modifier
                        .size(if (metrics.compactHeight) 88.dp else 110.dp)
                        .background(CreamWhite, CircleShape)
                        .border(4.dp, RiceGreenDark, CircleShape)
                        .clickable { speakPrompt() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "🔊",
                        style = MaterialTheme.typography.headlineLarge
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = metrics.spacing),
                    horizontalArrangement = Arrangement.spacedBy(metrics.gridSpacing, Alignment.CenterHorizontally)
                ) {
                    choices.forEach { pattern ->
                        PatternChip(
                            pattern = pattern,
                            size = metrics.choiceChipSize,
                            state = if (wrongPattern == pattern) ChoiceState.WRONG else ChoiceState.IDLE,
                            onClick = { onPick(pattern) }
                        )
                    }
                }
            }
        }

        if (finished) {
            ActivityCompleteOverlay(onContinue = onComplete)
        }
    }
}

@Preview(device = "spec:width=360dp,height=800dp,orientation=portrait", showBackground = true)
@Composable
private fun DigraphSoundsScreenPreview() {
    SgbReadTheme {
        DigraphSoundsScreen(
            audio = AudioManager.getInstance(LocalContext.current),
            onComplete = {},
            onBack = {}
        )
    }
}
