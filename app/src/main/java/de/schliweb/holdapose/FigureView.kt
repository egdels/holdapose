// Copyright (C) 2026 Christian Kierdorf
// SPDX-License-Identifier: GPL-3.0-or-later

package de.schliweb.holdapose

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.luminance
import de.schliweb.holdapose.core.Exercise
import de.schliweb.holdapose.core.Figure
import de.schliweb.holdapose.core.Ground
import de.schliweb.holdapose.core.HEAD
import de.schliweb.holdapose.core.Point
import de.schliweb.holdapose.core.Side

/** Shows how the exercise is done, slowly and over and over. */
@Composable
fun MovingFigure(exercise: Exercise, side: Side?, on: Color, modifier: Modifier = Modifier) {
    val part by rememberInfiniteTransition(label = "figure")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(exercise.figure.period, easing = LinearEasing)), label = "sway")
    FigureView(exercise.figure, side, on, modifier) { exercise.figure.moment(part) }
}

/** [figure] at [t], standing on the lower edge, as large as fits; [on] is the colour behind it. */
@Composable
fun FigureView(figure: Figure, side: Side?, on: Color, modifier: Modifier = Modifier, t: () -> Float = { figure.still }) {
    val near = MaterialTheme.colorScheme.primary
    // Of one colour also where two of them cross. Paler than the near ones, but still to be told from the ground
    // behind it (3:1): the far arm or leg is often the one that moves.
    val far = if (figure.front) near else near.copy(alpha = if (on.luminance() > 0.5f) 0.72f else 0.5f).compositeOver(on)
    val ground = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier) {
        val scale = minOf(size.width / Figure.WIDTH, size.height / (figure.height + 4))
        val left = (size.width - Figure.WIDTH * scale) / 2
        val floor = size.height - 3 * scale
        fun at(p: Point) = Offset(left + p.x * scale, floor - p.y * scale)
        fun line(points: List<Point>, width: Float, color: Color, filled: Boolean = false) {
            val path = Path()
            points.forEachIndexed { i, p -> at(p).let { if (i == 0) path.moveTo(it.x, it.y) else path.lineTo(it.x, it.y) } }
            if (filled) {
                path.close()
                drawPath(path, color, style = Fill)
            }
            drawPath(path, color, style = Stroke(width * scale, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        val body = figure.at(t(), side)
        val wall = if (side == null || side == figure.shows) 29f else Figure.WIDTH - 29f
        when (figure.ground) {
            Ground.MAT -> line(listOf(Point(2f, -1.5f), Point(118f, -1.5f)), 2.5f, ground)
            Ground.MAT_FROM_ABOVE ->
                line(listOf(Point(5f, 5f), Point(115f, 5f), Point(115f, 61f), Point(5f, 61f)), 4f, ground, filled = true)
            Ground.WALL -> {
                line(listOf(Point(wall, 0f), Point(wall, figure.height)), 2.5f, ground)
                line(listOf(Point(wall, 0f), Point(Figure.WIDTH - 10, 0f)), 2.5f, ground)
            }
            Ground.NONE -> Unit
        }
        val behind = if (figure.ground == Ground.MAT_FROM_ABOVE) ground else on
        // Who stands is cut off at the thighs.
        clipRect(bottom = if (figure.ground == Ground.NONE) floor else size.height) {
            line(body.farLeg, 7f, far)
            if (!figure.front) line(body.farArm, 6f, far)
            if (figure.front) {
                line(listOf(body.nearLeg[0], body.nearArm[0], body.farArm[0], body.farLeg[0]), 6f, near, filled = true)
            } else {
                val hip = at(body.hip)
                val bow = at(body.bow)
                val shoulder = at(body.shoulder)
                val torso = Path().apply {
                    moveTo(hip.x, hip.y)
                    quadraticTo(bow.x, bow.y, shoulder.x, shoulder.y)
                }
                drawPath(torso, near, style = Stroke(11 * scale, cap = StrokeCap.Round))
            }
            drawCircle(near, HEAD * scale, at(body.head))
            line(body.nearLeg, 7f, near)
            // With a gap around it, or an arm in front of the body could not be seen.
            for (arm in if (figure.front) listOf(body.nearArm, body.farArm) else listOf(body.nearArm)) {
                line(arm, 9f, behind)
                line(arm, 6f, near)
            }
        }
    }
}
