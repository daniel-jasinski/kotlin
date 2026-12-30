import java.io.File
import java.net.URLClassLoader
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import org.jetbrains.kotlin.cli.common.ExitCode
import org.jetbrains.kotlin.direct.DirectCompiler

/**
 * Compiles small programs that together cover every combination of a few
 * choices, such as each modifier on each declaration in each place. K2 judges
 * those that the direct compiler accepts, and the JVM verifies their classes.
 *
 * Arguments: the classpath, the report, the number of threads and the names
 * of tables. Without a name it takes all of them.
 */
object Tables {
    @JvmStatic
    fun main(args: Array<String>) {
        val classpath = args[0].split(File.pathSeparator).map { Path.of(it) }
        val names = args.drop(3).ifEmpty { tables.keys.toList() }
        val programs = names.flatMap { t -> tables.getValue(t)().map { (name, text) -> Triple(t, name, text) } }.toList()
        val library = URLClassLoader(classpath.map { it.toUri().toURL() }.toTypedArray(), ClassLoader.getPlatformClassLoader())
        val next = AtomicInteger()
        val totals = ConcurrentHashMap<String, AtomicInteger>()
        val found = ConcurrentHashMap<Int, String>()
        val accepted = ConcurrentHashMap<Int, String>()
        fun result(i: Int, what: String) { totals.computeIfAbsent("${programs[i].first}: $what") { AtomicInteger() }.incrementAndGet() }
        fun report(i: Int, error: String) { found[i] = programs[i].let { (table, name, text) -> "$error\t$table $name\t${text.trim().replace("\n", "\\n")}" } }
        fun crew(work: () -> Unit) = List(args[2].toInt()) { Thread(null, work, "tables", 16L shl 20).also { it.start() } }.forEach { it.join() }
        crew {
            val direct = DirectCompiler(1)
            while (true) {
                val i = next.getAndIncrement()
                if (i >= programs.size) break
                val classes = HashMap<String, ByteArray>()
                val declined = ours(direct, classpath, listOf("main.kt" to programs[i].third), classes)
                if (declined == null) accepted[i] = broken(classes, library).orEmpty()
                else if (declined.startsWith("CRASH")) { result(i, "crash"); report(i, declined) } else result(i, "declined")
            }
        }
        val batches = accepted.keys.sorted().chunked(BATCH)
        next.set(0)
        crew {
            while (true) {
                val batch = batches.getOrNull(next.getAndIncrement()) ?: break
                judge(classpath, batch.map { i -> Accepted("$i", emptyList(), listOf("main.kt" to programs[i].third), accepted.getValue(i).ifEmpty { null }) { it } }) { m, error ->
                    val i = m.id.toInt()
                    if (error == ExitCode.INTERNAL_ERROR.toString()) result(i, "K2 crashed")
                    else if (error != null) { result(i, "WRONGLY ACCEPTED"); report(i, error) }
                    else { result(i, "accepted by both"); m.broken?.let { result(i, "BROKEN CLASS"); report(i, it) } }
                }
            }
        }
        File(args[1]).writeText(found.toSortedMap().values.joinToString("") { it + "\n" })
        for ((what, n) in totals.toSortedMap()) println("$what=$n")
        Runtime.getRuntime().halt(if (found.isEmpty()) 0 else 1)
    }

    private val tables: Map<String, () -> Sequence<Pair<String, String>>> = linkedMapOf(
        "modifiers" to ::modifiers, "pairs" to ::pairs, "annotations" to ::annotations, "properties" to ::properties,
        "functions" to ::functions, "classes" to ::classes, "operators" to ::operators, "conversions" to ::conversions,
        "visibility" to ::visibility, "reads" to ::reads, "receivers" to ::receivers, "unreachable" to ::unreachable, "inference" to ::inference, "builders" to ::builders, "endings" to ::endings, "names" to ::names, "labels" to ::labels,
    )

    // ---- declarations ----

    private val modifiers = "internal protected private public open final abstract sealed lateinit override external inline data inner companion const expect actual suspend operator infix tailrec vararg noinline crossinline annotation enum value fun reified in out".split(' ')

    /** Declarations. A modifier or an annotation goes where the `%` is, or in front. */
    private val declarations = listOf(
        "class E", "class E(val x: Int)", "enum class E { A }", "interface E", "interface E { fun f() }", "object E", "annotation class E", "companion object", "data object E",
        "data class E(val x: Int)", "@JvmInline value class E(val x: Int)", "sealed class E", "typealias X = Int", "init {}", "constructor(s: String)", "class K %constructor(x: Int)",
        "fun f() {}", "fun f()", "fun plus(o: Int): Int = 1", "fun String.f(o: Int): Int = 1",
        "val x = 1", "val x: Int", "val x: Int get() = 1", "var x = 1", "var x: String", "var x: Int get() = 1\n set(v) {}", "val String.x: Int get() = 1", "val x by lazy { 1 }",
        "val x: Int %get() = 1", "var x: Int = 1\n %set", "fun f(%x: Int) {}", "fun f(%x: () -> Unit) {}", "class K(%val x: Int)", "class K(%x: Int)", "class K<%T>", "fun <%T> f() {}",
        "inline fun f(%x: () -> Unit) {}", "inline fun <%T> f() {}", "val x = %fun() {}",
    )

