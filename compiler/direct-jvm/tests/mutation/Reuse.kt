import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random
import kotlin.system.exitProcess
import org.jetbrains.kotlin.direct.Ast
import org.jetbrains.kotlin.direct.COLON
import org.jetbrains.kotlin.direct.Compiled
import org.jetbrains.kotlin.direct.Decline
import org.jetbrains.kotlin.direct.DirectCompiler
import org.jetbrains.kotlin.direct.EQ
import org.jetbrains.kotlin.direct.FUNCTION
import org.jetbrains.kotlin.direct.IDENTIFIER
import org.jetbrains.kotlin.direct.IMPORT_LIST
import org.jetbrains.kotlin.direct.KW_INTERFACE
import org.jetbrains.kotlin.direct.Options
import org.jetbrains.kotlin.direct.PACKAGE_DIRECTIVE
import org.jetbrains.kotlin.direct.PRIMARY_CONSTRUCTOR
import org.jetbrains.kotlin.direct.PROPERTY
import org.jetbrains.kotlin.direct.TYPE_REFERENCE
import org.jetbrains.kotlin.direct.VALUE_PARAMETER_LIST

/** The options that all compilations have in common. */
internal val shared: List<String> = System.getProperty("options").orEmpty().split(' ').filter { it.isNotEmpty() }

/** The sources of a module and how to compile it. */
class Sources(val name: String, val classpath: List<Path>, val files: List<Path>, val options: List<String> = shared)

/**
 * Changes one place after another in modules and compiles each version twice:
 * with what came out of the version before, and from nothing. Both have to give
 * the same bytes or the same reason to decline.
 *
 * Arguments: the classpath, the changes for each module, a seed, the directory
 * of a module, a list of tests, one of cases, and the directory of a module
 * of which some files can be a library of the others. Tests with a package of their
 * own make modules of many files.
 */
fun main(args: Array<String>) {
    val classpath = args[0].split(File.pathSeparator).map { Path.of(it) }
    val core = File(args[3]).walk().filter { it.extension == "kt" }.sorted().map { it.toPath() }.toList()
    val compiler = DirectCompiler()
    val tests = File(args[4]).readLines().filter { it.isNotEmpty() && it[0] != '#' }.map(::File)
        .filter { test -> test.readText().let { text -> Regex("^package ", RegexOption.MULTILINE).containsMatchIn(text) && "// FILE:" !in text && "// MODULE:" !in text } }.map { it.toPath() }
    val some = tests.chunked(25).mapIndexedNotNull { i, files ->
        val own = files.filter { (attempt { compiler.compile(classpath, "main", listOf(it), Options(shared), null) } is Compiled) }
        Sources("tests $i", classpath, own.distinctBy { Files.readString(it).lines().first { line -> line.startsWith("package ") } })
    }
    val count = args[1].toInt()
    if (!cases(File(args[5]), classpath) || !friends(classpath)) exitProcess(1)
    val modules = listOf(Sources("core", classpath, core)) + some
    if (!reuse(modules, count, args[2].toLong(), 4)) exitProcess(1)
    if (!libraries(modules.take(1), count, args[2].toLong(), 1)) exitProcess(1)
    val layers = Sources("layers", classpath, File(args[6]).walk().filter { it.extension == "kt" }.sorted().map { it.toPath() }.toList())
    if (!halves(List(4) { layers }, count, args[2].toLong(), 4)) exitProcess(1)
}

/**
 * Compiles the cases in [list], each before and after a change of some files.
 * A file with a lot of code of its own makes the module large enough to keep most of it.
 * Files whose names start with `lib` are a library of it.
 */
