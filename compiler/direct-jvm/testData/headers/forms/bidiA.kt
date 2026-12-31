package forms.bidiA
open class BD<IN, OUT>(val c: Class<OUT>, val o: (IN) -> OUT, val i: (OUT) -> IN) { companion object { inline operator fun <IN, reified T> invoke(noinline o: (IN) -> T, noinline i: (T) -> IN) = BD(T::class.java, o, i) } }
class ST(val code: Int)
interface AM<B> { fun <O> text(m: BD<String, O>): AM<B> }
fun p() = BD({ error("x") }, ST::code)
fun p2() = BD({ ST(it) }, ST::code)
inline fun <B, reified OUT> AM<B>.t1(noinline m: (OUT) -> String): AM<B> = text(BD(OUT::class.java, { throw java.lang.IllegalArgumentException() }, m))
inline fun <B, reified OUT> AM<B>.t2(noinline m: (String) -> OUT): AM<B> = text(BD(OUT::class.java, m, { throw java.lang.IllegalArgumentException() }))
