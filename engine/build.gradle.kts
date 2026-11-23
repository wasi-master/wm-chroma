plugins {
    // Version-less: the Kotlin plugin is on the build classpath through the Compose plugin.
    kotlin("jvm")
}

// Plain Kotlin with no Android import: every colour space, conversion, measure and generator, so
// they run in a JVM test exactly as they run on the phone.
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
    implementation(libs.material.color.utilities)
    testImplementation(libs.junit)
    // A second, independent implementation to diff conversions against. Test only, never shipped.
    testImplementation(libs.colormath)
}
