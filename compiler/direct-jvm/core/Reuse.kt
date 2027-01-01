package org.jetbrains.kotlin.direct

import java.util.BitSet

/**
 * The [classes] of a module, with what the next compilation of it can take
 * over: the trees of the [files] that are still the same, and their classes too
 * if no change in another file means anything for them. Two compilations with
 * one [key] differ in nothing but those files and the class path, of which it
 * knows the answers to the [inquiries].
 */
class Compiled internal constructor(val classes: Map<String, ByteArray>, internal val key: Any?, inquiries: Inquiries?, internal val files: List<CompiledFile>) {
    /** The answers of the class path that the classes come from, or later ones that mean the same for them. */
    internal var inquiries = inquiries
        internal set
    private val headers = HashMap<String, ClassFile>()
    internal val known = files.associateBy { it.ast.file }

    /** How many characters the sources have, which the memory for all of it goes with. */
    val size: Int get() = files.sumOf { it.ast.text.length }

    /** The declarations of the class [name]. */
    internal fun header(name: String): ClassFile = headers.getOrPut(name) { ClassFile(classes.getValue("$name.class")) }
}

/** The names of the [classes] that come from one file of the source set [home], and the paths of the files that it [expands]. */
internal class CompiledFile(val ast: Ast, val home: String?, val classes: Set<String>, val expands: Set<String>)

/**
 * What the files of a module say about their declarations, without the code
 * that no other file sees. All that code knows of another file starts with a
 * name that it mentions. So a declaration is another one if its text is, or if
 * it mentions the name of one that is.
 */
internal class Outline(private val ast: Ast) {
    /** A declaration with a [name]. Only the file can see it if it [isPrivate]. */
    class Part(val name: String, val owner: Part?, val kind: Int, val isPrivate: Boolean) {
        /** Where its text is. */
        val nodes = ArrayList<Int>(1)
        val references = HashSet<String>()
        var isSealed = false
        var isFunctional = false

        /** Whether other classes can have its members. */
        var isOpen = false

        /** The names in the list of supertypes. */
        var supers: Set<String> = emptySet()
        private val path: String = (owner?.path ?: "") + "/" + name

        /** What two versions of it have in common. */
        val key: String = "$path $kind $isPrivate"
        val isClass get() = kind == CLASS || kind == OBJECT_DECLARATION
        val isAlias get() = kind == TYPEALIAS || kind == IMPORT_DIRECTIVE

        /** Whether it is a name for something that belongs to the file, or to one class. */
        val isLocal get() = kind == IMPORT_DIRECTIVE || kind == CLASS_INITIALIZER
    }

    val parts = ArrayList<Part>()

    /** The bodies of functions and accessors that no other file sees, in the order of the source. */
    val bodies = ArrayList<Int>()

    /** The nodes that belong to another part than what is around them, or to none. */
    private val apart = BitSet()

    /** All names in the file, and those of supertypes, local classes included. */
    val words = HashSet<String>()
    val bases = HashSet<String>()

    /** The functions, local ones too, named like those that make arrays. The argument of an annotation can call these unless the module has one. */
    val arrays = HashSet<String>()
    private val byReference = HashMap<String, ArrayList<Part>>()

    init {
        members(0, null)
        for (i in ast.children(ast.child(0, IMPORT_LIST), IMPORT_DIRECTIVE)) {
            val names = ast.raw(i).split(Changes.SPLIT)
            words += names
            if (ast.has(i, IMPORT_ALIAS)) part(names.last { it.isNotEmpty() }, null, i, IMPORT_DIRECTIVE, true).references += names
        }
        for (i in 0 until ast.next(0)) {
            val name = word(i) ?: continue
            words.add(name)
            if (name.endsWith("rrayOf") || name == "emptyArray") ast.parent(i).let { if (ast.kind(it) == FUNCTION || ast.kind(it) == PROPERTY) arrays.add(name) }
        }
        for (i in 0 until ast.next(0)) if (ast.kind(i) == SUPER_TYPE_LIST) bases += names(i)
        for (p in parts) {
            visit(p) { n -> if (!declares(n)) word(n)?.let(p.references::add) }
            for (name in p.references) byReference.getOrPut(name) { ArrayList(1) }.add(p)
        }
    }

    fun mentioning(name: String): List<Part> = byReference[name].orEmpty()

    /** What the part says, without blanks and comments. */
    fun text(p: Part): String = buildString { p.nodes.forEach { write(it, true, this) } }

    /** What is about the file as a whole. */
    fun frame(): String = buildString { for (kind in intArrayOf(PACKAGE_DIRECTIVE, FILE_ANNOTATION_LIST)) for (n in ast.children(0, kind)) write(n, true, this) }

