import java.nio.file.Path

// Minted by the input owner. A token covers one immutable snapshot. The build
// must issue a new token when files, precedence, runtime, plugins or flags change.
class BuildSnapshot private constructor(val classpath: String, val key: String) {
    companion object {
        fun capture(classpath: String, flags: String = System.getenv("CACHE_FLAGS").orEmpty()) =
            BuildSnapshot(classpath, cacheKey(classpath, flags))
    }
}

// One bounded cache per worker. A lazy index owns mutable decoder state.
// Never retain a Module, source tree, type inference variable or previous answer.
class ResidentLibraries(private val capacity: Int = 2, private val directory: Path = Path.of("work/cache")) {
    private val worker = Thread.currentThread()
    private val entries = LinkedHashMap<String, Index>(capacity, 0.75f, true)
    var loads = 0
        private set

    init { require(capacity > 0) }

    fun acquire(snapshot: BuildSnapshot): Index {
        check(Thread.currentThread() === worker)
        val key = snapshot.key
        entries[key]?.let { return it }
        val library = cachedLibrary(snapshot.classpath, key, directory)
        if (entries.size == capacity) entries.remove(entries.keys.first())
        entries[key] = library
        loads++
        return library
    }
}
