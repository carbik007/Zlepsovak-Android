pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
// Apply security rules to settings-level build dependencies before plugin resolution.
buildscript {
    configurations.configureEach {
        resolutionStrategy.eachDependency {
            when {
                requested.group == "org.bouncycastle" && requested.name.endsWith("-jdk18on") -> useVersion("1.85")
                requested.group == "com.google.guava" && requested.name == "guava" -> useVersion("33.7.2-jre")
                requested.group == "com.google.protobuf" && requested.name in setOf("protobuf-java", "protobuf-kotlin", "protobuf-javalite", "protobuf-kotlin-lite") && requested.version?.startsWith("3.") == true -> useVersion("3.25.5")
                requested.group == "io.netty" && requested.name.startsWith("netty-") && requested.version?.startsWith("4.1.") == true -> useVersion("4.1.139.Final")
                requested.group == "org.jdom" && requested.name == "jdom2" -> useVersion("2.0.6.1")
            }
        }
    }
}
dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }
rootProject.name = "Zlepsovak"
include(":app")
