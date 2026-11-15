plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "dev.clean.play"
    compileSdk = 37
    defaultConfig {
        applicationId = "dev.clean.play"
        // D-020: Android 13+, so the app never needs a location permission for nearby play.
        minSdk = 33
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0-networking"
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint { abortOnError = true }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    // D-012/D-023: phone-to-phone play without internet or a router (owner-approved 2026-11-15).
    // Pinned to 19.3.0 on purpose: 19.4.0 needs an extra build library (core library desugaring)
    // and 19.5.x needs Kotlin 2.4. Revisit when the Kotlin/Android build tools are next upgraded.
    //noinspection GradleDependency
    implementation("com.google.android.gms:play-services-nearby:19.3.0")
    testImplementation("junit:junit:4.13.2")
}
