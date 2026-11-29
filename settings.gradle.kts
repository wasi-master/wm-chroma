pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    // Strict for the phone alone. The browser target's Kotlin plugin adds its own download
    // repositories for Node.js, Yarn and Binaryen to the project, which strict mode refuses.
    val wasm = "wasm" in (providers.gradleProperty("wm.kmp.targets").orNull ?: "jvm,wasm").split(',').map { it.trim() }
    repositoriesMode.set(if (wasm) RepositoriesMode.PREFER_PROJECT else RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "wm-chroma"

// The WM Suite libraries come from source, so F-Droid and CI need nothing but this
// checkout. `com.wasimaster.wmsuite:<module>` resolves to vendor/wm-suite.
includeBuild("vendor/wm-suite")

// Plain Kotlin, no Android: the colour maths, the file formats and the store.
include(":engine")
include(":formats")
include(":data")

// Android libraries.
include(":platform")
include(":capture")
include(":prefs")
include(":shell")
include(":ui:kit")
include(":ui:pickers")

include(":app")

// Off the phone, on the same core. `-Pwm.kmp.targets=jvm` (the F-Droid recipe) leaves it out.
val wmTargets = (providers.gradleProperty("wm.kmp.targets").orNull ?: "jvm,wasm").split(',').map { it.trim() }.toSet()
if ("wasm" in wmTargets) {
    include(":shared")
    include(":desktop")
    include(":web")
}
