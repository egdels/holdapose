// Copyright (C) 2026 Christian Kierdorf
// SPDX-License-Identifier: GPL-3.0-or-later

package de.schliweb.holdapose

import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.schliweb.holdapose.core.Course
import de.schliweb.holdapose.core.Part
import de.schliweb.holdapose.core.Side
import de.schliweb.holdapose.core.Training
import kotlinx.coroutines.delay

@Composable
fun TrainingScreen(plan: Training, course: Course, model: TrainingModel) {
    BackHandler { model.stop() }
    val part = course.at(model.time)
    if (part != null && !model.paused) KeepScreenOn()
    Scaffold { edges ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(edges).padding(16.dp)) {
            val width = maxWidth
            val height = maxHeight
            val short = height < 620.dp
            when {
                part == null -> Finished(plan) { model.stop() }
                width > height -> Row(Modifier.fillMaxSize(), Arrangement.spacedBy(24.dp), Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).fillMaxHeight(), Arrangement.spacedBy(8.dp)) { What(part, course, model.paused, height * 0.35f, Modifier.weight(1f)) }
                    Column(
                        Modifier.weight(0.8f).fillMaxHeight(), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally,
                    ) {
                        Box(Modifier.weight(1f), Alignment.Center) { Countdown(part, model, minOf(height * 0.65f, 300.dp)) }
                        Buttons(model)
                    }
                }
                else -> Column(Modifier.fillMaxSize(), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
                    What(part, course, model.paused, height * (if (short) 0.1f else 0.17f), Modifier.weight(1f))
                    Countdown(part, model, minOf(width * 0.62f, height * (if (short) 0.25f else 0.31f)))
                    Buttons(model)
                }
            }
        }
    }
}

/** Which exercise it is, or which comes next, and how it is done. */
@Composable
private fun What(part: Part, course: Course, paused: Boolean, textHeight: Dp, modifier: Modifier) {
    val step = part.step
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        Text(
            stringResource(if (paused) R.string.paused else if (part.work) R.string.now else if (part.number == 1) R.string.get_ready else R.string.rest),
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleMedium,
        )
        Text(
            stringResource(R.string.of, part.number, course.count),
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleMedium,
        )
    }
    Text(
        step.exercise.title.text(language), Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
    )
    step.side?.let {
        Text(
            stringResource(if (it == Side.LEFT) R.string.left else R.string.right), Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
        )
    }
    MovingFigure(step.exercise, step.side, MaterialTheme.colorScheme.background, modifier.fillMaxWidth())
    // Large type must not push the figure away. Every exercise begins at its first line.
    Text(
        step.exercise.how.text(language),
        Modifier.fillMaxWidth().heightIn(max = textHeight).verticalScroll(remember(step) { ScrollState(0) }),
        style = MaterialTheme.typography.bodyLarge,
    )
    SoundOff()
}

/** The seconds, large enough for the floor. While counting in or out, the whole disc is filled. */
@Composable
private fun Countdown(part: Part, model: TrainingModel, size: Dp) {
    val colors = MaterialTheme.colorScheme
    val counting = part.counting(model.time)
    val ring = if (part.work) colors.primary else colors.outline
    Box(Modifier.size(size), Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val width = this.size.minDimension * 0.06f
            val left = (part.end - model.time).toFloat() / part.length
            if (counting) drawCircle(colors.primary)
            else {
                val corner = Offset(width / 2, width / 2)
                val inside = Size(this.size.width - width, this.size.height - width)
                drawCircle(colors.surfaceContainerHighest, (this.size.minDimension - width) / 2, style = Stroke(width))
                drawArc(ring, -90f, 360 * left, false, corner, inside, style = Stroke(width, cap = StrokeCap.Round))
            }
        }
        // Follows the disc, not the font size of the device: it is large anyway.
        val digits = with(LocalDensity.current) { (size * (if (counting) 0.6f else 0.42f)).toSp() }
        Text(
            part.secondsLeft(model.time).toString(),
            color = if (counting) colors.onPrimary else colors.onSurface,
            style = TextStyle(fontSize = digits, lineHeight = digits, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
        )
    }
}

@Composable
private fun Buttons(model: TrainingModel) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
    val tall = Modifier.heightIn(min = 56.dp)
    PlainButton(stringResource(R.string.stop), tall) { model.stop() }
    if (model.paused) MainButton(stringResource(R.string.go_on), tall) { model.resume() }
    else MainButton(stringResource(R.string.pause), tall) { model.pause() }
    PlainButton(stringResource(R.string.skip), tall) { model.skip() }
}

@Composable
private fun Finished(plan: Training, onClose: () -> Unit) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    Alignment.CenterHorizontally,
) {
    Text(stringResource(R.string.finished), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
    Text(
        stringResource(R.string.finished_about, plan.title.text(language)),
        textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge,
    )
    MainButton(stringResource(R.string.close), Modifier.heightIn(min = 56.dp), onClick = onClose)
}

@Composable
private fun SoundOff() {
    val audio = LocalContext.current.getSystemService(AudioManager::class.java)
    var silent by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            silent = audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0
            delay(1000)
        }
    }
    if (silent) Notice(stringResource(R.string.silent))
}

/** The device must not fall asleep while training. */
@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}
