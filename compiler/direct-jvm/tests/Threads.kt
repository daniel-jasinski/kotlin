import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import kotlin.random.Random
import kotlin.system.exitProcess
import org.jetbrains.kotlin.direct.Decline
import org.jetbrains.kotlin.direct.DirectCompiler

/**
 * Compiles modules of many files on one thread and on several, which has to
 * give the same bytes or the same reason to decline.
 *
 * The arguments are the classpath, the directory of a module, a list of tests
 * and a directory for copies of those tests, each in a package of its own. All
 * that are accepted make one module, and some make small ones.
 */
fun main(args: Array<String>) {
    val classpath = args[0].split(File.pathSeparator).map { Path.of(it) }
    val core = File(args[1]).walk().filter { it.extension == "kt" }.sorted().map { it.toPath() }.toList()
    val tests = packaged(File(args[2]).readLines().filter { it.isNotEmpty() && it[0] != '#' }.map(::File), File(args[3]))
    val single = DirectCompiler(1)
    val accepted = tests.filter { compile(single, classpath, listOf(it)) is Map<*, *> }
    println("${tests.size} tests, ${accepted.size} of them accepted in a package of their own")
    val modules = LinkedHashMap<String, List<Path>>()
    modules["core"] = core
    modules["all tests"] = joint(single, classpath, accepted)
    for ((i, some) in accepted.shuffled(Random(1)).chunked(40).withIndex()) if (i % 4 == 0) modules["tests $i"] = some
    for ((i, some) in tests.shuffled(Random(2)).chunked(10).withIndex()) if (i % 16 == 0) modules["mixed tests $i"] = some
    var wrong = 0
    var declined = 0
    val few = DirectCompiler(3)
    val many = DirectCompiler(16)
    for ((name, files) in modules) {
        val expected = compile(single, classpath, files)
        if (expected is String) { declined++; if (name[0] == 't') println("$name declined: $expected") }
        val fresh = if (name[0] != 't') listOf(DirectCompiler(8), DirectCompiler(8)) else emptyList()
        for (compiler in listOf(few, many, many, many) + fresh) {
            val difference = difference(expected, compile(compiler, classpath, files)) ?: continue
            println("DIFFERS $name: $difference")
            wrong++
        }
    }
    println("${modules["all tests"]!!.size} tests in one module")
    println("${modules.size} modules, $declined of them declined, $wrong differences")
    if (wrong > 0) exitProcess(1)
}

private fun compile(compiler: DirectCompiler, classpath: List<Path>, files: List<Path>): Any =
    try { compiler.compile(classpath, "main", files) } catch (e: Decline) { e.reason }

/** Copies of the tests of one file that name no package. */
private fun packaged(tests: List<File>, to: File): List<Path> {
    to.mkdirs()
    return tests.mapIndexedNotNull { i, test ->
        val text = test.readText()
        if ("// FILE:" in text || "// MODULE:" in text || Regex("^package ", RegexOption.MULTILINE).containsMatchIn(text)) return@mapIndexedNotNull null
        val start = Regex("^(@file:.*\n|//.*\n|\\s*\n)*").find(text)!!.range.last + 1
        val file = File(to, "t$i.kt")
        file.writeText(text.substring(0, start) + "package t$i\n" + text.substring(start))
        file.toPath()
    }
}

/** What of [files] makes a module that is not declined. */
private fun joint(compiler: DirectCompiler, classpath: List<Path>, files: List<Path>): List<Path> {
    val reason = compile(compiler, classpath, files) as? String ?: return files
    println("${files.size} tests in one module are declined: $reason")
    if (files.size == 1) return emptyList()
    val half = files.size / 2
    val first = joint(compiler, classpath, files.take(half))
    val second = joint(compiler, classpath, files.drop(half))
    return (first + second).takeIf { compile(compiler, classpath, it) !is String } ?: if (first.size >= second.size) first else second
}

private fun difference(expected: Any, actual: Any): String? {
    if (expected !is Map<*, *> || actual !is Map<*, *>) return if (expected == actual) null else "${expected as? String ?: "accepted"} and ${actual as? String ?: "accepted"}"
    if (expected.keys.toList() != actual.keys.toList()) return "classes ${(expected.keys - actual.keys).take(3)} and ${(actual.keys - expected.keys).take(3)}"
    return expected.keys.firstOrNull { !(expected[it] as ByteArray).contentEquals(actual[it] as ByteArray) }?.toString()
}
