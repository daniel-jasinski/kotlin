// WITH_STDLIB
// MODULE: lib
// FILE: joi5/j/A.java
package joi5.j;
public interface A { java.util.List<? extends A> a(); java.util.List<? extends B> b(); java.util.Collection<? extends B> c(); java.util.Collection<? super B> s(); java.util.List<A> d(); java.util.List<? extends A> a2(); }
// FILE: joi5/j/B.java
package joi5.j;
public interface B extends A { }
// FILE: wci5/j/A.java
package wci5.j;
import java.util.*;
public interface A { List<? extends A> a(); Collection<? super B> s(); Map<? extends A, ? extends B> m(); Map<A, ? extends B> m2(); List<List<? extends A>> l(); Iterator<? extends A> i(); Set<? extends A> f(int x); Comparator<? super A> cp(); List<?> w(); ArrayList<? extends A> al(); Map.Entry<? extends A, ? extends B> en(); Iterable<? extends Number> it(); List<? extends List<? extends Number>> ll(); List<? extends Integer> li(); List<? extends String[]> ls(); List<A>[] ar(); List<? extends A>[] ar2(); }
// FILE: wci5/j/B.java
package wci5.j;
public interface B extends A { }
// FILE: wc2i7/j/A.java
package wc2i7.j;
import java.util.*;
public interface A { List a(); Map m(); List<String> s(); Set<Integer> i(); Map<String, List<Object>> o(); List<CharSequence> cs(); void p(List<? extends A> a); }
// FILE: jfi1/j/A.java
package jfi1.j;
import java.util.*;
public interface A { List<A> d(); List<? extends B> b(); ArrayList<B> al(); Set<? super B> s(); Set<A> sa(); Map<String, A> m(); Map<String, ? extends B> mb(); }
// FILE: jfi1/j/B.java
package jfi1.j;
public interface B extends A { }
// FILE: iti4/j/A.java
package iti4.j;
public interface A { java.util.List<? extends A> a(); java.util.List<A> b(); String getValue(); }
// FILE: iti6/j/A.java
package iti6.j;
public interface A { String getName(); String getOther(); }
// FILE: log.kt
package log
private val text = StringBuilder()
fun line(x: Any?) { text.append(x).append('\n') }
fun taken() = text.toString().also { text.clear() }
// MODULE: main(lib)
// FILE: joi5/main.kt
package joi5
fun o(e: joi5.j.A, z: Boolean) = listOf(if (z) e.a() else e.b())
fun o1(e: joi5.j.A, z: Boolean) = if (z) e.a() else e.b()
fun o2(e: joi5.j.A, z: Boolean) = if (z) e.a() else e.c()
fun o3(e: joi5.j.A, z: Boolean) = if (z) e.a() else e.d()
fun o4(e: joi5.j.A, z: Boolean) = if (z) e.d() else e.b()
fun o5(e: joi5.j.A, z: Boolean) = listOf(if (z) e.a() else e.a2())
fun o6(e: joi5.j.A, z: Boolean) = listOf(e.a(), e.b())
fun o7(e: joi5.j.A, z: Boolean) = listOf(e.a())
fun main() { for (m in Class.forName("joi5.MainKt").declaredMethods.sortedBy { it.name }) if ("lam" !in m.name) println(m.toGenericString()) }
// FILE: joi5/log.kt
package joi5
fun println(x: Any?) = log.line(x)
// FILE: wci5/main.kt
package wci5
fun a(e: wci5.j.A) = e.a()
fun b(e: wci5.j.A) = e.s()
fun c(e: wci5.j.A) = e.m()
fun d(e: wci5.j.A) = e.m2()
fun e(e: wci5.j.A) = e.l()
fun f(e: wci5.j.A) = e.i()
fun g(e: wci5.j.A) = e.f(1)
fun h(e: wci5.j.A) = e.cp()
fun i(e: wci5.j.A) = e.w()
fun j(e: wci5.j.A) = e.al()
fun k(e: wci5.j.A) = e.en()
fun l(e: wci5.j.A) = e.it()
fun m(e: wci5.j.A) = e.ll()
fun n(e: wci5.j.A) = e.li()
fun o(e: wci5.j.A) = e.ls()
fun p(e: wci5.j.A) = e.ar()
fun q(e: wci5.j.A) = e.ar2()
class P(e: wci5.j.A) { val a = e.a(); var b = e.m(); val c = listOf(e.a()) ; fun x(z: wci5.j.A) = Pair(z.a(), z.m()) }
fun r(e: wci5.j.A) = e.a().toMutableList()
fun s(e: wci5.j.A) = e.a().toList()
fun <T> id(x: T) = x
fun t(e: wci5.j.A) = id(e.a())
fun main() { for (m in Class.forName("wci5.MainKt").declaredMethods.sortedBy { it.name } + P::class.java.declaredMethods.sortedBy { it.name }) if ("lam" !in m.name) println(m.toGenericString()); for (m in P::class.java.declaredFields.sortedBy { it.name }) println(m.toGenericString()) }
// FILE: wci5/log.kt
package wci5
fun println(x: Any?) = log.line(x)
// FILE: wc2i7/main.kt
package wc2i7
fun a(e: wc2i7.j.A) = e.a()
fun b(e: wc2i7.j.A) = e.m()
fun c(e: wc2i7.j.A) = e.s()
fun d(e: wc2i7.j.A) = e.i()
fun e(e: wc2i7.j.A) = e.o()
fun f(e: wc2i7.j.A) = e.cs()
fun g(e: wc2i7.j.A) = Pair(e.cs(), e.o())
fun h(e: wc2i7.j.A) = { x: Int -> e.s() }
fun i(e: wc2i7.j.A) = { e.a() }
abstract class Q(e: wc2i7.j.A) : wc2i7.j.A by e
class R { var x = null as wc2i7.j.A?; var s = x!!.s(); var c = x!!.cs(); val l by lazy { x!!.cs() } }
fun main() { for (m in Class.forName("wc2i7.MainKt").declaredMethods.sortedBy { it.name } + Q::class.java.declaredMethods.sortedBy { it.name } + R::class.java.declaredMethods.sortedBy { it.name }) if ("lam" !in m.name && m.name != "main") println(m.toGenericString()) }
// FILE: wc2i7/log.kt
package wc2i7
fun println(x: Any?) = log.line(x)
// FILE: jfi1/main.kt
package jfi1
fun o1(e: jfi1.j.A, z: Boolean) = if (z) e.d() else e.b()
fun o2(e: jfi1.j.A, z: Boolean) = if (z) e.b() else e.d()
fun o3(e: jfi1.j.A, z: Boolean) = if (z) e.d() else e.al()
fun o5(e: jfi1.j.A, z: Boolean) = if (z) e.m() else e.mb()
fun o6(e: jfi1.j.A, z: Boolean) = listOf(e.m(), e.mb())
fun o7(e: jfi1.j.A, l: List<jfi1.j.B>, z: Boolean) = if (z) e.d() else l
fun o8(e: jfi1.j.A, l: MutableList<jfi1.j.B>, z: Boolean) = if (z) e.d() else l
fun o9(e: jfi1.j.A, z: Boolean) = if (z) e.d() else null
fun o10(e: jfi1.j.A, z: Boolean) = when { z -> e.d(); e.b().isEmpty() -> e.b(); else -> null }
fun o11(e: jfi1.j.A, z: Boolean) = e.b() ?: e.d()
fun use(e: jfi1.j.A, z: Boolean) { val x = if (z) e.d() else e.b(); val y: List<jfi1.j.A>? = x; println(y); val w: List<jfi1.j.A> = x; println(x?.size) }
fun main() { for (m in Class.forName("jfi1.MainKt").declaredMethods.map { it.toGenericString() }.sorted()) println(m) }
// FILE: jfi1/log.kt
package jfi1
fun println(x: Any?) = log.line(x)
// FILE: iti1/main.kt
package iti1
import javax.lang.model.element.*
fun <T> Iterable<T>.eq(o: Iterable<T>, by: (T, T) -> Boolean): Boolean { val i = o.iterator(); return all { by(it, i.next()) } }
fun f(e: AnnotationMirror, o: AnnotationMirror) = e.elementValues.values.eq(o.elementValues.values) { a, b -> a.value == b.value }
// FILE: iti2/main.kt
package iti2
import javax.lang.model.element.*
fun f(e: AnnotationMirror) = e.elementValues.values.all { a -> a.value == null }
// FILE: iti3/main.kt
package iti3
import javax.lang.model.element.*
fun <T> eq(o: Iterable<T>, p: Iterable<T>): T = o.first()
fun f(e: AnnotationMirror, o: AnnotationMirror) = eq(e.elementValues.values, o.elementValues.values).value
// FILE: iti4/main.kt
package iti4
fun <T> eq(o: Iterable<T>, p: Iterable<T>): T = o.first()
fun <T> eq3(o: List<T>, p: List<T>): T = o.first()
fun <T> ex(o: List<T>, f: (T) -> Unit) {}
fun f(e: iti4.j.A, o: iti4.j.A) = eq(e.a(), o.a()).value
fun g(e: iti4.j.A, o: iti4.j.A) = eq(e.b(), o.b()).value
fun h(e: iti4.j.A, o: iti4.j.A) = eq3(e.a(), o.a()).value
fun i(e: iti4.j.A, o: iti4.j.A) = eq3(e.a(), o.b()).value
fun k(e: iti4.j.A) = ex(e.a()) { it.value }
// FILE: iti6/main.kt
package iti6
interface K : iti6.j.A { override fun getName(): String }
open class L : K { fun getX() = 1; override fun getName() = "l"; override fun getOther() = "o" }
fun main() { val l = L(); println(l.name + l.other + (l as K).name) }
// FILE: iti6/log.kt
package iti6
fun println(x: Any?) = log.line(x)
// FILE: box.kt
private fun gives(name: String, expected: String, run: () -> Unit): String {
    run()
    val got = log.taken()
    return if (got == expected) "" else "$name: $got"
}

