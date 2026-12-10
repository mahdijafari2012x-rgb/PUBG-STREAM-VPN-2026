plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.pubgstream.vpn"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.pubgstream.vpn"
        minSdk = 23
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }
}

dependencies {
    implementation("com.wireguard.android:tunnel:1.0.20230706")
}
