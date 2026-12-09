plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "cz.zlepsovak.webapp"
    compileSdk = 36
    defaultConfig {
        applicationId = "cz.zlepsovak.webapp"
        minSdk = 23
        targetSdk = 36
        versionCode = 19
        versionName = "1.3.14"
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
        configName.startsWith("unifiedtestplatform") ||
        configName.startsWith("_internal-unified-test-platform-") ||
        configName == "kotlinbouncycastleconfiguration") {
        resolutionStrategy.eachDependency {
            when {
                requested.group == "org.bouncycastle" && requested.name.endsWith("-jdk18on") -> useVersion("1.85")
                requested.group == "com.google.guava" && requested.name == "guava" -> useVersion(if (requested.version?.endsWith("-android") == true) "33.7.2-android" else "33.7.2-jre")
                requested.group == "com.google.protobuf" && requested.name in setOf("protobuf-java", "protobuf-kotlin", "protobuf-javalite", "protobuf-kotlin-lite") && requested.version?.startsWith("3.") == true -> useVersion("3.25.5")
                requested.group == "io.netty" && requested.name.startsWith("netty-") && requested.version?.startsWith("4.1.") == true -> useVersion("4.1.139.Final")
                requested.group == "org.bitbucket.b_c" && requested.name == "jose4j" -> useVersion("0.9.6")
                requested.group == "org.apache.commons" && requested.name == "commons-lang3" && org.gradle.util.GradleVersion.version(requested.version ?: "0") < org.gradle.util.GradleVersion.version("3.18.0") -> useVersion("3.18.0")
                requested.group == "org.apache.commons" && requested.name == "commons-compress" -> useVersion("1.26.0")
                requested.group == "io.opentelemetry" && requested.name in setOf("opentelemetry-api", "opentelemetry-context", "opentelemetry-extension-trace-propagators") -> useVersion("1.67.0")
                requested.group == "org.jdom" && requested.name == "jdom2" -> useVersion("2.0.6.1")
            }
        }
    }
}

// Diagnostic only: report actual selected modules and unresolved dependencies.
tasks.register("securityResolvedVersions") {
    group = "verification"
    doLast {
        val watched = setOf("org.bouncycastle", "io.netty", "com.google.guava", "com.google.protobuf", "org.jdom", "org.bitbucket.b_c", "org.apache.commons", "io.opentelemetry")
        val targets = configurations.filter {
            val n = it.name.lowercase()
            it.isCanBeResolved && (n.startsWith("_internal-unified-test-platform-") ||
                n == "kotlinbouncycastleconfiguration" || n == "debugruntimeclasspath" || n == "releaseruntimeclasspath")
        }.sortedBy { it.name }
        println("Configurations checked: ${targets.size}")
        for (configuration in targets) {
            println("=== ${configuration.name} ===")
            val result = configuration.incoming.resolutionResult
            val modules = result.allComponents.mapNotNull {
                it.id as? org.gradle.api.artifacts.component.ModuleComponentIdentifier
            }.filter { it.group in watched }.map { "${it.group}:${it.module}:${it.version}" }.distinct().sorted()
            if (modules.isEmpty()) println("No watched modules selected")
            modules.forEach { println(it) }
            result.allDependencies.filterIsInstance<org.gradle.api.artifacts.result.UnresolvedDependencyResult>().forEach {
                println("UNRESOLVED: ${it.requested.displayName}: ${it.failure.message}")
            }
        }
    }
}
