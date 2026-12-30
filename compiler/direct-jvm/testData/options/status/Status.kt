interface Results {
    fun used(): Int
    @IgnorableReturnValue fun ignorable(): Int
    val property: Int
    fun body() = 1
}
class Implements(val x: Int) : Results {
    constructor() : this(1)
    override fun used() = 1
    @IgnorableReturnValue override fun ignorable() = 2
    override val property get() = 3
    override fun toString() = "implements"
    companion object { const val CONSTANT = 1 }
}
class Delegates(other: Results) : Results by other
data class Hidden private constructor(val x: Int)
data class Internal internal constructor(val x: Int)
@ExposedCopyVisibility data class Exposed private constructor(val x: Int)
data object Single
enum class Entries(val number: Int) { ONE(1), TWO(2); fun next() = number + 1 }
@JvmInline value class Value(val text: String) { val size get() = text.length }
class FromJava : Runnable, Comparator<String> { override fun run() {}; override fun compare(a: String, b: String) = 0 }
class Listed : ArrayList<String>() { override fun add(element: String) = true }
annotation class Note(val x: Int)
fun top() = 1
val constant = 1
var variable = 2
fun String.extension() = 1
inline fun inlined(block: () -> Unit) { block() }
private fun hidden() = 1
suspend fun suspends() = 1
val function = { x: Int -> x }
