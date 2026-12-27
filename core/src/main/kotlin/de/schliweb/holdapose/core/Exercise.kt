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

private fun Pose.tilted(head: Float) = Pose(hipX, hipY, torso, head, nearArm, farArm, nearLeg, farLeg, arch, shrug)

/** Upright, seen from the side, looking to the left. */
private fun aside(arm: Limb) = Limb(60f, -30f, 1, Point(60f, -10f)).let { Pose(60f, 8f, 90f, 92f, arm, arm, it, it) }

enum class Exercise(val title: Words, val how: Words, val twoSided: Boolean, val figure: Figure) {
    MARCH(
        Words("Auf der Stelle gehen", "Walk on the spot"),
        Words(
            "Zügig und locker auf der Stelle gehen. Die Arme schwingen mit, die Füße rollen ab. Ruhig atmen.",
            "Walk on the spot, briskly and loosely. The arms swing along, the feet roll. Breathe calmly.",
        ),
        false,
        run {
            val down = Limb(60f, 5f, -1, toes = 180f)
            val up = Limb(57f, 21f, -1, toes = 195f)
            fun pose(near: Limb, far: Limb, swing: Float) =
                Pose(60f, 46.8f, 90f, 92f, Limb(60f + swing, 53f), Limb(60f - swing, 53f), near, far)
            Figure(
                listOf(pose(down, down, 0f), pose(up, down, 9f), pose(down, down, 0f), pose(down, up, -9f)),
                FULL, circles = true, period = 2400,
            )
        },
    ),
    ARM_CIRCLES(
        Words("Arme rückwärts kreisen", "Circle the arms backwards"),
        Words(
            "Erst einen Arm, dann beide langsam rückwärts kreisen: vorn hoch, nah am Kopf vorbei, hinten hinunter. Der Oberkörper bleibt ruhig. Nur so weit es ohne Schmerzen geht.",
            "Slowly circle first one arm, then both backwards: up in front, close to the head, down behind. The upper body stays still. Only as far as it goes without pain.",
        ),
        false,
        Figure(
            listOf(Limb(60f, 11f, swings = true), Limb(31f, 40f, swings = true), Limb(60f, 69f, swings = true), Limb(89f, 40f, swings = true))
                .map(::aside),
            HALF, NONE, circles = true, period = 6000,
        ),
    ),
    NECK(
        Words("Nacken dehnen", "Stretch the neck"),
        Words(
            "Kopf langsam zu dieser Seite neigen, nicht drehen und nicht mit der Hand ziehen. Den anderen Arm sanft nach unten schieben. 15 Sekunden halten, lösen, wiederholen.",
            "Slowly tilt the head to this side, without turning it or pulling with the hand. Gently push the other arm down. Hold for 15 seconds, release, repeat.",
        ),
        true,
        Figure(
            front(Limb(73f, 12f), Limb(47f, 13f, -1)), front(Limb(73f, 12f), Limb(45f, 11.5f, -1)).tilted(62f),
            HALF, NONE, front = true, shows = Side.LEFT,
        ),
    ),
    CHEST(
        Words("Arme nach hinten dehnen", "Stretch the arms back"),
        Words(
            "Aufrecht stehen. Arme zur Seite und sanft nach hinten führen, Handflächen nach oben. 20 bis 30 Sekunden halten, nicht ins Hohlkreuz gehen.",
            "Stand upright. Bring the arms to the sides and gently back, palms up. Hold for 20 to 30 seconds, do not hollow your back.",
        ),
        false, Figure(aside(Limb(60f, 11f)), aside(Limb(86f, 28f, swings = true)), HALF, NONE),
    ),
    WALL_PRESS(
        Words("Von der Wand wegdrücken", "Press away from the wall"),
        Words(
            "Eine Fußlänge vor der Wand stehen, Rücken anlehnen, Ellbogen auf Schulterhöhe an die Wand. Mit den Ellbogen den Rücken von der Wand wegdrücken, 5 Sekunden halten, lösen.",
            "Stand one foot's length from a wall, lean your back on it, elbows at shoulder height against it. Press your back away from the wall with the elbows, hold for 5 seconds, release.",
        ),
        false,
        run {
            val feet = Limb(54f, 5f, -1)
            val arm = Limb(46f, 72f, 1, Point(33.5f, 77f))
            Figure(Pose(43.8f, 45.9f, 104f, 98f, arm, arm, feet, feet), Pose(46.5f, 46f, 96f, 92f, arm, arm, feet, feet), FULL, WALL)
        },
    ),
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
            "Füße hüftbreit aufstellen. Gesäß anspannen und Becken langsam heben, höchstens bis Schultern, Becken und Knie eine Linie bilden. Nacken locker lassen.",
            "Feet on the floor, hip-width apart. Tense the buttocks and slowly raise the pelvis, at most until shoulders, pelvis and knees are in line. Keep the neck loose.",
        ),
        false, Figure(back(), back(hipX = 58f, hipY = 22f, torso = 210f), LOW),
    ),
    BIRD_DOG(
        Words("Bird Dog (einfach)", "Bird dog (easy)"),
        Words(
            "Im Vierfüßlerstand langsam den Arm dieser Seite oder das Bein gegenüber ausstrecken, höchstens waagerecht. Rücken gerade, Blick zum Boden.",
            "On hands and knees, slowly stretch out the arm of this side or the opposite leg, at most level. Back straight, look at the floor.",
        ),
        true,
        // One of them at a time, as the text says: the arm, back, the leg, back.
        Figure(
            listOf(
                fours(), fours(Limb(9.5f, 30f, -1, swings = true), head = 156f),
                fours(Limb(39f, 4f, -1, swings = true)), fours(farLeg = Limb(111f, 30f, -1, toes = -20f), head = 156f),
            ),
            54f, shows = Side.LEFT, circles = true, period = 9000,
        ),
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
            "Auf dieser Seite liegen, Knie gebeugt, Ellbogen genau unter der Schulter. Becken leicht heben. Schulter weg vom Ohr. Zwischendurch absetzen ist gut.",
            "Lie on this side, knees bent, elbow right under the shoulder. Raise the pelvis slightly. Shoulder away from the ear. Putting it down in between is fine.",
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
            "Im Vierfüßlerstand den Rücken langsam rund machen, dann sanft durchhängen lassen. Nur so weit es angenehm ist, Blick zum Boden.",
            "On hands and knees, slowly round your back, then gently let it sink. Only as far as is comfortable, look at the floor.",
        ),
        false, Figure(fours(arch = -6f, head = 205f), fours(arch = 4f, head = 168f), 54f),
    ),
    CHILD(
        Words("Kindhaltung", "Child's pose"),
        Words(
            "Aus dem Knien das Gesäß Richtung Fersen senken, Oberkörper nach vorn ablegen, Arme lang. Nur so weit es angenehm ist, ruhig atmen.",
            "From kneeling, lower your bottom towards the heels, rest your upper body forward, arms long. Only as far as is comfortable, breathe calmly.",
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
            "Rückenlage, beide Füße aufgestellt. Ein Knie mit den Händen unter dem Oberschenkel sanft zur Brust holen, langsam zurück.",
            "Lie on your back, both feet on the floor. With your hands under the thigh, gently bring one knee to your chest, slowly back.",
        ),
        true, Figure(back(), back(Limb(57f, 14f), nearLeg = Limb(73f, 20f, toes = 40f)), LOW),
    ),
    KNEE_PLANK(
        Words("Unterarmstütz auf den Knien", "Forearm plank on the knees"),
        Words(
            "Ellbogen unter den Schultern, Knie am Boden. Bauch anspannen, Becken heben, bis der Rücken gerade ist. Nicht durchhängen, weiteratmen.",
            "Elbows under the shoulders, knees on the floor. Tense the belly, raise the pelvis until the back is straight. Do not sag, keep breathing.",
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
            "Ellbogen unter den Schultern, Bauch und Gesäß anspannen, Knie heben, bis der Körper gerade ist. Weiteratmen. Hängt das Becken durch: Knie ablegen.",
            "Elbows under the shoulders, tense belly and buttocks, raise the knees until the body is straight. Keep breathing. If the pelvis sags: knees down.",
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
            "Bauchlage. Oberkörper und Arme nur wenige Zentimeter heben und halten, Blick zum Boden, weiteratmen. Zwischendurch ablegen ist gut. Leichter: Arme neben dem Körper.",
            "Lie on your belly. Raise upper body and arms only a few centimetres and hold, look at the floor, keep breathing. Resting in between is fine. Easier: arms beside the body.",
        ),
        false,
        run {
            val leg = Limb(109.8f, 5f)
            Figure(
                Pose(68f, 6f, 180f, 162f, Limb(7f, 4f, -1), Limb(7f, 4f, -1), leg, leg),
                Pose(68f, 6f, 168f, 160f, Limb(8f, 9f, -1), Limb(8f, 9f, -1), leg, leg, 2f), LOW,
            )
        },
    ),
    DIAGONAL_CRUNCH(
        Words("Schräge Crunches", "Diagonal crunches"),
        Words(
            "Rückenlage, Beine aufgestellt, Hände locker am Kopf, nicht ziehen. Beim Ausatmen diese Schulter leicht Richtung anderes Knie heben, langsam senken. Der untere Rücken bleibt am Boden.",
            "Lie on your back, feet on the floor, hands loosely at the head, do not pull. Breathing out, raise this shoulder slightly towards the other knee, slowly lower it. The lower back stays on the floor.",
        ),
        true,
        run {
            val far = Limb(21f, 10f, 1, Point(26f, 13f))
            Figure(
                Pose(62f, 6f, 180f, 176f, Limb(20f, 9f, 1, Point(27f, 15f)), far, bentLeg, bentLeg),
                Pose(62f, 6f, 165f, 158f, Limb(22.5f, 22f, 1, Point(36.5f, 27f)), Limb(21f, 20f, 1, Point(27f, 22f)), bentLeg, bentLeg, 3f),
                LOW,
            )
        },
    ),
    LONG_SIDE_PLANK(
        Words("Seitliche Planke", "Side plank"),
        Words(
            "Auf dieser Seite liegen, Beine lang, Ellbogen genau unter der Schulter. Becken heben, bis der Körper gerade ist, weiteratmen. Zwischendurch absetzen ist gut. Zu schwer: Knie beugen und ablegen.",
            "Lie on this side, legs long, elbow right under the shoulder. Raise the pelvis until the body is straight, keep breathing. Putting it down in between is fine. Too hard: bend the knees and put them down.",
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
            "Aufrecht stehen, Ellbogen angewinkelt. Schulterblätter nach hinten und unten zusammenziehen, 5 Sekunden halten, lösen. Schultern nicht zu den Ohren ziehen.",
            "Stand upright, elbows bent. Draw the shoulder blades back, down and together, hold for 5 seconds, release. Do not pull the shoulders up to the ears.",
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
            "Aufrecht stehen, Daumen nach oben. Arme langsam seitlich und etwas nach vorn heben, höchstens bis Schulterhöhe und nur ohne Schmerzen, langsam senken.",
            "Stand upright, thumbs up. Slowly raise the arms sideways and slightly forward, at most to shoulder height and only without pain, slowly lower them.",
        ),
        false,
        Figure(
            front(Limb(73f, 11f), Limb(47f, 11f, -1)),
            front(Limb(98f, 37f, swings = true), Limb(22f, 37f, -1, swings = true)), HALF, NONE, front = true,
        ),
    ),
    WALL_SLIDE(
        Words("Hände an der Wand hochschieben", "Wall slide"),
        Words(
            "Nah vor der Wand stehen, Hände an der Wand. Hände langsam nach oben schieben, nur so weit es ohne Schmerzen geht, und zurück.",
            "Stand close to a wall, hands against it. Slowly slide the hands up, only as far as it goes without pain, and back down.",
        ),
        false,
        run {
            val feet = Limb(57.5f, 5f, 1, toes = 180f)
            fun pose(hand: Limb) = Pose(57f, 46.5f, 90f, 95f, hand, hand, feet, feet)
            Figure(pose(Limb(33.5f, 71f)), pose(Limb(33.5f, 95f)), FULL, WALL)
        },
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
            "Den Arm dieser Seite vor die Brust führen und mit der anderen Hand am Oberarm sanft heranziehen, nicht am Ellbogen. Schulter tief lassen.",
            "Bring the arm of this side across your chest and gently pull it closer with the other hand on the upper arm, not on the elbow. Keep the shoulder low.",
        ),
        true,
        Figure(
            front(Limb(43f, 32f), Limb(61f, 37f, 1, Point(53f, 27f))),
            front(Limb(39.5f, 38f), Limb(61f, 41f, 1, Point(54f, 28f))),
            HALF, NONE, front = true, shows = Side.LEFT,
        ),
    ),
}

