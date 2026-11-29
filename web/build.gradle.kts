plugins {
    kotlin("multiplatform")
    id("org.jetbrains.compose")
    alias(libs.plugins.kotlin.compose)
}

// The web app at wmchroma.pages.dev/app/: the shared screens (:shared) in a browser tab, on
// Kotlin/Wasm. This module is the shell around them: storage in sql.js, files, and the page
// itself (src/wasmJsMain/resources). assemble-site.sh puts its build together with the site's
// other pages.

// The version About shows, from gradle.properties.
val appVersionName = providers.gradleProperty("wmchroma.versionName")
val generatedVersionDir = layout.buildDirectory.dir("generated/wmchroma-version")
val generateAppVersion by tasks.registering {
    // Locals, so the action captures no script object (configuration cache).
    val version = appVersionName
    val outDir = generatedVersionDir
    inputs.property("version", version)
    outputs.dir(outDir)
    doLast {
        val file = outDir.get().file("com/wasimaster/wmchroma/web/AppVersion.kt").asFile
        file.parentFile.mkdirs()
        file.writeText(
            "package com.wasimaster.wmchroma.web\n\n" +
                "/** The app's version, from gradle.properties. Written by the build. */\n" +
                "internal const val APP_VERSION = \"${version.get()}\"\n",
        )
    }
}

kotlin {
    @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
    wasmJs {
        browser {
            commonWebpackConfig {
                outputFileName = "wmchroma.js"
            }
        }
        binaries.executable()
    }
    compilerOptions {
        optIn.addAll(
            "kotlin.js.ExperimentalWasmJsInterop",
            "androidx.compose.ui.ExperimentalComposeUiApi",
        )
        // Reading past an array's end otherwise traps, which nothing can catch: a bad file would
        // end the app instead of being refused.
        freeCompilerArgs.add("-Xwasm-enable-array-range-checks")
    }
    sourceSets {
        val wasmJsMain by getting {
            kotlin.srcDir(generateAppVersion)
            dependencies {
                implementation(project(":shared"))
                implementation(compose.ui)
                implementation("org.jetbrains.androidx.navigation:navigation-compose:2.10.0")
                // window and document: out of the Wasm standard library since Kotlin 2.2.
                implementation("org.jetbrains.kotlinx:kotlinx-browser:0.5.0")
                // SQLite compiled to WebAssembly. Not bundled: webpack.config.d/sqljs.js copies its
                // script and its .wasm next to index.html, which loads them as plain files.
                implementation(npm("sql.js", "1.17.0"))
            }
        }
    }
}

// The data files the phone ships as assets.
tasks.named<ProcessResources>("wasmJsProcessResources") {
    from(rootProject.file("app/src/main/assets")) { into("assets") }
}
