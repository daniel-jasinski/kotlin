package forms.ar2
class EM<T>(m: Map<T, String>) : MD<T, List<T>>; interface MD<A, B>
fun <A> req2(s: String, d: A?, m: Array<MD<A, *>>, g: (A) -> A) = 1
fun <T> e3(m: Map<T, String>, d: T?) = req2("", d, arrayOf(EM(m))) { it }