    private const val TOP = "%"
    private const val LOCAL = "fun t() { % }"
    private val members = listOf("class C { % }", "abstract class C { % }", "interface C { % }", "object C { % }", "enum class C { A; % }")
    private val places = listOf(TOP, LOCAL) + members + listOf(
        "open class C { % }", "class C { companion object { % } }", "@JvmInline value class C(val q: Int) { % }", "enum class C { A { % } }", "val o = object { % }",
        "class D { inner class C { % } }", "annotation class C { % }", "sealed class C { % }", "data class C(val q: Int) { % }",
    )

    private fun String.fill(vararg by: String): String = by.fold(this) { s, b -> s.replaceFirst("%", b) }
    private fun with(prefix: String, declaration: String) = if ('%' in declaration) declaration.fill("$prefix ") else "$prefix $declaration"

    private fun modifiers() = sequence { for (m in modifiers) for (d in declarations) for (p in places) yield("$m" to p.fill(with(m, d))) }

    private fun pairs() = sequence {
        for (d in declarations) for (p in listOf(TOP) + members) for ((i, a) in modifiers.withIndex()) for (b in modifiers.drop(i + 1)) yield("$a $b" to p.fill(with("$a $b", d)))
    }

    private val annotations = listOf(
        "@Deprecated(\"x\")", "@JvmStatic", "@JvmField", "@JvmName(\"zz\")", "@JvmOverloads", "@Synchronized", "@Throws(Exception::class)", "@Volatile", "@Transient", "@Suppress(\"x\")", "@JvmInline",
        "@PublishedApi", "@Strictfp", "@JvmSynthetic", "@DslMarker", "@Target(AnnotationTarget.CLASS)", "@Retention(AnnotationRetention.SOURCE)", "@kotlin.jvm.JvmSuppressWildcards", "@get:JvmName(\"g\")", "@set:JvmName(\"s\")",
        "@A", "@A @A", "@AClass", "@AField", "@AProperty", "@AValue", "@AType", "@AFunction", "@field:AField", "@get:AField", "@get:AFunction", "@set:AFunction", "@param:AValue", "@property:AProperty",
        "@setparam:AValue", "@delegate:AField", "@file:A", "@receiver:AValue", "@all:AField",
    )
    private const val DECLARED = "annotation class A\n@Target(AnnotationTarget.CLASS) annotation class AClass\n@Target(AnnotationTarget.FIELD) annotation class AField\n@Target(AnnotationTarget.PROPERTY) annotation class AProperty\n" +
        "@Target(AnnotationTarget.VALUE_PARAMETER) annotation class AValue\n@Target(AnnotationTarget.TYPE) annotation class AType\n" +
        "@Target(AnnotationTarget.PROPERTY_GETTER, AnnotationTarget.PROPERTY_SETTER, AnnotationTarget.FUNCTION) annotation class AFunction\n"

    private fun annotations() = sequence { for (a in annotations) for (d in declarations) for (p in listOf(TOP, LOCAL) + members) yield(a to DECLARED + p.fill(with(a, d))) }

    private fun properties() = sequence {
        for (m in listOf("", "abstract ", "open ", "override ", "lateinit ", "const ", "private ", "inline ", "final ")) for (kind in listOf("val", "var")) for (type in listOf("", ": Int", ": String", ": String?")) for (value in listOf("", " = 1", " = \"\"", " by lazy { 1 }"))
            for (getter in listOf("", "\nget() = 2", "\nget() { return field }", "\nprivate get")) for (setter in listOf("", "\nprivate set", "\nset(v) { field = v }", "\nset(v) {}")) for (p in listOf(TOP) + members)
                yield("" to p.fill("$m$kind p$type$value$getter$setter\n"))
    }

    private fun functions() = sequence {
        for (m in listOf("", "abstract ", "open ", "inline ", "operator ", "infix ", "tailrec ", "suspend ", "override ", "private ", "final ")) for (result in listOf("", ": Int", ": Unit")) for (body in listOf("", " = 1", " { }", " { return 1 }", " { return }", " = plus(1)"))
            for (f in listOf("fun plus()", "fun plus(x: Int)", "fun plus(x: Int = 1)", "fun plus(vararg x: Int)", "fun String.plus(x: Int)", "fun <T> plus(x: T)", "fun <T> plus()", "fun plus(x: Int, x: Int)")) for (p in listOf(TOP, LOCAL) + members)
                yield("" to p.fill("$m$f$result$body"))
    }

    private fun classes() = sequence {
        val parents = listOf(
            "class P", "open class P", "open class P(val x: Int)", "open class P(val x: Int = 1)", "abstract class P { abstract fun f() }", "abstract class P", "sealed class P", "interface P", "interface P { fun f() }", "interface P { fun f() {} }",
            "object P", "enum class P { A }", "annotation class P", "data class P(val x: Int = 1)", "@JvmInline value class P(val x: Int)", "fun interface P { fun f() }", "sealed interface P", "open class P private constructor()",
            "open class P protected constructor()", "open class Q\ntypealias P = Q", "typealias P = Any", "typealias P = Exception", "typealias P = Comparable<Int>", "open class P<T>", "interface P<T>", "typealias P = () -> Unit", "open class P { open fun f() {} }",
        )
        val children = listOf(
            "class C : %", "class C(p: Int) : %", "abstract class C : %", "sealed class C : %", "interface C : %", "object C : %", "enum class C : % { A }", "annotation class C : %", "data class C(val z: Int) : %", "@JvmInline value class C(val z: Int) : %",
            "val c = object : % {}", "fun interface C : %", "class C : % { constructor() }", "class C : % { constructor() : super() }", "class C : % { constructor() : this() }", "class C<T> : %", "class K { inner class C : % }", "fun t() { class C : % }",
            "class C : % { override fun f() {} }", "class C : % { fun f() {} }", "interface I\nclass C : I, %", "class C : %, P", "class C : % { fun g() = super.f() }", "class C : % { fun g() = super.toString() }",
        )
        for (a in parents) for (b in children) for (call in listOf("P", "P()", "P(1)", "P by TODO()", "P<Int>()", "P<Int>", "P?")) yield("" to a + "\n" + b.fill(call))
    }

