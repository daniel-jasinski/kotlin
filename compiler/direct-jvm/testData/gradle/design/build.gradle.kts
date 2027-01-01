apply(plugin = "org.jetbrains.kotlin.plugin.compose")
dependencies { "implementation"("androidx.compose.runtime:runtime-desktop:1.13.0") }

tasks.register<JavaExec>("runTests") {
    classpath = project.the<SourceSetContainer>()["test"].runtimeClasspath
    mainClass = "sample.TestsKt"
}

// Real builds give the option like this.
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    compilerOptions.freeCompilerArgs.addAll("-P", "plugin:androidx.compose.compiler.plugins.kotlin:generateFunctionKeyMetaAnnotations=true")
}
