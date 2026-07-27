package com.sgbread.app.screens.module1

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.sgbread.app.audio.AudioManager
import com.sgbread.app.audio.Sfx
import com.sgbread.app.data.LettersBank
import com.sgbread.app.ui.components.ActivityCompleteOverlay
import com.sgbread.app.ui.components.ActivityScaffold
import com.sgbread.app.ui.components.ResponsiveColumn
import com.sgbread.app.ui.components.activityLayoutMetrics
import com.sgbread.app.ui.theme.CreamWhite
import com.sgbread.app.ui.theme.RiceGreenDark
import com.sgbread.app.ui.theme.SgbReadTheme
import com.sgbread.app.ui.theme.SoilBrown
import com.sgbread.app.ui.theme.TextBrown
import kotlinx.coroutines.delay

private const val SAMPLE_GRID = 18
// Requires most of the glyph's interior to be covered (not just a rough scribble)
// before the trace counts as complete.
private const val COMPLETION_THRESHOLD = 0.9f
private const val LETTER_POPUP_MS = 1900L

/** The traceable region of a glyph: its filled outline plus a grid of interior sample
 * points used to measure how much of the letter the child has actually covered. */
private data class GlyphMask(
    val outline: Path,
    val samplePoints: List<Offset>,
    val revealRadius: Float,
    val brushWidth: Float
)

private fun buildGlyphMask(glyph: Char, width: Float, height: Float): GlyphMask? {
    if (width <= 0f || height <= 0f) return null
    val minDim = minOf(width, height)
    val paint = android.graphics.Paint().apply {
        isAntiAlias = true
        textSize = minDim * 0.7f
        textAlign = android.graphics.Paint.Align.CENTER
        isFakeBoldText = true
    }
    val outline = android.graphics.Path()
    paint.getTextPath(glyph.toString(), 0, 1, width / 2f, height * 0.72f, outline)
    val bounds = android.graphics.RectF()
    outline.computeBounds(bounds, true)
    val clipBounds = android.graphics.Region(0, 0, width.toInt().coerceAtLeast(1), height.toInt().coerceAtLeast(1))
    val region = android.graphics.Region().apply { setPath(outline, clipBounds) }

    val points = mutableListOf<Offset>()
    for (row in 0 until SAMPLE_GRID) {
        for (col in 0 until SAMPLE_GRID) {
            val x = bounds.left + (bounds.right - bounds.left) * (col + 0.5f) / SAMPLE_GRID
            val y = bounds.top + (bounds.bottom - bounds.top) * (row + 0.5f) / SAMPLE_GRID
            if (region.contains(x.toInt(), y.toInt())) points.add(Offset(x, y))
        }
    }
    if (points.isEmpty()) return null
    return GlyphMask(
        outline = outline.asComposePath(),
        samplePoints = points,
        revealRadius = minDim * 0.07f,
        brushWidth = minDim * 0.16f
    )
}

/**
 * One traceable practice box for a single glyph (either the upper or lower form). Tracks
 * its own ink/coverage independently so the uppercase and lowercase boxes never interfere
 * with each other. Completion can be reached either automatically (coverage crosses the
 * threshold mid-stroke) or via the external Check button ([checkSignal]); the external
 * Clear button ([clearSignal]) wipes this box's ink without affecting the other one.
 */
