package org.jetbrains.kotlin.direct

import org.jetbrains.kotlin.com.intellij.psi.tree.IElementType
import org.jetbrains.kotlin.parsing.DirectParser
import org.jetbrains.kotlin.parsing.SyntaxSink

/** The program is outside what the compiler can prove valid. The module goes to K2 as a whole. */
class Decline(val reason: String) : RuntimeException(reason, null, false, false)

internal fun decline(reason: String): Nothing = throw Decline(reason)

private const val UNKNOWN: Short = -1
private const val DROPPED: Short = -2
private val dropped = setOf(
    "LPAR", "RPAR", "COMMA", "LBRACE", "RBRACE", "SEMICOLON", "DOT", "SAFE_ACCESS", "LBRACKET", "RBRACKET",
    "INTEGER_LITERAL", "FLOAT_LITERAL", "CHARACTER_LITERAL", "REGULAR_STRING_PART", "ESCAPE_SEQUENCE", "OPEN_QUOTE", "CLOSING_QUOTE",
    "SHORT_TEMPLATE_ENTRY_START", "LONG_TEMPLATE_ENTRY_START", "LONG_TEMPLATE_ENTRY_END", "DOUBLE_ARROW", "AND", "ENUM_ENTRY_SUPERCLASS_REFERENCE_EXPRESSION",
    "null", "true", "false", "when", "for", "while", "do", "try", "catch", "finally", "return", "throw", "break", "continue",
)

/** Maps the parser's element types to the constants of Kinds.kt. The parser numbers its types at run time. */
private object KindTable {
    private val byName = HashMap<String, Short>().apply { kindNames.forEachIndexed { i, name -> put(name, i.toShort()) } }

    /** Threads that find the same entry missing fill it in alike. */
    @Volatile
    private var table = ShortArray(1024)

    fun of(type: IElementType): Short {
        val slot = type.index.toInt()
        var table = table
        if (slot >= table.size) table = table.copyOf(slot * 2).also { this.table = it }
        val known = table[slot]
        if (known != 0.toShort()) return known
        val name = type.toString()
        val kind = byName[name] ?: if (name in dropped) DROPPED else UNKNOWN
        table[slot] = kind
        return kind
    }
}

/**
 * The names of declarations and of what refers to them, each as one object, so
 * that a comparison of equal ones ends at once and a hash is known already.
 */
internal object Names {
    private const val LIMIT = 1 shl 17
    private class Table(val slots: Array<String?>, var used: Int)

    @Volatile
    private var table = Table(arrayOfNulls(1 shl 12), 0)

    fun of(text: String, start: Int, end: Int): String {
        var hash = 0
        for (i in start until end) hash = hash * 31 + text[i].code
        val slots = table.slots
        var at = place(hash, slots.size)
        while (true) {
            val known = slots[at] ?: return add(text.substring(start, end))
            if (known.length == end - start && known.hashCode() == hash && text.startsWith(known, start)) return known
            at = at + 1 and slots.size - 1
        }
    }

    fun of(name: String): String = of(name, 0, name.length)

    @Synchronized
    private fun add(name: String): String {
        var table = table
        // A service that runs for long sees ever more names. Those in use stay equal without the table.
        if (table.used >= LIMIT) table = Table(arrayOfNulls(1 shl 12), 0)
        else if (table.used * 2 >= table.slots.size) table = Table(arrayOfNulls(table.slots.size * 2), 0).also { new -> for (s in table.slots) if (s != null) put(new, s) }
        // The constants of the compiler are names too.
        return put(table, name.intern()).also { this.table = table }
    }

    private fun put(table: Table, name: String): String {
        val slots = table.slots
        var at = place(name.hashCode(), slots.size)
        while (true) {
            val known = slots[at] ?: break
            if (known == name) return known
            at = at + 1 and slots.size - 1
        }
        slots[at] = name
        table.used++
        return name
    }

    private fun place(hash: Int, size: Int) = hash xor (hash ushr 15) and size - 1
}

