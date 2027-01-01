import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import java.net.URLClassLoader
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random
import org.jetbrains.kotlin.cli.common.ExitCode
import org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
import org.jetbrains.kotlin.direct.Decline
import org.jetbrains.kotlin.direct.DirectCompiler
import org.jetbrains.kotlin.direct.Options

/**
 * Looks for programs that the direct compiler wrongly accepts. It changes one
 * place in a program that both compilers accept and asks K2 about every
 * change that the direct compiler still accepts. The JVM verifies the classes
 * of a change that both accept, but nothing runs them.
 *
 * Arguments: a list of test files, the classpath, the mutants for each file,
 * a seed, the report and the number of threads. The same arguments give the
 * same mutants.
 */
fun main(args: Array<String>) {
    val tests = File(args[0]).readLines().filter { it.isNotBlank() && !it.startsWith('#') }
    val classpath = args[1].split(File.pathSeparator).map { Path.of(it) }
    val count = args[2].toInt()
    val seed = args[3].toLong()
    val next = AtomicInteger()
    val totals = ConcurrentHashMap<String, AtomicInteger>()
    fun count(what: String) { totals.computeIfAbsent(what) { AtomicInteger() }.incrementAndGet() }
    val library = URLClassLoader(classpath.map { it.toUri().toURL() }.toTypedArray(), ClassLoader.getPlatformClassLoader())
    val found = ConcurrentHashMap<String, String>()
    fun work() {
        val direct = DirectCompiler()
        val waiting = ArrayList<Accepted>()
        fun judge(all: List<Accepted>) = judge(classpath, all) { m, error ->
            if (error == null) {
                count("accepted by both")
                m.broken?.let { count("BROKEN CLASS"); found[m.id] = m.report(it) }
            } else if (error == ExitCode.INTERNAL_ERROR.toString()) count("K2 crashed")
            else if (k2(classpath, m.base) != null) count("base rejected by K2")
            else { count("WRONGLY ACCEPTED"); found[m.id] = m.report(error) }
        }
        while (true) {
            val i = next.getAndIncrement()
            if (i >= tests.size) { judge(waiting); return }
            val parts = split(File(tests[i])) ?: continue
            val random = Random(seed * 1_000_003 + tests[i].hashCode())
            if (ours(direct, classpath, parts) != null) { count("base declined"); continue }
            val seen = HashSet<String>()
            repeat(count) {
                val at = random.nextInt(parts.size)
                val (rule, text) = mutate(parts[at].second, random) ?: return@repeat
                if (!seen.add("$at$text")) return@repeat
                val mutant = parts.toMutableList().also { it[at] = parts[at].first to text }
                count("mutants")
                val classes = HashMap<String, ByteArray>()
                val declined = ours(direct, classpath, mutant, classes)
                if (declined != null) { count(if (declined.startsWith("CRASH")) "crash" else "declined"); if (declined.startsWith("CRASH")) found["$i.$it"] = report(tests[i], rule, declined, parts[at].second, text); return@repeat }
                waiting.add(Accepted("$i.$it", parts, mutant, broken(classes, library)) { error -> report(tests[i], rule, error, parts[at].second, text) })
                if (waiting.size == BATCH) { judge(waiting); waiting.clear() }
            }
        }
    }
    List(args[5].toInt()) { Thread(null, ::work, "mutation", 16L shl 20).also { it.start() } }.forEach { it.join() }
    File(args[4]).writeText(found.toSortedMap().values.sorted().joinToString("") { it + "\n" })
    println(totals.toSortedMap())
    Runtime.getRuntime().halt(0)
}

internal const val BATCH = 20

/** A changed program that the direct compiler accepts. */
internal class Accepted(val id: String, val base: List<Pair<String, String>>, val parts: List<Pair<String, String>>, val broken: String?, val report: (String) -> String) {
    /** The program in a package of its own, or null where that could change what it means. */
    fun packed(n: Int): Pair<String, String>? {
        val text = parts.singleOrNull()?.second?.takeIf { "@file" !in it } ?: return null
        val own = header.find(text) ?: return "p$n.kt" to "package p$n\n$text"
        return "p$n.kt" to text.replaceRange(own.range, "package p$n.${own.groupValues[1]}")
    }
}

