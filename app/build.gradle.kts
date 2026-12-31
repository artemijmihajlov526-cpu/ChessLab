plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.chesslab"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.chesslab"
        minSdk = 23
        targetSdk = 35
        versionCode = 6
        versionName = "0.8.0"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    defaultConfig {
        buildConfigField("String", "QWEN_PROXY_URL", "\"\"")
        buildConfigField("String", "APP_ACCESS_TOKEN", "\"\"")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("com.github.bhlangonijr:chesslib:1.3.4")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
