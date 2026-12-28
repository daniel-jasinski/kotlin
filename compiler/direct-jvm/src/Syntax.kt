import java.nio.file.Files
import java.nio.file.Path
import org.jetbrains.kotlin.parsing.DirectParser

/** Syntax is independent of declaration and classpath changes. A worker owns the
 * store. Every request gets fresh inferred types, scopes, symbols and sites. */
class SyntaxStore(private val limit: Long = 48L shl 20) {
    private val versions = LinkedHashMap<String, Syntax>(256, 0.75f, true)
    private val parser = DirectParser()
    var parsed = 0
        private set
    var retainedBytes = 0L
        private set

    fun read(path: Path): Tree = parse(path.toString(), Files.readString(path).replace("\r\n","\n"))

    fun parse(file: String, text: String): Tree {
        val known = versions[file]
        if (known != null && known.text == text) return known.fresh(file)
        val tree = Tree(file, text, parser)
        parsed++
        val syntax = tree.freeze()
        if (known != null) {
            versions.remove(file)
            retainedBytes -= known.weight
        }
        if (syntax.weight <= limit) {
            val entries = versions.entries.iterator()
            while (retainedBytes + syntax.weight > limit) {
                retainedBytes -= entries.next().value.weight
                entries.remove()
            }
            versions[file] = syntax
            retainedBytes += syntax.weight
        }
        return tree
    }
}

class Syntax internal constructor(
    val text: String, internal val size: Int, internal val kind: Array<String>,
    internal val begin: IntArray, internal val end: IntArray,
    internal val after: IntArray, internal val up: IntArray,
) {
    val weight: Long = 2L * text.length + 24L * kind.size + 256
    fun fresh(file: String) = Tree(file,text,syntax=this)
}