    private fun visibility() = sequence {
        // Each declaration with what uses it.
        val declarations = listOf(
            "fun h() = 1" to listOf("h()", "::h"), "val h = 1" to listOf("h", "::h"), "var h = 1" to listOf("h = 2", "h++", "h += 1"), "val h: Int get() = 1" to listOf("h"), "const val h = 1" to listOf("h"),
            "val Int.h get() = 1" to listOf("1.h", "with(1) { h }"), "var Int.h: Int\nget() = 1\nset(v) {}" to listOf("1.h = 2"), "fun Int.h() = 1" to listOf("1.h()"), "val h by lazy { 1 }" to listOf("h"), "val h = { 1 }" to listOf("h()"),
            "class H" to listOf("H()", "H::class", "::H", "val x: H? = null", "g() is H", "listOf<H>()"), "object H { val x = 1 }" to listOf("H", "H.x"), "typealias H = Exception" to listOf("H()"), "enum class H { E }" to listOf("H.E", "H.entries"),
            "class H { companion object { val x = 1 } }" to listOf("H.x", "H"), "interface H" to listOf("object : H {}"), "inline fun h() = 1" to listOf("h()"), "fun h(x: Int = 1) = x" to listOf("h()"), "infix fun Int.h(x: Int) = x" to listOf("1 h 2"),
        )
        val holders = listOf("%\nfun g(): Any = 1\n#", "%\nfun g(): Any = 1\nclass U {\n#\n}") +
            listOf("class A", "internal class A", "private class A", "object A", "interface A", "open class A").map { "fun g(): Any = 1\n$it {\n%\n#\n}" } +
            listOf("fun g(): Any = 1\nopen class A {\n%\n}\nclass U : A() {\n#\n}", "fun g(): Any = 1\nclass U {\ncompanion object {\n%\n}\n#\n}", "fun g(): Any = 1\nclass A {\n%\nclass U {\n#\n}\n}", "fun g(): Any = 1\nclass A {\n%\ninner class U {\n#\n}\n}")
        val forms = listOf("fun u() { * }", "fun u() { run { * } }", "fun u(b: () -> Unit) { object { fun q() { * } } }", "fun u(b: () -> Unit = { * }) { b() }", "fun u() { val z = { * } }", "val u: Int get() { *; return 1 }", "fun <reified T> u() { * }")
        for (p in holders) for (v in listOf("", "internal ", "private ", "protected ", "@PublishedApi internal ")) for ((d, uses) in declarations) for (use in uses)
            for (u in listOf("inline ", "internal inline ", "private inline ", "protected inline ", "@PublishedApi internal inline ")) for (f in if (u == "inline ") forms else forms.take(2))
                yield("" to p.replace("%", v + d).replace("#", u + f.replace("*", use)))
    }

    // ---- order of the code ----

    private fun reads() = sequence {
        val helpers = "val l = listOf(1)\nfun <T> g(x: () -> T): T = x()\ninline fun <T> ig(x: () -> T): T = x()\ninline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }\ninline fun <T> ng(noinline x: () -> T): T = x()\n"
        val uses = listOf(
            "%", "l.map { % }.size", "g { % }", "ig { % }", "cg { % }", "ng { % }", "run { % }", "with(1) { % }", "{ % }()", "object { val z = % }.z", "object { fun z() = % }.z()", "(fun(): Int { return % })()", "if (l.isEmpty()) % else 1",
            "l.map { ig { % } }.size", "g { l.map { % }.size }", "g { run { % } }", "run { g { % } }", "try { % } finally { }", "when (%) { 1 -> 2; else -> 3 }", "ig { object { val z = % }.z }", "l.sumOf { % + it }", "\"\$%\".length", "l[%]", "(% as Any).hashCode()",
        )
        for (use in uses) {
            for (name in listOf("t", "w")) for (kind in listOf("val", "var")) for (last in listOf("val w: Int = 1", "val w: Int by lazy { 1 }", "val w: Int get() = 1", "var w: Int = 1", "lateinit var w: String", "const val w = 1"))
                for (holder in listOf("%", "class A {\n%\n}", "object A {\n%\n}", "class A { companion object {\n%\n} }", "enum class A { X;\n%\n}")) yield("" to helpers + holder.fill("$kind t: Int = ${use.replace("%", name)}\n$last"))
            for (declared in listOf("val w: Int", "var w: Int")) for (before in listOf("", "w = 1;", "if (l.isEmpty()) w = 1;", "run { w = 1 };", "try { w = 1 } catch (e: Exception) { };", "while (l.isEmpty()) { w = 1 };", "when (l.size) { 1 -> w = 1; else -> w = 2 };", "if (l.isEmpty()) w = 1 else return;")) {
                val code = "$before ${use.replace("%", "w")}"
                yield("" to helpers + "fun f() {\n$declared\n$code\n}")
                yield("" to helpers + "fun f() {\n$declared\n$code; w = 1\n}")
                if ("return" !in before) for (after in listOf("", "; w = 1")) yield("" to helpers + "class A {\n$declared\ninit { $code$after }\n}")
            }
        }
    }

