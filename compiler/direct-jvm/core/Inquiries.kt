package org.jetbrains.kotlin.direct

import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/** What a file or directory of a class path says about packages. */
internal class Contents(val packages: Set<String>, val parts: Map<String, List<Pair<String, String>>>, val isPlain: Boolean)

/**
 * What the modules with one class path have asked it about its [contents],
 * which [stamps] tell from others. As long as all of that has the same
 * answers, each of these modules compiles to the same classes.
 */
internal class Inquiries(private val stamps: List<List<Any>>, private val contents: List<Contents>) {
    /** The first entry that has a file, or their number if none has it. The [hash] is there if something read the file. */
    internal class Answer(val entry: Int, val hash: ByteArray?)

    private val files = ConcurrentHashMap<String, Answer>()
    private val packages = ConcurrentHashMap.newKeySet<String>()

    fun aboutPackage(name: String) { packages.add(name) }

    fun has(name: String, entry: Int) { files.putIfAbsent(name, Answer(entry, null)) }

    fun read(name: String, entry: Int, bytes: ByteArray) {
        if (files[name]?.hash == null) files[name] = Answer(entry, hash(bytes))
    }

    /**
     * What has been asked so far, if the entries [now] with other [stamps]
     * answer all of it in the same way. It is null if they do not.
     */
    fun over(stamps: List<List<Any>>, now: (Int) -> ClassPath.Entry): Inquiries? {
        // Friends are known by their paths.
        if (stamps.map { it.first() } != this.stamps.map { it.first() }) return null
        val changed = stamps.indices.filter { stamps[it] != this.stamps[it] }
        val result = Inquiries(stamps, contents)
        result.files.putAll(files)
        result.packages.addAll(packages)
        if (changed.isEmpty()) return result
        val entries = changed.associateWith(now)
        for ((i, entry) in entries) {
            val old = contents[i]
            val new = entry.contents
            if (!old.isPlain || !new.isPlain) return null
            if (result.packages.any { (it in old.packages) != (it in new.packages) || old.parts[it] != new.parts[it] }) return null
        }
        for ((name, answer) in result.files) for ((i, entry) in entries) {
            val isSame = when {
                i > answer.entry -> true
                i < answer.entry -> !entry.has(name)
                answer.hash == null -> entry.has(name)
                else -> entry.read(name)?.let { hash(it).contentEquals(answer.hash) } == true
            }
            if (!isSame) return null
        }
        return result
    }

    /** The files of an [entry] that something read, and those that no entry has. */
    internal fun read(entry: Int): List<String> = files.filterValues { it.entry == entry && it.hash != null }.keys.toList()
    internal fun missing(): List<String> = files.filterValues { it.entry == stamps.size }.keys.toList()

    /** Adds what [others] asked, which has to have the same answers here. */
    fun add(others: Inquiries) {
        packages.addAll(others.packages)
        for ((name, answer) in others.files) files.merge(name, answer) { a, b -> if (a.hash == null) b else a }
    }

    private fun hash(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(bytes)
}
