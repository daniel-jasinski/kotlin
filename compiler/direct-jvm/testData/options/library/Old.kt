package old

/** Compiled without JVM defaults, so that the bodies are in classes of their own. */
interface Old<T> {
    fun same(value: T): T = value
    val name: String get() = "old"
    fun open(): String
}