    private fun unreachable() = sequence {
        val jumps = listOf("fun f(q: Int): String {\nreturn \"\"\n%\n}", "fun f(q: Int): String {\nthrow Exception()\n%\n}", "fun f(q: Int): String {\nwhile (true) { }\n%\n}", "fun f(q: Int): String {\nTODO()\n%\n}", "fun f(q: Int) {\nfor (i in 0..q) { continue\n%\n}\n}",
            "fun f(q: Int) {\nwhile (true) { break\n%\n}\n}", "fun f(q: Int) {\nif (q > 0) return else throw Exception()\n%\n}", "fun f(q: Int) {\nrun { return\n%\n}\n}", "fun f(q: Int) {\ntry { return\n%\n} finally { println() }\n}", "fun f(q: Int) {\nlistOf(1).forEach { return@forEach\n%\n}\n}",
            "class A(q: Int) { init { throw Exception()\n%\n} }", "val f = { q: Int -> throw Exception()\n%\n}", "suspend fun f(q: Int) {\nreturn\n%\n}", "fun f(q: Int) = when (q) { 1 -> { return\n%\n}\nelse -> { } }")
        val rest = listOf(
            "println()", "val x = 1", "var x = q; x++; println(x)", "val x: Int; x = 1; println(x)", "if (q > 0) println()", "if (q > 0) println() else println(1)", "for (i in 0..q) println(i)", "while (q > 1) println()", "do { println() } while (q > 1)", "try { println() } catch (e: Exception) { }",
            "try { println() } finally { println(1) }", "when (q) { 1 -> println(); else -> println(2) }", "val b = { val x = 1 }; b()", "val b = { if (q > 0) println() }; b()", "val b = { x: Int -> x + q }; b(1)", "val b = fun(x: Int): Int { return x }; b(1)", "val b = fun() { }; b()", "fun b() { println() }; b()",
            "fun b(x: Int): Int { if (x > 0) return 1; return 2 }; b(1)", "val o = object { fun b(x: Int): Int { if (x > 0) return 1; return 2 } }; o.b(1)", "class L { val x = { q } }; L()", "listOf(1).map { it + 1 }", "listOf(1).forEach { if (it > 0) println() }", "run { println() }", "val x = run { 1 }", "val x = if (q > 0) 1 else 2", "val x = q ?: 1",
            "val s: String? = null; s?.length", "val s: String? = null; s!!.length", "\"\$q\"", "q == 1 && q > 2", "return", "throw Exception()", "val x by lazy { q }; println(x)", "val r = Runnable { println() }; r.run()", "val x = ::println", "val (a, b) = 1 to 2", "var x = 1; x += q; val y = x", "synchronized(Any()) { println() }", "TODO()",
        )
        for (jump in jumps) for (a in rest) { yield("" to jump.replace("%", a)); for (b in listOf("println()", "if (q > 0) println()", "val b2 = { val x = 1 }; b2()")) yield("" to jump.replace("%", "$a\n$b")) }
    }

    // ---- types ----

    private fun receivers() = sequence {
        val uses = listOf(
            "var %.p: Int\nget() = 1\nset(v) {}" to listOf("*.p", "*.p = 1", "*.p += 1", "*.p++", "*?.p", "with(*) { p }", "(*).p", "(if (q) * else *).p", "(*)::p", "*.let { it.p }", "(try { * } finally { }).p", "* .p.p"),
            "fun %.g(x: Int = 1) = x" to listOf("*.g()", "*?.g()", "*.g(2)", "(*).g()", "(if (q) * else *).g()", "with(*) { g() }", "(*)::g", "*.run { g() }"),
            "infix fun %.g(x: Int) = x" to listOf("* g 1", "(*) g 1", "* g 1 g 1"), "operator fun %.invoke(x: String) = 1" to listOf("(*)(\"\")", "*.invoke(\"\")"), "operator fun %.get(x: String) = 1" to listOf("*[\"\"]", "(*)[\"\"]"),
            "operator fun %.plus(x: List<Int>) = 1" to listOf("* + listOf(1)", "(*).plus(listOf(1))"), "operator fun %.not() = 1" to listOf("!*"), "operator fun %.contains(x: String) = true" to listOf("\"\" in *"), "operator fun %.iterator() = listOf(1).iterator()" to listOf("for (i in *) { }"),
            "operator fun %.getValue(a: Any?, b: Any?) = 1" to listOf("val x by *"), "val b: %.() -> Int = { 1 }" to listOf("*.b()", "*?.b()", "b(*)", "(*).b()", "with(*) { b() }", "(if (q) * else *).b()"), "val b: %.(%) -> Int = { 1 }" to listOf("*.b(*)", "b(*, *)", "*?.b(*)"),
            "class M { val %.p: Int get() = 1; fun t(q: Boolean) { # } }" to listOf("*.p", "*?.p"), "fun <T : %> T.g() = this" to listOf("*.g()", "*?.g()"), "context(c: %) fun g() = 1" to listOf("with(*) { g() }", "context(*) { g() }"),
        )
        val literals = listOf("1", "-1", "1L", "1u", "3000000000", "1.0", "1f", "'c'", "\"s\"", "null", "true", "{ 1 }", "1 + 1", "0x1F", "listOf(1)")
        for ((d, all) in uses) for (use in all) for (t in listOf("Byte", "Short", "Int", "Long", "UInt", "ULong", "Float", "Double", "Number", "Comparable<Int>", "Char", "String", "Any", "Any?", "Int?", "Long?", "Boolean", "() -> Int", "List<Int>", "List<Long>", "Nothing?")) for (a in literals) {
            val type = if ("->" in t || t.endsWith("?")) "($t)" else t
            val code = use.replace("*", a)
            yield("" to if ("#" in d) d.replace("%", type).replace("#", code) else d.replace("%", type) + "\nfun t(q: Boolean) { $code }")
        }
    }


