import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// One build. Chroma has no network code at all, so the siblings' F-Droid and offline variants
// would be the same APK: the manifest asks for no INTERNET permission in any build.

val localProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

fun appKey(name: String, env: String = name): String =
    providers.gradleProperty(name).orNull ?: localProperties.getProperty(name) ?: providers.environmentVariable(env).orNull ?: ""

// The family's release key, read the same way the keyboard reads it and never kept in the repo.
// Without the key the release build is unsigned.
val releaseStoreFile = appKey("RELEASE_STORE_FILE")

android {
    namespace = "com.wasimaster.wmchroma"
    compileSdk {
        version = release(37)
    }
    defaultConfig {
        applicationId = "com.wasimaster.wmchroma"
        minSdk = 26
        targetSdk = 36
        versionCode = providers.gradleProperty("wmchroma.versionCode").get().toInt()
        versionName = providers.gradleProperty("wmchroma.versionName").get()
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // No 32-bit x86 phones run Android 8 in any number; the 64-bit emulator still works.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    androidResources {
        // The app is English only, so the libraries' translations (AppCompat, Material3 and the
        // rest bring ~80 locales each) are dead weight in resources.arsc.
        localeFilters += listOf("en")
    }
    // The dependency list Play reads is encrypted for Google alone; F-Droid asks for it gone.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
    signingConfigs {
        create("release") {
            if (releaseStoreFile.isNotEmpty() && file(releaseStoreFile).exists()) {
                storeFile = file(releaseStoreFile)
                storePassword = appKey("RELEASE_STORE_PASSWORD")
                keyAlias = appKey("RELEASE_KEY_ALIAS")
                keyPassword = appKey("RELEASE_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        release {
            // One line, with findByName: F-Droid's builder deletes signing lines.
            signingConfig = signingConfigs.findByName("release")?.takeIf { it.storeFile?.exists() == true }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        // Release minus R8: release-signed, so it installs over a release build, and quick to
        // build. What it does not test is anything R8 does; that is release's job.
        create("fast") {
            initWith(getByName("release"))
            isMinifyEnabled = false
            isShrinkResources = false
            optimization { enable = false }
            matchingFallbacks += listOf("release")
        }
    }
    packaging {
        resources.excludes += setOf(
            "META-INF/{AL2.0,LGPL2.1}", "META-INF/LICENSE*", "META-INF/versions/9/OSGI-INF/MANIFEST.MF",
            // Read only by kotlin-reflect and by tools: the app uses neither at run time.
            "kotlin/**.kotlin_builtins", "META-INF/*.version", "META-INF/*.kotlin_module", "DebugProbesKt.bin",
            "META-INF/version-control-info.textproto", "META-INF/com/android/build/gradle/*",
            // One copy of the Apache 2.0 text per AndroidX artifact, which META-INF/LICENSE* above
            // already drops for every other library.
            "META-INF/androidx/**", "META-INF/NOTICE*",
        )
    }
    lint {
        // An error fails the build. What lint already found when it was turned on is listed in
        // lint-baseline.xml: fix one and delete its entry. The library modules are checked too.
        abortOnError = true
        checkDependencies = true
        baseline = file("lint-baseline.xml")
        lintConfig = file("lint.xml")
        // values-en-rUS holds only the strings whose American spelling differs; the rest fall back
        // to values, so lint's "not translated in en" is every other string.
        disable += "MissingTranslation"
        // Every activity is made again on a configuration change, so a resource read through
        // LocalContext is never stale here.
        warning += setOf("LocalContextGetResourceValueCall", "LocalContextConfigurationRead")
    }
    testOptions.unitTests.isIncludeAndroidResources = true
    testOptions.unitTests.all {
        // Shots and LayoutShots only write their stills. GoldenShots compares with the pictures in
        // src/test/goldens, and records them instead with -Pgoldens=record.
        it.systemProperty("roborazzi.test.record", "true")
        it.systemProperty("chroma.goldens", providers.gradleProperty("goldens").orNull ?: "verify")
        it.maxHeapSize = "3g"
        // Wiring's store, settings and session are one each for a process, so a class would start
        // with whatever the class before it left: each gets a process of its own.
        it.forkEvery = 1
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":engine"))
    implementation(project(":formats"))
    implementation(project(":data"))
    implementation(project(":platform"))
    implementation(project(":capture"))
    implementation(project(":prefs"))
    implementation(project(":shell"))
    implementation(project(":ui:kit"))
    implementation(project(":ui:pickers"))

    implementation("com.wasimaster.wmsuite:theme")
    implementation("com.wasimaster.wmsuite:ui-core")
    implementation("com.wasimaster.wmsuite:settings-ui")
    implementation("com.wasimaster.wmsuite:icons")

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.core.ktx)
    // Says where a hinge or a half-open fold is. Compose already ships this version for itself.
    implementation("androidx.window:window:1.5.0")
    implementation(libs.androidx.appcompat)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.zxing.core)
    // Installs the baseline profile (src/main/baseline-prof.txt and the libraries' own) where no
    // store does it: an APK from F-Droid or GitHub. Compose already brings it; named so it stays.
    implementation(libs.androidx.profileinstaller)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
