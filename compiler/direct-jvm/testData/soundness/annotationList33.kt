@[Retention(AnnotationRetention.SOURCE)] @[Target(AnnotationTarget.TYPE)] annotation class A
val f: @[A] (Int) -> Int = { it }
val g: @[A] Int.() -> Int = { this }
val h: List<@[A] suspend () -> Unit> = emptyList()
val i: (@[A] () -> Unit)? = null
val j: @[ExtensionFunctionType] (Int) -> Int = { it }
