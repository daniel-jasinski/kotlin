pluginManagement {
    repositories {
        maven(providers.gradleProperty("direct.repository"))
        gradlePluginPortal()
        mavenCentral()
    }
}
dependencyResolutionManagement { repositories { mavenCentral(); google() } }
rootProject.name = "sample"
include("lib", "app", "refused", "shared", "design")
