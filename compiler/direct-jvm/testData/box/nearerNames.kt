// WITH_STDLIB
// FILE: p0.kt
package p0

object None { override fun toString() = "obj"; fun f() = "of" }
open class B { class None }
class C : B() { fun g(): Any = None }
fun probe() = "" + C().g()

// FILE: p1.kt
package p1

object None { override fun toString() = "obj" }
class C { class None; fun g(): Any = None }
fun probe() = "" + C().g()

// FILE: p2.kt
package p2

val None = "prop"
class C { class None { companion object }; fun g(): Any = None }
fun probe() = "" + (C().g() == C.None)

// FILE: p3.kt
package p3

object None { override fun toString() = "obj" }
class C { interface None; fun g(): Any = None }
fun probe() = "" + C().g()

// FILE: p4.kt
package p4

object None { override fun toString() = "obj"; val A = "x" }
class C { enum class None { A }; fun h(): Any = None.A }
fun probe() = "" + C().h()

// FILE: p5.kt
package p5

object None { override fun toString() = "obj" }
class C<None> { fun g(): Any = None }
fun probe() = "" + C<Int>().g()

// FILE: p6.kt
package p6

object None { override fun toString() = "obj"; operator fun invoke() = "inv" }
class C { class None; fun g(): Any = None() }
fun probe() = "" + (C().g() is String)

// FILE: p7.kt
package p7

object None { override fun toString() = "obj" }
class C { typealias None = String; fun g(): Any = 1 }
fun probe() = "" + C().g()

// FILE: p8.kt
package p8

object None { override fun toString() = "obj" }
fun id(x: Any) = x
class C { class None; fun g(): Any = id(None); fun h() = listOf(None, None) + (if (true) None else 1) }
fun probe() = "" + C().g() + C().h()

// FILE: p9.kt
package p9
import java.util.AbstractMap.SimpleEntry

object None
class C { class None; fun g(): Any = None as Any; fun h(x: Any) = x == None; fun i(x: Any) = when (x) { None -> 1; is None -> 2; else -> 3 } }
fun probe() = "" + (C().g() === None) + C().h(None) + C().i(None) + C().i(C.None())

// FILE: p10.kt
package p10
import java.lang.reflect.AnnotatedElement

fun f(a: AnnotatedElement) = object : AnnotatedElement by a { override fun <T : Annotation?> getAnnotation(c: Class<T>) = null as T? }
fun probe() = "" + f(String::class.java).getAnnotation(Deprecated::class.java) + f(String::class.java).annotations.size

// FILE: p11.kt
package p11
import java.lang.reflect.AnnotatedElement

fun f(a: AnnotatedElement) = object : AnnotatedElement by a { override fun <T : Annotation> getAnnotation(c: Class<T>) = null as T? }
fun probe() = "" + f(String::class.java).getAnnotation(Deprecated::class.java) + f(String::class.java).annotations.size

// FILE: p12.kt
package p12
import java.lang.reflect.AnnotatedElement

interface El : AnnotatedElement { override fun getDeclaredAnnotations(): Array<out Annotation> = annotations; override fun <T : Annotation?> getAnnotation(c: Class<T>): T? = null }
class I(val a: AnnotatedElement) : El, AnnotatedElement by a { override fun toString() = "I" }
fun probe() = "" + I(String::class.java).getAnnotation(Deprecated::class.java) + I(String::class.java).annotations.size + I(String::class.java).declaredAnnotations.size

// FILE: p13.kt
package p13
import java.lang.reflect.AnnotatedElement

interface El : AnnotatedElement { override fun getDeclaredAnnotations(): Array<out Annotation> = annotations; override fun <T : Annotation> getAnnotation(c: Class<T>): T? = null }
class I(val a: AnnotatedElement) : El, AnnotatedElement by a { override fun toString() = "I" }
fun probe() = "" + I(String::class.java).getAnnotation(Deprecated::class.java) + I(String::class.java).annotations.size + I(String::class.java).declaredAnnotations.size

