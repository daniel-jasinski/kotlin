plugins {
    kotlin("jvm") version "2.5.0" apply false
    kotlin("plugin.compose") version "2.5.0" apply false
    id("org.jetbrains.kotlin.direct-jvm") version "0.1" apply false
}

subprojects {
    // The one plugin brings the other along.
    apply(plugin = "org.jetbrains.kotlin." + if (name == "shared") "multiplatform" else "jvm")
    apply(plugin = "org.jetbrains.kotlin.direct-jvm")
    extensions.configure<org.jetbrains.kotlin.gradle.dsl.KotlinBaseExtension> { jvmToolchain(17) }
}
