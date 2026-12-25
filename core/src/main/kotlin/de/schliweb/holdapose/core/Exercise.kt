// Copyright (C) 2026 Christian Kierdorf
// SPDX-License-Identifier: GPL-3.0-or-later

package de.schliweb.holdapose.core

import de.schliweb.holdapose.core.Ground.MAT_FROM_ABOVE
import de.schliweb.holdapose.core.Ground.NONE
import de.schliweb.holdapose.core.Ground.WALL

private const val LOW = 46f
private const val HALF = 78f // standing, down to the thighs
private const val FULL = 100f

private val beside = Limb(61f, 4f)
private val bentLeg = Limb(86f, 4f)

/** On the back, the head on the left. */
private fun back(
    nearArm: Limb = beside, farArm: Limb = nearArm, nearLeg: Limb = bentLeg, farLeg: Limb = bentLeg,
    hipX: Float = 62f, hipY: Float = 6f, torso: Float = 180f, arch: Float = 0f,
) = Pose(hipX, hipY, torso, 176f, nearArm, farArm, nearLeg, farLeg, arch)

private val kneeling = Limb(91f, 4f, -1)
private val propped = Limb(39f, 4f, -1)

/** On hands and knees. */
private fun fours(
    nearArm: Limb = propped, farLeg: Limb = kneeling, arch: Float = 0f, head: Float = 172f,
) = Pose(70f, 25f, 165.5f, head, nearArm, propped, kneeling, farLeg, arch)

private val downwards = Limb(66f, -30f, 1, Point(65f, -10f))

/** Upright, seen from the front. */
private fun front(nearArm: Limb, farArm: Limb, shrug: Float = 0f) =
    Pose(60f, 8f, 90f, 90f, nearArm, farArm, downwards, Limb(54f, -30f, 1, Point(55f, -10f)), shrug = shrug)