private val header = Regex("^package +([\\w.]+)", RegexOption.MULTILINE)

/** Asks K2 about programs. Those that it finds nothing wrong with together are right, so it takes a group apart only for an error. */
internal fun judge(classpath: List<Path>, all: List<Accepted>, result: (Accepted, String?) -> Unit) {
    val (packed, alone) = all.withIndex().map { (n, m) -> m to m.packed(n) }.partition { it.second != null }
    for ((m, _) in alone) result(m, k2(classpath, m.parts))
    fun check(some: List<Pair<Accepted, Pair<String, String>?>>) {
        if (some.size < 2) { for ((m, _) in some) result(m, k2(classpath, m.parts)) }
        else if (k2(classpath, some.map { it.second!! }) == null) for ((m, _) in some) result(m, null)
        else { check(some.take(some.size / 2)); check(some.drop(some.size / 2)) }
    }
    check(packed)
}

private fun report(test: String, rule: String, error: String, before: String, after: String): String {
    val old = before.lines()
    val new = after.lines()
    val at = old.indices.firstOrNull { new.getOrNull(it) != old[it] } ?: old.size
    return listOf(error, rule, test, at + 1, old.getOrElse(at) { "" }.trim(), new.getOrElse(at) { "" }.trim()).joinToString("\t")
}

/** The files of a test, or null for one whose settings only the test framework knows. */
internal fun split(test: File): List<Pair<String, String>>? {
    val text = test.readText().replace(marks, "")
    if (directives.containsMatchIn(text)) return null
    val parts = ArrayList<Pair<String, StringBuilder>>()
    for (line in text.lines()) {
        val name = Regex("^// ?FILE: ?(.*)$").find(line)?.groupValues?.get(1)?.trim()
        if (name != null) parts.add(name to StringBuilder())
        else {
            if (parts.isEmpty()) parts.add(test.name to StringBuilder())
            parts.last().second.append(line).append('\n')
        }
    }
    val files = parts.map { it.first to it.second.toString() }.filter { (_, t) -> t.lines().any { it.isNotBlank() && !it.startsWith("//") } }
    return files.takeIf { list -> list.isNotEmpty() && list.all { it.first.endsWith(".kt") } }
}

internal val marks = Regex("<!>|<!\\w+(\\(.*?\\))?((,|;) ?\\w+(\\(.*?\\))?)*!>")
private val directives = Regex("^// ?!?(MODULE|LANGUAGE|API_VERSION|OPT_IN|FILE:.*\\.java|WITH_COROUTINES|WITH_REFLECT|KOTLIN_CONFIGURATION_FLAGS|JVM_TARGET|JDK_KIND|ALLOW_KOTLIN_PACKAGE|ALLOW_DANGEROUS|WITH_EXTRA|WITH_THIRD|CHECK_TYPE|EXPLICIT_API)|OPTIONAL_JVM_INLINE_ANNOTATION|^package kotlin\\b", RegexOption.MULTILINE)

internal fun <T> inFolder(parts: List<Pair<String, String>>, use: (Path, List<Path>) -> T): T {
    val folder = Files.createTempDirectory("mutant")
    try {
        return use(folder, parts.map { (name, text) -> folder.resolve("in").resolve(name).also { Files.createDirectories(it.parent); Files.writeString(it, text) } })
    } finally {
        folder.toFile().deleteRecursively()
    }
}

/** The compiler plugins that both compilers get. */
private val plugins = System.getenv("KOTLIN_PLUGINS")?.let { listOf("-Xplugin=$it") }.orEmpty()

