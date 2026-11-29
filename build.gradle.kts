plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.compose.multiplatform) apply false
}

// One task for every JVM and Android unit test, so a run never skips :app.
tasks.register("unitTests") {
    group = "verification"
    description = "Runs the unit tests of every module."
    dependsOn(
        ":engine:jvmTest", ":formats:jvmTest", ":data:jvmTest",
        ":platform:testDebugUnitTest", ":capture:testDebugUnitTest", ":prefs:testDebugUnitTest", ":shell:testDebugUnitTest",
        ":ui:kit:testDebugUnitTest", ":ui:pickers:testDebugUnitTest",
        ":app:testDebugUnitTest",
    )
}