    /** The imports that give no other name. */
    fun imports(): Set<String> = ast.children(ast.child(0, IMPORT_LIST), IMPORT_DIRECTIVE).filter { !ast.has(it, IMPORT_ALIAS) }.mapTo(HashSet()) { ast.raw(it).trim().removeSuffix(";").trim() }

    private fun write(n: Int, top: Boolean, out: StringBuilder) {
        if (!top && apart[n]) { out.append('~'); return }
        out.append((ast.kind(n) + ' '.code).toChar())
        if (ast.next(n) == n + 1) out.append(ast.raw(n)) else ast.each(n) { write(it, false, out) }
        out.append('\u0000')
    }

    private inline fun visit(p: Part, action: (Int) -> Unit) {
        for (top in p.nodes) {
            var i = top
            while (i < ast.next(top)) if (i != top && apart[i]) i = ast.next(i) else action(i++)
        }
    }

    /** The word that is all of a node. */
    private fun word(n: Int): String? {
        if (ast.next(n) != n + 1 || ast.start(n) == ast.end(n)) return null
        val kind = ast.kind(n)
        if (kind == IDENTIFIER || kind == REFERENCE_EXPRESSION) return ast.name(n)
        if (kind == LITERAL_STRING_TEMPLATE_ENTRY) return null
        return if (ast.text[ast.start(n)].let { it.isLetter() || it == '_' || it == '`' }) ast.raw(n).replace("`", "") else null
    }

    private fun names(n: Int): List<String> = (n until ast.next(n)).mapNotNull { word(it) }

    private fun declares(n: Int): Boolean = ast.kind(n) == IDENTIFIER && ast.kind(ast.parent(n)) in declarations

    private fun part(name: String, owner: Part?, n: Int, kind: Int, isPrivate: Boolean = owner?.isPrivate == true || ast.modifier(n, KW_PRIVATE)): Part {
        if (n > 0) apart.set(n)
        return Part(name, owner, kind, isPrivate).also { it.nodes.add(n); parts.add(it) }
    }

    private fun members(parent: Int, owner: Part?) {
        val initial = ArrayList<Int>()
        val open = ArrayList<Part>()
        ast.each(parent) { n ->
            when (val kind = ast.kind(n)) {
                CLASS, OBJECT_DECLARATION -> {
                    val companion = ast.modifier(n, KW_COMPANION)
                    val p = part(ast.name(n).ifEmpty { "Companion" }, owner, n, kind)
                    val isInterface = ast.has(n, KW_INTERFACE)
                    p.isSealed = ast.modifier(n, KW_SEALED)
                    p.isFunctional = isInterface && ast.modifier(n, KW_FUN)
                    p.isOpen = isInterface || p.isSealed || ast.modifier(n, KW_OPEN) || ast.modifier(n, KW_ABSTRACT)
                    val supers = ast.child(n, SUPER_TYPE_LIST)
                    if (supers >= 0) p.supers = names(supers).toHashSet()
                    // The name of the class also stands for the companion.
                    if (companion) owner?.nodes?.add(n)
                    members(ast.child(n, CLASS_BODY), p)
                }
                FUNCTION -> { part(ast.name(n), owner, n, kind); hide(n) }
                PROPERTY -> {
                    val p = part(ast.name(n), owner, n, kind)
                    hide(n)
                    val value = value(n)
                    if (value >= 0) initial.add(value)
                    if (value >= 0 && !typed(n, IDENTIFIER)) open.add(p)
                }
                SECONDARY_CONSTRUCTOR -> {
                    part(owner!!.name, owner, n, kind)
                    ast.child(n, BLOCK).let { if (it >= 0) apart.set(it) }
                }
                TYPEALIAS -> part(ast.name(n), owner, n, kind)
                CLASS_INITIALIZER -> { apart.set(n); initial.add(n) }
                ENUM_ENTRY -> ast.each(ast.child(n, CLASS_BODY)) { if (ast.kind(it) == FUNCTION || ast.kind(it) == PROPERTY) hide(it) }
            }
        }
        // What the initializers before a property check can decide on the type that it gets.
        if (owner != null && open.isNotEmpty() && initial.size > 1) {
            val p = Part("\u0000" + owner.key, owner, CLASS_INITIALIZER, true)
            p.nodes += initial
            parts.add(p)
            for (o in open) o.references.add(p.name)
        }
    }

    /** What gives the property its value, other than an accessor. */
    private fun value(n: Int): Int {
        val delegate = ast.child(n, PROPERTY_DELEGATE)
        return if (delegate >= 0) ast.last(delegate) else ast.after(n, EQ)
    }

