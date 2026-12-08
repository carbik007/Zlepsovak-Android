// Security overrides for the build classpath only, not the APK runtime.
buildscript {
    configurations.named("classpath") {
        resolutionStrategy.eachDependency {
            when {
                requested.group == "io.netty" && requested.name.startsWith("netty-") && requested.version?.startsWith("4.1.") == true -> useVersion("4.1.139.Final")
                requested.group == "org.bouncycastle" && requested.name.endsWith("-jdk18on") -> useVersion("1.85")
                requested.group == "org.jdom" && requested.name == "jdom2" -> useVersion("2.0.6.1")
            }
        }
    }
}
plugins {
    id("com.android.application") version "8.13.2" apply false
    id("org.jetbrains.kotlin.android") version "2.2.21" apply false
}
