// WITH_STDLIB
// FILE: log.kt
package log
private val text = StringBuilder()
fun line(x: Any?) { text.append(x).append('\n') }
fun taken() = text.toString().also { text.clear() }
// FILE: hidh3/main.kt
package hidh3
class A(val x: Int) { @Deprecated("", level = DeprecationLevel.HIDDEN) constructor(a: String, vararg b: String) : this(1)
 constructor(vararg b: String) : this(2) }
fun main() { println(A("x").x) }
// FILE: hidh3/log.kt
package hidh3
fun println(x: Any?) = log.line(x)
// FILE: hidh7/main.kt
package hidh7
open class A(val x: Int) { @Deprecated("", level = DeprecationLevel.HIDDEN) constructor(a: String, vararg b: String) : this(1)
 constructor(vararg b: String) : this(2) }
class B : A("x")
class C : A { constructor() : super("x") }
fun main() { println(B().x); println(C().x) }
// FILE: hidh7/log.kt
package hidh7
fun println(x: Any?) = log.line(x)
// FILE: coc1/main.kt
package coc1
open class A(val i: Int) { @Deprecated("b", level = DeprecationLevel.HIDDEN) constructor(j: Int, k: String = "q", x: List<String>) : this(1); @Deprecated("e", level = DeprecationLevel.ERROR) constructor(j: Long) : this(2); @Deprecated("b", level = DeprecationLevel.HIDDEN) protected constructor(z: Char): this(1) ; @Deprecated("b", level = DeprecationLevel.HIDDEN) constructor(z: UInt, w: Int): this(1) ; @Deprecated("b") constructor(z: String): this(1) }
sealed class B { @Deprecated("b", level = DeprecationLevel.HIDDEN) constructor(z: Char) ; constructor() }
class P @Deprecated("b") constructor(val i: Int)
fun main() { for (c in listOf(A::class.java, B::class.java)) println(c.declaredConstructors.map { it.toString() + it.isSynthetic + it.annotations.toList().size }.sorted()) }
// FILE: coc1/log.kt
package coc1
fun println(x: Any?) = log.line(x)
// FILE: coc2/main.kt
package coc2
abstract class T { @Deprecated("b", level = DeprecationLevel.HIDDEN) constructor() }
class A { @Deprecated("b", level = DeprecationLevel.HIDDEN) constructor() }
fun main() { println(A::class.java.declaredConstructors.size) }
// FILE: coc2/log.kt
package coc2
fun println(x: Any?) = log.line(x)
// FILE: co2c1/main.kt
package co2c1
annotation class X
annotation class Y(val a: Int)
class A(val i: Int) { @X constructor(@Y(1) z: UInt, @Y(3) s: String, w: Int): this(1) ; @Deprecated("k") constructor(z: UInt, q: List<String> = listOf()) : this(3); @Deprecated("k") constructor(z: Long, q: List<String> = listOf()) : this(3) }
class D { @X private constructor(@Y(1) z: UInt); @X protected constructor(@Y(1) z: UInt, i: Int = 1);  @X internal constructor(@Y(1) z: UInt, i: String); inner class W @X constructor(@Y(3) val i: UInt?, @Y(4) val k: UInt) }
enum class E @X constructor(@Y(1) val i: UInt) { Q(1u) }
class F { inner class H(val s: String) { @X constructor(@Y(3) i: UInt = 1u, @Y(9) vararg k: Int) : this("") } }
class B @X constructor(@Y(2) val i: UInt)
sealed class C @X constructor(@Y(2) val i: String)
fun main() { for (c in listOf(A::class.java, B::class.java, C::class.java, D::class.java, E::class.java, D.W::class.java, F.H::class.java)) println(c.declaredConstructors.map { it.toString() + it.isSynthetic + it.annotations.toList() + it.parameterAnnotations.map { it.toList() } }.sorted()) }
// FILE: co2c1/log.kt
package co2c1
fun println(x: Any?) = log.line(x)
// FILE: box.kt
private fun gives(name: String, expected: String, run: () -> Unit): String {
    run()
    val got = log.taken()
    return if (got == expected) "" else "$name: $got"
}

