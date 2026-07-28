package com.sgbread.app.screens.module2

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sgbread.app.audio.AudioItem
import com.sgbread.app.audio.AudioManager
import com.sgbread.app.audio.Sfx
import com.sgbread.app.audio.playCorrectAnswerSequence
import com.sgbread.app.data.LettersBank
import com.sgbread.app.data.Praise
import com.sgbread.app.data.PhonicsItem
import com.sgbread.app.ui.components.ActivityCompleteOverlay
import com.sgbread.app.ui.components.ActivityScaffold
import com.sgbread.app.ui.components.AnswerFeedback
import com.sgbread.app.ui.components.ChoiceState
import com.sgbread.app.ui.components.LetterChip
import com.sgbread.app.ui.components.PictureChoiceCard
import com.sgbread.app.ui.components.activityLayoutMetrics
import com.sgbread.app.ui.components.borderColor
import com.sgbread.app.ui.theme.CreamWhite
import com.sgbread.app.ui.theme.SgbReadTheme
import com.sgbread.app.ui.theme.SunOrange
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val LETTER_PREFIX = "T:"
private const val SOUND_PREFIX = "S:"
private const val PAIRS_PER_ROUND = 5
private const val ROUND_COUNT = 4

/** A tappable tile representing "this letter's sound" rather than the letter itself --
 * visually matches [LetterChip]'s chrome so the two columns read as one consistent
 * interaction pattern, but shows a speaker icon since the letter itself isn't revealed. */
