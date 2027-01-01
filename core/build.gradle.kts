import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    // O app Android também consome a variante JVM, pois aqui só há Kotlin puro.
    jvm { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies { api(libs.serialization.json) }
        commonTest.dependencies { implementation(libs.kotlin.test) }
    }
}
