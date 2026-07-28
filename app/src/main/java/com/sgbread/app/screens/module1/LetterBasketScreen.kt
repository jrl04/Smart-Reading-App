package com.sgbread.app.screens.module1

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sgbread.app.audio.AudioItem
import com.sgbread.app.audio.AudioManager
import com.sgbread.app.audio.Sfx
import com.sgbread.app.audio.playCorrectAnswerSequence
import com.sgbread.app.data.LettersBank
import com.sgbread.app.data.PhonicsItem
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
import com.sgbread.app.ui.theme.CreamWhite
import com.sgbread.app.ui.theme.SgbReadTheme
import com.sgbread.app.ui.theme.SoilBrown
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

/** One of the five scattered cards for a round: either a match for the target letter
 * (uppercase or lowercase) or a distractor. [id] is a stable per-round identity used for
 * drag/position tracking, independent of which letter it happens to show. */
private data class HuntCard(val id: Int, val letter: Char, val isTarget: Boolean, val found: Boolean = false)

private const val CARDS_PER_ROUND = 5

private fun buildCards(target: PhonicsItem): List<HuntCard> {
    // Always both cases of the target letter, so the child practices recognizing it either way.
    val targetForms = listOf(target.letter.uppercaseChar(), target.letter.lowercaseChar())
    val distractorLetters = LettersBank.phonicsItems
        .filter { it.letter != target.letter }
        .shuffled()
        .take(CARDS_PER_ROUND - targetForms.size)
        .map { it.letter }
    val distractorForms = distractorLetters.map { if (Random.nextBoolean()) it.uppercaseChar() else it.lowercaseChar() }
    val cards = (targetForms.map { it to true } + distractorForms.map { it to false })
        .mapIndexed { index, (letter, isTarget) -> HuntCard(index, letter, isTarget) }
    return cards.shuffled()
}

@Composable
private fun TargetHeader(target: PhonicsItem, foundCount: Int, targetTotal: Int, audio: AudioManager) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Find:", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        LetterChip(
            letter = target.letter,
            size = 56.dp,
            onClick = { audio.playLetterName(target.letter) }
        )
        Text(
            "Found $foundCount of $targetTotal",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * Find the Letter: a target letter is shown at the top, five cards (mixing both cases of
 * the target with distractors) are scattered around the activity area, and the child taps
 * or drags every matching card into the basket. Wrong cards give gentle feedback and stay
 * in play; the round ends once both the uppercase and lowercase target forms are found.
 */
@Composable
fun LetterBasketScreen(audio: AudioManager, onComplete: () -> Unit, onBack: () -> Unit) {
    // Freshly shuffled each time the screen is entered, so replays don't always start on A-H.
    val basketRounds = remember { LettersBank.phonicsItems.shuffled().take(8) }
    var roundIndex by remember { mutableStateOf(0) }
    val target = basketRounds[roundIndex]
    var cards by remember(roundIndex) { mutableStateOf(buildCards(target)) }

    var feedback by remember { mutableStateOf<AnswerFeedback>(AnswerFeedback.None) }
    var lockInput by remember { mutableStateOf(false) }
    var lastWrongId by remember { mutableStateOf<Int?>(null) }
    var finished by remember { mutableStateOf(false) }
    var wordPopupVisible by remember { mutableStateOf(false) }

    val targetTotal = cards.count { it.isTarget }
    val foundCount = cards.count { it.isTarget && it.found }

    val dropState = rememberDropBasketState<Int>(roundIndex)
    var containerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val scope = rememberCoroutineScope()

    fun instructions() = audio.playRecordedPrompt("Find all the matching letters.", rate = 0.9f)
    LaunchedEffect(Unit) { instructions() }
    LaunchedEffect(roundIndex) { audio.playLetterName(target.letter) }

    fun evaluate(cardId: Int) {
        // Also blocks re-firing while a wrong-answer flash is still showing, not just while
        // the round-ending word popup is up -- otherwise rapid mis-taps queue repeat SFX.
        if (lockInput || feedback is AnswerFeedback.Incorrect) return
        val card = cards.firstOrNull { it.id == cardId && !it.found } ?: return
        if (card.isTarget) {
            audio.playSfx(Sfx.CORRECT)
            cards = cards.map { if (it.id == cardId) it.copy(found = true) else it }
            dropState.reset()
            if (cards.none { it.isTarget && !it.found }) {
                lockInput = true
                wordPopupVisible = true
                // Popup stays up for exactly as long as the audio sequence takes.
                scope.launch {
                    audio.playCorrectAnswerSequence(target = listOf(AudioItem.Word(target.word)))
                    wordPopupVisible = false
                    lockInput = false
                    if (roundIndex == basketRounds.size - 1) {
                        audio.playSfx(Sfx.HARVEST)
                        finished = true
                    } else {
                        roundIndex += 1
                    }
                }
            }
        } else {
            audio.playSfx(Sfx.INCORRECT)
            lastWrongId = cardId
            feedback = AnswerFeedback.Incorrect("Try another letter!")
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
        title = "Find the Letter",
        onBack = onBack,
        onReplayInstructions = { instructions() },
        feedback = feedback,
        audio = audio
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val metrics = activityLayoutMetrics(maxWidth, maxHeight)
            val density = LocalDensity.current
            val cardSize = metrics.chipSize
            val basketSize = if (metrics.compactWidth || metrics.compactHeight) 120.dp else 150.dp
            val hitRadiusPx = with(density) { maxOf(48.dp.toPx(), cardSize.toPx() * 0.9f) }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = metrics.horizontalPadding, vertical = metrics.verticalPadding),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "Round ${roundIndex + 1} of ${basketRounds.size}",
                    style = MaterialTheme.typography.labelMedium
                )
                TargetHeader(target = target, foundCount = foundCount, targetTotal = targetTotal, audio = audio)

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .onGloballyPositioned { containerCoords = it }
                        .dropBasketGestures(
                            state = dropState,
                            candidateKeys = cards.filter { !it.found }.map { it.id }.toSet(),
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
                            if (!card.found) {
                                LetterChip(
                                    letter = card.letter,
                                    size = cardSize,
                                    state = when {
                                        dropState.draggingKey == card.id -> ChoiceState.SELECTED
                                        lastWrongId == card.id -> ChoiceState.WRONG
                                        else -> ChoiceState.IDLE
                                    },
                                    onClick = { evaluate(card.id) }
                                )
                            }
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

            AnimatedVisibility(
                visible = wordPopupVisible,
                enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)),
                exit = scaleOut(),
                modifier = Modifier.matchParentSize()
            ) {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color(0x99000000)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .background(CreamWhite, RoundedCornerShape(28.dp))
                            .padding(if (metrics.compactHeight) 16.dp else 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Image(
                            painter = painterResource(target.image),
                            contentDescription = target.word,
                            modifier = Modifier.size(metrics.pictureSize),
                            contentScale = ContentScale.Fit
                        )
                        Text(
                            "\"${target.letter}\" is for \"${target.word}\"",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = SoilBrown,
                            modifier = Modifier.padding(top = metrics.gridSpacing)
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
private fun LetterBasketScreenPreview() {
    SgbReadTheme {
        LetterBasketScreen(audio = AudioManager.getInstance(LocalContext.current), onComplete = {}, onBack = {})
    }
}
