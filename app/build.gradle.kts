plugins {
    id("com.google.gms.google-services") version "4.4.4" apply false
    id("com.android.application") version "9.4.1"
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.10"
}

if (file("google-services.json").exists()) apply(plugin = "com.google.gms.google-services")

android {
    namespace = "kz.studyflow.campus"
    compileSdk = 37

    defaultConfig {
        applicationId = "kz.studyflow.campus"
        minSdk = 26
        targetSdk = 36
        val legacyOwner = providers.gradleProperty("legacyOwnerUid").orNull.orEmpty()
        require(legacyOwner.matches(Regex("[A-Za-z0-9_-]{0,128}")))
        buildConfigField("String", "LEGACY_OWNER_UID", "\"" + legacyOwner + "\"")
        versionCode = 2
        versionName = "0.2.0"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform("com.google.firebase:firebase-bom:34.7.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation(platform("androidx.compose:compose-bom:2026.03.00"))
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.10.2")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.12.4")
    implementation("androidx.navigation:navigation-compose:2.9.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.10.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
}


