// Copyright (C) 2026 Christian Kierdorf
// SPDX-License-Identifier: GPL-3.0-or-later

package de.schliweb.holdapose.core

import java.awt.BasicStroke
import java.awt.Color
import java.awt.RenderingHints
import java.awt.geom.Path2D
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FigureTest {
    private fun Body.points() = listOf(hip, shoulder, head) + nearArm + farArm + nearLeg + farLeg

    @Test
    fun nobodyLeavesThePictureOrSinksIntoTheFloor() {
        for (e in Exercise.entries) for (i in 0..20) for (side in listOf(null, Side.LEFT, Side.RIGHT)) {
            val body = e.figure.at(i / 20f, side)
            // Who stands is cut off below the hip.
            val seen = if (e.figure.ground == Ground.NONE) body.points() - body.nearLeg - body.farLeg else body.points()
            for (p in seen) assertTrue(p.x in 3f..117f && p.y in 3f..e.figure.height - 3, "$e at $i: $p")
            assertTrue(body.head.y - HEAD >= -0.5f && body.head.y + HEAD <= e.figure.height, "$e at $i: head ${body.head}")
        }
    }

    /** Hands and feet are where the pose says only if the limbs are long enough. */
    @Test
    fun limbsKeepTheirLength() {
        for (e in Exercise.entries) for (i in 0..20) {
            val body = e.figure.at(i / 20f)
            for ((limb, bone) in listOf(body.nearArm to ARM, body.farArm to ARM, body.nearLeg to LEG, body.farLeg to LEG)) {
                for ((a, b) in limb.take(3).zipWithNext()) {
                    val foreshortened = e in setOf(Exercise.KNEE_SWAY, Exercise.SIDE_PLANK, Exercise.WALL_PRESS, Exercise.CHILD, Exercise.DIAGONAL_CRUNCH)
                    assertTrue((b - a).length <= bone + 1.6f, "$e at $i: ${(b - a).length} instead of $bone")
                    if (!foreshortened) assertTrue((b - a).length >= bone - 5, "$e at $i: ${(b - a).length} instead of $bone")
                }
            }
        }
    }

    @Test
    fun theOtherSideIsTheMirrorImage() {
        for (e in Exercise.entries.filter { it.twoSided }) {
            val left = e.figure.at(0.5f, Side.LEFT).points()
            val right = e.figure.at(0.5f, Side.RIGHT).points()
            left.zip(right) { a, b -> assertTrue(abs(a.x + b.x - 120) < 0.01f && a.y == b.y) }
        }
    }

    @Test
    fun swayGoesThereAndBack() {
        assertEquals(listOf(0f, 1f, 1f, 0f), listOf(0f, 0.36f, 0.49f, 0.99f).map(Figure::sway))
    }

    @Test
    fun everyExerciseIsUsedAndExplained() {
        assertEquals(Exercise.entries.toSet(), Plan.entries.flatMap { it.exercises }.toSet())
        for (e in Exercise.entries) for (l in Language.entries) assertTrue(e.title.text(l).isNotBlank() && e.how.text(l).endsWith("."))
    }

    /** A circle has no jump at its end. */
    @Test
    fun circlesClose() {
        for (e in listOf(Exercise.MARCH, Exercise.ARM_CIRCLES, Exercise.BIRD_DOG)) {
            e.figure.at(0f).points().zip(e.figure.at(1f).points()) { a, b -> assertTrue((a - b).length < 0.01f, "$e") }
        }
    }

    /** For the eye: build/figures.png shows every exercise at its beginning, midway and at its end. */
    @Test
    fun drawAll() {
        val scale = 2.2f
        val (w, h) = 270 to 225
        val image = BufferedImage(w * 6, h * ((Exercise.entries.size + 1) / 2), BufferedImage.TYPE_INT_RGB)
        val g = image.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.color = Color.WHITE
        g.fillRect(0, 0, image.width, image.height)
        for ((n, e) in Exercise.entries.withIndex()) for (k in 0..2) {
            val f = e.figure
            val body = f.at(if (f.still < 1) k / 3f else k / 2f)
            val left = (n % 2 * 3 + k) * w
            val bottom = (n / 2 + 1) * h - 8
            g.setClip(left, bottom - h + 8, w - 6, h - 8)
            fun line(points: List<Point>, width: Float, color: Color, closed: Boolean = false) {
                val path = Path2D.Float()
                points.forEachIndexed { i, p ->
                    val (x, y) = left + p.x * scale to bottom - p.y * scale
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                g.color = color
                g.stroke = BasicStroke(width * scale, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
                if (closed) { path.closePath(); g.fill(path) }
                g.draw(path)
            }
            val near = Color(0x00796B)
            val far = if (f.front) near else Color(0x99C9C3)
            val mat = Color(0xDDE3E2)
            when (f.ground) {
                Ground.MAT -> line(listOf(Point(3f, -0.5f), Point(117f, -0.5f)), 3f, mat)
                Ground.MAT_FROM_ABOVE -> line(listOf(Point(5f, 5f), Point(115f, 5f), Point(115f, 61f), Point(5f, 61f)), 4f, mat, true)
                Ground.WALL -> line(listOf(Point(29f, 0f), Point(29f, 98f)), 3f, mat)
                Ground.NONE -> Unit
            }
            line(body.farLeg, 7f, far); if (!f.front) line(body.farArm, 6f, far)
            if (f.front) line(listOf(body.nearLeg[0], body.nearArm[0], body.farArm[0], body.farLeg[0]), 6f, near, true)
            else line((0..10).map { i -> (i / 10f).let { t -> body.hip * ((1 - t) * (1 - t)) + body.bow * (2 * t * (1 - t)) + body.shoulder * (t * t) } }, 11f, near)
            line(listOf(body.head, body.head), 2 * HEAD, near)
            line(body.nearLeg, 7f, near)
            line(body.nearArm, 9f, Color.WHITE); line(body.nearArm, 6f, near)
            if (f.front) { line(body.farArm, 9f, Color.WHITE); line(body.farArm, 6f, near) }
            g.color = Color.BLACK
            if (k == 0) g.drawString(e.name, left + 8, bottom - h + 24)
        }
        ImageIO.write(image, "png", File("build/figures.png").apply { parentFile.mkdirs() })
    }
}
