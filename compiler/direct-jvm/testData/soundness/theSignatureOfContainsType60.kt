// K2: the signature of 'constructor(): C.X' contains 'protected (in C)' type 'C.X', but is accessed from 'internal'
open class C { protected class X { fun k() = 1 } ; internal inline fun <R> w(b: () -> R): R { X().k(); return b() } }
fun f(c: C) = c.w { 1 }
