// WITH_STDLIB
// MODULE: lib
// FILE: mixm1/j/A.java
package mixm1.j;
public class A<S extends A<S>> { public S isNotEmpty() { return (S) this; } public S isOk() { return (S) this; } public boolean isB() { return true; } public Boolean isC() { return true; } public int isD() { return 1; } }
// FILE: mixm1/j/B.java
package mixm1.j;
public class B extends A<B> { }
// FILE: syny1/j/A.java
package syny1.j;
public class A<S extends A<S>> { public S isNotEmpty() { return (S) this; } public S isOk() { return (S) this; } public boolean isB() { return true; } public Boolean isC() { return true; } public int isD() { return 1; } public void isV() {} int d = 3; public int isE() { return d; } public void setE(int x) { d = x; } }
// FILE: syny1/j/B.java
package syny1.j;
public class B extends A<B> { }
// FILE: syny3/j/A.java
package syny3.j;
public interface A { String getName(); java.util.List<String> getItems(); boolean isX(); }
// FILE: syny7/j/A.java
package syny7.j;
public @interface A { String value() default "d"; }
// FILE: syny8/j/A.java
package syny8.j;
public @interface A { String[] value(); Class<?> k(); }
// FILE: synz5/j/A.java
package synz5.j;
public @interface A { @Deprecated String value(); int hashCode2(); String toString2(); }
// FILE: log.kt
package log
private val text = StringBuilder()
fun line(x: Any?) { text.append(x).append('\n') }
fun taken() = text.toString().also { text.clear() }
// MODULE: main(lib)
// FILE: mixm1/main.kt
package mixm1
import mixm1.j.*
fun main() { println(B().isNotEmpty.isOk.isB); println(B().isC); println(B().isD) }
// FILE: mixm1/log.kt
package mixm1
fun println(x: Any?) = log.line(x)
// FILE: mixm2/main.kt
package mixm2
interface F { val file: String; val content: String; operator fun component1(): String = file; operator fun component2(): String = content }
data class G(override val file: String, override val content: String, val x: Int) : F
fun main() { val (a, b, c) = G("a", "b", 3); println(a + b + c); val f: F = G("x", "y", 1); val (p, q) = f; println(p + q) }
// FILE: mixm2/log.kt
package mixm2
fun println(x: Any?) = log.line(x)
// FILE: mixm3/main.kt
package mixm3
import javax.lang.model.element.*
fun f(a: AnnotationMirror) = a.elementValues.values.map { it.value }
fun g(a: AnnotationMirror) { for ((k, v) in a.elementValues) println("$k ${v.value}") }
fun main() {}
// FILE: mixm3/log.kt
package mixm3
fun println(x: Any?) = log.line(x)
// FILE: mixm4/main.kt
package mixm4
abstract class E { open val isLeaf: Boolean = false; abstract val p: Map<String, Any> }
data class X(val t: Int, override val isLeaf: Boolean = false, override val p: Map<String, Any> = emptyMap()) : E()
fun main() { println(X(1)) }
// FILE: mixm4/log.kt
package mixm4
fun println(x: Any?) = log.line(x)
// FILE: mixm5/main.kt
package mixm5
import java.util.zip.*
import java.io.*
fun f(j: ZipFile) = j.entries().asSequence().any { it.name.isNotEmpty() }
fun g(j: ZipInputStream) = generateSequence { j.nextEntry }.any { it.name.isNotEmpty() }
fun h(f: File) = f.listFiles()?.any { it.name.endsWith("x") } == true
fun main() { println(h(File("/"))) }
// FILE: mixm5/log.kt
package mixm5
fun println(x: Any?) = log.line(x)
// FILE: syny1/main.kt
package syny1
import syny1.j.*
fun main() { println(B().isNotEmpty.isOk.isB); println(B().isC); println(B().isD); val b = B(); b.isE = 7; b.isE += 2; println(b.isE) }
// FILE: syny1/log.kt
package syny1
fun println(x: Any?) = log.line(x)
// FILE: syny3/main.kt
package syny3
interface K : syny3.j.A { override fun getName(): String; override fun getItems(): List<String> = listOf("a") }
open class C : K { override fun getName() = "c"; override fun isX() = true }
class D : C()
fun f(k: K) = k.name + k.items + k.isX
fun main() { println(f(D())); println(D().name + D().items) }
// FILE: syny3/log.kt
package syny3
fun println(x: Any?) = log.line(x)
// FILE: syny7/main.kt
package syny7
fun f() = syny7.j.A::value
fun g() = listOf<syny7.j.A>().map(syny7.j.A::value)
fun h(a: syny7.j.A) = a::value
fun main() {}
// FILE: syny7/log.kt
package syny7
fun println(x: Any?) = log.line(x)
// FILE: syny8/main.kt
package syny8
fun f(a: syny8.j.A): Array<String> = a.value
fun g(a: syny8.j.A): kotlin.reflect.KClass<*> = a.k
fun main() {}
// FILE: syny8/log.kt
package syny8
fun println(x: Any?) = log.line(x)
// FILE: synz2/main.kt
package synz2
fun interface SR { suspend fun run() }
suspend fun s() {}
fun n() {}
fun t(x: SR) {}
fun main() { t(::s); t(::n) }
// FILE: synz2/log.kt
package synz2
fun println(x: Any?) = log.line(x)
// FILE: synz3/main.kt
package synz3
fun interface SR { suspend fun run() }
suspend fun s() {}
fun t(x: SR) {}
fun main() { t(::s); val q: suspend () -> Unit = {}; t(q); val r = SR(q); t(r) }
// FILE: synz3/log.kt
package synz3
fun println(x: Any?) = log.line(x)
// FILE: synz5/main.kt
package synz5
fun g(a: synz5.j.A) = a.hashCode() + a.hashCode2
fun g(a: synz5.j.A?) = a?.toString() == a?.toString2
fun i(a: synz5.j.A) = a.annotationClass
fun main() {}
// FILE: synz5/log.kt
package synz5
fun println(x: Any?) = log.line(x)
// FILE: box.kt
private fun gives(name: String, expected: String, run: () -> Unit): String {
    run()
    val got = log.taken()
    return if (got == expected) "" else "$name: $got"
}

fun box(): String {
    val failed =
        gives("mixm1", "true\ntrue\n1\n") { mixm1.main() } +
        gives("mixm2", "ab3\nxy\n") { mixm2.main() } +
        gives("mixm3", "") { mixm3.main() } +
        gives("mixm4", "X(t=1, isLeaf=false, p={})\n") { mixm4.main() } +
        gives("mixm5", "false\n") { mixm5.main() } +
        gives("syny1", "true\ntrue\n1\n9\n") { syny1.main() } +
        gives("syny3", "c[a]true\nc[a]\n") { syny3.main() } +
        gives("syny7", "") { syny7.main() } +
        gives("syny8", "") { syny8.main() } +
        gives("synz2", "") { synz2.main() } +
        gives("synz3", "") { synz3.main() } +
        gives("synz5", "") { synz5.main() }
    return failed.ifEmpty { "OK" }
}
