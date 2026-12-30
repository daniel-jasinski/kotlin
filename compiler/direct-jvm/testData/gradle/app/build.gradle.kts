dependencies { "implementation"(project(":lib")) }

tasks.register<JavaExec>("run") {
    classpath = project.the<SourceSetContainer>()["main"].runtimeClasspath
    mainClass = "sample.MainKt"
}
