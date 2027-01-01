// Build só do backend: usado pelo Dockerfile, sem Android SDK nem Xcode.
rootProject.name = "pertinho"
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories { mavenCentral() }
}

include(":core", ":server")
