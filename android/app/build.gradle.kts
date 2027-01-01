import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

val local = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

// Push notifications switch on by dropping Firebase's google-services.json into this folder (it is git-ignored).
// Without it the app builds exactly as before, with no Firebase code inside.
val firebaseFile = file("google-services.json")
val push = firebaseFile.exists()
@Suppress("UNCHECKED_CAST")
val firebase: Map<String, String> = if (!push) emptyMap() else {
    val j = groovy.json.JsonSlurper().parse(firebaseFile) as Map<String, Any?>
    val info = j["project_info"] as Map<String, Any?>
    val client = (j["client"] as List<Map<String, Any?>>).first { c ->
        ((c["client_info"] as Map<String, Any?>)["android_client_info"] as Map<String, Any?>)["package_name"] == "com.tabby.app"
    }
    mapOf(
        "project" to info["project_id"].toString(), "sender" to info["project_number"].toString(),
        "app" to (client["client_info"] as Map<String, Any?>)["mobilesdk_app_id"].toString(),
        "key" to ((client["api_key"] as List<Map<String, Any?>>).first()["current_key"]).toString(),
    )
}

android {
    namespace = "com.tabby.app"
    compileSdk = 37
    compileSdkMinor = 1

    defaultConfig {
        applicationId = "com.tabby.app"
        minSdk = 26
        targetSdk = 36
        // -Ptabby.testCode / -Ptabby.updateUrl exist only to rehearse an update against a local server.
        versionCode = (findProperty("tabby.testCode") as String?)?.toInt() ?: 13
        versionName = "0.1.12"
        val updateUrl = findProperty("tabby.updateUrl") as String? ?: "https://tabby.ruvizo.com/version.json"
        buildConfigField("String", "UPDATE_URL", "\"$updateUrl\"")
        manifestPlaceholders["cleartext"] = updateUrl.startsWith("http://").toString()
        // The relay is public by design: it only ever sees encrypted data.
        buildConfigField("String", "RELAY_URL", "\"${local.getProperty("tabby.relayUrl", "https://tabby-sync.saurabhgmatprep.workers.dev")}\"")
        // Optional Google sign-in: set tabby.googleWebClientId in local.properties (see docs/GOOGLE_SIGN_IN.md).
        buildConfigField("boolean", "PUSH", push.toString())
        for (k in listOf("project", "sender", "app", "key")) buildConfigField("String", "FCM_" + k.uppercase(), "\"${firebase[k].orEmpty()}\"")
        manifestPlaceholders["pushEnabled"] = push.toString()
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${local.getProperty("tabby.googleWebClientId", "")}\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions { unitTests.isReturnDefaultValues = true }
    if (push) sourceSets.getByName("main").java.srcDir("src/push/java")
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
    if (push) {
        implementation(platform("com.google.firebase:firebase-bom:35.1.0"))
        implementation("com.google.firebase:firebase-messaging")
    }
    val bom = platform("androidx.compose:compose-bom:2026.12.00")
    implementation(bom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.biometric:biometric:1.4.0")
    implementation("androidx.camera:camera-camera2:1.7.0")
    implementation("androidx.camera:camera-lifecycle:1.7.0")
    implementation("androidx.camera:camera-view:1.7.0")
    implementation("com.google.android.gms:play-services-mlkit-text-recognition:19.0.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.navigation:navigation-compose:2.10.2")

    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    implementation("com.google.zxing:core:3.5.4")

    implementation("androidx.credentials:credentials:1.6.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.6.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.2.1")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
}
