// WITH_STDLIB
// FILE: log.kt
package log
private val text = StringBuilder()
fun line(x: Any?) { text.append(x).append('\n') }
fun taken() = text.toString().also { text.clear() }
// FILE: smd1/main.kt
package smd1
interface L { fun f(): Int; companion object { @JvmField val A: L = object : L { override fun f() = 3 }; @JvmField val B: String = "b" + A.f() } }
class M { fun g() = L.A.f() }
fun main() { println(L.A.f()); println(L.B); println(M().g()); println(L::class.java.getField("A").type); with(L) { println(B) }; println(L.Companion.B) }
// FILE: smd1/log.kt
package smd1
fun println(x: Any?) = log.line(x)
// FILE: smd5/main.kt
package smd5
interface L { companion object { @JvmField val A = listOf("1"); init { println("init") } ; @JvmStatic fun q() = A } }
fun main() { println(L.A); println(L.q()) }
// FILE: smd5/log.kt
package smd5
fun println(x: Any?) = log.line(x)
// FILE: smf1/main.kt
package smf1
fun main() { try { error("a") } catch (@Suppress("UNUSED") e: Exception) { println("c") } }
// FILE: smf1/log.kt
package smf1
fun println(x: Any?) = log.line(x)
// FILE: smg1/main.kt
package smg1
val String.y: Int get() { val field = this.length; return field }
fun main() { println("abc".y) }
// FILE: smg1/log.kt
package smg1
fun println(x: Any?) = log.line(x)
// FILE: smh1/main.kt
package smh1
annotation class X
annotation class A(@X val a: Int, @get:X val b: Int = 1, @property:X val c: Int = 2)
@A(1) class Q
fun main() { println(A::class.java.declaredMethods.map { it.name + it.annotations.toList() }.sorted()); println(Q::class.java.getAnnotation(A::class.java)) }
// FILE: smh1/log.kt
package smh1
fun println(x: Any?) = log.line(x)
// FILE: smi1/main.kt
package smi1
annotation class X
@Target(AnnotationTarget.FUNCTION) annotation class XF
fun main() {
 @X
 fun loc() = 1
 val k = 2
 @XF @IgnorableReturnValue
 fun cap(x: Int) = k + x
 println(loc() + cap(1))
}
// FILE: smi1/log.kt
package smi1
fun println(x: Any?) = log.line(x)
// FILE: smj1/main.kt
package smj1
class A { companion object { private val INSTANCE = "i"; internal val INSTANCE2 = A(); fun g() = INSTANCE } }
fun main() { println(A.g()) }
// FILE: smj1/log.kt
package smj1
fun println(x: Any?) = log.line(x)
// FILE: smj3/main.kt
package smj3
interface A { companion object { val INSTANCE = 1 } }
fun main() { println(A.INSTANCE) }
// FILE: smj3/log.kt
package smj3
fun println(x: Any?) = log.line(x)
// FILE: sm2h1/main.kt
package sm2h1
annotation class X
annotation class A(@X val a: Int, @get:X val b: Int = 1, @property:X val c: Int = 2)
@A(1) class Q
fun main() { println(A::class.java.declaredMethods.map { it.name + it.annotations.toList() }.sorted()); println(Q::class.java.getAnnotation(A::class.java)); println(A::class.java.declaredClasses.toList()) }
// FILE: sm2h1/log.kt
package sm2h1
fun println(x: Any?) = log.line(x)
// FILE: sm2h2/main.kt
package sm2h2
annotation class A(@Deprecated("x") val a: Int, val b: Int = 1)
// FILE: sm2i3/main.kt
package sm2i3
annotation class X
fun main() { @X
 fun k(x: Int = 1) = x
 println(k()) }
// FILE: sm2i3/log.kt
package sm2i3
fun println(x: Any?) = log.line(x)
// FILE: sm2q3/main.kt
package sm2q3
interface L { companion object : Runnable { @JvmField val A = 1; @JvmField val B = this; override fun run() { println(A) } } }
fun main() { L.run(); L.B.run(); println(L.A); println(L::B.get() === L); println(L.Companion::A.get()) }
// FILE: sm2q3/log.kt
package sm2q3
fun println(x: Any?) = log.line(x)
// FILE: sm2q4/main.kt
package sm2q4
interface L { companion object { @JvmField @Deprecated("a") val A = 1; @JvmField val B: Int; init { B = 3 } } }
fun main() { println(L.B) }
// FILE: sm2q4/log.kt
package sm2q4
fun println(x: Any?) = log.line(x)
// FILE: sm2q7/main.kt
package sm2q7
private interface L { companion object { @JvmField val A = "1" } }
fun main() { println(L.A) }
// FILE: sm2q7/log.kt
package sm2q7
fun println(x: Any?) = log.line(x)
// FILE: sm2q8/main.kt
package sm2q8
interface L { private companion object { @JvmField val A = "1" } ; fun g() = A }
fun main() { println(object : L {}.g()) }
// FILE: sm2q8/log.kt
package sm2q8
fun println(x: Any?) = log.line(x)
// FILE: box.kt
private fun gives(name: String, expected: String, run: () -> Unit): String {
    run()
    val got = log.taken()
    return if (got == expected) "" else "$name: $got"
}

fun box(): String {
    val failed =
        gives("smd1", "3\nb3\n3\ninterface smd1.L\nb3\nb3\n") { smd1.main() } +
        gives("smd5", "init\n[1]\n[1]\n") { smd5.main() } +
        gives("smf1", "c\n") { smf1.main() } +
        gives("smg1", "3\n") { smg1.main() } +
        gives("smh1", "[a[], b[@smh1.X()], c[]]\n@smh1.A(b=1, c=2, a=1)\n") { smh1.main() } +
        gives("smi1", "4\n") { smi1.main() } +
        gives("smj1", "i\n") { smj1.main() } +
        gives("smj3", "1\n") { smj3.main() } +
        gives("sm2h1", "[a[], b[@sm2h1.X()], c[]]\n@sm2h1.A(b=1, c=2, a=1)\n[class sm2h1.A\$DefaultImpls]\n") { sm2h1.main() } +
        gives("sm2i3", "1\n") { sm2i3.main() } +
        gives("sm2q3", "1\n1\n1\ntrue\n1\n") { sm2q3.main() } +
        gives("sm2q4", "3\n") { sm2q4.main() } +
        gives("sm2q7", "1\n") { sm2q7.main() } +
        gives("sm2q8", "1\n") { sm2q8.main() }
    return failed.ifEmpty { "OK" }
}
