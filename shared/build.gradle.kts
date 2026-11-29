plugins {
    kotlin("multiplatform")
    id("org.jetbrains.compose")
    alias(libs.plugins.kotlin.compose)
}

// The app off the phone, in Compose Multiplatform, for the desktop (:desktop) and the browser
// (:web). src/ported is copied from the phone's sources by tools/port_ui.py, and R.kt and
// res/Text.kt are made from its strings by tools/gen_strings.py; the rest is written here.
val wmTargets = (providers.gradleProperty("wm.kmp.targets").orNull ?: "jvm,wasm").split(',').map { it.trim() }.toSet()

kotlin {
    jvm("desktop") {
        compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
    }
    if ("wasm" in wmTargets) {
        @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
        wasmJs { browser() }
    }
    compilerOptions {
        optIn.addAll(
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "androidx.compose.foundation.ExperimentalFoundationApi",
            "androidx.compose.ui.ExperimentalComposeUiApi",
            "androidx.compose.animation.ExperimentalSharedTransitionApi",
        )
    }
    sourceSets {
        commonMain {
            kotlin.srcDir("src/ported/kotlin")
            // The suite's Material Symbols, which have no Android import.
            kotlin.srcDir("../vendor/wm-suite/icons/src/main/java")
            dependencies {
                api(project(":data"))
                api(project(":formats"))
                api(compose.runtime)
                api(compose.foundation)
                api(compose.animation)
                api(compose.material3)
                api(compose.ui)
                // The phone's navigation library, built for every target.
                implementation("org.jetbrains.androidx.navigation:navigation-compose:2.10.0")
                // What Back does, which that library answers to; the version it uses.
                implementation("org.jetbrains.androidx.navigationevent:navigationevent-compose:1.1.0")
                // Settings files.
                implementation(libs.kotlinx.serialization.json)
                // Only the Icons object the suite's icons hang off.
                implementation("org.jetbrains.compose.material:material-icons-core:1.7.3")
            }
        }
        val desktopTest by getting {
            dependencies {
                implementation(libs.junit)
                implementation(compose.desktop.currentOs)
                // The reader the phone scans QR codes with, to check the ones made here.
                implementation(libs.zxing.core)
            }
        }
    }
}
