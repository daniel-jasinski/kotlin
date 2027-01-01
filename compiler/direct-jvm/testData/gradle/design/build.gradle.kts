apply(plugin = "org.jetbrains.kotlin.plugin.compose")
dependencies { "implementation"("androidx.compose.runtime:runtime-desktop:1.13.0") }

tasks.register<JavaExec>("runTests") {
    classpath = project.the<SourceSetContainer>()["test"].runtimeClasspath
    mainClass = "sample.TestsKt"
}
