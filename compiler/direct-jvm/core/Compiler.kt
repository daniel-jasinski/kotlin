package org.jetbrains.kotlin.direct

import java.lang.ref.WeakReference
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Semaphore

/** How much greater the version of a class file is than that of its Java. */
internal const val CLASS_VERSIONS = 44

/** Two threads do nearly twice the work of one. A third one adds much less, and has more to do with another module. */
private const val THREADS = 2

/** A module with fewer characters is ready before a second thread pays off. */
private const val LARGE = 150_000

/** The modules of most builds have fewer class paths. A library takes a few megabytes. */
private const val LIBRARIES = 32

/**
 * Compiles modules against libraries it keeps loaded. A module it is not sure
 * of ends in a [Decline], and then K2 has to compile it. The number of threads
 * does not change what comes out.
 *
 * Several threads can compile a module each. They wait until [free] has a
 * processor for them, and large modules take one more when nobody needs it.
 */
class DirectCompiler @JvmOverloads constructor(private val threads: Int = THREADS, private val free: Semaphore = Semaphore(Runtime.getRuntime().availableProcessors())) {
    private val parsers = ConcurrentLinkedQueue<Parsers>()
    private val libraries = object : LinkedHashMap<Any, Lazy<Library>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<Any, Lazy<Library>>) = size > LIBRARIES
    }
    private val entries = HashMap<Any, WeakReference<ClassPath.Entry>>()

    /** The [sources] are Kotlin and Java files. The latter only tell their declarations. */
    @JvmOverloads
    fun compile(classpath: List<Path>, moduleName: String, sources: List<Path>, options: Options = Options()): Map<String, ByteArray> = compile(classpath, moduleName, sources, options, null).classes

    /** Does the same, and less of it when [before] is what came out of an earlier version of the module. Only one compilation at a time can use that. */
    fun compile(classpath: List<Path>, moduleName: String, sources: List<Path>, options: Options, before: Compiled?): Compiled {
        free.acquire()
        try {
            return Crew.alone { run(classpath, moduleName, sources, options, before) }
        } catch (_: StackOverflowError) {
            decline("nested too deeply")
        } finally {
            free.release()
        }
    }

    private fun run(classpath: List<Path>, moduleName: String, sources: List<Path>, options: Options, before: Compiled?): Compiled {
        val (java, kotlin) = sources.partition { it.toString().endsWith(".java") }
        val texts = kotlin.map { Files.readString(it).replace("\r\n", "\n").removePrefix("\uFEFF") }
        val known = before?.known.orEmpty()
        val same = kotlin.indices.map { i -> known[kotlin[i].toString()]?.ast?.takeIf { it.text == texts[i] } }
        val fresh = kotlin.indices.filter { same[it] == null }
        fun crew(files: List<Int>) = Crew(if (files.sumOf { texts[it].length } < LARGE) 1 else threads, free)
        val parsed = fresh zip crew(fresh).map(fresh, { texts[it].length }) { parse(kotlin[it].toString(), texts[it]) }
        val trees = ArrayList<Ast?>(same).also { for ((i, tree) in parsed) it[i] = tree }.map { it!! }
        val declared = java.map { Files.readString(it).removePrefix("\uFEFF") }
        val fragments = options.fragments
        val homes = if (fragments.isEmpty()) emptyList() else kotlin.map { home(it, fragments) }
        fun module(library: Library) = Module(moduleName, library, options, declared.map(::JavaFile), fragments.lastOrNull()).also { it.add(trees, homes) }
        val (standard, others) = classpath.partition { it.fileName.toString().startsWith("kotlin-stdlib") }
        val stamps = ClassPath.stamps(others)
        val settled = ClassPath.stamps(standard)
        // All that the classes depend on but for the Kotlin sources and the other libraries.
        val settings = if (stamps == null || settled == null) null else listOf(settled, moduleName, java, options.arguments.filterNot(Options::listsSources), declared)
        val isLike = settings != null && settings == before?.key && kotlin.indices.all { i -> known[kotlin[i].toString()].let { it == null || it.home == homes.getOrNull(i)?.name } }
        // The libraries can have changed where the module does not look.
        val inquiries = if (isLike) before.inquiries?.over(stamps!!, options) { entry(others[it], stamps[it]) } else null
        val outdated = if (inquiries != null) Changes(before!!, trees, declared.flatMapTo(HashSet()) { it.split(Changes.SPLIT) }, inquiries.changes).find() else null
        if (outdated?.isEmpty() == true && trees.size == before!!.files.size) return before.also { it.inquiries = inquiries }
        var library = shared(standard, others, settled, stamps, options)
        var module = module(library)
        // A library that other modules use can know such a class from there.
        val hides = module.hiding.isNotEmpty()
        if (hides) {
            library = library(standard, others.map(ClassPath::open), others, null, options)
            module = module(library)
        }
        val key = settings.takeIf { !hides && module.files.size == trees.size }
        fun emit(some: Set<Int>?): Compiled {
            val crew = crew(some?.toList() ?: kotlin.indices.toList())
            val resolved = module.resolveBodies(crew, some?.map(module.files::get))
            // K2 gives common code the meaning that it has without the sources of the platform.
            for (f in fragments.dropLast(1)) if (homes.indices.any { homes[it] === f && (some == null || it in some) }) {
                val view = Module(moduleName, library, options, emptyList(), f)
                view.add(trees, homes)
                view.resolveBodies(crew, some?.let { view.files.filter { file -> file.number in it } })
                Agreement(view, module).check(some)
            }
            return ModuleEmitter(module, options.target + CLASS_VERSIONS, resolved, before.takeIf { some != null }, some.orEmpty()).emit(crew, key, library.path.inquiries)
        }
        if (outdated != null && key != null) {
            try {
                // What stays as it is depends on the answers that it had.
                library.path.inquiries!!.add(inquiries!!)
                return emit(outdated)
            } catch (_: Exception) {
                // The module as a whole shows whether anything is wrong with it, and what.
                module = module(library)
            }
        }
        val compiled = emit(null)
        // Whatever names it in the library means the class there, so that there would be two of them.
        if (module.hiding.any(library::uses)) decline("class that a library has too")
        return compiled
    }

    private fun home(source: Path, fragments: List<Fragment>): Fragment {
        val key = ClassPath.key(source)
        return fragments.singleOrNull { key in it.sources } ?: if (fragments.last().name.isEmpty()) fragments.last() else decline("file outside the source sets")
    }

    /** The library that earlier modules with the same class path had, if nothing there has changed. */
    private fun shared(standard: List<Path>, others: List<Path>, settled: Any?, stamps: List<List<Any>>?, options: Options): Library {
        if (settled == null || stamps == null) return library(standard, others.map(ClassPath::open), others, null, options)
        val key = listOf(settled, stamps, options.jdk, options.release, options.target, options.progressive, options.strictJsr305, options.compose)
        return synchronized(libraries) { libraries.getOrPut(key) { lazy { library(standard, others.indices.map { entry(others[it], stamps[it]) }, others, stamps, options) } } }.value
    }

    /** The jar or directory at [path], which the libraries of most modules have in common. */
    private fun entry(path: Path, stamp: Any): ClassPath.Entry = synchronized(entries) {
        entries[stamp]?.get() ?: ClassPath.open(path).also { entry ->
            entries.values.removeIf { it.get() == null }
            entries[stamp] = WeakReference(entry)
        }
    }

    private fun library(standard: List<Path>, entries: List<ClassPath.Entry>, paths: List<Path>, stamps: List<List<Any>>?, options: Options): Library {
        if (standard.isEmpty()) decline("no standard library")
        val platform = Builtins.platform(standard, options.jdk, options.release)
        // Without this class it is older than Kotlin 1.8.20 and lacks functions that the class files call.
        if (platform.classOrNull("kotlin/enums/EnumEntries") == null) decline("old standard library")
        return Library(ClassPath(entries, paths, platform.path, stamps), platform, options.target + CLASS_VERSIONS, options.progressive, options.strictJsr305, options.compose).also { if (options.compose) StabilityMarks.check(it) }
    }

    private fun parse(path: String, text: String): Ast {
        val parser = parsers.poll() ?: Parsers()
        try {
            return Ast(path, text, parser).also { Shape(it).check() }
        } catch (e: IllegalArgumentException) {
            throw Decline("syntax: ${e.message}")
        } finally {
            parsers.add(parser)
        }
    }
}
