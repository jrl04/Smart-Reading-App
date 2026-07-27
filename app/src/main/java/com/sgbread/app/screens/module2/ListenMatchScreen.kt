package com.sgbread.app.screens.module2

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sgbread.app.audio.AudioManager
import com.sgbread.app.audio.Sfx
import com.sgbread.app.data.LettersBank
import com.sgbread.app.data.Praise
import com.sgbread.app.ui.components.ActivityCompleteOverlay
import com.sgbread.app.ui.components.ActivityScaffold
import com.sgbread.app.ui.components.AnswerFeedback
import com.sgbread.app.ui.components.ChoiceState
import com.sgbread.app.ui.components.LetterChip
import com.sgbread.app.ui.components.ResponsiveColumn
import com.sgbread.app.ui.components.activityLayoutMetrics
import com.sgbread.app.ui.theme.CreamWhite
import com.sgbread.app.ui.theme.RiceGreenDark
import com.sgbread.app.ui.theme.SgbReadTheme
import com.sgbread.app.util.rememberChoicesAvoidingRepeat
import kotlinx.coroutines.delay
import kotlin.random.Random

/** A letter choice as actually shown on screen: [display] is the case (upper or lower)
 * randomly chosen for this round, [baseLetter] is always the uppercase form used for
 * correctness checks (matching [com.sgbread.app.data.PhonicsItem.letter]'s convention). */
private data class LetterChoice(val display: Char, val baseLetter: Char)

private const val CHOICE_COUNT = 5

/**
 * Listen and Match the Sound (Phonics Sounds): a phonics sound plays, and the child taps
 * the letter that makes it -- no letter is shown up front, so the child must go by ear.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ListenMatchScreen(audio: AudioManager, onComplete: () -> Unit, onBack: () -> Unit) {
    // Freshly shuffled each time the screen is entered, not just once per app launch.
    val rounds = remember { LettersBank.phonicsItems.shuffled().take(10) }
    var roundIndex by remember { mutableStateOf(0) }
    var feedback by remember { mutableStateOf<AnswerFeedback>(AnswerFeedback.None) }
    var wrongLetter by remember { mutableStateOf<Char?>(null) }
    var pendingPraise by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }

    val round = rounds[roundIndex]
    val roundChoices = remember(roundIndex) {
        val distractorLetters = LettersBank.phonicsItems
            .filter { it.letter != round.letter }
            .shuffled()
            .take(CHOICE_COUNT - 1)
            .map { it.letter }
        (listOf(round.letter) + distractorLetters).map { base ->
            LetterChoice(display = if (Random.nextBoolean()) base.uppercaseChar() else base.lowercaseChar(), baseLetter = base)
        }
    }
    val correctChoice = roundChoices.first { it.baseLetter == round.letter }
    val choices = rememberChoicesAvoidingRepeat(roundIndex, roundChoices, correctChoice)

    fun speakPrompt() = audio.playLetterSound(round.letter)
    LaunchedEffect(roundIndex) {
        wrongLetter = null
        speakPrompt()
    }

    fun onPick(choice: LetterChoice) {
        // Blocks re-tapping any choice while the previous pick's feedback/audio is still
        // resolving, so a fast second tap can't restart the correct-answer sequence.
        if (feedback !is AnswerFeedback.None || pendingPraise) return
        if (choice.baseLetter == round.letter) {
            audio.playWord(round.word, rate = 0.9f)
            pendingPraise = true
        } else {
            audio.playSfx(Sfx.INCORRECT)
            wrongLetter = choice.display
            feedback = AnswerFeedback.Incorrect(Praise.randomEncouragement())
        }
    }

    LaunchedEffect(pendingPraise) {
        if (pendingPraise) {
            delay(900)
            audio.playSfx(Sfx.CORRECT)
            feedback = AnswerFeedback.Correct(Praise.randomCorrect())
            pendingPraise = false
        }
    }

    LaunchedEffect(feedback) {
        val current = feedback
        if (current is AnswerFeedback.Correct) {
            delay(1200)
            feedback = AnswerFeedback.None
            if (roundIndex == rounds.lastIndex) {
                audio.playSfx(Sfx.HARVEST)
                finished = true
            } else {
                roundIndex += 1
            }
        } else if (current is AnswerFeedback.Incorrect) {
            delay(1000)
            feedback = AnswerFeedback.None
        }
    }

    ActivityScaffold(
        title = "Listen and Match the Sound",
        onBack = onBack,
        onReplayInstructions = { speakPrompt() },
        feedback = feedback,
        audio = audio
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val metrics = activityLayoutMetrics(maxWidth, maxHeight)
            ResponsiveColumn(
                metrics = metrics,
                modifier = Modifier.padding(padding),
                verticalArrangement = Arrangement.spacedBy(if (metrics.compactHeight) 4.dp else metrics.spacing),
                verticalPadding = if (metrics.compactHeight) 2.dp else metrics.verticalPadding
            ) {
                Text(
                    "Round ${roundIndex + 1} of ${rounds.size}",
                    style = if (metrics.compactHeight) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge
                )
                Text(
                    "Listen to the sound, then tap the matching letter",
                    style = if (metrics.compactHeight) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.padding(bottom = if (metrics.compactHeight) 2.dp else metrics.spacing)
                )

                Box(
                    modifier = Modifier
                        .size(if (metrics.compactHeight) 88.dp else 110.dp)
                        .background(CreamWhite, CircleShape)
                        .border(4.dp, RiceGreenDark, CircleShape)
                        .clickable { speakPrompt() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Play the sound",
                        tint = RiceGreenDark,
                        modifier = Modifier.size(48.dp)
                    )
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(top = metrics.spacing),
                    horizontalArrangement = Arrangement.spacedBy(metrics.gridSpacing, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(metrics.gridSpacing)
                ) {
                    choices.forEach { choice ->
                        LetterChip(
                            letter = choice.display,
                            size = metrics.choiceChipSize,
                            state = if (wrongLetter == choice.display) ChoiceState.WRONG else ChoiceState.IDLE,
                            enabled = feedback is AnswerFeedback.None && !pendingPraise,
                            onClick = { onPick(choice) }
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
private fun ListenMatchScreenPreview() {
    SgbReadTheme {
        ListenMatchScreen(audio = AudioManager.getInstance(LocalContext.current), onComplete = {}, onBack = {})
    }
}
