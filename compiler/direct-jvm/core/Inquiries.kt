package org.jetbrains.kotlin.direct

import java.lang.ref.SoftReference
import java.util.concurrent.ConcurrentHashMap

/** What a file or directory of a class path says about packages. */
internal class Contents(val packages: Set<String>, val parts: Map<String, List<Pair<String, String>>>, val isPlain: Boolean)

/**
 * The class files of one version of a jar or directory that something read.
 * They are there to compare the next version with, which takes their place on
 * the disk. They can go when memory gets short.
 */
internal class ReadFiles {
    private var files = SoftReference(ConcurrentHashMap<String, ByteArray>())

    operator fun get(name: String): ByteArray? = files.get()?.get(name)

    @Synchronized fun add(name: String, bytes: ByteArray) {
        val all = files.get() ?: ConcurrentHashMap<String, ByteArray>().also { files = SoftReference(it) }
        all[name] = bytes
    }
}

/**
 * What the modules with one class path have asked it about its [contents],
 * which [stamps] tell from others. As long as all of that has the same
 * answers, each of these modules compiles to the same classes. Otherwise the
 * [changes] tell what the answers mean that are others now.
 */
internal class Inquiries(private val stamps: List<List<Any>>, private val contents: List<Contents>, private val kept: List<ReadFiles>) {
    /** The first entry that has a file, or their number if none has it, and whether something read the file. */
    private class Answer(val entry: Int, val isRead: Boolean)

    private val files = ConcurrentHashMap<String, Answer>()
    private val packages = ConcurrentHashMap.newKeySet<String>()

    /** The methods of class files whose code something copied. */
    private val codes = ConcurrentHashMap<String, MutableSet<String>>()
    var changes: LibraryChanges? = null
        private set

    fun aboutPackage(name: String) { packages.add(name) }

    fun has(name: String, entry: Int) { files.putIfAbsent(name, Answer(entry, false)) }

    fun read(name: String, entry: Int) { if (files[name]?.isRead != true) files[name] = Answer(entry, true) }

    /** Something copied the code of a [method] in the file, or that of all with [WHOLE]. */
    fun copied(name: String, method: String) { if (files[name]?.isRead == true) codes.computeIfAbsent(name) { ConcurrentHashMap.newKeySet() }.add(method) }

    /**
     * What has been asked so far, with the answers that the entries [now] with
     * other [stamps] give. It is null if nobody can tell what these mean.
     */
    fun over(stamps: List<List<Any>>, options: Options, now: (Int) -> ClassPath.Entry): Inquiries? = try {
        compare(stamps, options, now)
    } catch (_: Exception) {
        // A file that is no class file is for the module as a whole to report.
        null
    }