    private val types = listOf(
        "Byte", "Short", "Int", "Long", "Float", "Double", "Char", "UByte", "UInt", "ULong", "Boolean", "String", "Int?", "Long?", "String?", "Any", "Any?", "Number", "Unit", "Nothing?", "List<Int>", "List<Any>", "MutableList<Int>",
        "Array<Int>", "IntArray", "Comparable<Int>", "CharSequence", "E", "O", "V", "I", "() -> Int", "() -> Unit", "(Int) -> Unit",
    )
    private val literals = listOf("1", "-1", "1L", "1u", "3000000000", "1.0", "1f", "'c'", "\"s\"", "\"\$t\"", "null", "true", "{ 1 }", "{ }", "{ x -> }", "O", "E.X", "Unit", "::t", "1 + 1", "1.toByte()", "listOf(1)", "emptyList()", "object : I {}", "throw O2()", "if (t()) 1 else 2L", "if (t()) 1 else null")
    private const val USED = "enum class E { X }\nobject O\nclass O2 : Exception()\ninterface I\n@JvmInline value class V(val i: Int)\nfun t() = true\n"

    /** What an operand is: a parameter of each type, or a literal. */
    private class Operand(val type: String?, val literal: String?) {
        fun declare(name: String) = type?.let { "$name: $it" }
        fun use(name: String) = literal ?: name
    }

    private fun inference() = sequence {
        // Generic calls whose values can be null or never exist.
        val helpers = "fun <T> id(x: T): T = x\nfun <T : Any> nn(x: T?): T = x!!\nfun <T : Any> opt(x: T): T? = x\nfun <T> sel(x: T, y: T): T = x\nfun <T> mk(): T = TODO()\nfun <T : Any> mkn(): T? = null\nfun <T> r(f: () -> T): T = f()\nfun <T : Any> rn(f: () -> T?): T? = f()\nfun <T : CharSequence> cs(x: T?): T = x!!\nfun <A, B> ap(x: A, f: (A) -> B): B = f(x)\nfun <T> li(x: T): List<T> = listOf(x)\nfun <T> ot(x: List<T>): T = x[0]\nfun u(x: Any?) {}\n"
        val values = listOf("null", "1", "\"\"", "a", "b", "n", "nn", "TODO()", "mk()", "mkn()", "Unit", "return", "{ 1 }", "throw Exception()", "a ?: null", "a ?: return", "a?.length", "listOf<Nothing>()", "if (q) null else a", "if (q) 1 else null")
        val calls = listOf("id(%)", "nn(%)", "opt(%)", "sel(%, null)", "sel(%, 1)", "sel(b, %)", "r { % }", "rn { % }", "cs(%)", "ap(%) { it }", "ap(1) { % }", "ot(li(%))", "% ?: b", "b ?: %", "id(%) ?: b", "nn(id(%))", "id(r { % })", "r { id(%) }", "rn { id(%) }", "r { if (q) % else null }", "rn { if (q) null else % }",
            "run { % }", "%.let { it }", "%?.let { it }", "a?.let { % }", "id(%)!!", "listOf(%)[0]", "mapOf(1 to %)[1]", "try { % } catch (e: Exception) { null }", "when { q -> %; else -> mk() }", "li(%).firstOrNull()", "sel(id(%), mk())", "r { r { % } }", "%.also { }", "id(%).also { u(it) }")
        val uses = listOf("%", "val x = %", "val x: String = %", "val x: String? = %", "val x: Any = %", "val x: Int? = %", "val x: Nothing? = %", "u(%)", "return %", "val x = %\nu(x)", "val x = %\nx.hashCode()", "(%).toString()", "val x = %\nx?.length", "val x: Unit = %")
        for (use in uses) for (call in calls) for (v in values) yield("" to helpers + "fun f(q: Boolean, a: String?, b: String, n: Nothing?, nn: Nothing) {\n" + use.replace("%", call.replace("%", v)) + "\n}")
    }

