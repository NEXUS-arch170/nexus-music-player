import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.serialization)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":shared"))

    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)
    implementation(libs.jaudiotagger)

    // JavaFX is the audio and video engine. Gradle version catalogs cannot carry the
    // platform classifier these need, so they stay declared inline.
    implementation("org.openjfx:javafx-base:21.0.5:win")
    implementation("org.openjfx:javafx-graphics:21.0.5:win")
    implementation("org.openjfx:javafx-media:21.0.5:win")
}

compose.desktop {
    application {
        mainClass = "com.nexus.music.desktop.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Msi)
            packageName = "Nexus"
            packageVersion = "1.0.0"
            description = "Offline-first music player"
            vendor = "Nexus"
            copyright = "© 2026"

            // JavaFX and jaudiotagger reach outside the core module graph.
            modules("java.sql", "jdk.unsupported", "java.naming", "java.management")

            windows {
                iconFile.set(project.file("src/main/resources/icon.ico"))
                menuGroup = "Nexus"
                menu = true
                shortcut = true
                dirChooser = true
                perUserInstall = true
                // Must stay stable across releases so upgrades replace rather than duplicate.
                upgradeUuid = "8f3c9d41-5b27-4e8a-9c16-7a2d4e6b1f03"
            }
        }
    }
}
