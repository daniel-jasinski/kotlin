package forms.ar1
class EM<T>(m: Map<T, String>) : MD<T, List<T>>; interface MD<A, B>
fun <A> req(s: String, d: A?, m: Array<out MD<A, *>>, g: (A) -> A) = 1
fun <A> req2(s: String, d: A?, m: Array<MD<A, *>>, g: (A) -> A) = 1
inline fun <reified T : Enum<T>> en(m: Map<T, String>? = null, d: T? = null) = req("", d, arrayOf(EM(m ?: enumValues<T>().associateWith { it.toString() }))) { it }
fun <T> e2(m: Map<T, String>, d: T?) = req("", d, arrayOf(EM(m))) { it }