    private fun builders() = sequence {
        // Calls whose types only the body of a lambda tells.
        val shapes = listOf("class C<T> {", "class C<in T> {", "class C<out T> {", "class C<T : Any> {", "class C<T : CharSequence> {")
        val calls = listOf("fun <T> mk(f: C<T>.() -> Unit): T = TODO()", "fun <T> mk(f: (C<T>) -> Unit): T = TODO()", "fun <T> mk(f: C<T>.() -> Unit): C<T> = TODO()", "fun <T> mk(f: C<T>.() -> Unit) {}", "fun <T> mk(f: C<T>.(T) -> Unit): T = TODO()", "fun <T> mk(f: C<T>.() -> T): T = TODO()", "fun <T> mk(f: C<in T>.() -> Unit): T = TODO()", "fun <T : CharSequence> mk(f: C<T>.() -> Unit): T = TODO()")
        val parts = listOf("", "put(\"\")", "put(1)", "put(null)", "put(\"\"); put(1)", "put(get())", "get()", "get().length", "put(\"\"); get().length", "u(this)", "u(self)", "s(self)", "a(self)", "g(self)", "s(self); get().length", "self as C<String>; s(self)", "s(self as C<String>)", "s(self as C<String>); s(self)",
            "class L { val z: C<String> get() = this@mk }", "object { val z: C<String> = this@mk }", "val z = object { fun f() { s(this@mk) } }", "val l = { put(\"\") }", "val l = { put(\"\") }; l()", "run { put(\"\") }", "if (q) put(\"\")", "if (q) put(\"\") else put(1)", "val z = self; s(z)", "val z = get(); put(z)", "val z: String = get()", "val z: Int = get(); put(\"\")", "val z = get(); z.hashCode()", "put(\"\"); val z = get(); z.length",
            "x = \"\"", "x = x", "val z = x", "x = \"\"; x.length", "put(mk { put(\"\") })", "mk { put(\"\") }", "put(listOf(\"\"))", "put { 1 }", "put(TODO())", "for (i in 1..2) put(\"\")", "when { q -> put(\"\") }", "ext()", "exts()", "s(self); put(1)", "put(\"\") ; a(self)", "(self as? C<String>)?.put(\"\")", "if (self is C<String>) put(\"\")", "id(self).put(\"\")", "id(self)", "s(id(self))", "with(self) { put(\"\") }", "self.apply { put(\"\") }", "try { put(\"\") } finally {}", "put(\"\") to 1", "::put", "this::get")
        val uses = listOf("mk { % }", "val r = mk { % }", "val r: String = mk { % }", "val r: Any? = mk { % }", "return mk { % }", "u(mk { % })", "val r = mk<String> { % }", "val r = id(mk { % })", "val r = run { mk { % } }", "val r = if (q) mk { % } else null")
        for (c in shapes) for (m in calls) {
            val input = c.startsWith("class C<in")
            val output = c.startsWith("class C<out")
            val members = (if (input) "" else "\nfun get(): T = TODO()") + (if (output) "" else "\nfun put(t: T) {}") + (if (input || output) "" else "\nvar x: T = TODO()")
            val bound = c.substringAfter("T", "").substringBefore(">").let { if (it.isEmpty()) "T" else "T$it" }
            val helpers = "\n}\nfun u(x: Any?) {}\nfun s(x: C<String>) {}\nfun a(x: C<*>) {}\nfun <$bound> g(x: C<T>): T = TODO()\nfun <T> id(x: T): T = x\nfun <$bound> C<T>.ext() {}\nfun C<String>.exts() {}\n"
            for (use in uses) for (p in parts) {
                val named = m.contains("(C<T>)")
                if (named && Regex("\\bthis\\b").containsMatchIn(p)) continue
                val body = if (named) "self -> " + Regex("\\b(put|get|ext|exts|x)(?=\\(| \\{|\\.| =|$)").replace(p) { r -> if (p.getOrNull(r.range.first - 1) == '.' || p.getOrNull(r.range.first - 1) == ':') r.value else "self." + r.value } else "val self = this; $p"
                yield("" to c + members + helpers + m + "\nfun f(q: Boolean) {\n" + use.replace("%", body) + "\n}")
            }
        }
    }

