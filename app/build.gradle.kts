plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "cz.zlepsovak.webapp"
    compileSdk = 36
    defaultConfig {
        applicationId = "cz.zlepsovak.webapp"
        minSdk = 23
        targetSdk = 36
        versionCode = 6
        versionName = "1.3.1"
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
    implementation("com.google.firebase:firebase-messaging:24.1.2")
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.core:core-splashscreen:1.2.0")
}
