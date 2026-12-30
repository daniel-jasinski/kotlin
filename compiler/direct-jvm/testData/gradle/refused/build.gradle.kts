// The task has an action that has to run after the compilation.
tasks.named("compileKotlin") { doLast { println("after the compilation") } }
