import java.io.File
import java.nio.file.Path
import java.util.TreeMap
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import org.jetbrains.kotlin.cli.common.ExitCode
import org.jetbrains.kotlin.direct.DirectCompiler

/**
 * Asks for each error in a diagnostics test whether the direct compiler
 * refuses it. A test marks the places of its errors. For each of them the
 * statements and declarations with other errors are left out, and K2 judges
 * what the direct compiler accepts of the rest. What it refuses
 * without an error is left out too.
 *
 * An error is proved when the test without any error is accepted and the one
 * with it is not. The report names the kinds of errors that no test proves.
 *
 * Arguments: a list of test files, the classpath, the lists of the kinds of
 * errors in the sources of K2, separated like a classpath, the report and the
 * number of threads. The programs of the report go to a directory beside it.
 */
object Isolation {
    private class Mark(val start: Int, val end: Int, val names: List<String>)

    private class Unit(val start: Int, val end: Int)

    @JvmStatic
    fun main(args: Array<String>) {
        val tests = File(args[0]).readLines().filter { it.isNotBlank() && !it.startsWith('#') }
        val classpath = args[1].split(File.pathSeparator).map { Path.of(it) }
        val kinds = args[2].split(File.pathSeparator).flatMap { f -> Regex("val (\\w+) by (error|deprecationError)\\b").findAll(File(f).readText()).map { it.groupValues[1] } }.toSet() + "SYNTAX"
        val next = AtomicInteger()
        val totals = ConcurrentHashMap<String, AtomicInteger>()
        fun count(what: String) { totals.computeIfAbsent(what) { AtomicInteger() }.incrementAndGet() }
        val proved = ConcurrentHashMap<String, AtomicInteger>()
        val seen = ConcurrentHashMap<String, AtomicInteger>()
        val found = ConcurrentHashMap.newKeySet<String>()
        val programs = ConcurrentHashMap<String, String>()
        fun keep(test: File, n: Int, program: List<Pair<String, String>>) {
            programs["${test.nameWithoutExtension}.$n"] = program.joinToString("") { (name, t) -> "// FILE: $name\n" + t.lines().filter { it.isNotBlank() }.joinToString("") { it + "\n" } }
        }
        fun work() {
            val direct = DirectCompiler(1)
            while (true) {
                val i = next.getAndIncrement()
                if (i >= tests.size) return
                val test = File(tests[i])
                val text = File(tests[i].removeSuffix(".kt") + ".fir.kt").let { if (it.exists()) it else test }.readText()
                val files = parts(text) ?: continue
                val marked = files.map { (name, t) -> marks(t).let { (plain, marks) -> Triple(name, plain, marks.map { m -> Mark(m.start, m.end, m.names.filter { it in kinds }) }.filter { it.names.isNotEmpty() }) } }
                val errors = marked.flatMapIndexed { at, (_, _, marks) -> marks.map { at to it } }
                if (errors.isEmpty()) continue
                val units = marked.map { units(it.second) }
                val refused = Array(marked.size) { HashSet<Unit>() }
                /** The program with no error but [kept]. */
                fun only(kept: Pair<Int, Mark>?): List<Pair<String, String>> = marked.mapIndexed { at, (name, plain, marks) ->
                    val gone = marks.filter { it !== kept?.second }.mapNotNull { m ->
                        units[at].filter { u -> u.start <= m.start && m.end <= u.end && (kept == null || kept.first != at || kept.second.start < u.start || kept.second.end > u.end) }.minByOrNull { it.end - it.start }
                    }
                    val left = StringBuilder(plain)
                    for (u in gone + refused[at]) for (c in u.start until u.end) if (left[c] != '\n') left[c] = ' '
                    name to left.toString()
                }
                var clean = ours(direct, classpath, only(null)) == null
                if (clean) count("accepted without errors")
                else {
                    fun Unit.holds(u: Unit) = this !== u && start <= u.start && u.end <= end
                    val top = units.mapIndexed { at, all -> all.filter { u -> all.none { it.holds(u) } && !Regex("(package|import)\\b").matchesAt(marked[at].second, u.start) } }
                    fun accepts() = ours(direct, classpath, only(null)) == null
                    /** Takes the unit back, if need be without some of the units in it. */
                    fun take(at: Int, u: Unit, depth: Int) {
                        if (!refused[at].remove(u) || accepts()) return
                        val inside = if (depth == 0) emptyList() else units[at].filter { u.holds(it) }.let { all -> all.filter { v -> all.none { it.holds(v) } } }
                        refused[at].addAll(inside)
                        if (inside.isNotEmpty() && accepts()) for (v in inside) take(at, v, depth - 1)
                        else { refused[at].removeAll(inside.toSet()); refused[at].add(u) }
                    }
                    for ((at, all) in top.withIndex()) refused[at].addAll(all)
                    // A second round takes what needs something further down.
                    if (accepts()) {
                        for ((at, all) in top.withIndex()) for (u in all) take(at, u, 0)
                        for ((at, all) in top.withIndex()) for (u in all) take(at, u, 3)
                        clean = true
                    }
                    if (clean && refused.indices.any { refused[it].size < top[it].size }) count("accepted in part")
                }
                count("tests")
                for ((n, e) in errors.withIndex()) {
                    if (refused[e.first].any { it.start <= e.second.start && e.second.end <= it.end }) { count("errors in refused declarations"); continue }
                    val program = only(e)
                    count("errors")
                    for (k in e.second.names) seen.computeIfAbsent(k) { AtomicInteger() }.incrementAndGet()
                    val reason = ours(direct, classpath, program)
                    if (reason != null) {
                        if (reason.startsWith("CRASH")) { count("crash"); found.add("CRASH\t${e.second.names}\t${tests[i]}\t$n\t$reason"); keep(test, n, program) }
                        if (clean) { count("proved"); for (k in e.second.names) proved.computeIfAbsent(k) { AtomicInteger() }.incrementAndGet() }
                        continue
                    }
                    val error = k2(classpath, program)
                    if (error == null) { count("accepted by both"); continue }
                    if (error == ExitCode.INTERNAL_ERROR.toString()) { count("K2 crashed"); continue }
                    count("WRONGLY ACCEPTED")
                    val line = marked[e.first].second.substring(0, e.second.start).count { it == '\n' }
                    found.add(listOf(error, e.second.names, tests[i], n, line + 1, marked[e.first].second.lines()[line].trim()).joinToString("\t"))
                    keep(test, n, program)
                }
            }
        }
        List(args[4].toInt()) { Thread(null, ::work, "isolation", 16L shl 20).also { it.start() } }.forEach { it.join() }
        val open = kinds.filter { !proved.containsKey(it) }.sorted().map { "UNPROVED\t$it\t${seen[it] ?: 0}" }
        File(args[3]).writeText((found.sorted() + open).joinToString("") { it + "\n" })
        val folder = File(args[3] + ".programs").also { it.deleteRecursively(); it.mkdirs() }
        for ((name, program) in programs) File(folder, "$name.txt").writeText(program)
        println(TreeMap(totals))
        println("${kinds.size} kinds of errors, ${proved.keys.size} proved, ${kinds.count { seen.containsKey(it) && !proved.containsKey(it) }} only seen")
        Runtime.getRuntime().halt(0)
    }

