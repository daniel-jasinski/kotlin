// K2: extension property type parameter 'T' cannot be used in delegates. See https://youtrack.jetbrains.com/issue/KT-24643
import kotlin.reflect.KProperty
class D<in T, R>(val d: R) { operator fun getValue(t: T, p: KProperty<*>): R = d; operator fun setValue(t: T, p: KProperty<*>, v: R) {} }
class J; class K
var J.a: String? by D(null)
var J.b: Boolean by D(false)
var J.c by D(false)
val K.d: Int by D(1)
class H { val J.e: Int by D(2); val <T : J> T.f: Int by D(3) }
fun f(j: J) { j.a = "x"; j.b = !j.b; j.c = j.c; println(H().run { j.e + j.f }) }
