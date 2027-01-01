// WITH_STDLIB
// A lambda for a type parameter gets a value class in its box. What it hands to a closure of its own is the value.
import kotlin.coroutines.*

@JvmInline value class Any1(val a: Any?)
@JvmInline value class Text(val a: String)
@JvmInline value class Number1(val a: Long)

fun interface Sam<X> { fun go(x: X): String }

fun <A> pass(a: A, f: (A) -> String): String = f(a)
fun <A> viaSam(a: A, f: Sam<A>): String = f.go(a)
fun <A> viaSuspend(a: A, f: suspend (A) -> String): String = started { f(a) }
fun call(f: () -> String): String = f()
fun started(f: suspend () -> String): String {
    var r = ""
    f.startCoroutine(Continuation(EmptyCoroutineContext) { r = it.getOrThrow() })
    return r
}

fun box(): String {
    val results = listOf(
        "lambda" to pass(Any1("p")) { e -> call { "${e.a} $e" } },
        "null" to pass(Any1(null) as Any1?) { e -> call { "${e?.a ?: "p"} ${Any1(e?.a ?: "p")}" } },
        "sam" to viaSam(Any1("p"), Sam { e -> call { "${e.a} $e" } }),
        "suspend lambda" to viaSuspend(Any1("p")) { e -> started { "${e.a} $e" } },
        "object" to pass(Any1("p")) { e -> object { fun text() = "${e.a} $e" }.text() },
        "local class" to pass(Any1("p")) { e ->
            class Local(val before: String) { val x = e.a; fun text() = "$before$x $e" }
            Local("").text()
        },
        "local function" to pass(Any1("p")) { e ->
            fun text(): String = "${e.a} $e"
            text()
        },
        "reference" to pass(Any1("p")) { e ->
            fun text(): String = "${e.a} $e"
            call(::text)
        },
        "Java reference" to pass(Any1("p")) { e ->
            fun text(): String = "${e.a} $e"
            java.util.function.Supplier(::text).get()
        },
    )
    for ((name, result) in results) if (result != "p Any1(a=p)") return "fail $name: $result"
    val text = pass(Text("p")) { e -> call { "${e.a} $e" } }
    if (text != "p Text(a=p)") return "fail text: $text"
    val number = pass(Number1(7)) { e -> call { "${e.a} $e" } }
    if (number != "7 Number1(a=7)") return "fail number: $number"
    val unsigned = pass(9uL) { e -> call { "$e" } }
    if (unsigned != "9") return "fail unsigned: $unsigned"
    return "OK"
}
