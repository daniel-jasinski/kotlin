val multiplatform = extensions.getByType<org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension>()
multiplatform.jvm()

tasks.register<JavaExec>("runTests") {
    val tests = multiplatform.targets["jvm"].compilations["test"]
    classpath = tests.output.allOutputs + tests.runtimeDependencyFiles!!
    mainClass = "sample.shared.TestsKt"
}
