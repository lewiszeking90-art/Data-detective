plugins {
    id("com.android.application") version "8.7.3"
    id("org.jetbrains.kotlin.android") version "2.0.21"
}

android {
    namespace = "com.datadetective"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.datadetective"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    sourceSets {
        getByName("main") {
            manifest.srcFile("AndroidManifest.xml")
            java.setSrcDirs(listOf("."))
            java.exclude(
                ".github/**",
                ".gradle/**",
                "build/**",
                "README.md",
                "settings.gradle.kts",
                "build.gradle.kts",
                "gradle.properties"
            )
        }
    }
}