// FILE: p14.kt
package p14

interface R { val f: Boolean; val n: Int; fun c(): String }
interface A<T> { fun u(t: T): String; fun c(): String }
inline fun A<Unit>.asR(n: Int = 5, crossinline f: () -> Boolean = { false }): R { return object : R { override fun c() = this@asR.c() + u(Unit); override val f: Boolean get() = f(); override val n: Int get() = n } }
fun probe(): String { val a = object : A<Unit> { override fun u(t: Unit) = "u"; override fun c() = "c" }; val r = a.asR(); val s = a.asR(3) { true }; return r.c() + r.f + r.n + s.c() + s.f + s.n }

// FILE: p15.kt
package p15

object None { override fun toString() = "obj"; operator fun get(i: Int) = "g$i"; operator fun plus(s: String) = "p$s"; operator fun contains(i: Int) = true; operator fun component1() = "c1"; operator fun iterator() = listOf(1).iterator(); infix fun inf(i: Int) = "i$i"; operator fun not() = "not"; operator fun getValue(a: Any?, b: Any?) = "deleg" }
fun Any.ext() = "ext"
val Any.pext get() = "pext"
fun <T> vr(vararg x: T) = x.toList()
class C { class None
 fun g(): Any? { val (a) = None; return a } }
fun probe() = "" + C().g()

// FILE: p16.kt
package p16

object None { override fun toString() = "obj"; operator fun get(i: Int) = "g$i"; operator fun plus(s: String) = "p$s"; operator fun contains(i: Int) = true; operator fun component1() = "c1"; operator fun iterator() = listOf(1).iterator(); infix fun inf(i: Int) = "i$i"; operator fun not() = "not"; operator fun getValue(a: Any?, b: Any?) = "deleg" }
fun Any.ext() = "ext"
val Any.pext get() = "pext"
fun <T> vr(vararg x: T) = x.toList()
class C { class None
 fun g(): Any? { return None as Any } }
fun probe() = "" + C().g()

// FILE: p17.kt
package p17

object None { override fun toString() = "obj"; operator fun get(i: Int) = "g$i"; operator fun plus(s: String) = "p$s"; operator fun contains(i: Int) = true; operator fun component1() = "c1"; operator fun iterator() = listOf(1).iterator(); infix fun inf(i: Int) = "i$i"; operator fun not() = "not"; operator fun getValue(a: Any?, b: Any?) = "deleg" }
fun Any.ext() = "ext"
val Any.pext get() = "pext"
fun <T> vr(vararg x: T) = x.toList()
class C { class None
 fun g(): Any? { return None is Any } }
fun probe() = "" + C().g()

// FILE: p18.kt
package p18

object None { override fun toString() = "obj"; operator fun get(i: Int) = "g$i"; operator fun plus(s: String) = "p$s"; operator fun contains(i: Int) = true; operator fun component1() = "c1"; operator fun iterator() = listOf(1).iterator(); infix fun inf(i: Int) = "i$i"; operator fun not() = "not"; operator fun getValue(a: Any?, b: Any?) = "deleg" }
fun Any.ext() = "ext"
val Any.pext get() = "pext"
fun <T> vr(vararg x: T) = x.toList()
class C { class None
 fun g(): Any? { lateinit var x: Any; x = None; return x } }
fun probe() = "" + C().g()

// FILE: p19.kt
package p19

object None { override fun toString() = "obj"; operator fun get(i: Int) = "g$i"; operator fun plus(s: String) = "p$s"; operator fun contains(i: Int) = true; operator fun component1() = "c1"; operator fun iterator() = listOf(1).iterator(); infix fun inf(i: Int) = "i$i"; operator fun not() = "not"; operator fun getValue(a: Any?, b: Any?) = "deleg" }
fun Any.ext() = "ext"
val Any.pext get() = "pext"
fun <T> vr(vararg x: T) = x.toList()
class C { class None
 fun g(): Any? { var x: Any? = null; x = x ?: None; return x } }
