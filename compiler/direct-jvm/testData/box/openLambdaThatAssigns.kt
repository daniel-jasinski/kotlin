fun <T> keep(k: Any?, f: () -> T): T = f()
var v: String? = "a"
fun make(): ((() -> Float) -> String)? { val s = v; val r: ((g: () -> Float) -> String)? = keep(s) { s?.let { t -> { _ -> t.also { x -> v = x } } } }; return r }
private fun result() = make()!!({ 1f })

fun box(): String = result().let { if (it == "a") "OK" else it }
