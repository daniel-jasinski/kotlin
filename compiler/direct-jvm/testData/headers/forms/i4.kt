package forms.i4
fun interface MF<T, R> { fun a(h: T): R }
val a: MF<Int, String> = { "$it" }
val b: MF<in Int, out Any> = { "$it" }
val c: MF<Int, *> = { "$it" }
val d: MF<*, *> = { "$it" }
