plugins {
    // Version-less: the Kotlin plugin is on the build classpath through the Compose plugin.
    kotlin("multiplatform")
}

// Palette files in and out (ASE, ACO, GPL, Procreate swatches, CSS, tokens) and code export.
// Every file is treated as a stranger's: bounds-checked, capped, and never thrown out of.
// Common code is in src/main and the tests, which run on the JVM, in src/test.
val wmTargets = (providers.gradleProperty("wm.kmp.targets").orNull ?: "jvm,wasm").split(',').map { it.trim() }.toSet()

kotlin {
    jvm {
        compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
    }
    if ("wasm" in wmTargets) {
        @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
        wasmJs { browser() }
    }
    compilerOptions {
        optIn.add("kotlin.time.ExperimentalTime")
    }
    sourceSets {
        commonMain {
            kotlin.srcDir("src/main/kotlin")
            dependencies {
                api(project(":engine"))
            }
        }
        jvmTest {
            kotlin.srcDir("src/test/kotlin")
            resources.srcDir("src/test/resources")
            dependencies {
                implementation(libs.junit)
            }
        }
    }
}
