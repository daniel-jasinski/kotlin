package org.jetbrains.kotlin.direct.gradle

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/** One module to compile. What differs from [destination] goes to [output], which is empty. */
class Request(
    val compiler: List<String>, val classpath: List<String>, val module: String, val sources: List<String>, val options: List<String>, val destination: String, val output: String,
) {
    fun write(out: DataOutputStream) {
        for (list in listOf(compiler, classpath, listOf(module), sources, options, listOf(destination), listOf(output))) {
            out.writeInt(list.size)
            list.forEach(out::writeText)
        }
        out.flush()
    }

    companion object {
        fun read(input: DataInputStream): Request {
            fun list() = List(input.readInt()) { input.readText() }
            return Request(list(), list(), list().single(), list(), list(), list().single(), list().single())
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
 * All tasks of a build share it, so that it is warm for each and keeps one copy
 * of what they have in common. It ends with the Gradle daemon, or when it has
 * been idle for a while.
 */
internal object CompilerProcess {
    private const val HEAP = "2g"

    /** No module takes this long. A build must not hang because the compiler does. */
    private const val SECONDS = 120L

    private var running: Connection? = null

    /**
     * The result has the files of the destination that stay, by their names in
     * it. The process keeps its files in [directory] when it is the first of its kind.
     */
    fun compile(request: Request, directory: File): List<String> {
        val connection = synchronized(this) { running?.takeIf { it.isOpen } ?: Connection(start(request, directory)).also { running = it } }
        val (outcome, text) = connection.ask(request)
        when (outcome) {
            Outcome.COMPILED -> return text.lines()
            Outcome.REFUSED -> refuse(text)
            Outcome.FAILED -> error(text)
        }
    }

    /** Takes the requests of several threads to a process. Its answers come in any order. */
    private class Connection(private val process: Process) {
        private val output = DataOutputStream(process.outputStream.buffered())
        private val waiting = ConcurrentHashMap<Int, CompletableFuture<Pair<Outcome, String>>>()
        private val last = AtomicInteger()

        @Volatile
        private var end: IOException? = null
        val isOpen get() = end == null && process.isAlive

        init {
            thread(isDaemon = true, name = "direct-jvm answers") {
                try {
                    val input = DataInputStream(process.inputStream.buffered())
                    while (true) waiting.remove(input.readInt())?.complete(Outcome.entries[input.readByte().toInt()] to input.readText())
                } catch (e: IOException) {
                    end = e
                    process.destroyForcibly()
                    for (answer in waiting.values) answer.completeExceptionally(e)
                }
            }
        }

        fun ask(request: Request): Pair<Outcome, String> {
            val id = last.incrementAndGet()
            val answer = CompletableFuture<Pair<Outcome, String>>()
            waiting[id] = answer
            end?.let { throw it }
            try {
                synchronized(output) {
                    output.writeInt(id)
                    request.write(output)
                }
                return answer.get(SECONDS, TimeUnit.SECONDS)
            } catch (e: ExecutionException) {
                throw e.cause!!
            } catch (e: TimeoutException) {
                process.destroyForcibly()
                throw e
            } catch (e: InterruptedException) {
                // The build is cancelled, which K2 has to notice too.
                Thread.currentThread().interrupt()
                throw e
            } finally {
                waiting.remove(id)
            }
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