private fun cases(list: File, classpath: List<Path>): Boolean {
    val compiler = DirectCompiler()
    val whole = ArrayList<String>()
    var different = 0
    var part = 0
    var kept = 0
    for (case in list.readText().split(Regex("^== ", RegexOption.MULTILINE)).drop(1)) {
        val folder = Files.createTempDirectory("reuse")
        try {
            val lines = case.lines().filter { it.isNotBlank() }
            val files = List(2) { LinkedHashMap<String, String>() }
            for (line in lines.drop(1)) {
                val (name, arrow, text) = "$line ".split(' ', limit = 3)
                if (arrow == "->") files[0][name] = text.trim()
                files[1][name] = text.trim()
            }
            files.forEach { it["rest.kt"] = List(60) { i -> "private fun unrelated$i(a$i: Int): Int { return a$i + $i }" }.joinToString("\n") }
            val library = Files.createDirectory(folder.resolve("library"))
            val path = classpath + listOf(library)
            fun sources(i: Int): List<Path> {
                for ((name, text) in files[i]) folder.resolve(name).let { Files.deleteIfExists(it); if (text.isNotEmpty()) Files.writeString(it, text.split("; ").joinToString("\n")) }
                val (own, others) = files[i].filterValues { it.isNotEmpty() }.keys.map { folder.resolve(it) }.partition { !it.fileName.toString().startsWith("lib") }
                if (others.isNotEmpty()) {
                    library.toFile().listFiles()!!.forEach { it.deleteRecursively() }
                    for ((name, bytes) in compiler.compile(classpath, "library", others, Options(shared))) library.resolve(name).let { Files.createDirectories(it.parent); Files.write(it, bytes) }
                    // The compiler does not trust the times of newer files.
                    Thread.sleep(30)
                }
                return own
            }
            val before = compiler.compile(path, "main", sources(0), Options(shared), null)
            val after = sources(1)
            val expected = attempt { DirectCompiler().compile(path, "main", after, Options(shared), null) }
            val made = attempt { compiler.compile(path, "main", after, Options(shared), before) }
            if (made === before) kept++
            if (lines[0].endsWith("(kept)") && made !== before) { different++; println("NOT KEPT ${lines[0]}") }
            difference(expected, made)?.let { different++; println("DIFFERENT ${lines[0]}: $it") }
            if (lines[0].endsWith("(part)") && !(made is Compiled && made !== before && made.files.any { it in before.files })) { different++; println("NOT IN PART ${lines[0]}") }
            if (made is Compiled && made.files.any { it in before.files }) part++ else whole.add(lines[0] + if (made is String) ": $made" else "")
        } catch (e: Decline) {
            println("DECLINED before the change: ${case.lines()[0]}: ${e.reason}")
            different++
        } finally {
            folder.toFile().deleteRecursively()
        }
    }
    println("cases: $part compiled in part or not at all, $kept of them not at all, $different wrong, as a whole:\n  " + whole.joinToString("\n  "))
    return different == 0
}

