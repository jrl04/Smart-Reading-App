package com.sgbread.app.screens.module2

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sgbread.app.audio.AudioItem
import com.sgbread.app.audio.AudioManager
import com.sgbread.app.audio.Sfx
import com.sgbread.app.audio.playCorrectAnswerSequence
import com.sgbread.app.data.ALPHABET
import com.sgbread.app.data.LettersBank
import com.sgbread.app.data.Praise
import com.sgbread.app.ui.components.ActivityCompleteOverlay
import com.sgbread.app.ui.components.ActivityScaffold
import com.sgbread.app.ui.components.AnswerFeedback
import com.sgbread.app.ui.components.BasketDropTarget
import com.sgbread.app.ui.components.ChoiceState
import com.sgbread.app.ui.components.DraggableItem
import com.sgbread.app.ui.components.DropTargetAnchor
import com.sgbread.app.ui.components.LetterChip
import com.sgbread.app.ui.components.ScatteredChoiceArea
import com.sgbread.app.ui.components.activityLayoutMetrics
import com.sgbread.app.ui.components.dropBasketGestures
import com.sgbread.app.ui.components.rememberDropBasketState
import com.sgbread.app.ui.theme.SgbReadTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

/** A single scattered card: the one correct match for the round's target sound, or a
 * distractor letter with a clearly different sound. [id] is a stable per-round identity. */
private data class HuntCard(val id: Int, val letter: Char, val isTarget: Boolean)

private const val CARDS_PER_ROUND = 5

private fun buildCards(target: Char): List<HuntCard> {
    val targetForm = if (Random.nextBoolean()) target.uppercaseChar() else target.lowercaseChar()
    val distractorLetters = ALPHABET.filter { it != target.uppercaseChar() }.shuffled().take(CARDS_PER_ROUND - 1)
    val distractorForms = distractorLetters.map { if (Random.nextBoolean()) it.uppercaseChar() else it.lowercaseChar() }
    val cards = (listOf(targetForm to true) + distractorForms.map { it to false })
        .mapIndexed { index, (letter, isTarget) -> HuntCard(index, letter, isTarget) }
    return cards.shuffled()
}

/**
 * Find the Sound (Phonics Hunt): a phonics sound plays, five letter cards are scattered
 * around the activity area, and the child taps or drags the one that makes that sound
 * into the basket. Same scattered-choice design as "Find the Letter" in Module 1.
 */
@Composable
fun LetterHuntScreen(audio: AudioManager, onComplete: () -> Unit, onBack: () -> Unit) {
    // Freshly shuffled each time the screen is entered, not just once per app launch.
    val huntRounds = remember { LettersBank.phonicsItems.shuffled().take(10) }
    var roundIndex by remember { mutableStateOf(0) }
    var cards by remember(roundIndex) { mutableStateOf(buildCards(huntRounds[roundIndex].letter)) }
    var feedback by remember { mutableStateOf<AnswerFeedback>(AnswerFeedback.None) }
    var lockInput by remember { mutableStateOf(false) }
    var lastWrongId by remember { mutableStateOf<Int?>(null) }
    var finished by remember { mutableStateOf(false) }

    val round = huntRounds[roundIndex]
    val target = round.letter

    val dropState = rememberDropBasketState<Int>(roundIndex)
    var containerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val scope = rememberCoroutineScope()

    fun speakPrompt() = audio.playLetterSound(target)

    var hasIntroduced by remember { mutableStateOf(false) }
    LaunchedEffect(roundIndex) {
        lastWrongId = null
        if (!hasIntroduced) {
            hasIntroduced = true
            audio.playRecordedPrompt("Lets search the letter in the farm!")
            delay(900)
        }
        speakPrompt()
    }

    fun evaluate(cardId: Int) {
        if (lockInput || feedback is AnswerFeedback.Incorrect) return
        val card = cards.firstOrNull { it.id == cardId } ?: return
        if (card.isTarget) {
            lockInput = true
            dropState.reset()
            feedback = AnswerFeedback.Correct(Praise.randomCorrect())
            scope.launch {
                audio.playCorrectAnswerSequence(target = listOf(AudioItem.Word(round.word)))
                feedback = AnswerFeedback.None
                lockInput = false
                if (roundIndex == huntRounds.lastIndex) {
                    audio.playSfx(Sfx.HARVEST)
                    finished = true
                } else {
                    roundIndex += 1
                }
            }
        } else {
            audio.playSfx(Sfx.INCORRECT)
            lastWrongId = cardId
            feedback = AnswerFeedback.Incorrect(Praise.randomEncouragement())
            dropState.reset()
        }
    }

    LaunchedEffect(feedback) {
        if (feedback is AnswerFeedback.Incorrect) {
            delay(900)
            feedback = AnswerFeedback.None
            lastWrongId = null
        }
    }

    ActivityScaffold(
        title = "Find the Sound",
        onBack = onBack,
        onReplayInstructions = { speakPrompt() },
        feedback = feedback,
        audio = audio
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val metrics = activityLayoutMetrics(maxWidth, maxHeight)
            val density = LocalDensity.current
            val cardSize = metrics.chipSize
            val basketSize = if (metrics.compactWidth || metrics.compactHeight) 110.dp else 140.dp
            val hitRadiusPx = with(density) { maxOf(48.dp.toPx(), cardSize.toPx() * 0.9f) }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = metrics.horizontalPadding, vertical = metrics.verticalPadding),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "Round ${roundIndex + 1} of ${huntRounds.size}",
                    style = if (metrics.compactHeight) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge
                )
                Text(
                    "Listen and find the letter that makes the sound",
                    style = if (metrics.compactHeight) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = metrics.spacing)
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .onGloballyPositioned { containerCoords = it }
                        .dropBasketGestures(
                            state = dropState,
                            candidateKeys = cards.map { it.id }.toSet(),
                            hitRadiusPx = hitRadiusPx,
                            locked = lockInput || feedback is AnswerFeedback.Incorrect,
                            onDrop = { id -> evaluate(id) }
                        )
                ) {
                    ScatteredChoiceArea(
                        count = cards.size,
                        itemSize = cardSize,
                        seed = roundIndex,
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxSize()
                            .padding(bottom = basketSize + 24.dp)
                    ) { index ->
                        val card = cards[index]
                        DraggableItem(key = card.id, state = dropState, containerCoords = containerCoords) {
                            LetterChip(
                                letter = card.letter,
                                size = cardSize,
                                state = when {
                                    card.isTarget && feedback is AnswerFeedback.Correct -> ChoiceState.CORRECT
                                    dropState.draggingKey == card.id -> ChoiceState.SELECTED
                                    lastWrongId == card.id -> ChoiceState.WRONG
                                    else -> ChoiceState.IDLE
                                },
                                enabled = !lockInput,
                                onClick = { evaluate(card.id) }
                            )
                        }
                    }

                    DropTargetAnchor(
                        state = dropState,
                        containerCoords = containerCoords,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp)
                    ) {
                        BasketDropTarget(
                            state = if (dropState.isHoveringTarget) ChoiceState.SELECTED else ChoiceState.IDLE,
                            size = basketSize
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
private fun LetterHuntScreenPreview() {
    SgbReadTheme {
        LetterHuntScreen(audio = AudioManager.getInstance(LocalContext.current), onComplete = {}, onBack = {})
    }
}
