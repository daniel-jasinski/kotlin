pluginManagement {
    repositories {
        maven(providers.gradleProperty("direct.repository"))
        gradlePluginPortal()
        mavenCentral()
    }
}
dependencyResolutionManagement { repositories { mavenCentral() } }
rootProject.name = "sample"
include("lib", "app", "refused", "shared")
