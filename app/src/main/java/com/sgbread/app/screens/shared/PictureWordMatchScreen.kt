package com.sgbread.app.screens.shared

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.sgbread.app.audio.AudioManager
import com.sgbread.app.audio.Sfx
import com.sgbread.app.data.FarmIconKey
import com.sgbread.app.data.Praise
import com.sgbread.app.ui.components.ActivityCompleteOverlay
import com.sgbread.app.ui.components.ActivityScaffold
import com.sgbread.app.ui.components.AnswerFeedback
import com.sgbread.app.ui.components.TwoPaneActivityBody
import com.sgbread.app.ui.components.activityLayoutMetrics
import com.sgbread.app.ui.icons.FarmIcon
import com.sgbread.app.ui.theme.IncorrectRed
import com.sgbread.app.ui.theme.SunOrange
import com.sgbread.app.util.rememberChoicesAvoidingRepeat
import kotlinx.coroutines.delay

/** One round's picture + correct spelling for the shared Picture-to-Word Match mechanic.
 * [pattern], when set (a digraph like "ch"), is highlighted inside [word] after a correct
 * answer and gets its own sound played before the word -- used by the Module 4 wrapper;
 * Module 3's CVC wrapper leaves it null. */
data class MatchWordItem(
    val word: String,
    val pattern: String? = null,
    val icon: FarmIconKey? = null,
    val image: Int? = null
)

@Composable
private fun HighlightedWord(word: String, pattern: String?, style: TextStyle) {
    val index = pattern?.let { word.indexOf(it, ignoreCase = true) } ?: -1
    if (pattern == null || index < 0) {
        Text(word, style = style)
        return
    }
    val annotated = buildAnnotatedString {
        append(word.substring(0, index))
        withStyle(SpanStyle(color = SunOrange, fontWeight = FontWeight.ExtraBold)) {
            append(word.substring(index, index + pattern.length))
        }
        append(word.substring(index + pattern.length))
    }
    Text(annotated, style = style)
}

/**
 * Look at the picture, choose the correct word. Shared by Module 3 (CVC words, believable
 * one-letter-different distractors) and Module 4 (digraph words, with the digraph
 * highlighted and sounded out after a correct answer) so both reuse one mechanic instead
 * of duplicating it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PictureWordMatchScreen(
    title: String,
    words: List<MatchWordItem>,
    audio: AudioManager,
    onComplete: () -> Unit,
    onBack: () -> Unit
) {
    // Freshly shuffled each time the screen is entered, not just once per app launch.
    val rounds = remember { words.distinctBy { it.word }.shuffled().take(10) }
    var roundIndex by remember { mutableStateOf(0) }
    var feedback by remember { mutableStateOf<AnswerFeedback>(AnswerFeedback.None) }
    var wrongWord by remember { mutableStateOf<String?>(null) }
    var pendingPraise by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var revealedCorrect by remember { mutableStateOf(false) }

    val round = rounds[roundIndex]
    val roundChoiceWords = remember(roundIndex) {
        val distractors = rounds.filter { it.word != round.word }.shuffled().take(1).map { it.word }
        distractors + round.word
    }
    val choices = rememberChoicesAvoidingRepeat(roundIndex, roundChoiceWords, round.word)

    fun speakWord() = audio.playWord(round.word, rate = 0.85f)

    var hasIntroduced by remember { mutableStateOf(false) }
    LaunchedEffect(roundIndex) {
        wrongWord = null
        revealedCorrect = false
        if (!hasIntroduced) {
            hasIntroduced = true
            audio.playRecordedPrompt("Tap the picture!")
            delay(900)
        }
        speakWord()
    }

    fun onPick(word: String) {
        if (feedback !is AnswerFeedback.None || pendingPraise) return
        if (word == round.word) {
            revealedCorrect = true
            // Correct-answer confirmation: the digraph's sound (if any), then the whole word.
            if (round.pattern != null) audio.playDigraphSound(round.pattern)
            audio.playWord(round.word, rate = 0.9f)
            pendingPraise = true
        } else {
            audio.playSfx(Sfx.INCORRECT)
            wrongWord = word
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
            delay(1400)
            feedback = AnswerFeedback.None
            if (roundIndex == rounds.lastIndex) {
                audio.playSfx(Sfx.HARVEST)
                finished = true
            } else {
                roundIndex += 1
            }
        } else if (current is AnswerFeedback.Incorrect) {
            delay(900)
            feedback = AnswerFeedback.None
        }
    }

    ActivityScaffold(
        title = title,
        onBack = onBack,
        onReplayInstructions = { speakWord() },
        feedback = feedback,
        audio = audio
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val metrics = activityLayoutMetrics(maxWidth, maxHeight)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = metrics.horizontalPadding, vertical = metrics.verticalPadding),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Word ${roundIndex + 1} of ${rounds.size}", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Look at the picture and choose the correct word",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = metrics.spacing)
                )
                TwoPaneActivityBody(
                    metrics = metrics,
                    modifier = Modifier.weight(1f),
                    question = {
                        if (round.image != null) {
                            Image(
                                painter = painterResource(round.image),
                                contentDescription = round.word,
                                modifier = Modifier
                                    .size(metrics.largePictureSize)
                                    .clickable { speakWord() },
                                contentScale = ContentScale.Fit
                            )
                        } else if (round.icon != null) {
                            FarmIcon(
                                round.icon,
                                modifier = Modifier
                                    .size(metrics.largePictureSize)
                                    .clickable { speakWord() }
                            )
                        }
                    },
                    choices = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(metrics.gridSpacing),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            choices.forEach { word ->
                                OutlinedButton(
                                    onClick = { onPick(word) },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (wrongWord == word) IncorrectRed.copy(alpha = 0.2f) else androidx.compose.ui.graphics.Color.White
                                    )
                                ) {
                                    Text(word, style = MaterialTheme.typography.titleLarge)
                                }
                            }
                        }
                        if (revealedCorrect) {
                            HighlightedWord(
                                word = round.word,
                                pattern = round.pattern,
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold)
                            )
                        }
                    }
                )
            }
        }

        if (finished) {
            ActivityCompleteOverlay(onContinue = onComplete)
        }
    }
}
