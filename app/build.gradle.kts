plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "fr.pannesreseau"
    compileSdk = 35
    defaultConfig {
        applicationId = "fr.pannesreseau"
        minSdk = 28
        targetSdk = 35
        versionCode = 2
        versionName = "1.0"
    }
    defaultConfig {
        // Valeurs lues dans gradle.properties (voir README)
        fun champ(nom: String) = buildConfigField(
            "String", nom, "\"${project.findProperty(nom) ?: ""}\"")
        champ("URL_DONNEES")
        champ("FIREBASE_PROJET")
        champ("FIREBASE_APP_ID")
        champ("FIREBASE_CLE_API")
    }
    buildTypes {
        release { isMinifyEnabled = false }
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation(project(":core"))
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0")
    implementation("org.osmdroid:osmdroid-android:6.1.20")
}
