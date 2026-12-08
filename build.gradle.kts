plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.compose.multiplatform) apply false
}

/*
 * Gradle writes thousands of short-lived files into build/. When the project sits in a
 * synced folder, OneDrive holds those files open to upload them and deletes fail
 * mid-build with AccessDeniedException, on a different task each time.
 *
 * Only redirects when the project really is inside OneDrive, so a clone kept elsewhere
 * builds into the usual place.
 */
val insideSyncedFolder = rootDir.path.contains("OneDrive", ignoreCase = true)
if (insideSyncedFolder) {
    val outputRoot = File(System.getProperty("user.home"), "NexusBuild")
    allprojects {
        layout.buildDirectory.set(File(outputRoot, project.name))
    }
}
