plugins {
    // Version-less: the Kotlin plugin is on the build classpath through the Compose plugin.
    kotlin("multiplatform")
}

// Every colour space, conversion, measure and generator, with no platform import, so they run in a
// JVM test and a browser as they run on the phone.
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
                implementation(libs.material.color.utilities)
            }
        }
        jvmTest {
            kotlin.srcDir("src/test/kotlin")
            resources.srcDir("src/test/resources")
            dependencies {
                implementation(libs.junit)
                // A second, independent implementation to diff conversions against. Test only, never shipped.
                implementation(libs.colormath)
            }
        }
    }
}
