plugins {
    // Version-less: the Kotlin plugin is on the build classpath through the Compose plugin.
    kotlin("jvm")
}

// The store, over a plain [com.wasimaster.wmchroma.data.Sql] so the same code runs on the
// phone's SQLite and, in tests, on SQLite through JDBC.
kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    api(project(":engine"))
    api(libs.kotlinx.coroutines.core)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    // SQLite in a JVM test. Apache-2.0; never shipped.
    testImplementation(libs.sqlite.jdbc)
}