fun probe() = "" + C().g()

// FILE: p20.kt
package p20

object None { override fun toString() = "obj"; operator fun get(i: Int) = "g$i"; operator fun plus(s: String) = "p$s"; operator fun contains(i: Int) = true; operator fun component1() = "c1"; operator fun iterator() = listOf(1).iterator(); infix fun inf(i: Int) = "i$i"; operator fun not() = "not"; operator fun getValue(a: Any?, b: Any?) = "deleg" }
fun Any.ext() = "ext"
val Any.pext get() = "pext"
fun <T> vr(vararg x: T) = x.toList()
class C { class None
 fun g(): Any? { return None?.toString() } }
fun probe() = "" + C().g()

// FILE: p21.kt
package p21

object None { override fun toString() = "obj"; operator fun get(i: Int) = "g$i"; operator fun plus(s: String) = "p$s"; operator fun contains(i: Int) = true; operator fun component1() = "c1"; operator fun iterator() = listOf(1).iterator(); infix fun inf(i: Int) = "i$i"; operator fun not() = "not"; operator fun getValue(a: Any?, b: Any?) = "deleg" }
fun Any.ext() = "ext"
val Any.pext get() = "pext"
fun <T> vr(vararg x: T) = x.toList()
class C { class None
 fun g(): Any? { return None!!.inf(2) } }
fun probe() = "" + C().g()

// FILE: p22.kt
package p22

object None { override fun toString() = "obj"; operator fun get(i: Int) = "g$i"; operator fun plus(s: String) = "p$s"; operator fun contains(i: Int) = true; operator fun component1() = "c1"; operator fun iterator() = listOf(1).iterator(); infix fun inf(i: Int) = "i$i"; operator fun not() = "not"; operator fun getValue(a: Any?, b: Any?) = "deleg" }
fun Any.ext() = "ext"
val Any.pext get() = "pext"
fun <T> vr(vararg x: T) = x.toList()
class C { class None
 fun g(): Any? { return "a" + None } }
fun probe() = "" + C().g()

// FILE: p23.kt
package p23

object None { override fun toString() = "obj"; operator fun get(i: Int) = "g$i"; operator fun plus(s: String) = "p$s"; operator fun contains(i: Int) = true; operator fun component1() = "c1"; operator fun iterator() = listOf(1).iterator(); infix fun inf(i: Int) = "i$i"; operator fun not() = "not"; operator fun getValue(a: Any?, b: Any?) = "deleg" }
fun Any.ext() = "ext"
val Any.pext get() = "pext"
fun <T> vr(vararg x: T) = x.toList()
class C { class None
 fun g(): Any? { None; return 1 } }
fun probe() = "" + C().g()

// FILE: p24.kt
package p24

object None { override fun toString() = "obj"; operator fun get(i: Int) = "g$i"; operator fun plus(s: String) = "p$s"; operator fun contains(i: Int) = true; operator fun component1() = "c1"; operator fun iterator() = listOf(1).iterator(); infix fun inf(i: Int) = "i$i"; operator fun not() = "not"; operator fun getValue(a: Any?, b: Any?) = "deleg" }
fun Any.ext() = "ext"
val Any.pext get() = "pext"
fun <T> vr(vararg x: T) = x.toList()
class C { class None
 fun g(): Any? { return arrayOf<Any>(None).size } }
fun probe() = "" + C().g()

// FILE: p25.kt
package p25

