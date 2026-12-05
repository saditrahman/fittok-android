plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.gms.google-services") apply false
}

if (file("google-services.json").exists() || file("src/debug/google-services.json").exists() ||
    file("src/release/google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

android { namespace = "app.fittok.mobile"; compileSdk = 35
    defaultConfig { applicationId = "app.fittok.mobile"; minSdk = 26; targetSdk = 35; versionCode = 1; versionName = "1.0"; buildConfigField("String", "API_BASE_URL", "\"${providers.gradleProperty("fittokApiBaseUrl").orElse("https://fittok-server.onrender.com/api/").get()}\""); buildConfigField("String", "SOCKET_BASE_URL", "\"${providers.gradleProperty("fittokSocketUrl").orElse("https://fittok-server.onrender.com").get()}\""); buildConfigField("String", "FIREBASE_API_KEY", "\"${providers.gradleProperty("fittokFirebaseApiKey").orElse("").get()}\""); buildConfigField("String", "FIREBASE_APP_ID", "\"${providers.gradleProperty("fittokFirebaseAppId").orElse("").get()}\""); buildConfigField("String", "FIREBASE_PROJECT_ID", "\"${providers.gradleProperty("fittokFirebaseProjectId").orElse("").get()}\""); buildConfigField("String", "FIREBASE_SENDER_ID", "\"${providers.gradleProperty("fittokFirebaseSenderId").orElse("").get()}\"") }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    buildFeatures { compose = true; buildConfig = true }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}

kotlin { jvmToolchain(17) }

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.google.firebase:firebase-messaging:24.1.0")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("com.google.zxing:core:3.5.3")
    implementation("com.google.android.gms:play-services-location:21.3.0")
    implementation("io.socket:socket.io-client:2.1.0")
    implementation("androidx.media3:media3-common:1.9.0")
    implementation("androidx.media3:media3-transformer:1.9.0")
    implementation("androidx.media3:media3-effect:1.9.0")
    implementation("androidx.media3:media3-exoplayer:1.9.0")
    implementation("androidx.media3:media3-ui:1.9.0")
    implementation("androidx.camera:camera-camera2:1.5.2")
    implementation("androidx.camera:camera-lifecycle:1.5.2")
    implementation("androidx.camera:camera-view:1.5.2")
    implementation("androidx.camera:camera-video:1.5.2")
    implementation("com.google.mlkit:pose-detection:18.0.0-beta5")
    implementation("com.google.mlkit:barcode-scanning:17.3.0")
    implementation("com.twilio:video-android:7.10.6")
    implementation("org.osmdroid:osmdroid-android:6.1.20")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
