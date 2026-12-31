package forms.bidiB
open class BD<IN, OUT>(val c: Class<OUT>, val o: (IN) -> OUT, val i: (OUT) -> IN)
inline fun <reified OUT> t2(noinline m: (String) -> OUT) = BD(OUT::class.java, m, { throw java.lang.IllegalArgumentException() })
