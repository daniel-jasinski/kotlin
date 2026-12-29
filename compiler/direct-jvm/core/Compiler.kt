package org.jetbrains.kotlin.direct

import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.ConcurrentLinkedQueue
import org.jetbrains.kotlin.parsing.DirectParser

/** The class file version of Java 25. */
private const val CLASS_VERSION = 69

/** More threads than this wait for each other's work more than they add. */
private const val THREADS = 8

/**
 * Compiles modules against libraries it keeps loaded. A module it is not sure
 * of ends in a [Decline], and then K2 has to compile it. The number of threads
 * does not change what comes out.
 */
class DirectCompiler @JvmOverloads constructor(threads: Int = minOf(Runtime.getRuntime().availableProcessors(), THREADS)) {
    private val crew = Crew(threads)
    private val parsers = ConcurrentLinkedQueue<DirectParser>()
    private val libraries = HashMap<List<Path>, Library>()

    /** Forgets the libraries, for a classpath whose content can change. */
    fun forget() = libraries.clear()

    /** The [sources] are Kotlin and Java files. The latter only tell their declarations. */
    @JvmOverloads
    fun compile(classpath: List<Path>, moduleName: String, sources: List<Path>, options: Options = Options()): Map<String, ByteArray> = try {
        Crew.alone { run(classpath, moduleName, sources, options) }
    } catch (_: StackOverflowError) {
        decline("nested too deeply")
    }

    private fun run(classpath: List<Path>, moduleName: String, sources: List<Path>, options: Options): Map<String, ByteArray> {
        val library = libraries.getOrPut(classpath) {
            val (standard, others) = classpath.partition { it.fileName.toString().startsWith("kotlin-stdlib") }
            if (standard.isEmpty()) decline("no standard library")
            val platform = Builtins.platform(standard)
            Library(ClassPath(others, platform.path), platform)
        }
        val (java, kotlin) = sources.partition { it.toString().endsWith(".java") }
        val texts = kotlin.map { Files.readString(it).replace("\r\n", "\n").removePrefix("\uFEFF") }
        val trees = crew.map(kotlin.indices.toList(), { texts[it].length }) { parse(kotlin[it].toString(), texts[it]) }
        val module = Module(moduleName, library, options, java.map { JavaFile(Files.readString(it).removePrefix("\uFEFF")) })
        module.add(trees)
        module.resolveBodies(crew)
        return ModuleEmitter(module, CLASS_VERSION).emit(crew)
    }

    private fun parse(path: String, text: String): Ast {
        val parser = parsers.poll() ?: DirectParser()
        try {
            return Ast(path, text, parser).also { Shape(it).check() }
        } catch (e: IllegalArgumentException) {
            throw Decline("syntax: ${e.message}")
        } finally {
            parsers.add(parser)
        }
    }
}