/** Kinds of nodes. */
internal class KindSet(vararg kinds: Int) {
    private val bits = LongArray(WORDS)

    init { for (k in kinds) add(k) }

    operator fun contains(kind: Int): Boolean = kind >= 0 && bits[kind shr 6] ushr kind and 1 != 0L

    /** Returns whether [kind] is new. */
    fun add(kind: Int): Boolean = (kind !in this).also { bits[kind shr 6] = bits[kind shr 6] or (1L shl kind) }
    operator fun plus(kind: Int): KindSet = KindSet(kind).also { for (i in bits.indices) it.bits[i] = it.bits[i] or bits[i] }

    /** How many kinds are in both. */
    fun common(other: KindSet): Int { var n = 0; for (i in bits.indices) n += (bits[i] and other.bits[i]).countOneBits(); return n }

    inline fun any(test: (Int) -> Boolean): Boolean { each { if (test(it)) return true }; return false }
    inline fun none(test: (Int) -> Boolean): Boolean = !any(test)

    inline fun each(action: (Int) -> Unit) {
        for (i in 0 until WORDS) {
            var left = word(i)
            while (left != 0L) {
                action(i * 64 + left.countTrailingZeroBits())
                left = left and left - 1
            }
        }
    }

    fun word(i: Int): Long = bits[i]

    companion object { const val WORDS = 4 }
}

/** What one thread needs to read files. */
class Parsers internal constructor(internal val own: Parser?) {
    constructor() : this(Parser())

    /** Reads the files that [own] leaves to it. */
    internal val kotlin by lazy(LazyThreadSafetyMode.NONE) { DirectParser() }
}

/**
 * One file as a flat preorder tree. Node 0 is the file. Punctuation is
 * dropped, so the children of a node are its operands in source order.
 */
class Ast(val file: String, val text: String, parsers: Parsers) : SyntaxSink {
    private var kinds = ShortArray(0)
    private var starts = IntArray(0)
    private var ends = IntArray(0)
    private var nexts = IntArray(0)
    private var parents = IntArray(0)
    private var open = -1
    private var unknown: String? = null

    /** How many open nodes belong to a dropped one, which hides everything under it. */
    private var hidden = 0
    var size = 0
        private set

    /** Names of language annotations that an import of the file gives to other classes. */
    val foreign = HashSet<String>(0)

    /** Whether annotations share brackets somewhere. */
    private var listed = false

    /** The annotation entries of the whole file. */
    val annotations = ArrayList<Int>(0)

    init {
        if (parsers.own?.parse(text, this) != true) try {
            annotations.clear()
            parsers.kotlin.parse(text, this)
        } catch (e: IllegalArgumentException) {
            decline("syntax: ${e.message}")
        }
        unknown?.let { decline("syntax node $it") }
        unfold()
    }

    /** Makes of every `@field:[A B]` what `@field:A @field:B` is. */
    internal fun unfold() {
        if (!listed) return
        val kinds = kinds
        val starts = starts
        val ends = ends
        val nexts = nexts
        // An annotation has more nodes than the target that it gets.
        begin(size * 2)
        annotations.clear()
        size = 0
        fun copy(n: Int, parent: Int, target: Int) {
            open = parent
            val i = add(kinds[n], starts[n], ends[n])
            if (target >= 0) copy(target, i, -1)
            var c = n + 1
            while (c < nexts[n]) {
                if (kinds[c].toInt() != ANNOTATION) copy(c, i, -1) else {
                    var site = -1
                    var part = c + 1
                    while (part < nexts[c]) {
                        when (kinds[part].toInt()) {
                            ANNOTATION_TARGET -> site = part
                            ANNOTATION_ENTRY -> copy(part, i, site)
                        }
                        part = nexts[part]
                    }
                    if (site >= 0 && kinds[site + 1].toInt() == KW_ALL) decline("list of annotations for all targets")
                }
                c = nexts[c]
            }
            this.nexts[i] = size
        }
        copy(0, -1, -1)
        open = -1
        listed = false
    }

