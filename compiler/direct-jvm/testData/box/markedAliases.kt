// WITH_STDLIB
// An alias can have a marker, which its uses need an opt-in for. The class itself needs none.
@RequiresOptIn @Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY, AnnotationTarget.TYPEALIAS) annotation class M
open class C(val v: Int) { companion object { val w = 3 } }
object Ob { const val K = 5 }
fun interface J { fun i(): Int }
class Ge<T>(val t: T)

@M typealias A = C
@M typealias O = Ob
@M typealias I = J
@M typealias G<T> = Ge<T>

@M fun marked(a: A): Int = a.v + A(1).v + A.w
@OptIn(M::class) fun optedIn(x: Any): String = "${(x as A).v} ${::A.name.length} ${A::class == C::class} ${O.K} ${I { 2 }.i()} ${G("g").t}"
@OptIn(M::class) class D : A(7) { fun more() = A(v + 1).v }
@OptIn(M::class) typealias B = A
fun other(b: B): Int = b.v
fun plain(c: C): Int = c.v + C.w

fun box(): String {
    val all = listOf(@OptIn(M::class) marked(C(4)), optedIn(C(6)), D().more(), plain(C(9)), other(C(10)))
    return if ("$all" == "[8, 6 6 true 5 2 g, 8, 12, 10]") "OK" else "$all"
}