    private fun endings() = sequence {
        // What a block gives that ends in some way, where something is wanted of it.
        val helpers = "fun u(x: Any?) {}\nfun i(x: Any?): Int = 1\nfun n(): Nothing = TODO()\nfun <T> r(f: () -> T): T = f()\nfun <T> id(x: T): T = x\nfun g(f: () -> String) {}\nfun h(f: () -> Unit) {}\nfun a(f: () -> Any?) {}\ninline fun <T> k(f: () -> T): T = f()\n"
        val ends = listOf("u(1)", "u(n())", "i(n())", "n()", "u(return)", "throw Exception()", "while (true) {}", "while (q) {}", "do {} while (true)", "do { n() } while (q)", "for (z in 1..2) {}", "for (z in n() as List<Int>) {}", "val z = 1", "val z: Int = n()", "var z = 1; z = n()", "v = 2", "v = n()", "v += n() as Int", "w[0] = n()", "w[0] = 1", "v++", "w[n()] = 1",
            "if (q) n()", "if (q) 1", "if (n()) 1 else 2", "if (n()) 1", "if (q) n() else n()", "if (q) u(n()) else n()", "if (q) \"\" else n()", "if (q) n() else u(1)", "if (q) \"\" else u(n())", "if (q) \"\" else while (true) {}", "when { q -> n() }", "when { q -> n(); else -> n() }", "when { q -> \"\"; else -> u(n()) }", "when (n()) { else -> \"\" }",
            "try { n() } finally {}", "try { \"\" } finally { n() }", "try { u(n()) } finally {}", "try { n() } catch (e: Exception) { \"\" }", "try { \"\" } catch (e: Exception) { u(n()) }", "try { while (true) {} } finally {}", "\"\"", "1", "null", "", "class L", "fun l() {}", "fun l() = 1", "typealias X = Int", "u(1); \"\"", "n() ?: 1", "s ?: n()", "s ?: u(n())", "s?.let { n() }", "s?.let { u(n()) }", "s!!", "s", "return", "run { n() }", "run { u(n()) }", "k { return }", "k { u(return) }", "{ n() }", "fun(): String { n() }", "fun() { n() }", "q && n()", "q || n()", "!n()", "n() == 1", "n() is Int", "n() as String", "\"\${n()}\"", "v = 1; n()", "(n())", "n()::class", "listOf(n())", "s.also { u(it) }", "object { init { n() } }", "x@ while (true) { break@x }", "while (true) { if (q) break }")
        val uses = listOf("val x: String = r { % }", "val x: String = k { % }", "val x: Unit = r { % }", "val x = r { % }", "val x: Any? = r { % }", "val x = k { % }", "val x: () -> String = { % }", "val x: () -> Unit = { % }", "val x = { % }", "g { % }", "h { % }", "a { % }", "r { % }", "k { % }", "u(r { % })", "u(k { % })", "r<String> { % }", "r<Unit> { % }", "val x: () -> String = fun(): String { % }", "val x = fun() { % }", "g(fun(): String { % })", "val x: String = if (q) { % } else \"\"", "val x = if (q) { % } else \"\"", "val x: String = try { % } finally {}", "val x = when { q -> { % } else -> 1 }", "val x: String = id(r { % })", "val x: String? = r { r { % } }", "if (q) { % }", "val x by lazy { % }", "val x: String = \"\".let { % }", "\"\".apply { % }")
        for (use in uses) for (end in ends) yield("" to helpers + "fun f(q: Boolean, s: String?, w: Array<Int>) {\nvar v = 1\n" + use.replace("%", end) + "\n}")
        for (end in ends) for (type in listOf("String", "Unit", "Any?", "Nothing")) yield("" to helpers + "fun f(q: Boolean, s: String?, w: Array<Int>): $type {\nvar v = 1\n$end\n}")
    }

    private fun labels() = sequence {
        // Things of one name around each other, and what stands inside that means one of them.
        val around = listOf("fun String.a() { % }", "class a { fun m() { % } }", "class a { inner class b { fun m() { % } } }", "class a { class b { fun m() { % } } }", "object a { fun m() { % } }", "fun f() { class a { fun m() { % } } }", "fun f() { \"\".a { % } }", "fun f() { \"\".apply a@ { % } }", "fun f() { a@ while (true) { % } }", "fun f() { a@ for (z in 1..2) { % } }", "class a { companion object { fun m() { % } } }", "val String.a: Int get() { %; return 1 }", "fun f() { 1.b { % } }", "fun a() { % }", "interface a { fun m() { % } }", "enum class a { X; fun m() { % } }")
        val within = listOf("%", "\"\".a { % }", "1.a { % }", "1.b { % }", "class a { fun m() { % } }", "class b { fun a() { % } }", "class b { fun Int.a() { % } }", "fun Int.a() { % }", "fun a() { % }", "a@ while (true) { % }", "a@ do { % } while (true)", "1.apply a@ { % }", "object { fun a() { % } }", "object { fun Int.a() { % } }", "object { val z = run { % } }", "val l = a@ { % }", "val l = fun Int.() { % }", "run { % }", "run a@ { % }", "a@ run { % }")
        val uses = listOf("this@a.hashCode()", "this@b.hashCode()", "this.hashCode()", "this@a.length", "this@a.inc()", "this@b.inc()", "this@a.m()", "return@a", "return@b", "return", "break@a", "continue@a", "break", "super@a.toString()", "super.toString()", "return@run", "return@m", "return@apply")
        for (o in around) for (i in within) for (use in uses) yield("" to "inline fun <T> T.a(f: T.() -> Unit) { f() }\nfun <T> T.b(f: T.() -> Unit) { f() }\nopen class P {}\n".replace("inline fun <T> T.a", if (o.startsWith("fun a()")) "inline fun <T : Any> T.a" else "inline fun <T> T.a") + o.replace("%", i.replace("%", use)))
    }