    override fun begin(capacity: Int) {
        kinds = ShortArray(capacity)
        starts = IntArray(capacity)
        ends = IntArray(capacity)
        nexts = IntArray(capacity)
        parents = IntArray(capacity)
    }

    /**
     * Takes [count] nodes that are written after their children: kind, start, end and the number of nodes in each.
     * It works from the last one on, so that the place of a node is right before what is there of its parent.
     */
    internal fun fill(nodes: IntArray, count: Int, free: IntArray): Boolean {
        begin(count)
        var parent = -1
        for (i in count - 1 downTo 0) {
            val at = i * 4
            val kind = nodes[at]
            if (kind >= LPAR) return false
            val length = nodes[at + 3]
            while (parent >= 0 && free[parent] == parent + 1) parent = parents[parent]
            val place = if (parent < 0) 0 else free[parent] - length
            if (parent >= 0) free[parent] = place
            if (kind == ANNOTATION_ENTRY) annotations.add(place) else if (kind == ANNOTATION) listed = true
            kinds[place] = kind.toShort()
            starts[place] = nodes[at + 1]
            ends[place] = nodes[at + 2]
            nexts[place] = place + length
            parents[place] = parent
            if (length > 1) {
                free[place] = place + length
                parent = place
            }
        }
        annotations.sort()
        size = count
        return true
    }

    /** What the file says about its declarations. */
    internal val outline by lazy(LazyThreadSafetyMode.PUBLICATION) { Outline(this) }

    private var companions: HashMap<Int, Int>? = null

    /** Whether [n] is a companion object that only the compiler has added. */
    fun isAdded(n: Int): Boolean = companions?.containsValue(n) == true

    /** A node for a companion object that the source of the class at [n] does not have. */
    fun companion(n: Int): Int {
        val all = companions ?: HashMap<Int, Int>().also { companions = it }
        return all.getOrPut(n) {
            val at = size
            kinds = kinds.copyOf(at + 3)
            starts = starts.copyOf(at + 3)
            ends = ends.copyOf(at + 3)
            nexts = nexts.copyOf(at + 3)
            parents = parents.copyOf(at + 3)
            for ((i, kind) in intArrayOf(OBJECT_DECLARATION, MODIFIER_LIST, KW_COMPANION).withIndex()) {
                kinds[at + i] = kind.toShort()
                starts[at + i] = starts[n]
                ends[at + i] = starts[n]
                nexts[at + i] = at + 3
                parents[at + i] = if (i == 0) n else at + i - 1
            }
            size = at + 3
            at
        }
    }

    private fun add(kind: Short, start: Int, end: Int): Int {
        val i = size++
        if (kind.toInt() == ANNOTATION_ENTRY) annotations.add(i) else if (kind.toInt() == ANNOTATION) listed = true
        kinds[i] = kind
        starts[i] = start
        ends[i] = end
        parents[i] = open
        nexts[i] = size
        return i
    }

    override fun token(type: IElementType, start: Int, end: Int) {
        if (hidden > 0) return
        val kind = KindTable.of(type)
        if (kind == DROPPED) return
        if (kind == UNKNOWN) unknown = type.toString() else add(kind, start, end)
    }

    override fun open(type: IElementType, start: Int, end: Int) {
        val kind = KindTable.of(type)
        if (hidden > 0 || kind == DROPPED) { hidden++; return }
        if (kind < 0 && open >= 0) unknown = type.toString()
        open = add(if (kind < 0) 0 else kind, start, end)
    }

    override fun close() {
        if (hidden > 0) { hidden--; return }
        nexts[open] = size
        open = parents[open]
    }

    fun kind(n: Int): Int = if (n < 0) 0 else kinds[n].toInt()
    fun start(n: Int): Int = starts[n]
    fun end(n: Int): Int = ends[n]
    fun next(n: Int): Int = nexts[n]
    fun parent(n: Int): Int = parents[n]
    fun raw(n: Int): String = if (n < 0) "" else text.substring(starts[n], ends[n])
    fun first(n: Int): Int = if (n + 1 < nexts[n]) n + 1 else -1