@Composable
private fun TraceCanvas(
    glyph: Char,
    stateKey: Any?,
    done: Boolean,
    clearSignal: Int,
    checkSignal: Int,
    onFirstTouch: () -> Unit,
    onCompleted: () -> Unit,
    onCheckIncomplete: () -> Unit,
    canvasBoxSize: Dp,
    modifier: Modifier = Modifier
) {
    var strokes by remember(stateKey) { mutableStateOf(listOf<List<Offset>>()) }
    var currentStroke by remember(stateKey) { mutableStateOf(listOf<Offset>()) }
    var canvasSize by remember(stateKey) { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(clearSignal) {
        if (clearSignal > 0) {
            strokes = emptyList()
            currentStroke = emptyList()
        }
    }

    val glyphMask = remember(stateKey, canvasSize) {
        buildGlyphMask(glyph, canvasSize.width.toFloat(), canvasSize.height.toFloat())
    }
    val revealed = remember(glyphMask, clearSignal) {
        mutableStateListOf<Boolean>().apply { repeat(glyphMask?.samplePoints?.size ?: 0) { add(false) } }
    }

    fun coverage(): Float {
        val mask = glyphMask ?: return 0f
        if (mask.samplePoints.isEmpty()) return 0f
        return revealed.count { it } / mask.samplePoints.size.toFloat()
    }

    LaunchedEffect(checkSignal) {
        if (checkSignal > 0 && !done) {
            if (coverage() >= COMPLETION_THRESHOLD) onCompleted() else onCheckIncomplete()
        }
    }

    Canvas(
        modifier = modifier
            .size(canvasBoxSize)
            .onSizeChanged { canvasSize = it }
            .pointerInput(stateKey, canvasSize) {
                detectDragGestures(
                    onDragStart = { offset ->
                        if (strokes.isEmpty() && currentStroke.isEmpty()) onFirstTouch()
                        currentStroke = listOf(offset)
                    },
                    onDrag = { change, _ ->
                        val point = change.position
                        currentStroke = currentStroke + point
                        val mask = glyphMask
                        if (mask != null && !done && mask.samplePoints.isNotEmpty()) {
                            var newlyRevealed = false
                            for (i in mask.samplePoints.indices) {
                                if (!revealed[i] && (mask.samplePoints[i] - point).getDistance() < mask.revealRadius) {
                                    revealed[i] = true
                                    newlyRevealed = true
                                }
                            }
                            if (newlyRevealed && coverage() >= COMPLETION_THRESHOLD) {
                                onCompleted()
                            }
                        }
                    },
                    onDragEnd = {
                        if (currentStroke.isNotEmpty()) {
                            strokes = strokes + listOf(currentStroke)
                            currentStroke = emptyList()
                        }
                    },
                    onDragCancel = {
                        if (currentStroke.isNotEmpty()) {
                            strokes = strokes + listOf(currentStroke)
                            currentStroke = emptyList()
                        }
                    }
                )
            }
    ) {
        drawRoundRect(CreamWhite, cornerRadius = CornerRadius(20f, 20f))
        val mask = glyphMask
        val nativeCanvas = drawContext.canvas.nativeCanvas
        val guidePaint = Paint().asFrameworkPaint().apply {
            isAntiAlias = true
            textSize = size.minDimension * 0.7f
            color = android.graphics.Color.argb(70, 74, 52, 35)
            textAlign = android.graphics.Paint.Align.CENTER
            isFakeBoldText = true
        }
        nativeCanvas.drawText(glyph.toString(), size.width / 2f, size.height * 0.72f, guidePaint)
        if (mask != null) {
            clipPath(mask.outline) {
                (strokes + listOf(currentStroke)).forEach { stroke ->
                    if (stroke.size > 1) {
                        val revealPath = Path().apply {
                            moveTo(stroke.first().x, stroke.first().y)
                            stroke.drop(1).forEach { lineTo(it.x, it.y) }
                        }
                        drawPath(
                            revealPath,
                            RiceGreenDark,
                            style = Stroke(width = mask.brushWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TraceLetterScreen(audio: AudioManager, onComplete: () -> Unit, onBack: () -> Unit) {
    // Freshly shuffled each time the screen is entered, so replays don't always start on A-F.
    val traceLetters = remember { LettersBank.phonicsItems.shuffled().take(10) }
    var letterIndex by remember { mutableStateOf(0) }
    var upperDone by remember { mutableStateOf(false) }
    var lowerDone by remember { mutableStateOf(false) }
    var upperClearSignal by remember { mutableIntStateOf(0) }
    var lowerClearSignal by remember { mutableIntStateOf(0) }
    var upperCheckSignal by remember { mutableIntStateOf(0) }
    var lowerCheckSignal by remember { mutableIntStateOf(0) }
    var letterPopupVisible by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }

    val item = traceLetters[letterIndex]
    val upperGlyph = item.letter.uppercaseChar()
    val lowerGlyph = item.letter.lowercaseChar()

    // Manual replay gives the recorded letter name without revealing the reward word.
    fun speakCurrent() {
        audio.playLetterName(item.letter)
    }

    // Completion repeats the recorded letter name, then reveals its vocabulary word.
    fun speakCompletion() {
        audio.speakLetterNameThenWord(item.letter, item.word, rate = 0.85f)
    }

    var hasIntroduced by remember { mutableStateOf(false) }

    LaunchedEffect(letterIndex) {
        upperDone = false
        lowerDone = false
        letterPopupVisible = false
        if (!hasIntroduced) {
            hasIntroduced = true
            audio.playRecordedPrompt("Trace Letter!")
            delay(900)
        }
        // Only the letter's name is given up front -- the word is revealed after both
        // forms are traced, so it doesn't give the answer away early.
        audio.playLetterName(item.letter)
    }

    // Advance only once BOTH the uppercase and lowercase forms have been traced.
    LaunchedEffect(upperDone, lowerDone) {
        if (upperDone && lowerDone && !letterPopupVisible) {
            audio.playSfx(Sfx.CORRECT)
            speakCompletion()
            letterPopupVisible = true
        }
    }

    LaunchedEffect(letterPopupVisible) {
        if (letterPopupVisible) {
            delay(LETTER_POPUP_MS)
            letterPopupVisible = false
            if (letterIndex == traceLetters.lastIndex) {
                audio.playSfx(Sfx.HARVEST)
                finished = true
            } else {
                letterIndex += 1
            }
        }
    }

    ActivityScaffold(
        title = "Trace the Letter",
        onBack = onBack,
        onReplayInstructions = { speakCurrent() },
        audio = audio
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val metrics = activityLayoutMetrics(maxWidth, maxHeight)
            // Two canvases sit side by side in one Row, so their combined width (plus the
            // Row's spacing) must fit inside the screen's content width even at the common
            // 360dp reference width -- 170dp x2 + spacing overflows there, so a mid-tier
            // size is needed between the compact and full sizes.
            val canvasBoxSize = when {
                metrics.compactWidth || metrics.compactHeight -> 130.dp
                maxWidth < 400.dp -> 145.dp
                else -> 170.dp
            }
            ResponsiveColumn(
                metrics = metrics,
                modifier = Modifier.padding(padding),
                verticalArrangement = Arrangement.spacedBy(if (metrics.compactHeight) 4.dp else 10.dp),
                verticalPadding = if (metrics.compactHeight) 2.dp else 8.dp
            ) {
                Text(
                    "Letter ${letterIndex + 1} of ${traceLetters.size}",
                    style = if (metrics.compactHeight) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyMedium
                )
                Text(
                    "${upperGlyph} ${lowerGlyph}",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextBrown
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(if (metrics.compactWidth) 12.dp else 20.dp, Alignment.CenterHorizontally)
                ) {
                    // weight(1f) bounds each half to a fixed share of the row's width, so
                    // neither the canvas nor its Clear/Check buttons can push the other
                    // column (or the whole row) past the screen edge.
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Uppercase", style = MaterialTheme.typography.labelMedium)
                        TraceCanvas(
                            glyph = upperGlyph,
                            stateKey = letterIndex to "upper",
                            done = upperDone,
                            clearSignal = upperClearSignal,
                            checkSignal = upperCheckSignal,
                            onFirstTouch = { audio.playLetterName(item.letter) },
                            onCompleted = {
                                if (!upperDone) {
                                    upperDone = true
                                    audio.playSfx(Sfx.CORRECT)
                                }
                            },
                            onCheckIncomplete = { audio.playSfx(Sfx.TAP) },
                            canvasBoxSize = canvasBoxSize
                        )
                        // Stacked, not side by side: each button then gets the whole
                        // column's width to itself, so it can never be squeezed narrower
                        // than its own text -- two buttons sharing a ~150dp-wide half was
                        // forcing "Check" to wrap one letter per line.
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            OutlinedButton(
                                onClick = { upperClearSignal += 1 },
                                enabled = !upperDone,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(" Clear", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { upperCheckSignal += 1 },
                                enabled = !upperDone,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = RiceGreenDark),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(" Check", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                        }
                    }
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Lowercase", style = MaterialTheme.typography.labelMedium)
                        TraceCanvas(
                            glyph = lowerGlyph,
                            stateKey = letterIndex to "lower",
                            done = lowerDone,
                            clearSignal = lowerClearSignal,
                            checkSignal = lowerCheckSignal,
                            onFirstTouch = { audio.playLetterName(item.letter) },
                            onCompleted = {
                                if (!lowerDone) {
                                    lowerDone = true
                                    audio.playSfx(Sfx.CORRECT)
                                }
                            },
                            onCheckIncomplete = { audio.playSfx(Sfx.TAP) },
                            canvasBoxSize = canvasBoxSize
                        )
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            OutlinedButton(
                                onClick = { lowerClearSignal += 1 },
                                enabled = !lowerDone,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(" Clear", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { lowerCheckSignal += 1 },
                                enabled = !lowerDone,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = RiceGreenDark),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(" Check", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = letterPopupVisible,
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
                            painter = painterResource(item.image),
                            contentDescription = item.word,
                            modifier = Modifier.size(metrics.pictureSize),
                            contentScale = ContentScale.Fit
                        )
                        Text(
                            "\"$upperGlyph $lowerGlyph\" is for \"${item.word}\"",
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
private fun TraceLetterScreenPreview() {
    SgbReadTheme {
        TraceLetterScreen(audio = AudioManager.getInstance(LocalContext.current), onComplete = {}, onBack = {})
    }
}
