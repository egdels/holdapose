# HoldAPose

Back and shoulder exercises with a clock: 30 seconds each, 10 seconds to change position. A figure shows
the movement, and every beginning and end is counted in, to be seen and to be heard. Android 10 and newer,
in German and English. It asks for no permissions and has no access to the network. What you have trained is kept on the device, and on several
devices through a folder that another app synchronises.

It does not replace medical or physiotherapeutic advice.

**Please note:** This is an early version, and there are no downloads yet. It was written with the help of an
AI (Claude), and nobody but the author and the AI has reviewed the code. The exercises were compared with public
instructions, but **no doctor or physiotherapist has looked at them yet**. It has been installed on one phone and
tried on Android 10 and 17 in the emulator.

## Checking a download

Every release has `SHA256SUMS` and a proof that GitHub built the files from this repository:

    gh attestation verify <file> --repo egdels/holdapose \
        --signer-workflow egdels/holdapose/.github/workflows/release.yml --source-ref refs/tags/v<version>
    sha256sum --check --ignore-missing SHA256SUMS

Android checks by itself that an update comes from the same author as the version before. For the first
installation compare the certificate with `app/certificate.sha256`:

    apksigner verify --print-certs HoldAPose-<version>.apk

## Building

Needs JDK 25 and the Android SDK.

    ./gradlew :core:test               also draws all the figures: core/build/figures.png
    ./gradlew :app:lintRelease :app:assembleDebug :app:assembleRelease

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
