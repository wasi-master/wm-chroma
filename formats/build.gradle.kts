plugins {
    // Version-less: the Kotlin plugin is on the build classpath through the Compose plugin.
    kotlin("jvm")
}

// Palette files in and out (ASE, ACO, GPL, Procreate swatches, CSS, tokens) and code export.
// Every file is treated as a stranger's: bounds-checked, capped, and never thrown out of.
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
    testImplementation(libs.junit)
}
