import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import java.lang.reflect.InvocationTargetException
import java.net.URLClassLoader
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import org.jetbrains.kotlin.cli.common.ExitCode
import org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
import org.jetbrains.kotlin.direct.Decline
import org.jetbrains.kotlin.direct.DirectCompiler
import org.jetbrains.kotlin.direct.Options
import org.jetbrains.kotlin.metadata.jvm.deserialization.JvmProtoBufUtil
import org.jetbrains.org.objectweb.asm.ClassReader
import org.jetbrains.org.objectweb.asm.tree.ClassNode

private class Module(val name: String, val dependencies: List<String>) { val files = ArrayList<Path>() }

private class Program(val name: String, val folder: Path, val modules: List<Module>)

private const val OK = "OK"

private val libraries = System.getProperty("libraries").split(File.pathSeparator).map(Path::of)
private val target = System.getProperty("target")
/** The plugin that the programs are about, which also names the test, and any other. */
private val kind = System.getProperty("kind")
private val plugins = System.getProperty("plugins").split(File.pathSeparator).map { "-Xplugin=$it" }

/**
 * Compiles programs that use a plugin with K2 and with the direct compiler and compares what they do,
 * and with the Compose plugin also how their classes are marked.
 * A program of several modules is also put together from the output of both.
 *
 * Arguments: an output directory, a file that names the files, or the programs in them, that are valid and the direct compiler refuses, and the files.
 */
fun main(args: Array<String>) {
    val out = Path.of(args[0])
    val refused = File(args[1]).readLines().filter { it.isNotBlank() && !it.startsWith('#') }.toSet()
    val programs = args.drop(2).flatMap { read(File(it), out) }
    val pool = Executors.newFixedThreadPool(WORKERS) { Thread(null, it, "programs", 16L shl 20) }
    val results = pool.invokeAll(programs.map { Callable { check(it) } }).map { it.get() }
    pool.shutdown()
    val wrong = ArrayList<String>()
    for ((program, result) in programs.zip(results)) {
        val expected = program.name.substringBefore('.') in refused || program.name in refused
        when {
            result.startsWith("declined") -> if (!expected) wrong += "${program.name}: $result"
            result != "same" && !result.startsWith("invalid") -> wrong += "${program.name}: $result"
            expected -> wrong += "${program.name} is accepted now. Take it off the list."
        }
    }
    println(results.groupingBy { it.substringBefore(':') }.eachCount().toSortedMap())
    wrong.forEach { println("FAIL $it") }
    if (wrong.isEmpty()) println("PASS $kind")
    // Libraries may leave threads behind.
    Runtime.getRuntime().halt(if (wrong.isEmpty()) 0 else 1)
}

private val WORKERS = (Runtime.getRuntime().availableProcessors() / 2).coerceAtLeast(4)

/** The program in a [file], or each of several that start with a line `// CASE: name`. */
private fun read(file: File, out: Path): List<Program> {
    val lines = file.readLines()
    val starts = lines.indices.filter { lines[it].startsWith(CASE) }
    if (starts.isEmpty()) return listOf(read(file.nameWithoutExtension, lines, out))
    return starts.zip(starts.drop(1) + lines.size).map { (from, to) -> read(file.nameWithoutExtension + "." + lines[from].removePrefix(CASE), lines.subList(from + 1, to), out) }
}

private const val CASE = "// CASE: "

private fun read(program: String, lines: List<String>, out: Path): Program {
    val folder = out.resolve(program)
    val modules = ArrayList<Module>()
    var name = "main.kt"
    val text = StringBuilder()
    fun finish() {
        if (text.isNotBlank()) {
            if (modules.isEmpty()) modules += Module("main", emptyList())
            val path = folder.resolve("source").resolve(modules.last().name).resolve(name)
            Files.createDirectories(path.parent)
            modules.last().files.add(Files.writeString(path, text))
        }
        text.clear()
    }
    for (line in lines) {
        val module = Regex("// MODULE: (\\w+)(?:\\((\\w+)\\))?").matchEntire(line)
        val start = Regex("// FILE: (.+)").matchEntire(line)
        if (module != null) {
            finish()
            modules += Module(module.groupValues[1], listOf(module.groupValues[2]).filter { it.isNotEmpty() })
        } else if (start != null) {
            finish()
            name = start.groupValues[1]
        } else text.appendLine(line)
    }
    finish()
    return Program(program, folder, modules)
}

private fun check(program: Program): String {
    val stock = all(program, "k2", ::stock)
    val direct = all(program, "direct", ::direct)
    if (stock != null) return if (direct == null) "ACCEPTED WRONGLY: $stock" else if (direct.startsWith("CRASH")) direct else "invalid: $stock"
    if (direct != null) return direct
    val expected = run(program, "k2", "k2")
    if (!expected.startsWith(OK) && !expected.startsWith("THROWS")) return "BROKEN TEST: $expected"
    run(program, "direct", "direct").let { if (it != expected) return "DIFFERS: ${change(expected, it)}" }
    if (program.modules.size == 1) return "same"
    for ((user, library, compile) in listOf(Triple("direct-k2", "k2", ::direct), Triple("k2-direct", "direct", ::stock))) {
        compile(program, program.modules.last(), library, program.folder.resolve(user))?.let { return "MIXED $user: $it" }
        run(program, user, library).let { if (it != expected) return "MIXED $user: ${change(expected, it)}" }
    }
    return "same"
}