object None { override fun toString() = "obj"; operator fun get(i: Int) = "g$i"; operator fun plus(s: String) = "p$s"; operator fun contains(i: Int) = true; operator fun component1() = "c1"; operator fun iterator() = listOf(1).iterator(); infix fun inf(i: Int) = "i$i"; operator fun not() = "not"; operator fun getValue(a: Any?, b: Any?) = "deleg" }
fun Any.ext() = "ext"
val Any.pext get() = "pext"
fun <T> vr(vararg x: T) = x.toList()
class C { class None
 fun g(): Any? { return 1.let { None }.inf(3) } }
fun probe() = "" + C().g()

// FILE: p26.kt
package p26

inline fun f(crossinline g: () -> Int = { 7 }): () -> Int = object : () -> Int { override fun invoke() = g() }
fun probe() = "" + f()() + f { 8 }()

// FILE: p27.kt
package p27

object None { override fun toString() = "obj"; operator fun get(i: Int) = "g$i"; operator fun plus(s: String) = "p$s"; operator fun contains(i: Int) = true; operator fun component1() = "c1"; operator fun iterator() = listOf(1).iterator(); infix fun inf(i: Int) = "i$i"; operator fun not() = "not"; operator fun getValue(a: Any?, b: Any?) = "deleg" }
fun Any.ext() = "ext"
val Any.pext get() = "pext"
fun <T> vr(vararg x: T) = x.toList()
class M { object None { override fun toString() = "mid" }; class C { class None; fun g(): Any = None } }
fun probe() = "" + M.C().g()

// FILE: p28.kt
package p28

object None { override fun toString() = "obj"; operator fun get(i: Int) = "g$i"; operator fun plus(s: String) = "p$s"; operator fun contains(i: Int) = true; operator fun component1() = "c1"; operator fun iterator() = listOf(1).iterator(); infix fun inf(i: Int) = "i$i"; operator fun not() = "not"; operator fun getValue(a: Any?, b: Any?) = "deleg" }
fun Any.ext() = "ext"
val Any.pext get() = "pext"
fun <T> vr(vararg x: T) = x.toList()
class M { class None { companion object { override fun toString() = "comp" } }; class C { class None; fun g(): Any = None } }
fun probe() = "" + M.C().g()

// FILE: p29.kt
package p29

object None { override fun toString() = "obj"; operator fun get(i: Int) = "g$i"; operator fun plus(s: String) = "p$s"; operator fun contains(i: Int) = true; operator fun component1() = "c1"; operator fun iterator() = listOf(1).iterator(); infix fun inf(i: Int) = "i$i"; operator fun not() = "not"; operator fun getValue(a: Any?, b: Any?) = "deleg" }
fun Any.ext() = "ext"
val Any.pext get() = "pext"
fun <T> vr(vararg x: T) = x.toList()
typealias Al = None
class C { class Al; fun g(): Any = Al }
fun probe() = "" + C().g()

// FILE: p30.kt
package p30

interface R { val f: Int }
inline fun f(crossinline g: () -> Int = { 7 }): R = object : R { override val f get() = g() }
inline fun h(crossinline g: () -> Int = { 7 }, crossinline k: () -> Int = { 9 }): R = object : R { override val f get() = g() + k() }
fun probe() = "" + f().f + f { 8 }.f + h().f + h({ 1 }).f + h(k = { 2 }).f + h { 3 }.f

// FILE: p31.kt
package p31

object None { override fun toString() = "obj"; operator fun get(i: Int) = "g$i"; operator fun plus(s: String) = "p$s"; operator fun contains(i: Int) = true; operator fun component1() = "c1"; operator fun iterator() = listOf(1).iterator(); infix fun inf(i: Int) = "i$i"; operator fun not() = "not"; operator fun getValue(a: Any?, b: Any?) = "deleg" }
fun Any.ext() = "ext"
val Any.pext get() = "pext"
fun <T> vr(vararg x: T) = x.toList()
class C { class None; object C2 { val x = None }
 fun g(): Any? = None!! }
fun probe() = "" + C().g()

// FILE: p32.kt
package p32

