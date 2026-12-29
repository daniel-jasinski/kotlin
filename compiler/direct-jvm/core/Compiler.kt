package org.jetbrains.kotlin.direct

import java.nio.file.Files
import java.nio.file.Path
import org.jetbrains.kotlin.parsing.DirectParser

/** The class file version of Java 25. */
private const val CLASS_VERSION = 69

/**
 * Compiles modules against libraries it keeps loaded. A module it is not sure
 * of ends in a [Decline], and then K2 has to compile it.
 */
class DirectCompiler {
    private val parser = DirectParser()
    private val libraries = HashMap<List<Path>, Library>()

    /** Forgets the libraries, for a classpath whose content can change. */
    fun forget() = libraries.clear()

    /** The [sources] are Kotlin and Java files. The latter only tell their declarations. */
    @JvmOverloads
    fun compile(classpath: List<Path>, moduleName: String, sources: List<Path>, options: Options = Options()): Map<String, ByteArray> = try {
        run(classpath, moduleName, sources, options)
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
        val trees = kotlin.map { path ->
            val text = Files.readString(path).replace("\r\n", "\n").removePrefix("\uFEFF")
            try {
                Ast(path.toString(), text, parser).also { Shape(it).check() }
            } catch (e: IllegalArgumentException) {
                throw Decline("syntax: ${e.message}")
            }
        }
        val module = Module(moduleName, library, options, java.map { JavaFile(Files.readString(it).removePrefix("\uFEFF")) })
        module.bodies = ModuleBodies(module)
        module.add(trees)
        module.bodies.resolveAll()
        module.bodies.checkDelegationCycles()
        return ModuleEmitter(module, CLASS_VERSION).emit()
    }
}
