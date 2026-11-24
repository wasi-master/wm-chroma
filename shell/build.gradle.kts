plugins {
    alias(libs.plugins.android.library)
}

// Shell identity for the few things no ordinary app may do: a screen picture without the
// screen-share prompt, the system's colour settings, and app-op grants to WM Chroma itself.
// Commands run as the shell user through Shizuku (or Sui), or as root once the person turns
// Use root on. Nothing here runs until one of those doors has been opened; see ShellAccess.
android {
    namespace = "com.wasimaster.wmchroma.shell"
    compileSdk {
        version = release(37)
    }
    defaultConfig {
        minSdk = 26
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    // IShellService, the Shizuku user service's interface.
    buildFeatures { aidl = true }
    testOptions.unitTests.isIncludeAndroidResources = true
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    api(libs.shizuku.api)
    implementation(libs.shizuku.provider)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}