object None { override fun toString() = "obj"; operator fun get(i: Int) = "g$i"; operator fun plus(s: String) = "p$s"; operator fun contains(i: Int) = true; operator fun component1() = "c1"; operator fun iterator() = listOf(1).iterator(); infix fun inf(i: Int) = "i$i"; operator fun not() = "not"; operator fun getValue(a: Any?, b: Any?) = "deleg" }
fun Any.ext() = "ext"
val Any.pext get() = "pext"
fun <T> vr(vararg x: T) = x.toList()
class C { class None; object C2 { val x = None }
 fun g(): Any? = with(None) { toString() } }
fun probe() = "" + C().g()

// FILE: p33.kt
package p33

object None { override fun toString() = "obj"; operator fun get(i: Int) = "g$i"; operator fun plus(s: String) = "p$s"; operator fun contains(i: Int) = true; operator fun component1() = "c1"; operator fun iterator() = listOf(1).iterator(); infix fun inf(i: Int) = "i$i"; operator fun not() = "not"; operator fun getValue(a: Any?, b: Any?) = "deleg" }
fun Any.ext() = "ext"
val Any.pext get() = "pext"
fun <T> vr(vararg x: T) = x.toList()
class C { class None; object C2 { val x = None }
 fun g(): Any? = run { None } }
fun probe() = "" + C().g()

// FILE: p34.kt
package p34

object None { override fun toString() = "obj"; operator fun get(i: Int) = "g$i"; operator fun plus(s: String) = "p$s"; operator fun contains(i: Int) = true; operator fun component1() = "c1"; operator fun iterator() = listOf(1).iterator(); infix fun inf(i: Int) = "i$i"; operator fun not() = "not"; operator fun getValue(a: Any?, b: Any?) = "deleg" }
fun Any.ext() = "ext"
val Any.pext get() = "pext"
fun <T> vr(vararg x: T) = x.toList()
class C { class None; object C2 { val x = None }
 fun g(): Any? = None as? String }
fun probe() = "" + C().g()

// FILE: p35.kt
package p35

object None { override fun toString() = "obj"; operator fun get(i: Int) = "g$i"; operator fun plus(s: String) = "p$s"; operator fun contains(i: Int) = true; operator fun component1() = "c1"; operator fun iterator() = listOf(1).iterator(); infix fun inf(i: Int) = "i$i"; operator fun not() = "not"; operator fun getValue(a: Any?, b: Any?) = "deleg" }
fun Any.ext() = "ext"
val Any.pext get() = "pext"
fun <T> vr(vararg x: T) = x.toList()
class C { class None; object C2 { val x = None }
 fun g(): Any? = vr(None, 1) }
fun probe() = "" + C().g()

// FILE: p36.kt
package p36

object None { override fun toString() = "obj"; operator fun get(i: Int) = "g$i"; operator fun plus(s: String) = "p$s"; operator fun contains(i: Int) = true; operator fun component1() = "c1"; operator fun iterator() = listOf(1).iterator(); infix fun inf(i: Int) = "i$i"; operator fun not() = "not"; operator fun getValue(a: Any?, b: Any?) = "deleg" }
fun Any.ext() = "ext"
val Any.pext get() = "pext"
fun <T> vr(vararg x: T) = x.toList()
class C { class None; object C2 { val x = None }
 fun g(): Any? = vr(*arrayOf(None)) }
fun probe() = "" + C().g()

// FILE: p37.kt
package p37

object None { override fun toString() = "obj"; operator fun get(i: Int) = "g$i"; operator fun plus(s: String) = "p$s"; operator fun contains(i: Int) = true; operator fun component1() = "c1"; operator fun iterator() = listOf(1).iterator(); infix fun inf(i: Int) = "i$i"; operator fun not() = "not"; operator fun getValue(a: Any?, b: Any?) = "deleg" }
fun Any.ext() = "ext"
val Any.pext get() = "pext"
fun <T> vr(vararg x: T) = x.toList()
class C { class None; object C2 { val x = None }
 fun g(): Any? = "${None}" }