    /** The files of a test with their marks, or null for one that needs settings. */
    private fun parts(text: String): List<Pair<String, String>>? {
        if (settings.containsMatchIn(text)) return null
        val parts = ArrayList<Pair<String, StringBuilder>>()
        for (line in text.lines()) {
            val name = Regex("^// ?FILE: ?(.*)$").find(line)?.groupValues?.get(1)?.trim()
            if (name != null) parts.add(name to StringBuilder())
            else {
                if (parts.isEmpty()) parts.add("a.kt" to StringBuilder())
                parts.last().second.append(line).append('\n')
            }
        }
        return parts.map { it.first to it.second.toString() }.filter { (n, t) -> (n.endsWith(".kt") || n.endsWith(".java")) && t.lines().any { it.isNotBlank() && !it.startsWith("//") } }
    }

    private val settings = Regex("^// ?!?(MODULE|LANGUAGE|API_VERSION|OPT_IN|WITH_COROUTINES|WITH_REFLECT|KOTLIN_CONFIGURATION_FLAGS|JVM_TARGET|JDK_KIND|ALLOW_KOTLIN_PACKAGE|ALLOW_DANGEROUS|WITH_EXTRA|WITH_THIRD|CHECK_TYPE|EXPLICIT_API)|^package kotlin\\b", RegexOption.MULTILINE)
    private val mark = Regex("<!>|<!(\\w+(\\(.*?\\))?((,|;) ?\\w+(\\(.*?\\))?)*)!>", RegexOption.DOT_MATCHES_ALL)