/** What is trained in one go. */
/** Something to train: one of the [Plan]s, or an [OwnPlan]. */
interface Training {
    val id: String
    val title: Words
    val about: Words?
    val exercises: List<Exercise>
    /** What to know before starting. */
    val caution: Words?
    val steps: List<Step>
        get() = exercises.flatMapIndexed { i, e ->
            if (e.twoSided) Side.entries.map { Step(e, it, i) } else listOf(Step(e, null, i))
        }
}

enum class Plan(
    override val title: Words, override val about: Words, override val exercises: List<Exercise>,
    override val caution: Words? = null,
) : Training {
    WARM_UP(
        Words("Aufwärmen und Lockern", "Warm up and loosen"), Words("Vor jedem Training, im Stehen; endet an einer Wand", "Before every training, standing; ends at a wall"),
        listOf(
            Exercise.MARCH, Exercise.SHOULDER_ROLL, Exercise.ARM_CIRCLES, Exercise.NECK, Exercise.CHEST, Exercise.WALL_PRESS,
        ),
    ),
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
            Exercise.CHILD, Exercise.DIAGONAL_CRUNCH, Exercise.LONG_SIDE_PLANK,
        ),
        Words(
            "Nur für einen gesunden Rücken und erst, wenn dir „Bauch und Rücken“ leicht fällt. Bei Osteoporose, hohem Blutdruck, Herz- oder Rückenleiden vorher ärztlich fragen.",
            "Only for a healthy back, and once “Belly and back” is easy for you. With osteoporosis, high blood pressure, or a heart or back condition, ask a doctor first.",
        ),
    ),
    SHOULDERS(
        Words("Schultern", "Shoulders"), Words("Im Stehen, mit einer freien Wand", "Standing, with a free wall"),
        listOf(
            Exercise.SHOULDER_ROLL, Exercise.SHOULDER_BLADES, Exercise.SIDE_RAISE,
            Exercise.WALL_SLIDE, Exercise.WALL_PUSH_UP, Exercise.ARM_ACROSS,
        ),
    );

    /** An exercise with two sides counts twice. */
    override val id get() = name

    companion object {
        /** Exercises that are only in the plan for a healthy back. */
        val demanding: Set<Exercise> = STRONG.exercises.toSet() - entries.filter { it != STRONG }.flatMap { it.exercises }.toSet()
    }
}

/** [place] is that of the exercise in its training: the same one may be there twice. */
data class Step(val exercise: Exercise, val side: Side?, val place: Int = 0)