    private fun names() = sequence {
        // Things of one name in the scopes around a place, each of a type of its own, and what the name means there.
        val outer = listOf("", "val b = T0()", "fun b() = T0()", "class b { companion object { val x = T0() }\nval y = T0() }", "object b { val x = T0() }", "val T9.b: T0 get() = T0()", "fun T9.b() = T0()", "enum class b { x }", "typealias b = T0", "var b: () -> T0 = { T0() }")
        val inner = listOf("", "val b = T1()", "fun b() = T1()", "class b { val y = T1() }", "companion object { val b = T1() }", "companion object { fun b() = T1() }", "object b { val x = T1() }", "inner class b { val y = T1() }", "val T9.b: T1 get() = T1()", "private val b = T1()", "lateinit var b: T1", "val b by lazy { T1() }", "val b: T1 get() = T1()", "companion object b { val x = T1() }", "val b: () -> T1 = { T1() }")
        val places = listOf("fun m() { % }", "fun m(b: T2) { % }", "fun m(a: Any? = run { % }, b: T2 = T2()) {}", "fun m(b: T2 = T2(), a: Any? = run { % }) {}", "fun m() { val b = T2(); % }", "fun m() { %; val b = T2() }", "fun m() { fun b() = T2(); % }", "fun m() { class b { val y = T2() }; % }", "init { % }", "val z = run { % }", "fun m() { for (b in listOf(T2())) { % } }", "fun m() { T2().let { b -> % } }", "fun m() { T3().run { % } }", "fun m() { object : S() { fun n() { % } } }", "fun m() { object { val b = T2(); fun n() { % } } }",
            "fun <b> m() { % }", "fun m() { try {} catch (b: Exception) { % } }", "fun T3.m() { % }", "class N { fun m() { % } }", "inner class N { fun m() { % } }", "inner class N : S() { fun m() { % } }", "class N(b: T2) { init { % }\nfun m() {} }", "class N(b: T2) { fun m() { % } }", "class N(val b: T2) { fun m() { % } }", "class N(b: T2) { val q = run { % } }", "class N(b: T2) : P(run { % }) { }", "class N(a: Any? = run { % }, b: T2 = T2())", "class N(a: Any? = run { % }, val b: T2 = T2())", "class N : S() { constructor(b: T2) : super() { % } }", "val q: Any? get() { %; return 1 }", "var q: Any? = 1\nset(b) { % }", "companion object { fun m() { % } }", "fun m() { val b: Any = T2(); if (b is T4) { % } }", "fun m() { T9().run { % } }", "fun m() { run { val b = T2() }; % }", "fun m() { when (val b = T2()) { else -> { % } } }", "fun m() { val (b, c) = Pair(T2(), 1); % }")
        val uses = listOf("t0(b)", "t1(b)", "t2(b)", "t3(b)", "t0(b())", "t1(b())", "t2(b())", "t0(b.x)", "t1(b.x)", "t0(b().y)", "t1(b().y)", "t2(b().y)", "u(::b)", "t0(b.b)", "val w: b? = null")
        val helpers = "class T0\nclass T1\nclass T2\nclass T3 { val b = T3() }\ninterface T4\nclass T9\nopen class S { val b = T3() }\nopen class P(x: Any?)\nfun t0(x: T0) {}\nfun t1(x: T1) {}\nfun t2(x: T2) {}\nfun t3(x: T3) {}\nfun u(x: Any?) {}\n"
        for (o in outer) for (i in inner) for (p in places) for (use in uses) yield("" to helpers + o + "\nclass H {\n" + i + "\n" + p.replace("%", use) + "\n}")
    }

    private fun operators() = sequence {
        val operands = types.filter { it !in setOf("Unit", "List<Any>", "Array<Int>", "CharSequence", "(Int) -> Unit", "() -> Unit") }.map { Operand(it, null) } + listOf("1", "-1", "1L", "1u", "1.0", "1f", "'c'", "null", "3000000000", "\"s\"").map { Operand(null, it) }
        for (op in listOf("+", "-", "*", "%", "==", "!=", "===", "<", "..", "..<", "&&", "shl", "and", "in", "?:")) for (a in operands) for (b in operands)
            yield("" to USED + "fun f(${listOfNotNull(a.declare("a"), b.declare("b")).joinToString()}) = ${a.use("a")} $op ${b.use("b")}")
        for (op in listOf("-", "+", "!", "++", "--")) for (a in operands) yield("" to USED + "fun f(${a.declare("a") ?: ""}) = $op${a.use("a")}")
        for (op in listOf("+=", "-=", "*=", "%=", "++", "--")) for (a in types) for (b in if ('=' in op) operands else listOf(Operand(null, ""))) yield("" to USED + "fun f(${listOfNotNull("o: $a", b.declare("b")).joinToString()}) { var x = o; x$op ${b.use("b")} }")
    }

    private fun conversions() = sequence {
        val uses = listOf(
            "fun f(#) { val x: % = * }", "fun g(x: %) {}\nfun f(#) { g(*) }", "fun f(#): % { return * }", "fun f(q: Boolean, o: %, #): % = if (q) o else *", "fun g(x: () -> %) {}\nfun f(#) { g { * } }", "fun f(#): List<%> = listOf(*)",
            "fun f(o: %, #) { var x = o; x = * }", "fun f(#) = * as %", "fun f(#) = * is %", "fun f(#): Boolean = when (*) { is % -> true; else -> false }", "fun g(vararg x: %) {}\nfun f(#) { g(*) }", "class G<T>(val x: T)\nfun f(#): G<%> = G(*)",
            "fun f(#) = listOf<%>(*)", "fun f(o: %, #) = o == *", "fun f(#): % = try { * } finally { }", "class G { var x: %? = null }\nfun f(g: G, #) { g.x = * }",
        )
        for (use in uses) for (a in types.map { Operand(it, null) } + literals.map { Operand(null, it) }) for (to in types)
            yield("" to USED + use.replace("%", to).replace("#", a.declare("a") ?: "").replace(", )", ")").replace("*", a.use("a")))
    }
}