internal fun attempt(compile: () -> Compiled): Any = try { compile() } catch (e: Decline) { e.reason } catch (e: Exception) { "CRASH $e at ${e.stackTrace.firstOrNull()}" }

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
        val first = module.files.mapIndexed { i, file -> folder.resolve("$i").resolve(file.fileName.toString()).also { Files.createDirectories(it.parent); Files.copy(file, it) } }
        val texts = first.associateWithTo(LinkedHashMap()) { Files.readString(it) }
        var options = placed(module.options, module.files.map { it.toString() }.zip(first).toMap())
        fun compile(before: Compiled?) = attempt { compiler.compile(module.classpath, "main", texts.keys.toList(), Options(options), before) }
        val base = compile(null)
        if (base !is Compiled) { note("declined modules"); return }
        var before: Compiled = base

        /** Compiles the module with the files [changed], of which some can be new and one without a text goes, and compares. */
        fun step(rule: String, changed: Map<Path, String?>, keep: (Compiled?) -> Boolean) {
            fun put(all: Map<Path, String?>) = all.forEach { (path, text) -> if (text == null) { Files.delete(path); texts.remove(path) } else { Files.createDirectories(path.parent); Files.writeString(path, text); texts[path] = text } }
            val order = texts.toMap()
            val settings = options
            val old = changed.mapValues { texts[it.key] }
            for (path in changed.keys) if (path !in texts) options = options.map { option ->
                // A new file belongs where the one it comes from does.
                val homes = option.removePrefix(SOURCE_SETS).split(',')
                val home = homes.find { home -> changed.keys.any { it in texts && home.endsWith(":$it") } }
                if (!option.startsWith(SOURCE_SETS) || home == null || homes.any { it.endsWith(":$path") }) option else "$option,${home.substringBefore(':')}:$path"
            }
            put(changed)
            val expected = compile(null)
            val made = compile(before)
            val kept = if (made is Compiled) made.files.count { it in before.files } else 0
            val what = module.name + " " + changed.keys.map { path -> first.indexOf(path).let { if (it < 0) "new" else module.files[it].fileName } } + " $rule"
            if (made is String && made.startsWith("CRASH")) println("$what: $made")
            note(if (made is String) (if (made.startsWith("CRASH")) "crashed" else "declined") else if (kept == 0) "compiled as a whole" else "compiled in part")
            if (made is Compiled) note("$rule " + if (kept == 0) "whole" else "part")
            if (kept > 0) repeat(made.let { (it as Compiled).files.size } - kept) { note("files compiled for a part") }
            difference(expected, made)?.let {
                note("DIFFERENT")
                println("DIFFERENT $what: $it")
                for ((path, text) in changed) if (text != null && old[path] != null) println("  " + old[path]!!.lines().zip(text.lines()).find { (a, b) -> a != b })
            }
            if (keep(made as? Compiled)) before = made as Compiled else {
                put(old)
                // A file that comes back has its place.
                if (texts.keys.toList() != order.keys.toList()) { texts.clear(); texts.putAll(order) }
                options = settings
            }
        }
        repeat(count) {
            val kotlin = texts.keys.filter { it.toString().endsWith(".kt") }
            val file = kotlin[random.nextInt(kotlin.size)]
            val text = texts.getValue(file)
            when (random.nextInt(12)) {
                0, 1 -> {
                    // The code comes back to a module that has compiled without it, and with it all that it needs from other files.
                    step("empty bodies", mapOf(file to emptied(before.files.first { it.ast.file == file.toString() }.ast))) { it != null }
                    step("bodies back", mapOf(file to text)) { it != null }
                }
                2 -> mutate(text, random)?.let { (rule, changed) -> step(rule, mapOf(file to changed)) { it != null && random.nextBoolean() } }
                3, 4 -> add(text, random)?.let { (rule, changed) -> step(rule, mapOf(file to changed)) { it != null && random.nextBoolean() } }
                else -> {
                    val trees = before.files.associate { Path.of(it.ast.file) to it.ast }
                    declare(trees, file, random, it)?.let { (rule, changed) ->
                        var accepted = false
                        step(rule, changed) { made -> (made != null).also { accepted = it } }
                        // Going back is a change too.
                        val back = changed.keys.associateWith { if (it in trees) trees.getValue(it).text else null }
                        if (accepted && random.nextBoolean()) step("$rule back", back) { it != null }
                    }
                }
            }
        }
    } finally {
        folder.toFile().deleteRecursively()
    }
}

