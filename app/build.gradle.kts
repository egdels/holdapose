// Copyright (C) 2026 Christian Kierdorf
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val appVersion = providers.gradleProperty("appVersion").get()
// The version code is made of the three parts and has to grow with them: the last two stay below 100.
require(Regex("""\d+\.\d{1,2}\.\d{1,2}""").matches(appVersion)) { "appVersion has to be like 1.2.3, the last two parts below 100: $appVersion" }
val versionParts = appVersion.split('.').map { it.toInt() }
// What is no release says so in its name: -rc1 for a pre-release, -trial.<commit> for a run started by hand.
val versionSuffix = providers.gradleProperty("versionSuffix").getOrElse("")

android {
    namespace = "de.schliweb.holdapose"
    compileSdk = 37

    defaultConfig {
        applicationId = "de.schliweb.holdapose"
        minSdk = 29
        targetSdk = 37
        versionCode = versionParts[0] * 10000 + versionParts[1] * 100 + versionParts[2]
        versionName = appVersion + versionSuffix
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    // Leaves out the encrypted dependency list, which F-Droid does not accept.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures { compose = true }
}

/** The texts of the menu are written once, in the repository's root; the GPL is appended to the licenses. */
abstract class CopyDocumentsTask : DefaultTask() {
    /** One of each for every language, named after it. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val texts: ConfigurableFileCollection

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val licenses: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val gpl: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun copy() {
        val target = outputDirectory.get().asFile.resolve("docs")
        target.mkdirs()
        texts.forEach { it.copyTo(target.resolve(it.name), overwrite = true) }
        target.resolve("LICENSES.md").writeText(
            licenses.get().asFile.readText() +
                "\n## GNU General Public License, version 3\n\n```\n${gpl.get().asFile.readText()}```\n",
        )
    }
}

androidComponents {
    onVariants { variant ->
        val documents =
            tasks.register<CopyDocumentsTask>("copyDocuments${variant.name.replaceFirstChar { it.uppercase() }}") {
                texts.from(listOf("help/HELP", "PRIVACY").flatMap { name -> listOf("de", "en").map { rootDir.resolve("$name.$it.md") } })
                licenses = rootDir.resolve("OPEN-SOURCE-LICENSES.md")
                gpl = rootDir.resolve("LICENSE")
            }
        variant.sources.assets?.addGeneratedSourceDirectory(documents, CopyDocumentsTask::outputDirectory)
    }
}

dependencies {
    implementation(project(":core"))
    implementation(libs.kotlinx.coroutines.android)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
}
