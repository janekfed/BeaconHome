plugins { id("com.android.application") }
android {
    namespace = "pl.janekfed.beacondetector"
    compileSdk = 36
    defaultConfig {
        applicationId = "pl.janekfed.beacondetector"
        minSdk = 33
        targetSdk = 36
        versionCode = 5
        versionName = "1.4"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
