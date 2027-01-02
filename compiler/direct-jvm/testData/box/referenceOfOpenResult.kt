fun <T> same(t: T): T { log += "same$t"; return t }
fun <T> made(f: () -> T): T { log += "made"; return f() }
fun <T : Any> any(x: Int): T? { log += "any"; return null }
fun <T> both(a: T, b: T): List<T> = listOf(a, b)
fun <T> first(a: List<T>): T = a[0]
var log = ""
fun take(f: (Unit) -> Unit) = f(Unit)
private fun result(): String { take(::same); val f: (Unit) -> Unit = ::same; f(Unit); return log + f.javaClass.superclass.name }

fun box(): String = result().let { if (it == "samekotlin.Unitsamekotlin.Unitkotlin.jvm.internal.FunctionReferenceImpl") "OK" else it }
