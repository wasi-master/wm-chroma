import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm")
    id("org.jetbrains.compose")
    alias(libs.plugins.kotlin.compose)
}

// The desktop app: a window and a menu bar around the shared screens (:shared), over bundled
// SQLite, packaged by jpackage for macOS, Windows and Linux.

val versionName: String = providers.gradleProperty("wmchroma.versionName").get()

// jpackage takes only MAJOR[.MINOR[.BUILD]] numbers, so "0.1.0-beta" packages as "0.1.0".
val packageNumbers: String = Regex("""^\d+(\.\d+){0,2}""").find(versionName)?.value ?: "1.0.0"

// macOS refuses a bundle version whose first number is 0, so the Mac package alone carries 0.x.y
// as 1.x.y. Drop this once the app reaches 1.0, or a 0.9 and a 1.9 would share a Mac version.
val macPackageNumbers: String = packageNumbers.split('.').toMutableList()
    .also { if (it[0] == "0") it[0] = "1" }
    .joinToString(".")

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        optIn.add("androidx.compose.ui.ExperimentalComposeUiApi")
    }
}

// The version About shows, the data files the phone ships as assets, and the window's icon, all
// read from where they already are.
tasks.named<ProcessResources>("processResources") {
    val version = versionName
    inputs.property("version", version)
    filesMatching("version.txt") { expand("version" to version) }
    from(rootProject.file("app/src/main/assets")) { into("assets") }
    from("icons") {
        include("wm-chroma-256.png")
        into("icon")
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(compose.desktop.currentOs)
    implementation(libs.androidx.sqlite)
    implementation(libs.androidx.sqlite.bundled)
    // Dispatchers.Main, for the system's file dialogs.
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(compose.desktop.uiTestJUnit4)
    testImplementation("org.jetbrains.androidx.navigation:navigation-compose:2.10.0")
}

// ScreensTest's pictures, so they come back with a result reused from the build cache.
tasks.named<Test>("test") {
    outputs.dir(layout.buildDirectory.dir("screens")).withPropertyName("screens")
}

compose.desktop {
    application {
        mainClass = "com.wasimaster.wmchroma.desktop.MainKt"

        // Nothing is shrunk or renamed: SQLite's native code finds its classes by name.
        buildTypes.release.proguard {
            isEnabled.set(false)
        }

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Exe, TargetFormat.Deb, TargetFormat.Rpm)
            packageName = "WM Chroma"
            packageVersion = packageNumbers
            description = "Pick, mix, check and keep colours."
            vendor = "Wasi Master"
            copyright = "Copyright (c) 2026 Wasi Master. MIT License."
            licenseFile.set(rootProject.file("LICENSE"))
            // SQLite's and Skia's loaders use sun.misc.Unsafe; the rest is what the app calls.
            // `./gradlew :desktop:suggestRuntimeModules` checks the list.
            modules("java.instrument", "jdk.unsupported")

            // Palette files open in the app. The phone's other kinds (JSON, CSS, text) have
            // their own apps on a computer, and come in through Import.
            fileAssociation(mimeType = "application/x-adobe-swatch-exchange", extension = "ase", description = "Adobe swatch exchange")
            fileAssociation(mimeType = "application/x-photoshop-swatches", extension = "aco", description = "Photoshop swatches")
            fileAssociation(mimeType = "text/x-gimp-gpl", extension = "gpl", description = "GIMP palette")
            fileAssociation(mimeType = "application/x-procreate-swatches", extension = "swatches", description = "Procreate swatches")

            macOS {
                bundleID = "com.wasimaster.wmchroma"
                packageVersion = macPackageNumbers
                dmgPackageVersion = macPackageNumbers
                pkgPackageVersion = macPackageNumbers
                appCategory = "public.app-category.graphics-design"
                iconFile.set(file("icons/wm-chroma.icns"))
                infoPlist {
                    // wmchroma: share codes open in Import.
                    extraKeysRawXml = """
                        <key>CFBundleURLTypes</key>
                        <array>
                          <dict>
                            <key>CFBundleURLName</key>
                            <string>com.wasimaster.wmchroma.share</string>
                            <key>CFBundleURLSchemes</key>
                            <array>
                              <string>wmchroma</string>
                            </array>
                          </dict>
                        </array>
                    """.trimIndent()
                }
            }

            windows {
                menuGroup = "WM Chroma"
                shortcut = true
                perUserInstall = true
                dirChooser = true
                // Fixed for the life of the app, so a new MSI replaces the old install.
                upgradeUuid = "669170d9-8193-40d1-ac41-f29a7166ddbd"
                iconFile.set(file("icons/wm-chroma.ico"))
            }

            linux {
                // Debian and RPM package names may not hold spaces.
                packageName = "wm-chroma"
                // The Debian section and RPM group; the menu group becomes the .desktop entry's category.
                appCategory = "graphics"
                menuGroup = "Graphics"
                shortcut = true
                rpmLicenseType = "MIT"
                iconFile.set(file("icons/wm-chroma-512.png"))
            }
        }
    }
}