    /** Takes out the code of a function or property that says nothing about it. */
    private fun hide(n: Int) {
        if (ast.modifier(n, KW_INLINE)) return
        if (ast.kind(n) == FUNCTION) return body(n, typed(n, VALUE_PARAMETER_LIST))
        val typed = typed(n, IDENTIFIER)
        if (typed && !ast.modifier(n, KW_CONST)) value(n).let { if (it >= 0) apart.set(it) }
        for (a in ast.children(n, PROPERTY_ACCESSOR)) if (!ast.modifier(a, KW_INLINE)) body(a, typed || ast.has(a, KW_SET) || ast.has(a, TYPE_REFERENCE))
    }

    /** Whether the declaration has a type behind its part of the kind [name]. */
    private fun typed(n: Int, name: Int): Boolean {
        val at = ast.child(n, name)
        ast.each(n) { if (it > at && ast.kind(it) == TYPE_REFERENCE) return true }
        return false
    }

    private fun body(n: Int, typed: Boolean) {
        val block = ast.child(n, BLOCK)
        // A contract is part of what the function says about itself.
        val body = if (block >= 0) block.takeIf { contractCall(ast, it) < 0 } ?: -1 else if (typed) ast.after(n, EQ) else -1
        // The name decides whether the property has a field.
        if (body < 0 || ast.kind(n) == PROPERTY_ACCESSOR && (body until ast.next(body)).any { word(it) == "field" }) return
        apart.set(body)
        bodies.add(body)
    }

    private companion object {
        val declarations = KindSet(CLASS, FUNCTION, PROPERTY, OBJECT_DECLARATION, TYPEALIAS, ENUM_ENTRY, TYPE_PARAMETER, VALUE_PARAMETER, DESTRUCTURING_DECLARATION_ENTRY)
    }
}

/** Finds the files that [trees] and the [library] make different from those [before]. [java] has the names in the Java files of the module. */
internal class Changes(private val before: Compiled, private val trees: List<Ast>, private val java: Set<String>, private val library: LibraryChanges?) {
    private class Unknown : RuntimeException(null, null, false, false)

    private val places = HashMap<String, Int>()
    private val outdated = HashSet<Int>()

    /** The names that are new, gone or mean something else, and those that do in one file. */
    private val names = HashSet<String>()
    private val own = HashSet<Pair<String, Int>>()
    private val inherited = HashSet<String>()
    private val done = HashSet<Outline.Part>()
    private val waiting = ArrayDeque<() -> Unit>()
    private val outlines by lazy(LazyThreadSafetyMode.NONE) { trees.map { it.outline } }

    /** The places of the files whose classes can change, or null if that can be most of them. */
    fun find(): Set<Int>? {
        trees.forEachIndexed { i, tree -> places[tree.file] = i }
        try {
            trees.forEachIndexed { i, tree ->
                val old = before.known[tree.file]?.ast
                if (old === tree) return@forEachIndexed
                outdated.add(i)
                compare(old?.outline, tree.outline, i)
            }
            for ((path, file) in before.known) if (path !in places) compare(file.ast.outline, null, -1)
            // A package is there with its first file, and with that of one below it.
            val old = packages(before.files.map { it.ast })
            val new = packages(trees)
            for (name in (old - new) + (new - old)) change(name.substringAfterLast('.'))
            library?.names?.forEach(::change)
            library?.bases?.forEach(::inherit)
            while (true) {
                waiting.removeFirstOrNull()?.invoke() ?: break
                if (isMost()) return null
            }
        } catch (_: Unknown) {
            return null
        }
        // Such a file has copies of code that is now on other lines.
        while (true) {
            val changed = outdated.mapTo(HashSet()) { trees[it].file }
            val next = trees.indices.filter { it !in outdated && before.known.getValue(trees[it].file).expands.any { file -> file in changed || file !in places } }
            if (next.isEmpty()) break
            outdated += next
        }
        return outdated.takeIf { !isMost() }
    }

    private fun packages(trees: List<Ast>): Set<String> {
        val result = HashSet<String>()
        for (name in trees.mapTo(HashSet()) { it.raw(it.child(0, PACKAGE_DIRECTIVE)).removePrefix("package").filterNot(Char::isWhitespace).removeSuffix(";") }) {
            var n = name
            while (n.isNotEmpty() && result.add(n)) n = n.substringBeforeLast('.', "")
        }
        return result
    }

    /** The rest would not save what it takes to go through the declarations of all files. */
    private fun isMost() = trees.sumOf { it.size } <= 2 * outdated.sumOf { trees[it].size }