    /** The text without marks, and what they said. */
    private fun marks(text: String): Pair<String, List<Mark>> {
        val plain = StringBuilder()
        val open = ArrayList<Pair<Int, List<String>>>()
        val all = ArrayList<Mark>()
        var at = 0
        for (m in mark.findAll(text)) {
            plain.append(text, at, m.range.first)
            at = m.range.last + 1
            if (m.value != "<!>") open.add(plain.length to m.groupValues[1].replace(Regex("\\(.*?\\)|\".*?\""), "").split(',', ';').map { it.trim() })
            else open.removeLastOrNull()?.let { (start, names) -> all.add(Mark(start, plain.length, names)) }
        }
        plain.append(text, at, text.length)
        return plain.toString() to all
    }

    private val token = Regex("//[^\\n]*|/\\*.*?\\*/|\"\"\".*?\"\"\"|\"(\\\\.|[^\"\\\\\\n])*\"|'(\\\\.|[^'\\\\\\n])+'|`[^`\\n]*`|\\w+|[?!]?\\.|\\?:|->|&&|\\|\\||[-+*/%=!<>]=?|\\n|[^\\S\\n]+|.", RegexOption.DOT_MATCHES_ALL)
    private val continues = setOf(".", "?.", "?:", "&&", "||", "{", "else", "catch", "finally", "get", "set", "=", ":", "where", ")", "]", "->", "as", "is", "in", "by")
    private val waits = setOf("=", "->", ",", "(", "[", "+", "-", "*", "/", "&&", "||", "?:", ".", "?.", ":", "else", "return", "in", "is", "as", "by", "==", "!=", "+=", "-=", "where")

    /** The statements and declarations at every depth, found by lines and brackets. */
    private fun units(text: String): List<Unit> {
        class Open(val bracket: Char, var start: Int, var end: Int)
        val units = ArrayList<Unit>()
        val stack = arrayListOf(Open('{', -1, -1))
        var last = ""
        var broken = false
        // What stands between round brackets is no statement.
        fun close(level: Open) { if (level.start >= 0 && level.bracket == '{') units.add(Unit(level.start, level.end)); level.start = -1 }
        for (m in token.findAll(text)) {
            val t = m.value
            if (t.startsWith("//") || t.startsWith("/*") || t.isBlank() && t != "\n") continue
            val level = stack.last()
            if (t == "\n") { broken = true; continue }
            if (level.bracket == '{' && t != "}" && (t == ";" || broken && t !in continues && last !in waits)) close(level)
            broken = false
            if (t == ";") { last = t; continue }
            if (t == "}" || t == ")" || t == "]") {
                if (stack.size > 1) { close(level); stack.removeLast(); stack.last().end = m.range.last + 1 }
            } else {
                if (level.start < 0) level.start = m.range.first
                level.end = m.range.last + 1
                if (t == "{" || t == "(" || t == "[") stack.add(Open(t[0], -1, -1))
                // The parameters of a lambda are no statement.
                else if (t == "->" && level.bracket == '{') level.start = -1
            }
            last = t
        }
        stack.forEach(::close)
        return units.filter { it.start < it.end }
    }
}
