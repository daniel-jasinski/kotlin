import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random
import kotlin.system.exitProcess
import org.jetbrains.kotlin.direct.Ast
import org.jetbrains.kotlin.direct.Compiled
import org.jetbrains.kotlin.direct.Decline
import org.jetbrains.kotlin.direct.DirectCompiler
import org.jetbrains.kotlin.direct.IMPORT_LIST
import org.jetbrains.kotlin.direct.Options
import org.jetbrains.kotlin.direct.Outline

/** The sources of a module and how to compile it. */
class Sources(val name: String, val classpath: List<Path>, val files: List<Path>, val options: List<String> = emptyList())

/**
 * Changes one place after another in modules and compiles each version twice:
 * with what came out of the version before, and from nothing. Both have to give
 * the same bytes or the same reason to decline.
 *
 * Arguments: the classpath, the changes for each module, a seed, the directory
 * of a module and a list of tests. Those with a package of their own make
 * modules of many files.
 */
fun main(args: Array<String>) {
    val classpath = args[0].split(File.pathSeparator).map { Path.of(it) }
    val core = File(args[3]).walk().filter { it.extension == "kt" }.sorted().map { it.toPath() }.toList()
    val compiler = DirectCompiler()
    val tests = File(args[4]).readLines().filter { it.isNotEmpty() && it[0] != '#' }.map(::File)
        .filter { test -> test.readText().let { text -> Regex("^package ", RegexOption.MULTILINE).containsMatchIn(text) && "// FILE:" !in text && "// MODULE:" !in text } }.map { it.toPath() }
    val some = tests.chunked(25).mapIndexedNotNull { i, files ->
        val own = files.filter { (attempt { compiler.compile(classpath, "main", listOf(it), Options(), null) } is Compiled) }
        Sources("tests $i", classpath, own.distinctBy { Files.readString(it).lines().first { line -> line.startsWith("package ") } })
    }
    val count = args[1].toInt()
    if (!reuse(listOf(Sources("core", classpath, core)) + some, count, args[2].toLong(), 4)) exitProcess(1)
}

private fun attempt(compile: () -> Compiled): Any = try { compile() } catch (e: Decline) { e.reason } catch (e: Exception) { "CRASH $e at ${e.stackTrace.firstOrNull()}" }

/** Whether it makes no difference for any of the [modules]. */
fun reuse(modules: List<Sources>, count: Int, seed: Long, threads: Int): Boolean {
    // All modules share one compiler, as in a build.
    val compiler = DirectCompiler()
    val queue = ConcurrentLinkedQueue(modules)
    val totals = ConcurrentHashMap<String, AtomicInteger>()
    fun count(what: String) { totals.computeIfAbsent(what) { AtomicInteger() }.incrementAndGet() }
    fun work() {
        while (true) {
            val module = queue.poll() ?: break
            try { check(module, compiler, count, Random(seed * 1_000_003 + module.name.hashCode()), ::count) } catch (e: Throwable) { println("FAILED ${module.name}: ${e.stackTraceToString()}"); count("DIFFERENT") }
        }
    }
    List(threads) { Thread(null, ::work, "reuse", 16L shl 20).also { it.start() } }.forEach { it.join() }
    println("${modules.size} modules: " + totals.toSortedMap())
    return !totals.containsKey("DIFFERENT")
}