    private fun compare(old: Outline?, new: Outline?, place: Int) {
        if (old == null || new == null) {
            val one = old ?: new!!
            if ("JvmMultifileClass" in one.frame() || one.arrays.isNotEmpty()) throw Unknown()
            for (p in one.parts) if (!p.isLocal) change(p, place, false)
            return
        }
        if (old.frame() != new.frame() || old.arrays != new.arrays) throw Unknown()
        val a = old.imports()
        val b = new.imports()
        for (i in (a - b) + (b - a)) {
            val name = i.substringAfterLast('.')
            if (!isWritten(name)) throw Unknown()
            change(name, place)
        }
        fun group(o: Outline) = o.parts.groupBy { it.key }
        val before = group(old)
        val after = group(new)
        for (key in before.keys + after.keys) {
            val x = before[key].orEmpty()
            val y = after[key].orEmpty()
            val stays = x.size == y.size
            if (stays && x.map(old::text).sorted() == y.map(new::text).sorted()) continue
            for (p in x + y) change(p, place, stays)
        }
        // A sealed class lists those below it in the order of the source.
        fun order(o: Outline, other: Map<String, *>) = o.parts.filter { it.supers.isNotEmpty() && it.key in other }
        val first = order(old, after)
        val second = order(new, before)
        if (first.map { it.key } != second.map { it.key }) for (p in second) change(p, place, true)
    }

    /** A declaration of the file at [place] is not what it was. It [stays] if there still is one of this name. */
    private fun change(p: Outline.Part, place: Int, stays: Boolean) {
        if (!done.add(p)) return
        if (p.isLocal || p.isPrivate && stays) change(p.name, place) else change(p.name)
        for (name in p.supers) sealed(name, HashSet())
        // What is asked of a class can be about those around it.
        if (p.isClass && place >= 0) for (q in outlines[place].parts) if (q.isClass && q.owner === p) change(q, place, true)
        val owner = p.owner ?: return
        if (p.isPrivate || p.kind == CLASS_INITIALIZER || !owner.isOpen) return
        if (owner.isFunctional) change(owner, place, true)
        inherit(owner.name)
    }

    /** One class more or less, or another one, below a sealed class is a change of that. */
    private fun sealed(name: String, seen: HashSet<String>) {
        if (!seen.add(name)) return
        for (o in outlines) for (p in o.parts) if (p.name == name) {
            if (p.isSealed) change(name) else if (p.isAlias) for (n in p.references) sealed(n, seen)
        }
    }

    private fun change(name: String) {
        if (!names.add(name)) return
        if (!isWritten(name) || name in java) throw Unknown()
        waiting.add {
            outlines.forEachIndexed { i, o ->
                if (name in o.words) outdated.add(i)
                for (p in o.mentioning(name)) change(p, i, true)
            }
        }
        // Kotlin code can use the methods of Java as a property.
        for (prefix in listOf("get", "set")) if (name.startsWith(prefix) && name.length > 3 && !name[3].isLowerCase()) {
            change(name[3].lowercase() + name.substring(4))
            change(name.substring(3).let { rest -> rest.takeWhile { it.isUpperCase() }.let { if (it.length > 1 && it.length < rest.length) it.dropLast(1).lowercase() + rest.drop(it.length - 1) else it.lowercase() + rest.drop(it.length) } })
        }
    }

    private fun change(name: String, place: Int) {
        if (!own.add(name to place)) return
        if (name in unwritten || component.matches(name)) throw Unknown()
        if (place >= 0) waiting.add { for (p in outlines[place].mentioning(name)) change(p, place, true) }
    }

    /** The classes below [name] have other members. */
    private fun inherit(name: String) {
        if (!inherited.add(name)) return
        if (name in java) throw Unknown()
        waiting.add {
            outlines.forEachIndexed { i, o ->
                if (name in o.bases) outdated.add(i)
                for (p in o.parts) if (name in p.supers || p.isAlias && name in p.references) inherit(p.name)
            }
        }
    }

    companion object {
        /** What is between names. */
        val SPLIT = Regex("[^\\p{L}\\p{Nl}\\p{Nd}_]+")

        /** The names by which code calls functions without writing them. */
        private val unwritten = operators.keys + setOf("invoke", "get", "set", "of", "toString", "hashCode", "emptyArray")
        private val component = Regex("component\\d+|\\w*rrayOf")

        /** Whether all code that uses something of this [name] mentions it. */
        fun isWritten(name: String) = isPlain(name) && name !in unwritten && !component.matches(name)
        private fun isPlain(name: String) = name.startsWith("\u0000") || name.isNotEmpty() && name.all { it.isLetterOrDigit() || it == '_' }
    }
}
