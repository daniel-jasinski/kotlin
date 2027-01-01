package org.jetbrains.kotlin.direct

/**
 * The [classes] of a module, with what the next compilation of it can take
 * over: the trees of the [files] that are still the same, and their classes too
 * if a change in another file tells them nothing. Two compilations with one
 * [key] differ in nothing but those files.
 */
class Compiled internal constructor(val classes: Map<String, ByteArray>, internal val key: Any?, internal val files: List<CompiledFile>) {
    private val headers = HashMap<String, ClassFile>()

    /** How many characters the sources have, which the memory for all of it goes with. */
    val size: Int get() = files.sumOf { it.ast.text.length }

    /** The declarations of the class [name]. */
    internal fun header(name: String): ClassFile = headers.getOrPut(name) { ClassFile(classes.getValue("$name.class")) }

    /**
     * The places of the files whose classes [trees] change, or null if that
     * can be any. No other file sees what is different in them, but it can have
     * copies of code that is now on other lines.
     */
    internal fun outdated(trees: List<Ast>): Set<Int>? {
        val changed = trees.indices.filter { trees[it] !== files[it].ast }
        if (changed.any { !Outline.isSame(files[it].ast, trees[it]) }) return null
        val result = HashSet(changed)
        while (true) {
            val next = files.indices.filter { it !in result && files[it].expands.any(result::contains) }
            if (next.isEmpty()) break
            result += next
        }
        // The rest would not save what it takes to go through the declarations of all files.
        return result.takeIf { trees.sumOf { it.size } > 2 * it.sumOf { i -> trees[i].size } }
    }
}

/** The names of the [classes] that come from one file, and the places of the files that it [expands]. */
internal class CompiledFile(val ast: Ast, val classes: Set<String>, val expands: Set<Int>)

/** Compares what two versions of a file tell to other files. */
internal object Outline {
    /** The names by which code calls functions without writing them. */
    private val unwritten = operators.keys + setOf("invoke", "get", "set", "of")
    private val component = Regex("component\\d+")

    /** How the functions are named that make arrays, which the argument of an annotation can call unless the module has one too. */
    private fun makesArray(name: String) = name == "emptyArray" || name.endsWith("rrayOf")

    /**
     * Whether the files only differ in bodies that other files cannot see, and
     * in imports that nothing else in the file needs.
     */
    fun isSame(before: Ast, after: Ast): Boolean {
        val a = hidden(before)
        val b = hidden(after)
        if (a.size != b.size) return false
        var i = 0
        var j = 0
        var from = 0
        var to = 0
        var at = 0
        // The trees around the bodies have the same nodes, and the text around them is the same.
        while (i < before.next(0) || j < after.next(0)) {
            val body = a.getOrNull(at)
            if (body != i) {
                if (i >= before.next(0) || j >= after.next(0) || b.getOrNull(at) == j || before.kind(i) != after.kind(j)) return false
                i++
                j++
                continue
            }
            if (b[at] != j || before.kind(i) != after.kind(j) || before.start(i) - from != after.start(j) - to || !before.text.regionMatches(from, after.text, to, before.start(i) - from)) return false
            from = before.end(i)
            to = after.end(j)
            i = before.next(i)
            j = after.next(j)
            at++
        }
        if (before.text.length - from != after.text.length - to || !before.text.regionMatches(from, after.text, to, before.text.length - from)) return false
        val calls = callables(before)
        val others = callables(after)
        if (calls.any { makesArray(it) && it !in others } || others.any { makesArray(it) && it !in calls }) return false
        return areSame(before, after, b)
    }

    private fun callables(ast: Ast): Set<String> = (0 until ast.next(0)).filter { ast.kind(it) == FUNCTION || ast.kind(it) == PROPERTY }.mapTo(HashSet()) { ast.name(it) }

    /** Whether the imports are the same but for names that only the [bodies] can use. */
    private fun areSame(before: Ast, after: Ast, bodies: List<Int>): Boolean {
        val a = imports(before)
        val b = imports(after)
        if (a == b) return true
        val changed = a - b + (b - a)
        // One with a new name also hides the old one.
        if (changed.any { ' ' in it.removePrefix("import ") || '`' in it }) return false
        val names = changed.map { it.substringAfterLast('.').removeSuffix(";") }
        if (names.any { it == "*" || it in unwritten || component.matches(it) }) return false
        val different = names.toSet()
        var i = 0
        var at = 0
        while (i < after.next(0)) {
            if (bodies.getOrNull(at) == i) { at++; i = after.next(i); continue }
            if ((after.kind(i) == IDENTIFIER || after.kind(i) == REFERENCE_EXPRESSION) && after.name(i) in different) return false
            i++
        }
        return true
    }

    private fun imports(ast: Ast): Set<String> = ast.children(ast.child(0, IMPORT_LIST), IMPORT_DIRECTIVE).mapTo(HashSet()) { ast.raw(it).trim() }

    /** The nodes that no other file sees, in the order of the source: the imports and the bodies of functions and accessors with a type of their own. */
    fun hidden(ast: Ast): List<Int> {
        val found = ArrayList<Int>()
        ast.child(0, IMPORT_LIST).let { if (it >= 0) found.add(it) }
        members(ast, 0, found)
        return found
    }

    private fun members(ast: Ast, parent: Int, found: ArrayList<Int>): Unit = ast.each(parent) { n ->
        when (ast.kind(n)) {
            CLASS, OBJECT_DECLARATION -> ast.child(n, CLASS_BODY).let { if (it >= 0) members(ast, it, found) }
            FUNCTION -> if (!ast.modifier(n, KW_INLINE)) body(ast, n, typed(ast, n, VALUE_PARAMETER_LIST), found)
            PROPERTY -> if (!ast.modifier(n, KW_INLINE)) {
                val typed = typed(ast, n, IDENTIFIER)
                for (a in ast.children(n, PROPERTY_ACCESSOR)) if (!ast.modifier(a, KW_INLINE)) body(ast, a, typed || ast.has(a, KW_SET) || ast.has(a, TYPE_REFERENCE), found) { !mentionsField(ast, it) }
            }
        }
    }

    /** Whether the declaration has a type behind its part of the kind [name]. */
    private fun typed(ast: Ast, n: Int, name: Int): Boolean {
        val at = ast.child(n, name)
        ast.each(n) { if (it > at && ast.kind(it) == TYPE_REFERENCE) return true }
        return false
    }

    private inline fun body(ast: Ast, n: Int, typed: Boolean, found: ArrayList<Int>, fits: (Int) -> Boolean = { true }) {
        val block = ast.child(n, BLOCK)
        // A contract is part of what the function says about itself.
        val body = if (block >= 0) block.takeIf { contractCall(ast, it) < 0 } ?: -1 else if (typed) ast.after(n, EQ) else -1
        if (body >= 0 && fits(body)) found.add(body)
    }

    /** The name decides whether the property has a field. */
    private fun mentionsField(ast: Ast, n: Int): Boolean = (n until ast.next(n)).any { (ast.kind(it) == REFERENCE_EXPRESSION || ast.kind(it) == IDENTIFIER) && ast.name(it) == "field" }
}