private fun check(module: Sources, compiler: DirectCompiler, count: Int, random: Random, note: (String) -> Unit) {
    val folder = Files.createTempDirectory("reuse")
    try {
        val files = module.files.mapIndexed { i, file -> folder.resolve("$i").resolve(file.fileName.toString()).also { Files.createDirectories(it.parent); Files.copy(file, it) } }
        val kotlin = files.filter { it.toString().endsWith(".kt") }
        val options = placed(module.options, module.files.map { it.toString() }.zip(files).toMap())
        fun compile(before: Compiled?) = attempt { compiler.compile(module.classpath, "main", files, Options(options), before) }
        val base = compile(null)
        if (base !is Compiled) { note("declined modules"); return }
        var before: Compiled = base
        /** Compiles the module with [changed] in [file] and compares. The result is null if it is declined. */
        fun step(file: Path, rule: String, changed: String): Compiled? {
            val text = Files.readString(file)
            Files.writeString(file, changed)
            val expected = compile(null)
            val made = compile(before)
            val kept = if (made is Compiled) made.files.count { it in before.files } else 0
            val source = module.files[files.indexOf(file)]
            if (made is String && made.startsWith("CRASH")) println("${module.name} $source: $made")
            note(if (made is String) (if (made.startsWith("CRASH")) "crashed" else "declined") else if (kept == 0) "compiled as a whole" else "compiled in part")
            if (kept > 0) repeat(kotlin.size - kept) { note("files compiled for a part") }
            difference(expected, made)?.let {
                note("DIFFERENT")
                println("DIFFERENT ${module.name} $source, $rule: $it\n  " + text.lines().zip(changed.lines()).find { (a, b) -> a != b })
            }
            return made as? Compiled
        }
        repeat(count) {
            val file = kotlin[random.nextInt(kotlin.size)]
            val text = Files.readString(file)
            if (random.nextInt(4) == 0) {
                // The code comes back to a module that has compiled without it, and with it all that it needs from other files.
                before = step(file, "empty bodies", emptied(before.files[kotlin.indexOf(file)].ast)) ?: before
                before = step(file, "bodies back", text) ?: error("the module is declined now")
                return@repeat
            }
            val (rule, changed) = (if (random.nextInt(3) == 0) mutate(text, random) else add(text, random)) ?: return@repeat
            val made = step(file, rule, changed)
            // The next change comes on top of this one, or takes its place.
            if (made != null && random.nextBoolean()) before = made else Files.writeString(file, text)
        }
    } finally {
        folder.toFile().deleteRecursively()
    }
}

/** The options with the [copies] of the sources where they say which source set a file belongs to. */
fun placed(options: List<String>, copies: Map<String, Path>): List<String> = options.map { option ->
    if (!option.startsWith(SOURCE_SETS)) option
    else SOURCE_SETS + option.removePrefix(SOURCE_SETS).split(',').joinToString(",") { it.substringBefore(':') + ":" + (copies[it.substringAfter(':')] ?: it.substringAfter(':')) }
}

private const val SOURCE_SETS = "-Xfragment-sources="
private val statements = listOf("println(1)", "val added = 2", "fun added() = 3", "val added = { 4 }", "listOf(1).forEach { println(it) }", "class Added", "val added = object : Any() {}", "")

/** The file without what its functions and accessors do. */
private fun emptied(ast: Ast): String {
    val result = StringBuilder(ast.text)
    for (n in Outline.hidden(ast).asReversed()) if (ast.kind(n) != IMPORT_LIST) result.replace(ast.start(n), ast.end(n), if (ast.text[ast.start(n)] == '{') "{ throw Error() }" else "throw Error()")
    return result.toString()
}

/** Adds a statement or a blank line where a body can start, or an import. */
private fun add(text: String, random: Random): Pair<String, String>? {
    val lines = text.lines().toMutableList()
    if (random.nextInt(12) == 0) {
        val at = lines.indexOfFirst { it.startsWith("import ") }
        if (at < 0) return null
        lines.add(at, listOf("import kotlin.math.abs", "import java.util.Deque", "import kotlin.math.*", "import kotlin.collections.plus", lines[at]).random(random))
        return "import" to lines.joinToString("\n")
    }
    val places = lines.indices.filter { lines[it].endsWith("{") && ("fun " in lines[it] || "if (" in lines[it] || "for (" in lines[it] || "get()" in lines[it]) }
    if (places.isEmpty()) return null
    val statement = statements.random(random)
    lines.add(places.random(random) + 1, statement)
    return "statement $statement" to lines.joinToString("\n")
}

private fun difference(expected: Any, actual: Any): String? {
    if (expected !is Compiled || actual !is Compiled) return if (expected is String && expected == actual) null else "${expected as? String ?: "accepted"} and ${actual as? String ?: "accepted"}"
    if (expected.classes.keys != actual.classes.keys) return "classes ${(expected.classes.keys - actual.classes.keys).take(3)} and ${(actual.classes.keys - expected.classes.keys).take(3)}"
    return expected.classes.keys.firstOrNull { !expected.classes.getValue(it).contentEquals(actual.classes.getValue(it)) }?.let { name ->
        System.getenv("DUMP")?.let { to -> for ((i, c) in listOf(expected, actual).withIndex()) File(to, "$i/" + name.replace('/', '.')).also { it.parentFile.mkdirs() }.writeBytes(c.classes.getValue(name)) }
        "other bytes in $name"
    }
}