internal fun ours(compiler: DirectCompiler, classpath: List<Path>, parts: List<Pair<String, String>>, classes: MutableMap<String, ByteArray> = HashMap()): String? = inFolder(parts) { _, sources ->
    try {
        for ((path, bytes) in compiler.compile(classpath, "main", sources, Options(plugins))) if (path.endsWith(".class")) classes[path.removeSuffix(".class").replace('/', '.')] = bytes
        null
    } catch (e: Decline) {
        e.message.orEmpty()
    } catch (e: Throwable) {
        "CRASH $e " + e.stackTrace.take(4).joinToString(" ") { "${it.fileName}:${it.lineNumber}" }
    }
}

/** What the JVM says against the classes. */
internal fun broken(classes: Map<String, ByteArray>, library: ClassLoader): String? {
    val loader = object : ClassLoader(library) {
        override fun findClass(name: String): Class<*> = classes[name]?.let { defineClass(name, it, 0, it.size) } ?: throw ClassNotFoundException(name)
    }
    for (name in classes.keys.sorted()) {
        try {
            // Asking for the methods verifies a class without running its initializer.
            loader.loadClass(name).declaredMethods
        } catch (e: NoClassDefFoundError) {
            continue
        } catch (e: SecurityException) {
            // The JVM keeps the packages of Java for itself.
            continue
        } catch (e: LinkageError) {
            return "BROKEN " + e.toString().lineSequence().map { it.trim() }.take(6).joinToString(" ").take(300)
        }
    }
    return null
}

/** The name of the first error that K2 has for the program. */
internal fun k2(classpath: List<Path>, parts: List<Pair<String, String>>): String? = inFolder(parts) { folder, sources ->
    val messages = ByteArrayOutputStream()
    val code = PrintStream(messages).use {
        K2JVMCompiler().exec(
            it, "-no-stdlib", "-no-reflect", "-jvm-target", "25", "-nowarn", "-Xrender-internal-diagnostic-names", "-module-name", "main", *plugins.toTypedArray(),
            "-classpath", classpath.joinToString(File.pathSeparator), "-d", folder.resolve("out").toString(), *sources.map { s -> s.toString() }.toTypedArray(),
        )
    }
    if (code == ExitCode.OK) null else if ("Couldn't transform method node" in messages.toString()) ExitCode.INTERNAL_ERROR.toString() else messages.toString().lineSequence().firstOrNull { "error: " in it }?.substringAfter("error: ")?.take(200) ?: code.toString()
}

// ---- changes ----

private val token = Regex("//[^\\n]*|/\\*.*?\\*/|\"\"\".*?\"\"\"|\"(\\\\.|[^\"\\\\\\n])*\"|'(\\\\.|[^'\\\\\\n])+'|[A-Za-z_][A-Za-z0-9_]*|`[^`]*`|[0-9][0-9A-Za-z_.]*|!!|\\?\\.|\\?:|===|!==|==|!=|<=|>=|->|::|\\s+|.", RegexOption.DOT_MATCHES_ALL)
private val modifiers = listOf("private", "protected", "internal", "public", "open", "final", "abstract", "override", "sealed", "inner", "data", "inline", "noinline", "crossinline", "reified", "operator", "infix", "suspend", "tailrec", "lateinit", "const", "vararg", "in", "out")
internal val words = setOf("fun", "val", "var", "class", "interface", "object", "return", "if", "else", "when", "while", "for", "do", "try", "catch", "finally", "is", "as", "in", "null", "true", "false", "this", "super", "package", "import", "typealias", "throw", "break", "continue", "by", "where", "constructor", "init", "get", "set", "companion", "enum", "annotation") + modifiers
private val swaps = mapOf(
    "val" to listOf("var"), "var" to listOf("val"), "?." to listOf("."), "!!" to listOf(""), "?" to listOf(""), "==" to listOf("===", "<"), "===" to listOf("=="), "is" to listOf("!is", "as"), "as" to listOf("as?", "is"),
    "class" to listOf("interface", "object"), "interface" to listOf("class"), "true" to listOf("null", "1"), "null" to listOf("1", "\"\""), "this" to listOf("null"), "break" to listOf("continue"), "&" to listOf("|"), "abstract" to listOf("open"),
    "Transient" to listOf("Required"), "Required" to listOf("Transient", "Contextual"), "Contextual" to listOf("Polymorphic"), "Polymorphic" to listOf("Contextual"),
)
private val types = listOf("Int", "String", "Any", "Any?", "Unit", "Nothing", "Long", "List<Int>", "() -> Unit")