    private fun compare(stamps: List<List<Any>>, options: Options, now: (Int) -> ClassPath.Entry): Inquiries? {
        // Friends are known by their paths.
        if (stamps.map { it.first() } != this.stamps.map { it.first() }) return null
        val entries = stamps.indices.filter { stamps[it] != this.stamps[it] }.associateWith(now)
        val result = Inquiries(stamps, stamps.indices.map { entries[it]?.contents ?: contents[it] }, stamps.indices.map { entries[it]?.kept ?: kept[it] })
        result.files.putAll(files)
        result.packages.addAll(packages)
        for ((name, methods) in codes) result.codes[name] = ConcurrentHashMap.newKeySet<String>().also { it.addAll(methods) }
        if (entries.isEmpty()) return result
        if ((entries.keys.map { contents[it] } + entries.values.map { it.contents }).any { !it.isPlain }) return null

        // All that has another answer: the file, and what it was and is.
        val others = HashMap<String, Pair<ByteArray?, ByteArray?>>()
        val moved = HashSet<String>()
        fun old(name: String, entry: Int): ByteArray? = if (entry == stamps.size) null else kept[entry][name]
        for ((name, answer) in files) {
            fun has(i: Int) = (entries[i] ?: now(i)).has(name)
            val before = entries.keys.filter { it < answer.entry }.sorted().firstOrNull(::has)
            val at = before ?: if (answer.entry !in entries || has(answer.entry)) answer.entry else (answer.entry + 1 until stamps.size).firstOrNull(::has) ?: stamps.size
            if (at == answer.entry && (!answer.isRead || at !in entries)) continue
            if (at != answer.entry && options.friends.isNotEmpty()) return null
            val was = old(name, answer.entry)
            if (was == null && answer.isRead) return null
            val new = if (at == stamps.size) null else (entries[at] ?: now(at)).file(name)
            if (at == answer.entry && was.contentEquals(new)) continue
            // These mean something for code that does not mention them.
            if (name.endsWith("-info.class") || options.serialization && name.startsWith(SERIALIZATION)) return null
            result.files[name] = Answer(at, answer.isRead || new != null)
            others[name] = was to new
            if (at != answer.entry) moved.add(name)
        }
        val added = HashMap<String, ByteArray>()
        val gone = HashMap<String, ByteArray>()
        val named = HashSet<String>()
        for (pack in packages) {
            if (contents.any { pack in it.packages } != result.contents.any { pack in it.packages }) named.add(pack.substringAfterLast('/'))
            for ((i, entry) in entries) {
                val was = contents[i].parts[pack].orEmpty()
                val new = entry.contents.parts[pack].orEmpty()
                if (was == new) continue
                if (was.toSet() == new.toSet()) return null
                // A package that nobody looked into has parts that nobody read.
                for ((part, _) in was - new.toSet()) "$part.class".let { name ->
                    val bytes = old(name, i)
                    if (bytes != null) gone[name] = bytes else if (files[name]?.isRead == true) return null
                }
                for ((part, _) in new - was.toSet()) "$part.class".let { name -> 
                    val bytes = entry.file(name) ?: return@let
                    added[name] = bytes
                    result.files.putIfAbsent(name, Answer(i, true))
                }
            }
        }
        if (others.isEmpty() && added.isEmpty() && gone.isEmpty() && named.isEmpty()) return result

        val versions = HashMap<String, List<ByteArray>>()
        for ((name, answer) in result.files) if (answer.isRead) versions[name] = listOfNotNull(others[name]?.first ?: gone[name], if (answer.entry == stamps.size) null else result.kept[answer.entry][name] ?: return null)
        for ((name, pair) in others) if (name !in versions) versions[name] = listOfNotNull(pair.first, pair.second)
        val comparison = LibraryComparison(versions, codes)
        named.forEach(comparison::name)
        for (bytes in added.values + gone.values) comparison.members(bytes)
        for ((name, pair) in others) {
            val (was, new) = pair
            if (was == null || new == null || name in moved) comparison.file(name.removeSuffix(".class"), was, new) else comparison.change(name.removeSuffix(".class"), was, new)
        }
        result.changes = comparison.result()
        return result
    }

    /** The files of an [entry] that something read, and those that no entry has. */
    internal fun read(entry: Int): List<String> = files.filterValues { it.entry == entry && it.isRead }.keys.toList()
    internal fun missing(): List<String> = files.filterValues { it.entry == stamps.size }.keys.toList()

    /** Adds what [others] asked, which has to have the same answers here. */
    fun add(others: Inquiries) {
        packages.addAll(others.packages)
        for ((name, answer) in others.files) {
            files.merge(name, answer) { a, b -> if (a.isRead) a else b }
            if (answer.isRead && answer.entry < kept.size && kept[answer.entry] !== others.kept[answer.entry] && kept[answer.entry][name] == null) others.kept[answer.entry][name]?.let { kept[answer.entry].add(name, it) }
        }
        for ((name, methods) in others.codes) codes.computeIfAbsent(name) { ConcurrentHashMap.newKeySet() }.addAll(methods)
    }
}