@Composable
private fun SoundTile(
    state: ChoiceState,
    size: androidx.compose.ui.unit.Dp,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .background(CreamWhite, RoundedCornerShape(14.dp))
            .border(3.dp, state.borderColor(), RoundedCornerShape(14.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Sound", modifier = Modifier.size(size * 0.45f))
    }
}

/**
 * Match the Letter and Sound (Phonics Match): the child drags a line from each letter to
 * the sound tile that matches it, same drag-connect mechanic as Module 1's Match the
 * Letters. Every audio cue here is the letter's phonetic sound, never its name.
 */
@Composable
fun TapLetterScreen(audio: AudioManager, onComplete: () -> Unit, onBack: () -> Unit) {
    // Freshly shuffled each time the screen is entered, so replays don't always start on A-C.
    val rounds = remember { LettersBank.phonicsItems.shuffled().take(PAIRS_PER_ROUND * ROUND_COUNT).chunked(PAIRS_PER_ROUND) }
    var roundIndex by remember { mutableStateOf(0) }
    val matchTargets = rounds[roundIndex]
    val letters = remember(roundIndex) { matchTargets.map { it.letter }.shuffled() }
    val sounds = remember(roundIndex) { matchTargets.map { it.letter }.shuffled() }
    val currentKeys = remember(roundIndex) {
        (letters.map { "$LETTER_PREFIX$it" } + sounds.map { "$SOUND_PREFIX$it" }).toSet()
    }

    var matched by remember { mutableStateOf(setOf<Char>()) }
    var feedback by remember { mutableStateOf<AnswerFeedback>(AnswerFeedback.None) }
    var reveal by remember { mutableStateOf<PhonicsItem?>(null) }
    var finished by remember { mutableStateOf(false) }
    var lastWrongPair by remember { mutableStateOf<Pair<Char, Char>?>(null) }

    var dragFromKey by remember { mutableStateOf<String?>(null) }
    var dragCurrentPos by remember { mutableStateOf<Offset?>(null) }
    val chipPositions = remember { mutableMapOf<String, Offset>() }
    var containerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val scope = rememberCoroutineScope()

    fun instructions() = audio.playRecordedPrompt("Tap a letter and match it with its sound.", rate = 0.9f)
    LaunchedEffect(Unit) { instructions() }

    fun evaluate(letter: Char, soundLetter: Char) {
        if (feedback !is AnswerFeedback.None) return
        if (letter == soundLetter) {
            val item = matchTargets.first { it.letter == letter }
            matched = matched + letter
            reveal = item
            feedback = AnswerFeedback.Correct(Praise.randomCorrect())
            // Reveal card stays up for exactly as long as the audio sequence takes.
            scope.launch {
                audio.playCorrectAnswerSequence(
                    target = listOf(AudioItem.LetterSound(item.letter), AudioItem.Word(item.word))
                )
                feedback = AnswerFeedback.None
                reveal = null
                if (matched.size == matchTargets.size) {
                    if (roundIndex == rounds.size - 1) {
                        audio.playSfx(Sfx.HARVEST)
                        finished = true
                    } else {
                        roundIndex += 1
                        matched = emptySet()
                    }
                }
            }
        } else {
            audio.playSfx(Sfx.INCORRECT)
            lastWrongPair = letter to soundLetter
            feedback = AnswerFeedback.Incorrect("Try again!")
        }
    }

    LaunchedEffect(feedback) {
        if (feedback is AnswerFeedback.Incorrect) {
            delay(900)
            feedback = AnswerFeedback.None
            lastWrongPair = null
        }
    }

    ActivityScaffold(
        title = "Match the Letter and Sound",
        onBack = onBack,
        onReplayInstructions = { instructions() },
        feedback = feedback,
        audio = audio
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val metrics = activityLayoutMetrics(maxWidth, maxHeight)
            val reservedForHeader = if (metrics.compactHeight) 60.dp else 80.dp
            val availableForChips = maxHeight - reservedForHeader
            val maxChipHeight = ((availableForChips - metrics.spacing * (PAIRS_PER_ROUND - 1)) / PAIRS_PER_ROUND)
                .coerceAtLeast(metrics.chipSize)
            val bigChipSize = (metrics.chipSize * 1.7f).coerceIn(metrics.chipSize, maxChipHeight)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "Tap a letter and match it with its sound",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
                Text(
                    "Round ${roundIndex + 1} of ${rounds.size}",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(bottom = 4.dp)
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(top = 4.dp)
                        .onGloballyPositioned { containerCoords = it }
                        .pointerInput(roundIndex, matched, bigChipSize) {
                            val hitRadius = maxOf(42.dp.toPx(), bigChipSize.toPx() * 0.8f)

                            fun closestUnmatched(prefix: String, near: Offset): Map.Entry<String, Offset>? =
                                chipPositions.entries
                                    .filter { (key, _) -> key.startsWith(prefix) && key in currentKeys && key.substring(2)[0] !in matched }
                                    .minByOrNull { (_, pos) -> (pos - near).getDistance() }

                            detectDragGestures(
                                onDragStart = { offset ->
                                    val nearest = chipPositions.entries
                                        .filter { (key, _) -> key in currentKeys && key.substring(2)[0] !in matched }
                                        .minByOrNull { (_, pos) -> (pos - offset).getDistance() }
                                    if (nearest != null && (nearest.value - offset).getDistance() < hitRadius) {
                                        dragFromKey = nearest.key
                                        dragCurrentPos = offset
                                        audio.playLetterSound(nearest.key.substring(2)[0])
                                    }
                                },
                                onDrag = { _, dragAmount ->
                                    if (dragFromKey != null) {
                                        dragCurrentPos = (dragCurrentPos ?: Offset.Zero) + dragAmount
                                    }
                                },
                                onDragEnd = {
                                    val fromKey = dragFromKey
                                    val endPos = dragCurrentPos
                                    if (fromKey != null && endPos != null) {
                                        val fromIsLetter = fromKey.startsWith(LETTER_PREFIX)
                                        val targetPrefix = if (fromIsLetter) SOUND_PREFIX else LETTER_PREFIX
                                        val nearestTarget = closestUnmatched(targetPrefix, endPos)
                                        if (nearestTarget != null && (nearestTarget.value - endPos).getDistance() < hitRadius) {
                                            val fromLetter = fromKey.substring(2)[0]
                                            val toLetter = nearestTarget.key.substring(2)[0]
                                            if (fromIsLetter) evaluate(fromLetter, toLetter) else evaluate(toLetter, fromLetter)
                                        }
                                    }
                                    dragFromKey = null
                                    dragCurrentPos = null
                                },
                                onDragCancel = {
                                    dragFromKey = null
                                    dragCurrentPos = null
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(
                            modifier = Modifier.fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            letters.forEach { c ->
                                val isMatched = c in matched
                                val key = "$LETTER_PREFIX$c"
                                LetterChip(
                                    letter = if (isMatched) ' ' else c,
                                    size = bigChipSize,
                                    fontSize = (bigChipSize.value * 0.48f).sp,
                                    state = when {
                                        isMatched -> ChoiceState.CORRECT
                                        dragFromKey == key -> ChoiceState.SELECTED
                                        lastWrongPair?.first == c -> ChoiceState.WRONG
                                        else -> ChoiceState.IDLE
                                    },
                                    enabled = !isMatched,
                                    modifier = Modifier.onGloballyPositioned { coords ->
                                        val container = containerCoords ?: return@onGloballyPositioned
                                        val center = Offset(coords.size.width / 2f, coords.size.height / 2f)
                                        chipPositions[key] = container.localPositionOf(coords, center)
                                    }
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            sounds.forEach { c ->
                                val isMatched = c in matched
                                val key = "$SOUND_PREFIX$c"
                                SoundTile(
                                    state = when {
                                        isMatched -> ChoiceState.CORRECT
                                        dragFromKey == key -> ChoiceState.SELECTED
                                        lastWrongPair?.second == c -> ChoiceState.WRONG
                                        else -> ChoiceState.IDLE
                                    },
                                    size = bigChipSize,
                                    onClick = { audio.playLetterSound(c) },
                                    modifier = Modifier.onGloballyPositioned { coords ->
                                        val container = containerCoords ?: return@onGloballyPositioned
                                        val center = Offset(coords.size.width / 2f, coords.size.height / 2f)
                                        chipPositions[key] = container.localPositionOf(coords, center)
                                    }
                                )
                            }
                        }
                    }

                    Canvas(modifier = Modifier.matchParentSize()) {
                        val from = dragFromKey?.let { chipPositions[it] }
                        val to = dragCurrentPos
                        if (from != null && to != null) {
                            drawLine(SunOrange, from, to, strokeWidth = 10f, cap = StrokeCap.Round)
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = reveal != null,
                modifier = Modifier.align(Alignment.Center)
            ) {
                reveal?.let { item ->
                    PictureChoiceCard(image = item.image, label = item.word, imageSize = metrics.choiceImageSize, onClick = {})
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
private fun TapLetterScreenPreview() {
    SgbReadTheme {
        TapLetterScreen(audio = AudioManager.getInstance(LocalContext.current), onComplete = {}, onBack = {})
    }
}
