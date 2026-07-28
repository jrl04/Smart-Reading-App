package com.sgbread.app.screens.module3

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sgbread.app.audio.AudioItem
import com.sgbread.app.audio.AudioManager
import com.sgbread.app.audio.Sfx
import com.sgbread.app.audio.playCorrectAnswerSequence
import com.sgbread.app.data.LettersBank
import com.sgbread.app.data.Praise
import com.sgbread.app.ui.components.ActivityCompleteOverlay
import com.sgbread.app.ui.components.ActivityScaffold
import com.sgbread.app.ui.components.AnswerFeedback
import com.sgbread.app.ui.components.ChoiceState
import com.sgbread.app.ui.components.DraggableItem
import com.sgbread.app.ui.components.DropTargetAnchor
import com.sgbread.app.ui.components.LetterChip
import com.sgbread.app.ui.components.TwoPaneActivityBody
import com.sgbread.app.ui.components.activityLayoutMetrics
import com.sgbread.app.ui.components.dropBasketGestures
import com.sgbread.app.ui.components.rememberDropBasketState
import com.sgbread.app.ui.icons.FarmIcon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val DROP_HIT_RADIUS_DP = 44

/**
 * Complete the Word: a three-letter word is shown with either its first or last letter
 * blanked out (alternating every round), a picture as a hint, and two letter choices to
 * drag or tap into the blank. Only beginning/ending sounds are ever missing -- never the
 * middle -- per the beginner CVC word introduction.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MissingLetterScreen(audio: AudioManager, onComplete: () -> Unit, onBack: () -> Unit) {
    // Freshly shuffled each time the screen is entered, not just once per app launch.
    val rounds = remember { LettersBank.blendWords.shuffled().take(10) }
    var roundIndex by remember { mutableStateOf(0) }
    var feedback by remember { mutableStateOf<AnswerFeedback>(AnswerFeedback.None) }
    var wrongLetter by remember { mutableStateOf<Char?>(null) }
    var filledLetter by remember { mutableStateOf<Char?>(null) }
    var finished by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()

    val round = rounds[roundIndex]
    // Alternates beginning (even rounds) and ending (odd rounds) blanks, per the spec --
    // never the middle letter.
    val blankIndex = if (roundIndex % 2 == 0) 0 else round.word.length - 1
    val missingLetter = round.word[blankIndex]
    val choices = remember(roundIndex) {
        val distractors = ('a'..'z').filter { it != missingLetter }.shuffled().take(1)
        (distractors + missingLetter).shuffled()
    }

    val dropState = rememberDropBasketState<Char>(roundIndex)
    var containerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    fun speakPrompt() = audio.playWord(round.word, rate = 0.85f)

    var hasIntroduced by remember { mutableStateOf(false) }
    LaunchedEffect(roundIndex) {
        wrongLetter = null
        filledLetter = null
        if (!hasIntroduced) {
            hasIntroduced = true
            // "Which letter is missing?" has a matching recording (which_letter_is_missing.mp3);
            // the on-screen instruction text below uses the spec's fuller wording instead.
            audio.playRecordedPrompt("Which letter is missing?")
            delay(900)
        }
        speakPrompt()
    }

    fun onPick(letter: Char) {
        // The drag path is already locked via dropBasketGestures(locked = filledLetter !=
        // null, ...); this mirrors that guard for the tap path on the same chips, which had
        // no such guard -- without it, re-tapping the already-correct chip mid-delay re-fires
        // the correct SFX/word and restarts the round-advance countdown.
        if (filledLetter != null) return
        if (letter == missingLetter) {
            filledLetter = letter
            dropState.reset()
            feedback = AnswerFeedback.Correct(Praise.randomCorrect())
            scope.launch {
                // Phonics sounds first, then the whole blended word, per the spec.
                audio.playCorrectAnswerSequence(
                    target = round.word.map { AudioItem.LetterSound(it) } + AudioItem.Word(round.word)
                )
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
            wrongLetter = letter
            dropState.reset()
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
        title = "Complete the Word",
        onBack = onBack,
        onReplayInstructions = { speakPrompt() },
        feedback = feedback,
        audio = audio
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val metrics = activityLayoutMetrics(maxWidth, maxHeight)
            val density = LocalDensity.current
            val hitRadiusPx = with(density) { maxOf(DROP_HIT_RADIUS_DP.dp.toPx(), metrics.chipSize.toPx() * 0.85f) }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = metrics.horizontalPadding, vertical = metrics.verticalPadding),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "Word ${roundIndex + 1} of ${rounds.size}",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = metrics.spacing)
                )

                // Wraps both panes so a letter can be dragged from the choices (right)
                // across into the blank (left); the gesture and position tracking need
                // one shared coordinate space regardless of which pane a chip sits in.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { containerCoords = it }
                        .dropBasketGestures(
                            state = dropState,
                            candidateKeys = choices.toSet(),
                            hitRadiusPx = hitRadiusPx,
                            locked = filledLetter != null,
                            onPickup = { c -> audio.playLetterSound(c) },
                            onDrop = { c -> onPick(c) }
                        )
                ) {
                    TwoPaneActivityBody(
                        metrics = metrics,
                        question = {
                            if (round.image != null) {
                                Image(
                                    painter = painterResource(round.image),
                                    contentDescription = round.word,
                                    modifier = Modifier
                                        .size(metrics.largePictureSize)
                                        .padding(bottom = metrics.spacing)
                                        .clickable { audio.playWord(round.word, rate = 0.9f) },
                                    contentScale = ContentScale.Fit
                                )
                            } else if (round.icon != null) {
                                FarmIcon(
                                    round.icon,
                                    modifier = Modifier
                                        .size(metrics.largePictureSize)
                                        .padding(bottom = metrics.spacing)
                                        .clickable { audio.playWord(round.word, rate = 0.9f) }
                                )
                            }
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(metrics.gridSpacing, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(metrics.gridSpacing)
                            ) {
                                round.word.forEachIndexed { i, c ->
                                    if (i == blankIndex) {
                                        DropTargetAnchor(
                                            state = dropState,
                                            containerCoords = containerCoords,
                                            radiusMultiplier = 1.4f,
                                            modifier = Modifier.padding(3.dp)
                                        ) {
                                            LetterChip(
                                                letter = filledLetter ?: ' ',
                                                size = metrics.chipSize,
                                                state = when {
                                                    filledLetter != null -> ChoiceState.CORRECT
                                                    dropState.isHoveringTarget -> ChoiceState.SELECTED
                                                    else -> ChoiceState.IDLE
                                                }
                                            )
                                        }
                                    } else {
                                        LetterChip(letter = c, size = metrics.chipSize, modifier = Modifier.padding(3.dp))
                                    }
                                }
                            }
                        },
                        choices = {
                            Text(
                                "Choose the missing beginning or ending letter",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = metrics.spacing)
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(metrics.gridSpacing, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(metrics.gridSpacing)
                            ) {
                                choices.forEach { c ->
                                    DraggableItem(key = c, state = dropState, containerCoords = containerCoords) {
                                        LetterChip(
                                            letter = c,
                                            size = metrics.choiceChipSize,
                                            state = when {
                                                dropState.draggingKey == c -> ChoiceState.SELECTED
                                                wrongLetter == c -> ChoiceState.WRONG
                                                else -> ChoiceState.IDLE
                                            },
                                            enabled = filledLetter == null,
                                            onClick = { onPick(c) }
                                        )
                                    }
                                }
                            }
                        }
                    )
                }
            }
        }

        if (finished) {
            ActivityCompleteOverlay(onContinue = onComplete)
        }
    }
}
