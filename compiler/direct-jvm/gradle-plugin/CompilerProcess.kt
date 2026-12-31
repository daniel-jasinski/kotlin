package org.jetbrains.kotlin.direct.gradle

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

/** One module to compile. The classes go to [output], which does not exist yet. */
class Request(
    val compiler: List<String>, val classpath: List<String>, val module: String, val sources: List<String>, val options: List<String>, val output: String,
) {
    fun write(out: DataOutputStream) {
        for (list in listOf(compiler, classpath, listOf(module), sources, options, listOf(output))) {
            out.writeInt(list.size)
            list.forEach(out::writeText)
        }
        out.flush()
    }

    companion object {
        fun read(input: DataInputStream): Request {
            fun list() = List(input.readInt()) { input.readText() }
            return Request(list(), list(), list().single(), list(), list(), list().single())
        }
    }
}

internal enum class Outcome { COMPILED, REFUSED, FAILED }

internal fun DataOutputStream.writeText(text: String) {
    val bytes = text.toByteArray()
    writeInt(bytes.size)
    write(bytes)
}

internal fun DataInputStream.readText(): String = String(readNBytes(readInt()))

/**
 * The compiler in a process of its own, which stays warm from build to build.
 *
 * It uses several threads for a module, so one process takes the modules of a
 * build one after the other. It ends with the Gradle daemon, or when it has
 * been idle for a while.
 */
internal object CompilerProcess {
    private const val HEAP = "2g"

    /** No module takes this long. A build must not hang because the compiler does. */
    private const val SECONDS = 120L

    private var process: Process? = null

    /** The process keeps its files in [directory] when it is the first of its kind. */
    @Synchronized
    fun compile(request: Request, directory: File) {
        val process = process?.takeIf { it.isAlive } ?: start(request, directory).also { process = it }
        val watch = CompletableFuture.runAsync({ process.destroyForcibly() }, CompletableFuture.delayedExecutor(SECONDS, TimeUnit.SECONDS))
        try {
            request.write(DataOutputStream(process.outputStream.buffered()))
            val input = DataInputStream(process.inputStream)
            val outcome = Outcome.entries[input.readByte().toInt()]
            val text = input.readText()
            when (outcome) {
                Outcome.COMPILED -> {}
                Outcome.REFUSED -> refuse(text)
                Outcome.FAILED -> error(text)
            }
        } catch (e: java.io.IOException) {
            process.destroyForcibly()
            throw e
        } finally {
            watch.cancel(false)
        }
    }

    private fun start(request: Request, directory: File): Process {
        val own = File(CompilerProcess::class.java.protectionDomain.codeSource.location.toURI())
        val classpath = listOf(own.path) + request.compiler
        val arguments = arrayListOf("-Xmx$HEAP", "-XX:+ExitOnOutOfMemoryError", "--enable-native-access=ALL-UNNAMED")
        // Newer versions warn about what the parser of K2 does.
        if (Runtime.version().feature() >= 24) arguments.add("--sun-misc-unsafe-memory-access=allow")
        // The answers go to the standard output, where the JVM must not write.
        arguments.addAll(listOf("-Xlog:disable", "-XX:+DisplayVMOutputToStderr", Archive.VERIFY, "-cp", classpath.joinToString(File.pathSeparator)))
        val archive = Archive(directory, classpath)
        val command = arrayListOf(Archive.java)
        if (archive.exists) command.add(archive.use())
        // A build server ends the process long before the second compiler of the JVM pays off.
        val brief = System.getenv("CI") != null
        if (brief) command.add("-XX:TieredStopAtLevel=1")
        command.addAll(arguments)
        command.add("org.jetbrains.kotlin.direct.gradle.CompilerServerKt")
        // It creates a missing archive when it has nothing else to do.
        if (Archive.supported && !brief) command.addAll(listOf(directory.path) + arguments)
        return ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.INHERIT).start()
    }
}
