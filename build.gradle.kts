// Security overrides for the build classpath only, not the APK runtime.
buildscript {
    configurations.named("classpath") {
        resolutionStrategy.eachDependency {
            when {
                requested.group == "com.google.guava" && requested.name == "guava" -> useVersion("33.7.2-jre")
                requested.group == "com.google.protobuf" && requested.name in setOf("protobuf-java", "protobuf-kotlin", "protobuf-javalite", "protobuf-kotlin-lite") && requested.version?.startsWith("3.") == true -> useVersion("3.25.5")
                requested.group == "io.netty" && requested.name.startsWith("netty-") && requested.version?.startsWith("4.1.") == true -> useVersion("4.1.139.Final")
                requested.group == "org.bouncycastle" && requested.name.endsWith("-jdk18on") -> useVersion("1.85")
                requested.group == "org.bitbucket.b_c" && requested.name == "jose4j" -> useVersion("0.9.6")
                requested.group == "org.apache.commons" && requested.name == "commons-lang3" && org.gradle.util.GradleVersion.version(requested.version ?: "0") < org.gradle.util.GradleVersion.version("3.18.0") -> useVersion("3.18.0")
                requested.group == "org.apache.commons" && requested.name == "commons-compress" -> useVersion("1.26.0")
                requested.group == "io.opentelemetry" && requested.name in setOf("opentelemetry-api", "opentelemetry-context", "opentelemetry-extension-trace-propagators") -> useVersion("1.67.0")
                requested.group == "org.jdom" && requested.name == "jdom2" -> useVersion("2.0.6.1")
            }
        }
    }
}
plugins {
    id("com.android.application") version "8.13.2" apply false
    id("org.jetbrains.kotlin.android") version "2.5.0" apply false
}