enum class Exercise(val title: Words, val how: Words, val twoSided: Boolean, val figure: Figure) {
    TENSE(
        Words("Bauchspannung", "Tense the belly"),
        Words(
            "Rückenlage, Beine aufstellen. Unterbauch sanft anspannen, 8 bis 10 Sekunden halten, normal weiteratmen.",
            "Lie on your back, feet on the floor. Gently tense the lower belly, hold for 8 to 10 seconds, keep breathing.",
        ),
        false,
        Limb(52f, 13f, 1, Point(43f, 6f)).let { Figure(back(it, arch = -1.8f), back(it), LOW) },
    ),
    HEEL_SLIDE(
        Words("Fersenschieben", "Heel slide"),
        Words(
            "Rückenlage, Bauch leicht anspannen. Die Ferse langsam nach vorn schieben und zurück. Rücken ruhig halten.",
            "Lie on your back, belly slightly tense. Slowly slide the heel forward and back. Keep your back still.",
        ),
        true, Figure(back(), back(nearLeg = Limb(103f, 5f, toes = 65f)), LOW),
    ),
    BRIDGE(
        Words("Beckenheben", "Bridge"),
        Words(
            "Füße hüftbreit aufstellen. Gesäß anspannen und Becken langsam anheben, kurz halten, langsam senken.",
            "Feet on the floor, hip-width apart. Tense the buttocks, slowly raise the pelvis, hold briefly, slowly lower it.",
        ),
        false, Figure(back(), back(hipX = 58f, hipY = 22f, torso = 210f), LOW),
    ),
    BIRD_DOG(
        Words("Bird Dog (einfach)", "Bird dog (easy)"),
        Words(
            "Im Vierfüßlerstand langsam den Arm dieser Seite oder das Bein gegenüber ausstrecken. Becken und Rücken ruhig halten.",
            "On hands and knees, slowly stretch out the arm of this side or the opposite leg. Keep pelvis and back still.",
        ),
        true,
        Figure(fours(), fours(Limb(9.5f, 30f, -1, swings = true), Limb(111f, 30f, -1, toes = -20f), head = 148f), 54f, shows = Side.LEFT),
    ),
    PELVIC_TILT(
        Words("Beckenkippen", "Pelvic tilt"),
        Words(
            "Rückenlage, Beine aufstellen. Becken langsam kippen, sodass der untere Rücken sich leicht der Matte nähert, dann zurück.",
            "Lie on your back, feet on the floor. Slowly tilt the pelvis so that the lower back comes closer to the mat, then back.",
        ),
        false, Figure(back(arch = -3.5f), back(hipY = 8f, torso = 183.5f), LOW),
    ),
    DEAD_BUG(
        Words("Dead Bug (vereinfacht)", "Dead bug (simplified)"),
        Words(
            "Rückenlage, Bauch sanft anspannen. Den Fuß wenige Zentimeter anheben und wieder absetzen.",
            "Lie on your back, belly gently tense. Raise the foot a few centimetres and put it down again.",
        ),
        true, Figure(back(), back(nearLeg = Limb(92f, 17f, toes = 35f)), LOW),
    ),
    SIDE_PLANK(
        Words("Seitstütz auf den Knien", "Side plank on the knees"),
        Words(
            "Auf dieser Seite liegen, Knie gebeugt, Unterarm unter der Schulter. Becken leicht anheben und halten.",
            "Lie on this side, knees bent, forearm under the shoulder. Raise the pelvis slightly and hold it.",
        ),
        true,
        run {
            val knees = Limb(94f, 8f, 1, Point(81.5f, 5f), toes = 50f)
            fun pose(hipY: Float, torso: Float) = Pose(
                63f, hipY, torso, torso, Limb(55f, hipY + 6, 1, Point(44f, hipY + 15)), Limb(21f, 4f, 1, Point(33f, 4f)), knees, knees,
            )
            Figure(pose(6f, 156f), pose(14f, 169f), LOW)
        },
    ),
    KNEE_SWAY(
        Words("Kniependel", "Knee sway"),
        Words(
            "Rückenlage, Beine aufstellen. Die Knie langsam einige Zentimeter nach links und rechts bewegen. Schultern bleiben auf der Matte.",
            "Lie on your back, feet on the floor. Slowly move the knees a few centimetres to the left and right. The shoulders stay on the mat.",
        ),
        false,
        run {
            fun pose(sway: Float) = Pose(
                62f, 33f, 180f, 180f, Limb(51f, 56f, 1), Limb(51f, 10f, -1),
                Limb(86f, 38f, 1, Point(77f, 38f + sway)), Limb(86f, 28f, 1, Point(77f, 28f + sway)),
            )
            Figure(pose(-11f), pose(11f), 66f, MAT_FROM_ABOVE, front = true)
        },
    ),
    CAT_COW(
        Words("Katze und Kuh", "Cat and cow"),
        Words(
            "Im Vierfüßlerstand den Rücken langsam rund machen, Kopf senken, dann sanft durchhängen lassen und nach vorn schauen.",
            "On hands and knees, slowly round your back and lower the head, then gently let the back sink and look ahead.",
        ),
        false, Figure(fours(arch = -6f, head = 210f), fours(arch = 5f, head = 150f), 54f),
    ),
    CHILD(
        Words("Kindhaltung", "Child's pose"),
        Words(
            "Auf die Fersen setzen, Oberkörper nach vorn ablegen, Arme lang nach vorn. Ruhig in den Rücken atmen.",
            "Sit on your heels, rest your upper body forward, arms long in front of you. Breathe calmly into your back.",
        ),
        false,
        run {
            val leg = Limb(87f, 4f, 1, Point(66f, 5f))
            fun pose(hand: Float, arch: Float) = Pose(83f, 15f, 192f, 166f, Limb(hand, 4f, -1), Limb(hand, 4f, -1), leg, leg, arch)
            Figure(pose(25f, -1f), pose(22.5f, -3f), LOW)
        },
    ),
    KNEE_TO_CHEST(
        Words("Knie zur Brust", "Knee to chest"),
        Words(
            "Rückenlage. Das Knie mit den Händen sanft zur Brust ziehen, das andere Bein bleibt aufgestellt. Schultern locker lassen.",
            "Lie on your back. Gently pull the knee to your chest with your hands, the other foot stays on the floor. Keep the shoulders loose.",
        ),
        true, Figure(back(), back(Limb(55f, 20f), nearLeg = Limb(73f, 20f, toes = 40f)), LOW),
    ),
    KNEE_PLANK(
        Words("Unterarmstütz auf den Knien", "Forearm plank on the knees"),
        Words(
            "Unterarme unter den Schultern, Knie am Boden. Bauch anspannen, Becken anheben, bis der Rücken gerade ist, und halten.",
            "Forearms under the shoulders, knees on the floor. Tense the belly, raise the pelvis until the back is straight, and hold.",
        ),
        false,
        run {
            val leg = Limb(102f, 9f, 1, Point(82f, 5f), toes = 60f)
            val arm = Limb(20f, 4f, 1, Point(33f, 4f))
            Figure(Pose(63f, 7f, 158f, 172f, arm, arm, leg, leg), Pose(63f, 14f, 169f, 172f, arm, arm, leg, leg), LOW)
        },
    ),
    PLANK(
        Words("Planke", "Plank"),
        Words(
            "Unterarme unter den Schultern, Zehen aufstellen. Bauch und Gesäß anspannen, Knie heben, bis der Körper gerade ist, und halten.",
            "Forearms under the shoulders, toes on the floor. Tense belly and buttocks, raise the knees until the body is straight, and hold.",
        ),
        false,
        run {
            val arm = Limb(20f, 4f, 1, Point(33f, 4f))
            val down = Limb(102f, 9.5f, 1, Point(82f, 5f), toes = -80f)
            val up = Limb(105f, 9.5f, 1, Point(85f, 11.6f), toes = -80f)
            Figure(Pose(63f, 12f, 167f, 172f, arm, arm, down, down), Pose(65f, 13.5f, 170f, 172f, arm, arm, up, up), LOW)
        },
    ),
    BACK_LIFT(
        Words("Oberkörper heben", "Raise the upper body"),
        Words(
            "Bauchlage, Arme nach vorn. Oberkörper und Arme anheben und angehoben lassen. Blick zum Boden, weiteratmen.",
            "Lie on your belly, arms forward. Raise the upper body and the arms and keep them raised. Look at the floor, keep breathing.",
        ),
        false,
        run {
            val leg = Limb(109.8f, 5f)
            Figure(
                Pose(68f, 6f, 180f, 162f, Limb(7f, 4f, -1), Limb(7f, 4f, -1), leg, leg),
                Pose(68f, 6f, 162f, 152f, Limb(8f, 14f, -1), Limb(8f, 14f, -1), leg, leg, 3f), LOW,
            )
        },
    ),
    BACK_LIFT_SWAY(
        Words("Oberkörper schwenken", "Sway the raised upper body"),
        Words(
            "Bauchlage, Oberkörper und Arme anheben. Lang gestreckt und schwebend langsam nach links und rechts bewegen.",
            "Lie on your belly, raise the upper body and the arms. Stretched long and floating, slowly move to the left and right.",
        ),
        false,
        run {
            fun pose(angle: Float, nearArm: Limb, farArm: Limb) =
                Pose(68f, 33f, angle, angle, nearArm, farArm, Limb(109f, 38f, 1, Point(89f, 38f)), Limb(109f, 28f, 1, Point(89f, 28f)))
            Figure(
                pose(168f, Limb(9.5f, 54.7f, -1), Limb(5.7f, 37.1f)), pose(192f, Limb(5.7f, 28.9f, -1), Limb(9.5f, 11.3f)),
                66f, MAT_FROM_ABOVE, front = true,
            )
        },
    ),
    SIDE_SIT_UP(
        Words("Seitliche Sit-ups", "Side sit-ups"),
        Words(
            "Auf dieser Seite liegen, Knie gebeugt, obere Hand am Kopf. Oberkörper langsam seitlich anheben und wieder senken.",
            "Lie on this side, knees bent, upper hand at your head. Slowly raise the upper body sideways and lower it again.",
        ),
        true,
        run {
            val knees = Limb(94f, 8f, 1, Point(81.5f, 5f), toes = 50f)
            Figure(
                Pose(62f, 6f, 180f, 178f, Limb(20f, 10f, 1, Point(31f, 19f)), Limb(53f, 4f, 1, Point(40.5f, 4f)), knees, knees),
                Pose(62f, 6f, 150f, 143f, Limb(26f, 33f, 1, Point(38f, 35f)), Limb(53f, 4f, 1, Point(40.5f, 9f)), knees, knees, 3f), LOW,
            )
        },
    ),
    LONG_SIDE_PLANK(
        Words("Seitliche Planke", "Side plank"),
        Words(
            "Auf dieser Seite liegen, Beine lang, Unterarm unter der Schulter. Becken heben, bis der Körper gerade ist, und halten.",
            "Lie on this side, legs long, forearm under the shoulder. Raise the pelvis until the body is straight, and hold.",
        ),
        true,
        run {
            fun pose(hipX: Float, hipY: Float, torso: Float) = Pose(
                hipX, hipY, torso, torso, Limb(56f, hipY + 6, 1, Point(45f, hipY + 15)), Limb(21f, 4f, 1, Point(33f, 4f)),
                Limb(105f, 5f, 1, Point(hipX / 2 + 52.5f, hipY / 2 + 2.5f)), Limb(105f, 5f, 1, Point(hipX / 2 + 52.5f, hipY / 2 + 2.5f)),
            )
            Figure(pose(63.5f, 6f, 156f), pose(64.5f, 13.5f, 169f), LOW)
        },
    ),
    SHOULDER_ROLL(
        Words("Schulterkreisen", "Shoulder rolls"),
        Words(
            "Aufrecht stehen oder sitzen, Arme hängen lassen. Schultern langsam hoch, nach hinten und wieder nach unten kreisen.",
            "Stand or sit upright, let your arms hang. Slowly roll the shoulders up, back and down again.",
        ),
        false,
        Figure(front(Limb(73f, 11f), Limb(47f, 11f, -1)), front(Limb(74f, 16f), Limb(46f, 16f, -1), shrug = 4.5f), HALF, NONE, front = true),
    ),
    SHOULDER_BLADES(
        Words("Schulterblätter zusammenziehen", "Squeeze the shoulder blades"),
        Words(
            "Aufrecht stehen, Ellbogen angewinkelt. Ellbogen nach hinten ziehen und die Schulterblätter zusammenführen, kurz halten, lösen.",
            "Stand upright, elbows bent. Pull the elbows back and bring the shoulder blades together, hold briefly, release.",
        ),
        false,
        run {
            val leg = Limb(60f, -30f, 1, Point(60f, -10f))
            fun pose(hand: Limb, arch: Float) = Pose(60f, 8f, 90f, 92f, hand, hand, leg, leg, arch)
            Figure(pose(Limb(36f, 30f), 0f), pose(Limb(56f, 27f), 1.5f), HALF, NONE)
        },
    ),
    SIDE_RAISE(
        Words("Arme seitlich heben", "Raise the arms sideways"),
        Words(
            "Aufrecht stehen. Beide Arme langsam zur Seite bis auf Schulterhöhe heben und langsam senken. Schultern tief lassen.",
            "Stand upright. Slowly raise both arms sideways to shoulder height and slowly lower them. Keep the shoulders low.",
        ),
        false,
        Figure(
            front(Limb(73f, 11f), Limb(47f, 11f, -1)),
            front(Limb(98.5f, 41f, swings = true), Limb(21.5f, 41f, -1, swings = true)), HALF, NONE, front = true,
        ),
    ),
    WALL_ANGEL(
        Words("Wandengel", "Wall angel"),
        Words(
            "Mit dem Rücken an der Wand stehen, Arme angewinkelt an der Wand. Arme langsam nach oben schieben und zurück.",
            "Stand with your back against a wall, arms bent against it. Slowly slide the arms up and back down.",
        ),
        false,
        Figure(
            front(Limb(86f, 49f, -1), Limb(34f, 49f)), front(Limb(80f, 67f, -1), Limb(40f, 67f)), HALF, NONE, front = true,
        ),
    ),
    WALL_PUSH_UP(
        Words("Wandliegestütz", "Wall push-up"),
        Words(
            "Eine Armlänge vor der Wand stehen, Hände auf Schulterhöhe. Arme langsam beugen und strecken. Der Körper bleibt gerade.",
            "Stand at arm's length from a wall, hands at shoulder height. Slowly bend and stretch the arms. The body stays straight.",
        ),
        false,
        run {
            val feet = Limb(84f, 5f, 1, toes = 180f)
            Figure(
                Pose(71.9f, 45f, 107f, 105f, Limb(33.5f, 67f), Limb(33.5f, 67f), feet, feet),
                Pose(64.8f, 42f, 118f, 112f, Limb(33.5f, 67f), Limb(33.5f, 67f), feet, feet), FULL, WALL,
            )
        },
    ),
    ARM_ACROSS(
        Words("Arm vor die Brust ziehen", "Pull the arm across"),
        Words(
            "Den Arm dieser Seite gestreckt vor die Brust führen und mit dem anderen Arm sanft heranziehen. Schulter tief lassen.",
            "Bring the arm of this side straight across your chest and gently pull it closer with the other arm. Keep the shoulder low.",
        ),
        true,
        Figure(
            front(Limb(43f, 32f), Limb(54f, 36f, 1, Point(46f, 26.5f))),
            front(Limb(39.5f, 38f), Limb(55f, 41f, 1, Point(47f, 27f))),
            HALF, NONE, front = true, shows = Side.LEFT,
        ),
    ),
}