/** What is in one of two results only. */
private fun change(expected: String, found: String): String {
    val (was, now) = listOf(expected, found).map { it.split("; ") }
    return "${now - was.toSet()} instead of ${was - now.toSet()}"
}

/** Null, or what the compiler has against the first module that it refuses. */
private fun all(program: Program, side: String, compile: (Program, Module, String, Path) -> String?): String? =
    program.modules.firstNotNullOfOrNull { compile(program, it, side, program.folder.resolve(side).resolve(it.name)) }

private fun path(program: Program, module: Module, side: String): List<Path> = module.dependencies.map { program.folder.resolve(side).resolve(it) } + libraries

private fun stock(program: Program, module: Module, side: String, out: Path): String? {
    val messages = ByteArrayOutputStream()
    val code = PrintStream(messages).use {
        K2JVMCompiler().exec(
            it, "-no-stdlib", "-no-reflect", "-jvm-target", target, "-nowarn", "-module-name", module.name, *plugins.toTypedArray(),
            "-classpath", path(program, module, side).joinToString(File.pathSeparator), "-d", out.toString(), *module.files.map(Path::toString).toTypedArray(),
        )
    }
    return if (code == ExitCode.OK) null else messages.toString().lineSequence().firstOrNull { "error: " in it }?.substringAfter("error: ") ?: code.toString()
}

private val compilers = ThreadLocal.withInitial { DirectCompiler() }

private fun direct(program: Program, module: Module, side: String, out: Path): String? = try {
    Files.createDirectories(out)
    for ((name, bytes) in compilers.get().compile(path(program, module, side), module.name, module.files, Options(plugins + "-jvm-target=$target"))) {
        val file = out.resolve(name)
        Files.createDirectories(file.parent)
        Files.write(file, bytes)
    }
    null
} catch (e: Decline) {
    "declined: ${e.message}"
} catch (e: Exception) {
    "CRASH $e at ${e.stackTrace.firstOrNull()}"
}

/** Verifies all classes, calls `box` and then reads the marks. */
private fun run(program: Program, own: String, library: String): String {
    val last = program.modules.last()
    val classes = if (own == library) program.folder.resolve(own).resolve(last.name) else program.folder.resolve(own)
    val folders = listOf(classes) + last.dependencies.map { program.folder.resolve(library).resolve(it) }
    URLClassLoader((folders + libraries).map { it.toUri().toURL() }.toTypedArray(), ClassLoader.getPlatformClassLoader()).use { loader ->
        for (folder in folders) for (file in folder.toFile().walk().filter { it.name.endsWith(".class") }) {
            val name = file.relativeTo(folder.toFile()).path.removeSuffix(".class").replace(File.separatorChar, '.')
            // Asking for the methods verifies a class without running its initializer.
            try { loader.loadClass(name).declaredMethods } catch (e: LinkageError) { return "BROKEN $name: $e" }
        }
        val result = try {
            OK + " " + (loader.loadClass("MainKt").methods.find { it.name == "box" }?.invoke(null) ?: "without box")
        } catch (e: ClassNotFoundException) {
            "$OK without functions"
        } catch (e: InvocationTargetException) {
            "THROWS ${e.cause}"
        }
        return result + folders.flatMap { folder -> folder.toFile().walk().filter { it.name.endsWith(".class") }.mapNotNull { mark(it.readBytes(), loader) } }.sorted().joinToString("") { "; $it" }
    }
}

private const val INFERRED = "androidx/compose/runtime/internal/StabilityInferred"

/** What a class file, its metadata and the running class say about the stability of the class, null if that is nothing. */
private fun mark(bytes: ByteArray, loader: ClassLoader): String? {
    val node = ClassNode().also { ClassReader(bytes).accept(it, ClassReader.SKIP_CODE) }
    val field = node.fields.find { it.name == "\$stable" }
    val inferred = node.invisibleAnnotations.orEmpty().find { it.desc == "L$INFERRED;" }?.values
    val metadata = node.visibleAnnotations.orEmpty().find { it.desc == "Lkotlin/Metadata;" }?.values.orEmpty().chunked(2).associate { (name, value) -> name to value }
    val told = if (metadata["k"] != 1) null else {
        fun strings(name: String) = (metadata[name] as List<*>).map { it as String }.toTypedArray()
        val (names, proto) = JvmProtoBufUtil.readClassDataFrom(strings("d1"), strings("d2"))
        proto.annotationList.find { names.getQualifiedClassName(it.id) == INFERRED }?.argumentList?.map { names.getString(it.nameId) + "=" + it.value.intValue }
    }
    if (field == null && inferred == null && told == null) return null
    val value = if (field == null) null else try { Class.forName(node.name.replace('/', '.'), true, loader).getDeclaredField(field.name).also { it.isAccessible = true }.getInt(null) } catch (e: LinkageError) { e.javaClass.simpleName }
    return "${node.name} ${field?.access} $value $inferred $told"
}
