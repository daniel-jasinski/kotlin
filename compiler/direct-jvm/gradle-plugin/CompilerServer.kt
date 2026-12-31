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
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess
import org.jetbrains.kotlin.direct.Decline
import org.jetbrains.kotlin.direct.DirectCompiler
import org.jetbrains.kotlin.direct.Options

/** Longer than a pause between two builds of somebody at work. */
private const val IDLE_MINUTES = 30L

/** Few builds have more than one version of the standard library or of the JDK. */
private const val COMPILERS = 3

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
    while (true) {
        val pause = after(PAUSE_SECONDS) { if (args.isNotEmpty()) archive.value }
        val idle = after(TimeUnit.MINUTES.toSeconds(IDLE_MINUTES)) { exitProcess(0) }
        val request = try { Request.read(input) } catch (_: EOFException) {
            // The build is over, and with it the last chance. This waits if it has begun.
            if (args.isNotEmpty()) archive.value
            exitProcess(0)
        }
        pause.cancel(false)
        idle.cancel(false)
        val (outcome, text) = try {
            val refusal = compilers.of(request)(request)
            if (refusal == null) Outcome.COMPILED to "" else Outcome.REFUSED to refusal
        } catch (e: Exception) {
            Outcome.FAILED to e.stackTraceToString()
        }
        out.writeByte(outcome.ordinal)
        out.writeText(text)
        out.flush()
    }
}

private fun after(seconds: Long, action: () -> Unit) = CompletableFuture.runAsync(action, CompletableFuture.delayedExecutor(seconds, TimeUnit.SECONDS))

/** A compiler keeps one standard library and one JDK for good, so each pair of them gets a class loader. */
private class Compilers(private val own: List<String>) {
    private var started = false
    private val loaded = object : LinkedHashMap<List<String>, (Request) -> String?>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<List<String>, (Request) -> String?>) = size > COMPILERS
    }

    fun of(request: Request): (Request) -> String? {
        val library = request.classpath.filter { File(it).name.startsWith("kotlin-stdlib") }.flatMap { listOf(it, File(it).length().toString(), File(it).lastModified().toString()) }
        val jdk = request.options.filter { it.startsWith("-jdk-home=") || it.startsWith("-Xjdk-release=") }
        return loaded.getOrPut(library + jdk + request.compiler) {
            val files = listOf(own.first()) + request.compiler
            // What the class path of the process has starts faster, since the JVM can keep it in an archive.
            val loader = if (!started && files == own) Compilers::class.java.classLoader
            else URLClassLoader(files.map { File(it).toURI().toURL() }.toTypedArray(), ClassLoader.getPlatformClassLoader())
            started = true
            val type = loader.loadClass(Compilation::class.java.name)
            val compile = type.getMethod("compile", List::class.java, String::class.java, List::class.java, List::class.java, String::class.java)
            val compilation = type.getConstructor().newInstance();
            { r -> compile.invoke(compilation, r.classpath, r.module, r.sources, r.options, r.output) as String? }
        }
    }
}

/** Runs in the class loader of a compiler, so that the server only shares classes of the JDK with it. */
class Compilation {
    private val compiler = DirectCompiler()
    private var known: Any? = null

    /** The result is why the compiler refused the module, or null. */
    fun compile(classpath: List<String>, module: String, sources: List<String>, options: List<String>, output: String): String? {
        val libraries = classpath.map { Path.of(it) }
        // What a directory has can change without a trace on it.
        val stamp = if (libraries.any { Files.isDirectory(it) }) null else libraries.map { Triple(it, Files.size(it), Files.getLastModifiedTime(it)) }
        if (stamp == null || stamp != known) compiler.forget()
        known = stamp
        val classes = try {
            compiler.compile(libraries, module, sources.map { Path.of(it) }, Options(options))
        } catch (e: Decline) {
            return e.message
        }
        val root = Path.of(output)
        Files.createDirectories(root)
        for ((name, bytes) in classes) {
            val file = root.resolve(name)
            Files.createDirectories(file.parent)
            Files.write(file, bytes)
        }
        return null
    }
}