/** What is trained in one go. */
enum class Plan(val title: Words, val about: Words, val exercises: List<Exercise>) {
    CORE(
        Words("Bauch und Rücken", "Belly and back"), Words("Sanfte Stabilität auf der Matte", "Gentle stability on the mat"),
        listOf(
            Exercise.TENSE, Exercise.HEEL_SLIDE, Exercise.BRIDGE, Exercise.BIRD_DOG,
            Exercise.PELVIC_TILT, Exercise.DEAD_BUG, Exercise.SIDE_PLANK, Exercise.KNEE_SWAY,
        ),
    ),
    BACK(
        Words("Beweglicher Rücken", "Supple back"), Words("Lockern und dehnen auf der Matte", "Loosen and stretch on the mat"),
        listOf(
            Exercise.PELVIC_TILT, Exercise.KNEE_SWAY, Exercise.KNEE_TO_CHEST, Exercise.CAT_COW, Exercise.KNEE_PLANK, Exercise.CHILD,
        ),
    ),
    STRONG(
        Words("Kräftiger Rücken", "Strong back"), Words("Fordernder: halten und heben", "More demanding: hold and raise"),
        listOf(
            Exercise.SHOULDER_ROLL, Exercise.CAT_COW, Exercise.PLANK, Exercise.BACK_LIFT,
            Exercise.BACK_LIFT_SWAY, Exercise.CHILD, Exercise.SIDE_SIT_UP, Exercise.LONG_SIDE_PLANK,
        ),
    ),
    SHOULDERS(
        Words("Schultern", "Shoulders"), Words("Im Stehen, mit einer freien Wand", "Standing, with a free wall"),
        listOf(
            Exercise.SHOULDER_ROLL, Exercise.SHOULDER_BLADES, Exercise.SIDE_RAISE,
            Exercise.WALL_ANGEL, Exercise.WALL_PUSH_UP, Exercise.ARM_ACROSS,
        ),
    );

    /** An exercise with two sides counts twice. */
    val steps: List<Step> get() = exercises.flatMap { e ->
        if (e.twoSided) Side.entries.map { Step(e, it) } else listOf(Step(e, null))
    }
}

data class Step(val exercise: Exercise, val side: Side?)
