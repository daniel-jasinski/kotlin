package org.jetbrains.kotlin.direct.gradle

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.File
import java.io.IOException
import java.net.URLClassLoader
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.system.exitProcess
import org.jetbrains.kotlin.direct.Compiled
import org.jetbrains.kotlin.direct.Decline
import org.jetbrains.kotlin.direct.DirectCompiler
import org.jetbrains.kotlin.direct.Options

/** Longer than a pause between two builds of somebody at work. */
private const val IDLE_MINUTES = 30L

/** Few builds have more than one version of the standard library or of the JDK. */
private const val COMPILERS = 3

/** How many characters the sources can have that the process remembers the compilation of, each of which takes about 13 bytes. */
private const val REMEMBERED = 30_000_000L

/** Longer than most pauses within a build. */
private const val PAUSE_SECONDS = 10L

/**
 * Compiles modules for [CompilerProcess]. With arguments it also creates the
 * archive for later processes: the first is the directory for it, and the
 * others are those that such a process starts with.
 */
fun main(args: Array<String>) {
    val input = DataInputStream(System.`in`.buffered())
    val out = DataOutputStream(System.out.buffered())
    // Nothing may get between the answers.
    System.setOut(System.err)
    val classpath = System.getProperty("java.class.path").split(File.pathSeparator)
    val archive = lazy {
        try {
            Archive(File(args[0]), classpath).create(args.drop(1))
        } catch (_: IOException) {
            // Processes only start faster with it.
        }
    }
    val compilers = Compilers(classpath)
    val rest = Rest { if (args.isNotEmpty()) archive.value }
    while (true) {
        val (id, request) = try { input.readInt() to Request.read(input) } catch (_: EOFException) {
            // The build is over, and with it the last chance. This waits if it has begun.
            if (args.isNotEmpty()) archive.value
            exitProcess(0)
        }
        rest.end()
        thread(name = request.module) {
            val (outcome, text) = try {
                compilers.of(request).compile(request)
            } catch (e: Exception) {
                Outcome.FAILED to e.stackTraceToString()
            }
            synchronized(out) {
                out.writeInt(id)
                out.writeByte(outcome.ordinal)
                out.writeText(text)
                out.flush()
            }
            rest.begin()
        }
    }
}

/** What the process does while it has nothing to compile: [work] when that takes a while, and in the end nothing more. */
private class Rest(private val work: () -> Unit) {
    private var busy = 1
    private var plans = emptyList<CompletableFuture<Void>>()

    init { begin() }

    @Synchronized
    fun begin() {
        if (--busy == 0) plans = listOf(after(PAUSE_SECONDS, work), after(TimeUnit.MINUTES.toSeconds(IDLE_MINUTES)) { exitProcess(0) })
    }

    @Synchronized
    fun end() {
        busy++
        for (plan in plans) plan.cancel(false)
    }
}

private fun after(seconds: Long, action: () -> Unit) = CompletableFuture.runAsync(action, CompletableFuture.delayedExecutor(seconds, TimeUnit.SECONDS))

/** A compiler keeps one standard library and one JDK for good, so each pair of them gets a class loader. */
private class Compilers(private val own: List<String>) {
    private val free = Semaphore(Runtime.getRuntime().availableProcessors())
    private var started = false
    private val loaded = object : LinkedHashMap<List<String>, Loaded>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<List<String>, Loaded>) = size > COMPILERS
    }

    @Synchronized
    fun of(request: Request): Loaded {
        val library = request.classpath.filter { File(it).name.startsWith("kotlin-stdlib") }.flatMap { listOf(it, File(it).length().toString(), File(it).lastModified().toString()) }
        val jdk = request.options.filter { it.startsWith("-jdk-home=") || it.startsWith("-Xjdk-release=") }
        return loaded.getOrPut(library + jdk + request.compiler) {
            val files = listOf(own.first()) + request.compiler
            // What the class path of the process has starts faster, since the JVM can keep it in an archive.
            val loader = if (!started && files == own) Compilers::class.java.classLoader
            else URLClassLoader(files.map { File(it).toURI().toURL() }.toTypedArray(), ClassLoader.getPlatformClassLoader())
            started = true
            Loaded(loader.loadClass(Compilation::class.java.name), free)
        }
    }
}

/** A [Compilation] in another class loader. */
private class Loaded(type: Class<*>, free: Semaphore) {
    private val compilation = type.getConstructor(Semaphore::class.java).newInstance(free)
    private val compile = type.getMethod("compile", List::class.java, String::class.java, List::class.java, List::class.java, String::class.java, String::class.java)

    fun compile(r: Request): Pair<Outcome, String> {
        val answer = compile.invoke(compilation, r.classpath, r.module, r.sources, r.options, r.destination, r.output) as Map.Entry<*, *>
        return (if (answer.key == true) Outcome.COMPILED else Outcome.REFUSED) to answer.value as String
    }
}

/** Runs in the class loader of a compiler, so that the server only shares classes of the JDK with it. */
class Compilation(free: Semaphore) {
    private val compiler = DirectCompiler(free = free)

    /** What came out of the modules by their destinations, the one that was used last at the end. */
    private val before = LinkedHashMap<String, Compiled>()

    /**
     * Writes the files that [destination] does not have like this to [output].
     * The result is true and the names of the others, or false and why the compiler refused the module.
     */
    fun compile(classpath: List<String>, module: String, sources: List<String>, options: List<String>, destination: String, output: String): Map.Entry<Boolean, String> {
        // Only one compilation at a time can use it.
        val known = synchronized(before) { before.remove(destination) }
        var compiled = known
        val classes = try {
            compiler.compile(classpath.map { Path.of(it) }, module, sources.map { Path.of(it) }, Options(options), known).also { compiled = it }.classes
        } catch (e: Decline) {
            return java.util.Map.entry(false, e.reason)
        } finally {
            compiled?.let { remember(destination, it) }
        }
        val (same, others) = classes.entries.partition { (name, bytes) -> isSame(Path.of(destination, name), bytes) }
        for ((name, bytes) in others) {
            val file = Path.of(output, name)
            Files.createDirectories(file.parent)
            Files.write(file, bytes)
        }
        return java.util.Map.entry(true, same.joinToString("\n") { it.key })
    }

    private fun remember(destination: String, compiled: Compiled) = synchronized(before) {
        before[destination] = compiled
        var size = before.values.sumOf { it.size.toLong() }
        val oldest = before.values.iterator()
        while (size > REMEMBERED) {
            size -= oldest.next().size
            oldest.remove()
        }
    }

    private fun isSame(file: Path, bytes: ByteArray): Boolean = try {
        Files.size(file) == bytes.size.toLong() && Files.readAllBytes(file).contentEquals(bytes)
    } catch (_: IOException) {
        false
    }
}