    inline fun each(n: Int, action: (Int) -> Unit) {
        if (n < 0) return
        var child = n + 1
        val end = next(n)
        while (child < end) {
            action(child)
            child = next(child)
        }
    }

    fun child(n: Int, kind: Int): Int {
        each(n) { if (kind(it) == kind) return it }
        return -1
    }

    fun has(n: Int, kind: Int): Boolean = child(n, kind) >= 0

    fun last(n: Int): Int {
        var result = -1
        each(n) { result = it }
        return result
    }

    fun after(n: Int, kind: Int): Int {
        val at = child(n, kind)
        return if (at >= 0 && next(at) < next(n)) next(at) else -1
    }

    fun children(n: Int, kind: Int): List<Int> {
        if (n < 0) return emptyList()
        var result: ArrayList<Int>? = null
        each(n) { if (kind(it) == kind) (result ?: ArrayList<Int>().also { list -> result = list }).add(it) }
        return result ?: emptyList()
    }

    /** The line of a declaration, which starts after its annotations. */
    fun declared(n: Int): Int {
        each(n) { part ->
            if (kind(part) != MODIFIER_LIST) return line(start(part))
            each(part) { if (kind(it) != ANNOTATION_ENTRY) return line(start(it)) }
        }
        return line(start(n))
    }

    /** The line of a declaration with its annotations, but without its comment. */
    fun annotated(n: Int): Int = line(start(if (first(n) >= 0 && text.startsWith("/*", start(n))) first(n) else n))

    private var names = emptyArray<String?>()

    /** The text of an identifier, or of the identifier a node holds, without its backticks. Equal names are the same object. */
    fun name(n: Int): String {
        if (n < 0) return ""
        if (names.size < size) names = arrayOfNulls(size)
        val names = names
        return names[n] ?: read(n).also { names[n] = it }
    }

    private fun read(n: Int): String {
        val id = if (kind(n) == IDENTIFIER) n else child(n, IDENTIFIER)
        if (id < 0) return if (kind(n) == REFERENCE_EXPRESSION) Names.of(text, starts[n], ends[n]) else ""
        val start = starts[id]
        val end = ends[id]
        return if (text[start] == '`') Names.of(text, start + 1, end - 1) else Names.of(text, start, end)
    }

    fun modifier(n: Int, keyword: Int): Boolean = has(child(n, MODIFIER_LIST), keyword)

    private val lines: IntArray by lazy {
        var result = IntArray(text.length / 32 + 8)
        var count = 1
        var at = text.indexOf('\n')
        while (at >= 0) {
            if (count == result.size) result = result.copyOf(count * 2)
            result[count++] = at + 1
            at = text.indexOf('\n', at + 1)
        }
        result.copyOf(count)
    }

    private var near = 0

    fun line(offset: Int): Int {
        // Most questions are about the line of the last one or one after it.
        val lines = lines
        var line = near
        if (lines[line] <= offset) for (step in 0..2) {
            if (line + 1 == lines.size || offset < lines[line + 1]) { near = line; return line + 1 }
            line++
        }
        return search(lines, offset).also { near = it - 1 }
    }

    private fun search(lines: IntArray, offset: Int): Int {
        val found = lines.binarySearch(offset)
        return if (found >= 0) found + 1 else -found - 1
    }
}

/** The character of an escape in a string or character literal. */
internal fun escape(text: String): Char = when (text.getOrNull(1)) {
    't' -> '\t'; 'b' -> '\b'; 'n' -> '\n'; 'r' -> '\r'; '\'' -> '\''; '"' -> '"'; '\\' -> '\\'; '$' -> '$'
    'u' -> text.drop(2).takeIf { it.length == 4 }?.toIntOrNull(16)?.toChar() ?: decline("malformed escape")
    else -> decline("malformed escape")
}
