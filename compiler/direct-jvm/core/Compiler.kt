package org.jetbrains.kotlin.direct

import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.ConcurrentLinkedQueue
import org.jetbrains.kotlin.parsing.DirectParser

/** How much greater the version of a class file is than that of its Java. */
internal const val CLASS_VERSIONS = 44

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
    private val libraries = HashMap<Any, Library>()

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
        val (java, kotlin) = sources.partition { it.toString().endsWith(".java") }
        val texts = kotlin.map { Files.readString(it).replace("\r\n", "\n").removePrefix("\uFEFF") }
        val trees = crew.map(kotlin.indices.toList(), { texts[it].length }) { parse(kotlin[it].toString(), texts[it]) }
        val declarations = java.map { JavaFile(Files.readString(it).removePrefix("\uFEFF")) }
        val fragments = options.fragments
        val homes = if (fragments.isEmpty()) emptyList() else kotlin.map { home(it, fragments) }
        fun module(library: Library) = Module(moduleName, library, options, declarations, fragments.lastOrNull()).also { it.add(trees, homes) }
        val key = listOf(classpath, options.jdk, options.release, options.target, options.progressive, options.strictJsr305)
        var library = libraries.getOrPut(key) { library(classpath, options) }
        var module = module(library)
        // A library that an earlier module used can know such a class from there.
        if (module.hiding.any(library::uses)) {
            library = library(classpath, options).also { libraries[key] = it }
            module = module(library)
        }
        module.resolveBodies(crew)
        // K2 gives common code the meaning that it has without the sources of the platform.
        for (f in fragments.dropLast(1)) if (f in homes) {
            val view = Module(moduleName, library, options, emptyList(), f)
            view.add(trees, homes)
            view.resolveBodies(crew)
            Agreement(view, module).check()
        }
        val classes = ModuleEmitter(module, options.target + CLASS_VERSIONS).emit(crew)
        // Whatever names it in the library means the class there, so that there would be two of them.
        if (module.hiding.any(library::uses)) decline("class that a library has too")
        return classes
    }

    private fun home(source: Path, fragments: List<Fragment>): Fragment {
        val key = ClassPath.key(source)
        return fragments.singleOrNull { key in it.sources } ?: if (fragments.last().name.isEmpty()) fragments.last() else decline("file outside the source sets")
    }

    private fun library(classpath: List<Path>, options: Options): Library {
        val (standard, others) = classpath.partition { it.fileName.toString().startsWith("kotlin-stdlib") }
        if (standard.isEmpty()) decline("no standard library")
        val platform = Builtins.platform(standard, options.jdk, options.release)
        // Without this class it is older than Kotlin 1.8.20 and lacks functions that the class files call.
        if (platform.classOrNull("kotlin/enums/EnumEntries") == null) decline("old standard library")
        return Library(ClassPath(others, platform.path), platform, options.target + CLASS_VERSIONS, options.progressive, options.strictJsr305)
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