fun box(): String {
    val failed =
        gives("hidh3", "2\n") { hidh3.main() } +
        gives("hidh7", "2\n2\n") { hidh7.main() } +
        gives("coc1", "[private coc1.A(int,int)false0, protected coc1.A(char)true1, public coc1.A(int)false0, public coc1.A(int,int,kotlin.jvm.internal.DefaultConstructorMarker)true1, public coc1.A(int,java.lang.String,java.util.List)true1, public coc1.A(int,java.lang.String,java.util.List,int,kotlin.jvm.internal.DefaultConstructorMarker)true0, public coc1.A(java.lang.String)false1, public coc1.A(long)false1]\n[private coc1.B()false0, private coc1.B(char)true1, public coc1.B(char,kotlin.jvm.internal.DefaultConstructorMarker)true0, public coc1.B(kotlin.jvm.internal.DefaultConstructorMarker)true0]\n") { coc1.main() } +
        gives("coc2", "1\n") { coc2.main() } +
        gives("co2c1", "[private co2c1.A(int,java.lang.String,int)false[][[], [], []], private co2c1.A(int,java.util.List)false[][[], []], public co2c1.A(int)false[][[]], public co2c1.A(int,java.lang.String,int,kotlin.jvm.internal.DefaultConstructorMarker)true[@co2c1.X()][[@co2c1.Y(a=1)], [@co2c1.Y(a=3)], [], []], public co2c1.A(int,java.util.List,int,kotlin.jvm.internal.DefaultConstructorMarker)true[][[], [], [], []], public co2c1.A(int,java.util.List,kotlin.jvm.internal.DefaultConstructorMarker)true[@kotlin.Deprecated(level=WARNING, replaceWith=@kotlin.ReplaceWith(expression=\"\", imports={}), message=\"k\")][[], [], []], public co2c1.A(long,java.util.List)false[@kotlin.Deprecated(level=WARNING, replaceWith=@kotlin.ReplaceWith(expression=\"\", imports={}), message=\"k\")][[], []], public co2c1.A(long,java.util.List,int,kotlin.jvm.internal.DefaultConstructorMarker)true[][[], [], [], []]]\n[private co2c1.B(int)false[][[]], public co2c1.B(int,kotlin.jvm.internal.DefaultConstructorMarker)true[@co2c1.X()][[@co2c1.Y(a=2)], []]]\n[private co2c1.C(java.lang.String)false[@co2c1.X()][[@co2c1.Y(a=2)]], public co2c1.C(java.lang.String,kotlin.jvm.internal.DefaultConstructorMarker)true[][[], []]]\n[private co2c1.D(int)false[@co2c1.X()][[@co2c1.Y(a=1)]], private co2c1.D(int,int)false[][[], []], private co2c1.D(int,java.lang.String)false[][[], []], public co2c1.D(int,int,int,kotlin.jvm.internal.DefaultConstructorMarker)true[][[], [], [], []], public co2c1.D(int,int,kotlin.jvm.internal.DefaultConstructorMarker)true[@co2c1.X()][[@co2c1.Y(a=1)], [], []], public co2c1.D(int,java.lang.String,kotlin.jvm.internal.DefaultConstructorMarker)true[@co2c1.X()][[@co2c1.Y(a=1)], [], []]]\n[private co2c1.E(java.lang.String,int,int)false[@co2c1.X()][[], [], [@co2c1.Y(a=1)]]]\n[private co2c1.D\$W(co2c1.D,kotlin.UInt,int)false[][[], [], []], public co2c1.D\$W(co2c1.D,kotlin.UInt,int,kotlin.jvm.internal.DefaultConstructorMarker)true[@co2c1.X()][[], [@co2c1.Y(a=3)], [@co2c1.Y(a=4)], []]]\n[private co2c1.F\$H(co2c1.F,int,int[])false[][[], [], []], public co2c1.F\$H(co2c1.F,int,int[],int,kotlin.jvm.internal.DefaultConstructorMarker)true[][[], [], [], [], []], public co2c1.F\$H(co2c1.F,int,int[],kotlin.jvm.internal.DefaultConstructorMarker)true[@co2c1.X()][[], [@co2c1.Y(a=3)], [@co2c1.Y(a=9)], []], public co2c1.F\$H(co2c1.F,java.lang.String)false[][[], []]]\n") { co2c1.main() }
    return failed.ifEmpty { "OK" }
}