/** One change to the program, with the name of the rule that made it. */
internal fun mutate(text: String, random: Random): Pair<String, String>? {
    val tokens = token.findAll(text).map { it.value }.toMutableList()
    fun code(i: Int) = tokens[i].let { it.isNotBlank() && !it.startsWith("//") && !it.startsWith("/*") }
    val real = tokens.indices.filter(::code)
    if (real.isEmpty()) return null
    fun previous(i: Int) = (i - 1 downTo 0).firstOrNull(::code)?.let { tokens[it] }
    fun following(i: Int) = (i + 1 until tokens.size).firstOrNull(::code)?.let { tokens[it] }
    fun name(i: Int) = tokens[i].let { (it[0].isLetter() || it[0] == '_') && it !in words }
    fun pick(where: (Int) -> Boolean): Int? = real.filter(where).let { if (it.isEmpty()) null else it[random.nextInt(it.size)] }
    fun change(i: Int?, to: (String) -> String): String? = i?.let { tokens[it] = to(tokens[it]); tokens.joinToString("") }
    val isType = { i: Int -> name(i) && tokens[i][0].isUpperCase() }
    val rule = random.nextInt(12)
    return when (rule) {
        0 -> change(pick { isType(it) && previous(it).let { p -> p == "<" || p == "," } && following(it).let { f -> f == ">" || f == "," } }) { listOf("*", "in $it", "out $it", "$it?").random(random) }?.let { "projection" to it }
        1 -> change(pick { tokens[it] in modifiers }) { "" }?.let { "drop modifier" to it }
        2 -> change(pick { tokens[it].let { t -> t == "fun" || t == "val" || t == "var" || t == "class" || t == "interface" || t == "constructor" } }) { modifiers.dropLast(2).random(random) + " " + it }?.let { "add modifier" to it }
        3, 4 -> change(pick { tokens[it] in swaps }) { swaps.getValue(it).random(random) }?.let { "swap" to it }
        5 -> change(pick { isType(it) && previous(it) == ":" }) { "$it?" }?.let { "nullable" to it }
        6 -> change(pick { isType(it) && previous(it) == ":" && following(it) != "<" }) { types.random(random) }?.let { "type" to it }
        7 -> {
            val lines = text.lines().toMutableList()
            val whole = lines.indices.filter { l -> lines[l].isNotBlank() && !lines[l].trimStart().startsWith("//") && lines[l].count { it == '{' } == lines[l].count { it == '}' } && lines[l].count { it == '(' } == lines[l].count { it == ')' } }
            if (whole.isEmpty()) return null
            val l = whole.random(random)
            when (random.nextInt(3)) {
                0 -> "drop line" to lines.also { it.removeAt(l) }.joinToString("\n")
                1 -> "repeat line" to lines.also { it.add(l, lines[l]) }.joinToString("\n")
                else -> whole.random(random).let { m -> "swap lines" to lines.also { val x = it[l]; it[l] = it[m]; it[m] = x }.joinToString("\n") }
            }
        }
        8, 9 -> {
            val names = real.filter(::name).map { tokens[it] }.distinct()
            if (names.size < 2) return null
            change(pick(::name)) { names.random(random) }?.let { "name" to it }
        }
        10 -> change(pick { tokens[it][0].let { c -> c.isDigit() || c == '"' } }) { listOf("null", "1", "\"\"", "1L", "{}", "Unit", "'c'").random(random) }?.let { "literal" to it }
        else -> change(pick { tokens[it].let { t -> t == "return" || t == "else" || t == "=" || t == "." || t == "->" || t == "," } }) { "" }?.let { "drop token" to it }
    }.takeIf { it?.second != text }
}
