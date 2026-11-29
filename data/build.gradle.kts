plugins {
    // Version-less: the Kotlin plugin is on the build classpath through the Compose plugin.
    kotlin("multiplatform")
}

// The store, over a plain [com.wasimaster.wmchroma.data.Sql]: the phone's SQLite, sql.js in a
// browser and, in tests, SQLite through JDBC.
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
                api(libs.kotlinx.coroutines.core)
            }
        }
        jvmTest {
            kotlin.srcDir("src/test/kotlin")
            resources.srcDir("src/test/resources")
            dependencies {
                implementation(libs.junit)
                implementation(libs.kotlinx.coroutines.test)
                // SQLite in a JVM test. Apache-2.0; never shipped.
                implementation(libs.sqlite.jdbc)
            }
        }
    }
}
