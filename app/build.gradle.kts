plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "cz.zlepsovak.webapp"
    compileSdk = 36
    defaultConfig {
        applicationId = "cz.zlepsovak.webapp"
        minSdk = 23
        targetSdk = 36
        versionCode = 15
        versionName = "1.3.10"
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
dependencies {
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.2.0")
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.core:core-splashscreen:1.2.0")
}

// Android test infrastructure and lint only; leave production runtime untouched.
configurations.configureEach {
    val configName = name.lowercase()
    if (configName.startsWith("utp") || configName.startsWith("androidtest") ||
        configName.contains("androidtest") || configName.startsWith("lint") ||
        configName.startsWith("unifiedtestplatform")) {
        resolutionStrategy.eachDependency {
            when {
                requested.group == "org.bouncycastle" && requested.name.endsWith("-jdk18on") -> useVersion("1.85")
                requested.group == "com.google.guava" && requested.name == "guava" -> useVersion(if (requested.version?.endsWith("-android") == true) "33.7.2-android" else "33.7.2-jre")
                requested.group == "com.google.protobuf" && requested.name in setOf("protobuf-java", "protobuf-kotlin", "protobuf-javalite", "protobuf-kotlin-lite") && requested.version?.startsWith("3.") == true -> useVersion("3.25.5")
                requested.group == "io.netty" && requested.name.startsWith("netty-") && requested.version?.startsWith("4.1.") == true -> useVersion("4.1.139.Final")
                requested.group == "org.jdom" && requested.name == "jdom2" -> useVersion("2.0.6.1")
            }
        }
    }
}
