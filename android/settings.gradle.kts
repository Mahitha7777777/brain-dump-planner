pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "scheduler-android"

// Pure Kotlin business logic. Builds with only a JDK.
include(":domain")

// The Android app needs the Android SDK. Android Studio writes local.properties (sdk.dir)
// when it opens the project, so the module is included only when an SDK is found.
val localProps = file("local.properties").takeIf { it.exists() }?.readLines().orEmpty()
val hasSdk = localProps.any { it.startsWith("sdk.dir=") } ||
    System.getenv("ANDROID_HOME") != null ||
    System.getenv("ANDROID_SDK_ROOT") != null
if (hasSdk) {
    include(":app")
} else {
    logger.lifecycle("Android SDK not found: building :domain only. Open this folder in Android Studio to enable :app.")
}
