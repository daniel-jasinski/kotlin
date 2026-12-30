tasks.register<JavaExec>("runTests") {
    classpath = project.the<SourceSetContainer>()["test"].runtimeClasspath
    mainClass = "sample.TestsKt"
}
