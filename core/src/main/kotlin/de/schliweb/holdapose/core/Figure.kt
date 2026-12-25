// Copyright (C) 2026 Christian Kierdorf
// SPDX-License-Identifier: GPL-3.0-or-later

package de.schliweb.holdapose.core

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

data class Point(val x: Float, val y: Float) {
    operator fun plus(o: Point) = Point(x + o.x, y + o.y)
    operator fun minus(o: Point) = Point(x - o.x, y - o.y)
    operator fun times(f: Float) = Point(x * f, y * f)
    val length get() = hypot(x, y)
}

private fun direction(degrees: Float) = (degrees * PI / 180).let { Point(cos(it).toFloat(), sin(it).toFloat()) }
private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t
private fun mix(a: Point, b: Point, t: Float) = Point(mix(a.x, b.x, t), mix(a.y, b.y, t))

const val TORSO = 32f
const val ARM = 15f // upper and lower each
const val LEG = 21f
const val HEAD = 6f // radius
private const val NECK = 11.5f
private const val FOOT = 6f

/**
 * An arm or a leg by where its hand or ankle is. The elbow or knee follows from the lengths, on the side
 * [bend] says, unless [joint] places it: where the picture looks along the limb, it seems shorter.
 */
class Limb(
    val x: Float, val y: Float, val bend: Int = 1, val joint: Point? = null,
    /** Where the toes point to, in degrees. */
    val toes: Float = 0f,
    /** On the way here the limb turns around its root, instead of the straight way. */
    val swings: Boolean = false,
)

/** Everything in a picture 120 wide, y upwards from the floor; angles in degrees, 0 to the right, 90 up. */
class Pose(
    val hipX: Float, val hipY: Float, val torso: Float, val head: Float,
    val nearArm: Limb, val farArm: Limb, val nearLeg: Limb, val farLeg: Limb,
    /** How far the back is bent. */
    val arch: Float = 0f,
    /** How far the shoulders are drawn up. */
    val shrug: Float = 0f,
)

enum class Ground { MAT, MAT_FROM_ABOVE, NONE, WALL }

/** The joints to draw. */
class Body(
    val hip: Point, val shoulder: Point, val bow: Point, val head: Point,
    val nearArm: List<Point>, val farArm: List<Point>, val nearLeg: List<Point>, val farLeg: List<Point>,
)

/** A movement through the poses and back, or, if it [circles], from the last on to the first. */
class Figure(
    private val poses: List<Pose>, val height: Float,
    val ground: Ground = Ground.MAT,
    /** Seen from the front or above, both shoulders and hips are apart. */
    val front: Boolean = false,
    /** For exercises with two sides: which one this is. The other is its mirror image. */
    val shows: Side = Side.RIGHT,
    private val circles: Boolean = false,
    /** Milliseconds for the whole movement. */
    val period: Int = 5000,
) {
    constructor(from: Pose, to: Pose, height: Float, ground: Ground = Ground.MAT, front: Boolean = false, shows: Side = Side.RIGHT) :
        this(listOf(from, to), height, ground, front, shows)

    /** Where in the movement to stop for a picture that does not move. */
    val still = if (circles) 1f / poses.size else 1f

    /** Where in the movement it is after [part] of the period, both from 0 to 1. */
    fun moment(part: Float) = if (circles) part else sway(part)

    /** [moment] from 0 to 1. */
    fun at(moment: Float, side: Side? = null): Body {
        val ways = if (circles) poses.size else poses.size - 1
        val way = (moment * ways).toInt().coerceIn(0, ways - 1)
        return between(poses[way], poses[(way + 1) % poses.size], moment * ways - way, side)
    }

    private fun between(from: Pose, to: Pose, t: Float, side: Side?): Body {
        val angle = mix(from.torso, to.torso, t)
        val up = direction(angle)
        val across = Point(up.y, -up.x)
        val hip = Point(mix(from.hipX, to.hipX, t), mix(from.hipY, to.hipY, t))
        val shoulder = hip + up * TORSO
        val shoulders = shoulder + up * mix(from.shrug, to.shrug, t)
        val aside = across * (if (front) 9f else 0f)
        val hips = across * (if (front) 4.5f else 0f)
        val body = Body(
            hip, shoulder,
            (hip + shoulder) * 0.5f + across * (-2 * mix(from.arch, to.arch, t)),
            shoulder + direction(mix(from.head, to.head, t)) * NECK,
            limb(shoulders + aside, from.nearArm, to.nearArm, t, ARM), limb(shoulders - aside, from.farArm, to.farArm, t, ARM),
            leg(hip + hips, from.nearLeg, to.nearLeg, t), leg(hip - hips, from.farLeg, to.farLeg, t),
        )
        return if (side == null || side == shows) body else body.mirrored()
    }

    private fun leg(root: Point, a: Limb, b: Limb, t: Float) =
        limb(root, a, b, t, LEG).let { it + (it.last() + direction(mix(a.toes, b.toes, t)) * FOOT) }

    private fun limb(root: Point, a: Limb, b: Limb, t: Float, bone: Float): List<Point> {
        val start = Point(a.x, a.y)
        val stop = Point(b.x, b.y)
        var end = mix(start, stop, t)
        if (b.swings) {
            val s = start - root
            val e = stop - root
            val s0 = atan2(s.y, s.x)
            var turn = atan2(e.y, e.x) - s0
            if (turn > PI) turn -= 2 * PI.toFloat()
            if (turn < -PI) turn += 2 * PI.toFloat()
            end = root + direction(((s0 + turn * t) * 180 / PI).toFloat()) * mix(s.length, e.length, t)
        }
        if (a.joint != null && b.joint != null) return listOf(root, mix(a.joint, b.joint, t), end)
        val way = end - root
        val aside = sqrt((bone * bone - way.length * way.length / 4).coerceAtLeast(0f)) * b.bend
        return listOf(root, root + way * 0.5f + Point(-way.y, way.x) * (aside / way.length), end)
    }

    private fun Body.mirrored(): Body {
        fun Point.m() = Point(WIDTH - x, y)
        fun List<Point>.m() = map { it.m() }
        return Body(hip.m(), shoulder.m(), bow.m(), head.m(), nearArm.m(), farArm.m(), nearLeg.m(), farLeg.m())
    }

    companion object {
        const val WIDTH = 120f

        /** Slowly there, hold, and back; [part] of the period from 0 to 1. */
        fun sway(part: Float): Float {
            val way = if (part < 0.5f) part / 0.35f else 1 - (part - 0.5f) / 0.35f
            return way.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
        }
    }
}
