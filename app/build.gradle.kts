plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// Amíg nincs Firebase-fájl, az app akkor is lefordul, csak a beállítási képernyőt mutatja
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

// A verziót a gradle.properties appVersion sora adja meg
val appVersion = providers.gradleProperty("appVersion").get().trim()
val (versionMajor, versionMinor, versionPatch) = appVersion.split(".").map { it.toInt() }

android {
    namespace = "hu.csalad.golvaros"
    compileSdk = 35

    defaultConfig {
        applicationId = "hu.csalad.golvaros"
        minSdk = 26
        targetSdk = 35
        versionCode = versionMajor * 10_000 + versionMinor * 100 + versionPatch
        versionName = appVersion
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // A beépített frissítő innen tudja, melyik repó kiadásait nézze
        buildConfigField(
            "String", "GITHUB_REPO", "\"${System.getenv("GITHUB_REPOSITORY").orEmpty()}\""
        )
    }

    // A kulcsot a CI adja át a GitHub Secretsből; a repóban nincs kulcs.
    val signingKeystore = System.getenv("SIGNING_KEYSTORE_FILE")
    if (signingKeystore != null) {
        signingConfigs.create("release") {
            storeFile = file(signingKeystore)
            storePassword = System.getenv("SIGNING_PASSWORD")
            keyAlias = "golvaros"
            keyPassword = System.getenv("SIGNING_PASSWORD")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.12.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")

    val lifecycleVersion = "2.8.7"
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:$lifecycleVersion")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:$lifecycleVersion")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    // Csak az ingyenes Spark csomagban is elérhető Firebase-részek
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0")

    testImplementation("junit:junit:4.13.2")
}

// A küldetések mért teljesítési aránya így látszik a GitHub naplójában
tasks.withType<Test> {
    testLogging { showStandardStreams = true; events("started", "failed") }
}
