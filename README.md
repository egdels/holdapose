# HoldAPose

Back and shoulder exercises with a clock: 30 seconds each, 10 seconds to change position. A figure shows
the movement, and every beginning and end is counted in, to be seen and to be heard. Android 10 and newer,
in German and English. No permissions and no network. What you have trained is kept on the device, and on several
devices through a folder that another app synchronises.

It does not replace medical or physiotherapeutic advice.

## Building

Needs JDK 25 and the Android SDK.

    ./gradlew :core:test               also draws all the figures: core/build/figures.png
    ./gradlew :app:lintRelease :app:assembleDebug

## Parts

| Folder | Content |
|---|---|
| `core` | exercises and plans, the course of a training, the history and how devices merge it, sounds and figures; plain Kotlin, no Android |
| `app` | the Android app |
| `help` | the help texts, shown in the app |

`EXERCISES.md` says which public instructions each exercise was compared with. Look for a source before adding a new one.

**A new exercise** is one entry in `Exercise.kt`: its texts and two poses, between which the figure moves.
The test draws it. Then add it to a plan in the same file.

## License

GPL-3.0-or-later, see `LICENSE`. Other people's work in the app: `OPEN-SOURCE-LICENSES.md`.
