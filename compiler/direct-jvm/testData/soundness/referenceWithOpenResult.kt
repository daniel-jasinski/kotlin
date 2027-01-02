// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
import kotlinx.coroutines.*
import kotlin.coroutines.*
fun <T> same(t: T): T { log += "same$t"; return t }
fun <T> made(f: () -> T): T { log += "made"; return f() }
fun <T : Any> any(x: Int): T? { log += "any"; return null }
fun <T> both(a: T, b: T): List<T> = listOf(a, b)
fun <T> first(a: List<T>): T = a[0]
var log = ""
fun box(): String { val f: (Int) -> Unit = ::same; f(3); val g: (() -> Unit) -> Unit = ::made; g { log += "x" }; listOf("a").forEach(::same); return log + f.javaClass.superclass.name + g.javaClass.superclass.name }