fun box(): String {
    val failed =
        gives("joi5", "public static void joi5.MainKt.main(java.lang.String[])\npublic static final void joi5.MainKt.main()\npublic static final java.util.List<java.util.List<? extends joi5.j.A>> joi5.MainKt.o(joi5.j.A,boolean)\npublic static final java.util.List<? extends joi5.j.A> joi5.MainKt.o1(joi5.j.A,boolean)\npublic static final java.util.Collection<? extends joi5.j.A> joi5.MainKt.o2(joi5.j.A,boolean)\npublic static final java.util.List<? extends joi5.j.A> joi5.MainKt.o3(joi5.j.A,boolean)\npublic static final java.util.List<? extends joi5.j.A> joi5.MainKt.o4(joi5.j.A,boolean)\npublic static final java.util.List<java.util.List<? extends joi5.j.A>> joi5.MainKt.o5(joi5.j.A,boolean)\npublic static final java.util.List<java.util.List<? extends joi5.j.A>> joi5.MainKt.o6(joi5.j.A,boolean)\npublic static final java.util.List<java.util.List<? extends joi5.j.A>> joi5.MainKt.o7(joi5.j.A,boolean)\n") { joi5.main() } +
        gives("wci5", "public static final java.util.List<? extends wci5.j.A> wci5.MainKt.a(wci5.j.A)\npublic static final java.util.Collection<? super wci5.j.B> wci5.MainKt.b(wci5.j.A)\npublic static final java.util.Map<? extends wci5.j.A, ? extends wci5.j.B> wci5.MainKt.c(wci5.j.A)\npublic static final java.util.Map<wci5.j.A, ? extends wci5.j.B> wci5.MainKt.d(wci5.j.A)\npublic static final java.util.List<java.util.List<? extends wci5.j.A>> wci5.MainKt.e(wci5.j.A)\npublic static final java.util.Iterator<wci5.j.A> wci5.MainKt.f(wci5.j.A)\npublic static final java.util.Set<? extends wci5.j.A> wci5.MainKt.g(wci5.j.A)\npublic static final java.util.Comparator<? super wci5.j.A> wci5.MainKt.h(wci5.j.A)\npublic static final java.util.List<?> wci5.MainKt.i(wci5.j.A)\npublic static final <T> T wci5.MainKt.id(T)\npublic static final java.util.ArrayList<? extends wci5.j.A> wci5.MainKt.j(wci5.j.A)\npublic static final java.util.Map\$Entry<? extends wci5.j.A, ? extends wci5.j.B> wci5.MainKt.k(wci5.j.A)\npublic static final java.lang.Iterable<java.lang.Number> wci5.MainKt.l(wci5.j.A)\npublic static final java.util.List<? extends java.util.List<? extends java.lang.Number>> wci5.MainKt.m(wci5.j.A)\npublic static void wci5.MainKt.main(java.lang.String[])\npublic static final void wci5.MainKt.main()\npublic static final java.util.List<? extends java.lang.Integer> wci5.MainKt.n(wci5.j.A)\npublic static final java.util.List<? extends java.lang.String[]> wci5.MainKt.o(wci5.j.A)\npublic static final java.util.List<wci5.j.A>[] wci5.MainKt.p(wci5.j.A)\npublic static final java.util.List<? extends wci5.j.A>[] wci5.MainKt.q(wci5.j.A)\npublic static final java.util.List<wci5.j.A> wci5.MainKt.r(wci5.j.A)\npublic static final java.util.List<wci5.j.A> wci5.MainKt.s(wci5.j.A)\npublic static final java.util.List<? extends wci5.j.A> wci5.MainKt.t(wci5.j.A)\npublic final java.util.List<? extends wci5.j.A> wci5.P.getA()\npublic final java.util.Map<? extends wci5.j.A, ? extends wci5.j.B> wci5.P.getB()\npublic final java.util.List<java.util.List<? extends wci5.j.A>> wci5.P.getC()\npublic final void wci5.P.setB(java.util.Map<? extends wci5.j.A, ? extends wci5.j.B>)\npublic final kotlin.Pair<java.util.List<? extends wci5.j.A>, java.util.Map<? extends wci5.j.A, ? extends wci5.j.B>> wci5.P.x(wci5.j.A)\nprivate final java.util.List<? extends wci5.j.A> wci5.P.a\nprivate java.util.Map<? extends wci5.j.A, ? extends wci5.j.B> wci5.P.b\nprivate final java.util.List<java.util.List<? extends wci5.j.A>> wci5.P.c\n") { wci5.main() } +
        gives("wc2i7", "public static final java.util.List wc2i7.MainKt.a(wc2i7.j.A)\npublic static final java.util.Map wc2i7.MainKt.b(wc2i7.j.A)\npublic static final java.util.List<java.lang.String> wc2i7.MainKt.c(wc2i7.j.A)\npublic static final java.util.Set<java.lang.Integer> wc2i7.MainKt.d(wc2i7.j.A)\npublic static final java.util.Map<java.lang.String, java.util.List<java.lang.Object>> wc2i7.MainKt.e(wc2i7.j.A)\npublic static final java.util.List<java.lang.CharSequence> wc2i7.MainKt.f(wc2i7.j.A)\npublic static final kotlin.Pair<java.util.List<java.lang.CharSequence>, java.util.Map<java.lang.String, java.util.List<java.lang.Object>>> wc2i7.MainKt.g(wc2i7.j.A)\npublic static final kotlin.jvm.functions.Function1<java.lang.Integer, java.util.List<java.lang.String>> wc2i7.MainKt.h(wc2i7.j.A)\npublic static final kotlin.jvm.functions.Function0<java.util.List> wc2i7.MainKt.i(wc2i7.j.A)\npublic java.util.List wc2i7.Q.a()\npublic java.util.List<java.lang.CharSequence> wc2i7.Q.cs()\npublic java.util.Set<java.lang.Integer> wc2i7.Q.i()\npublic java.util.Map wc2i7.Q.m()\npublic java.util.Map<java.lang.String, java.util.List<java.lang.Object>> wc2i7.Q.o()\npublic void wc2i7.Q.p(java.util.List<? extends wc2i7.j.A>)\npublic java.util.List<java.lang.String> wc2i7.Q.s()\npublic final java.util.List<java.lang.CharSequence> wc2i7.R.getC()\npublic final java.util.List<java.lang.CharSequence> wc2i7.R.getL()\npublic final java.util.List<java.lang.String> wc2i7.R.getS()\npublic final wc2i7.j.A wc2i7.R.getX()\npublic final void wc2i7.R.setC(java.util.List<java.lang.CharSequence>)\npublic final void wc2i7.R.setS(java.util.List<java.lang.String>)\npublic final void wc2i7.R.setX(wc2i7.j.A)\n") { wc2i7.main() } +
        gives("jfi1", "public static final java.util.List<? extends jfi1.j.A> jfi1.MainKt.o1(jfi1.j.A,boolean)\npublic static final java.util.List<? extends jfi1.j.A> jfi1.MainKt.o10(jfi1.j.A,boolean)\npublic static final java.util.List<? extends jfi1.j.A> jfi1.MainKt.o11(jfi1.j.A,boolean)\npublic static final java.util.List<? extends jfi1.j.A> jfi1.MainKt.o2(jfi1.j.A,boolean)\npublic static final java.util.List<? extends jfi1.j.A> jfi1.MainKt.o3(jfi1.j.A,boolean)\npublic static final java.util.List<? extends jfi1.j.A> jfi1.MainKt.o8(jfi1.j.A,java.util.List<jfi1.j.B>,boolean)\npublic static final java.util.List<java.util.Map<java.lang.String, ? extends jfi1.j.A>> jfi1.MainKt.o6(jfi1.j.A,boolean)\npublic static final java.util.List<jfi1.j.A> jfi1.MainKt.o7(jfi1.j.A,java.util.List<? extends jfi1.j.B>,boolean)\npublic static final java.util.List<jfi1.j.A> jfi1.MainKt.o9(jfi1.j.A,boolean)\npublic static final java.util.Map<java.lang.String, ? extends jfi1.j.A> jfi1.MainKt.o5(jfi1.j.A,boolean)\npublic static final void jfi1.MainKt.main()\npublic static final void jfi1.MainKt.use(jfi1.j.A,boolean)\npublic static void jfi1.MainKt.main(java.lang.String[])\n") { jfi1.main() } +
        gives("iti6", "lol\n") { iti6.main() }
    return failed.ifEmpty { "OK" }
}