fun probe() = "" + C().g()

// FILE: p38.kt
package p38

object None { override fun toString() = "obj"; operator fun get(i: Int) = "g$i"; operator fun plus(s: String) = "p$s"; operator fun contains(i: Int) = true; operator fun component1() = "c1"; operator fun iterator() = listOf(1).iterator(); infix fun inf(i: Int) = "i$i"; operator fun not() = "not"; operator fun getValue(a: Any?, b: Any?) = "deleg" }
fun Any.ext() = "ext"
val Any.pext get() = "pext"
fun <T> vr(vararg x: T) = x.toList()
class C { class None; object C2 { val x = None }
 fun g(): Any? = if (1 == 1) None else 2 }
fun probe() = "" + C().g()

// FILE: p39.kt
package p39

object None { override fun toString() = "obj"; operator fun get(i: Int) = "g$i"; operator fun plus(s: String) = "p$s"; operator fun contains(i: Int) = true; operator fun component1() = "c1"; operator fun iterator() = listOf(1).iterator(); infix fun inf(i: Int) = "i$i"; operator fun not() = "not"; operator fun getValue(a: Any?, b: Any?) = "deleg" }
fun Any.ext() = "ext"
val Any.pext get() = "pext"
fun <T> vr(vararg x: T) = x.toList()
class C { class None; object C2 { val x = None }
 fun g(): Any? = try { None } finally { } }
fun probe() = "" + C().g()

// FILE: main.kt
fun check(name: String, is_: String, wanted: String) { if (is_ != wanted) throw AssertionError("$name: $is_ instead of $wanted") }

fun box(): String {
    check("p0", "" + p0.probe(), "obj")
    check("p1", "" + p1.probe(), "obj")
    check("p2", "" + p2.probe(), "true")
    check("p3", "" + p3.probe(), "obj")
    check("p4", "" + p4.probe(), "A")
    check("p5", "" + p5.probe(), "obj")
    check("p6", "" + p6.probe(), "false")
    check("p7", "" + p7.probe(), "1")
    check("p8", "" + p8.probe(), "obj[obj, obj, obj]")
    check("p9", "" + p9.probe(), "truetrue12")
    check("p10", "" + p10.probe(), "null0")
    check("p11", "" + p11.probe(), "null0")
    check("p12", "" + p12.probe(), "null00")
    check("p13", "" + p13.probe(), "null00")
    check("p14", "" + p14.probe(), "cufalse5cutrue3")
    check("p15", "" + p15.probe(), "c1")
    check("p16", "" + p16.probe(), "obj")
    check("p17", "" + p17.probe(), "true")
    check("p18", "" + p18.probe(), "obj")
    check("p19", "" + p19.probe(), "obj")
    check("p20", "" + p20.probe(), "obj")
    check("p21", "" + p21.probe(), "i2")
    check("p22", "" + p22.probe(), "aobj")
    check("p23", "" + p23.probe(), "1")
    check("p24", "" + p24.probe(), "1")
    check("p25", "" + p25.probe(), "i3")
    check("p26", "" + p26.probe(), "78")
    check("p27", "" + p27.probe(), "mid")
    check("p28", "" + p28.probe(), "comp")
    check("p29", "" + p29.probe(), "obj")
    check("p30", "" + p30.probe(), "781610910")
    check("p31", "" + p31.probe(), "obj")
    check("p32", "" + p32.probe(), "obj")
    check("p33", "" + p33.probe(), "obj")
    check("p34", "" + p34.probe(), "null")
    check("p35", "" + p35.probe(), "[obj, 1]")
    check("p36", "" + p36.probe(), "[obj]")
    check("p37", "" + p37.probe(), "obj")
    check("p38", "" + p38.probe(), "obj")
    check("p39", "" + p39.probe(), "obj")
    return "OK"
}