/** Changes what a file says about its declarations. */
internal fun declare(trees: Map<Path, Ast>, file: Path, random: Random, round: Int): Pair<String, Map<Path, String?>>? {
    val ast = trees.getValue(file)
    val text = ast.text
    val declarations = ast.outline.parts.filter { !it.isLocal && it.nodes[0] > 0 }
    val part = declarations.randomOrNull(random) ?: return null
    val node = part.nodes[0]
    fun cut(from: Int, to: Int, by: String) = mapOf<Path, String?>(file to text.replaceRange(from, to, by))
    fun result(): Int { var found = -1; ast.each(node) { if (ast.kind(it) == TYPE_REFERENCE && found < 0 && it > ast.child(node, if (ast.kind(node) == FUNCTION) VALUE_PARAMETER_LIST else IDENTIFIER)) found = it }; return found }
    return when (random.nextInt(12)) {
        0, 1, 2 -> {
            // Another declaration of some name that the module uses somewhere.
            val name = if (random.nextBoolean()) "added$round" else trees.values.random(random).outline.words.filter { it.all(Char::isLetterOrDigit) && it !in words }.sorted().randomOrNull(random) ?: return null
            val added = listOf(
                "fun $name(x: Int) = x", "private fun $name() {}", "fun $name(): String = \"\"", "val $name = 1", "private val $name: Int = 2", "class $name", "open fun $name() {}", "abstract fun $name()",
                "private class $name(val x: Int)", "object $name", "internal fun <T> T.$name(): T = this", "interface $name { fun $name() }", "companion object { fun $name() {} }", "inline fun $name(f: () -> Unit) = f()", "typealias $name = String",
            ).random(random)
            "add " + added.replace(name, "_") to cut(ast.end(node), ast.end(node), "\n$added\n")
        }
        3 -> "remove" to cut(ast.start(node), ast.end(node), "")
        4, 5 -> {
            if (!part.name.all(Char::isLetterOrDigit) || part.name.isEmpty()) return null
            val whole = Regex("\\b${part.name}\\b")
            "rename" to trees.filterValues { part.name in it.text }.mapValues { (_, tree) -> tree.text.replace(whole, part.name + "New") }
        }
        6 -> result().let { if (it < 0 || ast.child(node, EQ) < 0 && ast.kind(node) != PROPERTY) null else "drop type" to cut(ast.start(ast.child(node, COLON).let { c -> if (c < 0) it else c }), ast.end(it), "") }
        7 -> {
            val params = ast.child(node, VALUE_PARAMETER_LIST).let { if (it < 0) ast.child(ast.child(node, PRIMARY_CONSTRUCTOR), VALUE_PARAMETER_LIST) else it }
            if (params < 0) null else "add parameter" to cut(ast.end(params) - 1, ast.end(params) - 1, (if (ast.first(params) < 0 || text.substring(0, ast.end(params) - 1).trimEnd().endsWith(",")) "" else ", ") + "added: Int = 0")
        }
        8 -> {
            // A class below another one of the module.
            val above = trees.values.flatMap { tree -> tree.outline.parts.filter { it.isOpen && it.owner == null && tree.outline.frame() == ast.outline.frame() }.map { it to tree } }.randomOrNull(random) ?: return null
            val isInterface = above.second.has(above.first.nodes[0], KW_INTERFACE)
            "add subclass" to cut(text.length, text.length, "\nclass Below$round : ${above.first.name}${if (isInterface) "" else "()"}\n")
        }
        9 -> {
            // A file of its own for a declaration.
            val top = declarations.filter { it.owner == null && !it.isPrivate }.randomOrNull(random) ?: return null
            val n = top.nodes[0]
            val head = text.substring(0, ast.child(0, IMPORT_LIST).let { if (it < 0) ast.end(ast.child(0, PACKAGE_DIRECTIVE).coerceAtLeast(0)) else ast.end(it) })
            if ("@file" in head) return null
            "move to a new file" to cut(ast.start(n), ast.end(n), "") + (file.resolveSibling("New$round.kt") to head + "\n\n" + text.substring(ast.start(n), ast.end(n)) + "\n")
        }
        10 -> if (trees.size > 2) "remove file" to mapOf(file to null) else null
        else -> "comment" to cut(ast.start(node), ast.start(node), "/** Says more about it. */\n")
    }
}

/** The options with the [copies] of the sources where they say which source set a file belongs to. */
fun placed(options: List<String>, copies: Map<String, Path>): List<String> = options.map { option ->
    if (!option.startsWith(SOURCE_SETS)) option
    else SOURCE_SETS + option.removePrefix(SOURCE_SETS).split(',').joinToString(",") { it.substringBefore(':') + ":" + (copies[it.substringAfter(':')] ?: it.substringAfter(':')) }
}

internal const val SOURCE_SETS = "-Xfragment-sources="
private val statements = listOf("println(1)", "val added = 2", "fun added() = 3", "val added = { 4 }", "listOf(1).forEach { println(it) }", "class Added", "val added = object : Any() {}", "")

/** The file without what its functions and accessors do. */
internal fun emptied(ast: Ast): String {
    val result = StringBuilder(ast.text)
    for (n in ast.outline.bodies.sortedDescending()) result.replace(ast.start(n), ast.end(n), if (ast.text[ast.start(n)] == '{') "{ throw Error() }" else "throw Error()")
    return result.toString()
}

/** Adds a statement or a blank line where a body can start, or an import. */
internal fun add(text: String, random: Random): Pair<String, String>? {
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

internal fun difference(expected: Any, actual: Any): String? {
    if (expected !is Compiled || actual !is Compiled) return if (expected is String && expected == actual) null else "${expected as? String ?: "accepted"} and ${actual as? String ?: "accepted"}"
    if (expected.classes.keys != actual.classes.keys) return "classes ${(expected.classes.keys - actual.classes.keys).take(3)} and ${(actual.classes.keys - expected.classes.keys).take(3)}"
    return expected.classes.keys.firstOrNull { !expected.classes.getValue(it).contentEquals(actual.classes.getValue(it)) }?.let { name ->
        System.getenv("DUMP")?.let { to -> for ((i, c) in listOf(expected, actual).withIndex()) File(to, "$i/" + name.replace('/', '.')).also { it.parentFile.mkdirs() }.writeBytes(c.classes.getValue(name)) }
        "other bytes in $name"
    }
}
