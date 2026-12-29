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
 * One file as a flat preorder tree. Node 0 is the file. Punctuation is
 * dropped, so the children of a node are its operands in source order.
 */
class Ast(val file: String, val text: String, parser: DirectParser) : SyntaxSink {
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

    /** The annotation entries of the whole file. */
    val annotations = ArrayList<Int>(0)

    init {
        try {
            parser.parse(text, this)
        } catch (e: IllegalArgumentException) {
            decline("syntax: ${e.message}")
        }
        unknown?.let { decline("syntax node $it") }
    }

    override fun begin(capacity: Int) {
        kinds = ShortArray(capacity)
        starts = IntArray(capacity)
        ends = IntArray(capacity)
        nexts = IntArray(capacity)
        parents = IntArray(capacity)
    }

    private fun add(kind: Short, start: Int, end: Int): Int {
        val i = size++
        if (kind.toInt() == ANNOTATION_ENTRY) annotations.add(i)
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

    /** The text of an identifier, or of the identifier a node holds, without its backticks. */
    fun name(n: Int): String {
        val id = if (kind(n) == IDENTIFIER) n else child(n, IDENTIFIER)
        if (id < 0) return if (kind(n) == REFERENCE_EXPRESSION) raw(n) else ""
        val start = starts[id]
        val end = ends[id]
        return if (text[start] == '`') text.substring(start + 1, end - 1) else text.substring(start, end)
    }

    fun modifier(n: Int, keyword: Int): Boolean = has(child(n, MODIFIER_LIST), keyword)

    private val lines: IntArray by lazy {
        var count = 1
        for (c in text) if (c == '\n') count++
        val result = IntArray(count)
        var line = 1
        for (i in text.indices) if (text[i] == '\n') result[line++] = i + 1
        result
    }

    fun line(offset: Int): Int {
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
