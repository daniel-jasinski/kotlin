plugins {
    kotlin("jvm") version "2.5.0" apply false
    id("org.jetbrains.kotlin.direct-jvm") version "0.1" apply false
}

subprojects {
    apply(plugin = "org.jetbrains.kotlin.jvm")
    apply(plugin = "org.jetbrains.kotlin.direct-jvm")
    extensions.configure<org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension> { jvmToolchain(17) }
}
