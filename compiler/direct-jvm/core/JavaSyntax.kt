package org.jetbrains.kotlin.direct

import org.jetbrains.org.objectweb.asm.Opcodes

/** An annotation as written. The arguments are the text from [args] on, or absent when that is negative. */
class JavaNote(val name: String, val args: Int)

sealed class JavaType {
    var notes: List<JavaNote> = emptyList()
}
class JavaPrimitive(val code: Char) : JavaType()
class JavaArray(val element: JavaType) : JavaType()
class JavaNamed(val parts: List<JavaPart>) : JavaType()
/** `*`, or `+` and `-` with a bound. */
class JavaWildcard(val kind: Char, val bound: JavaType?) : JavaType()
class JavaPart(val name: String, val args: List<JavaType>?)

class JavaTypeParam(val name: String, val bounds: List<JavaType>)
class JavaImport(val path: String, val star: Boolean, val static: Boolean)
class JavaParam(val name: String, val type: JavaType, val notes: List<JavaNote>, val vararg: Boolean)

/** A method, or a constructor, which has no [result]. */
class JavaMethod(
    val name: String, val access: Int, val notes: List<JavaNote>, val typeParams: List<JavaTypeParam>, val params: List<JavaParam>,
    val result: JavaType?, val hasDefault: Boolean,
)

/** A field. The initializer is the text from [start] on, or absent when that is negative. An enum entry has no [type]. */
class JavaField(val name: String, val access: Int, val notes: List<JavaNote>, val type: JavaType?, val start: Int)

/** A class as written, without the bodies of its methods. */
class JavaDeclaration(val file: JavaFile, val name: String, val outer: JavaDeclaration?, val kind: Kind, val access: Int, val notes: List<JavaNote>) {
    enum class Kind { CLASS, INTERFACE, ENUM, ANNOTATION, RECORD }

    var typeParams: List<JavaTypeParam> = emptyList()
    var superclass: JavaType? = null
    var interfaces: List<JavaType> = emptyList()
    var permits: List<JavaType>? = null
    var sealed = false
    var components: List<JavaParam> = emptyList()
    val fields = ArrayList<JavaField>()
    val methods = ArrayList<JavaMethod>()
    val nested = ArrayList<JavaDeclaration>()

    /** A record whose canonical constructor is written without its parameters. */
    var compact = -1

    val isInterface: Boolean get() = kind == Kind.INTERFACE || kind == Kind.ANNOTATION
    val isStatic: Boolean get() = access and Opcodes.ACC_STATIC != 0
    val jvmName: String = if (outer != null) outer.jvmName + "$" + name else if (file.pack.isEmpty()) name else file.pack + "/" + name
}

/**
 * The declarations of a Java source file. Only headers and the places of
 * constant expressions are read, and everything in braces is skipped. What
 * this parser does not know is refused. That a file is valid Java is for the
 * Java compiler to say.
 */
class JavaFile(source: String) {
    /** The text without comments in the way: `\u` escapes are gone, as the language replaces them first. */
    val text: String = if ("\\u" in source) unescaped(source) else source
    var pack: String = ""
        private set
    var packageNotes: List<JavaNote> = emptyList()
        private set
    val imports = ArrayList<JavaImport>()
    val classes = ArrayList<JavaDeclaration>()

    private var start = 0
    private var end = 0
    private var kind = ' '

    init {
        next()
        val notes = notes()
        if (isWord("package")) {
            packageNotes = notes
            next()
            pack = path().replace('.', '/')
            expect(';')
        }
        while (isWord("import") || at(';')) {
            if (accept(';')) continue
            next()
            val static = acceptWord("static")
            var name = word()
            var star = false
            while (accept('.')) if (accept('*')) star = true else name += "/" + word()
            expect(';')
            imports.add(JavaImport(name, star, static))
        }
        var first = if (packageNotes.isEmpty()) notes else emptyList()
        while (kind != EOF) {
            if (accept(';')) continue
            if (pack.isEmpty() && (isWord("module") || isWord("open")) && classes.isEmpty() && peekWord()) decline("Java module declaration")
            declaration(modifiers(first), null)?.let { classes.add(it) } ?: decline("Java declaration outside a class")
            first = emptyList()
        }
    }

    // ---- tokens ----

    /** Moves to the next token: a word, a number, a literal or one character of anything else. */
    private fun next() {
        start = skipBlank(text, end)
        if (start >= text.length) { kind = EOF; end = start; return }
        val c = text[start]
        end = start + 1
        kind = when {
            Character.isJavaIdentifierStart(c) || Character.isHighSurrogate(c) -> {
                while (end < text.length && (Character.isJavaIdentifierPart(text[end]) || Character.isSurrogate(text[end]))) end++
                WORD
            }
            c == '"' || c == '\'' -> { end = skipQuoted(text, start); LITERAL }
            c in '0'..'9' -> { while (end < text.length && (Character.isJavaIdentifierPart(text[end]) || text[end] == '.')) end++; LITERAL }
            else -> c
        }
    }

    private fun at(c: Char) = kind == c
    private fun accept(c: Char): Boolean = (kind == c).also { if (it) next() }
    private fun expect(c: Char) { if (!accept(c)) fail() }
    private fun isWord(w: String) = kind == WORD && end - start == w.length && text.startsWith(w, start)
    private fun acceptWord(w: String): Boolean = isWord(w).also { if (it) next() }
    private fun word(): String {
        if (kind != WORD) fail()
        return text.substring(start, end).also { next() }
    }
    private fun fail(): Nothing = decline("Java syntax at ${text.substring(minOf(start, text.length), minOf(start + 20, text.length)).lineSequence().firstOrNull().orEmpty()}")

    /** Whether a word follows the current token. */
    private fun peekWord(): Boolean = skipBlank(text, end).let { it < text.length && Character.isJavaIdentifierStart(text[it]) }
    private fun peek(): Char = skipBlank(text, end).let { if (it < text.length) text[it] else EOF }

    private fun path(): String {
        val sb = StringBuilder(word())
        while (accept('.')) sb.append('.').append(word())
        return sb.toString()
    }

    /** Moves behind the bracket that closes the current one. */
    private fun skipGroup() {
        end = skipGroup(text, start)
        next()
    }

    // ---- modifiers ----

    private class Modifiers(var access: Int, val notes: ArrayList<JavaNote>) {
        var default = false
        var sealed = false
    }

    private fun note(): JavaNote {
        val name = path()
        if (!at('(')) return JavaNote(name, -1)
        val from = start + 1
        skipGroup()
        return JavaNote(name, from)
    }

    private fun notes(): List<JavaNote> {
        if (!at('@') || isAnnotationClass()) return emptyList()
        val result = ArrayList<JavaNote>(1)
        while (at('@') && !isAnnotationClass()) { next(); result.add(note()) }
        return result
    }

    private fun isAnnotationClass(): Boolean {
        if (!at('@')) return false
        val i = skipBlank(text, end)
        return text.startsWith("interface", i) && (i + 9 >= text.length || !Character.isJavaIdentifierPart(text[i + 9]))
    }

    private fun modifiers(first: List<JavaNote> = emptyList()): Modifiers {
        val result = Modifiers(0, ArrayList(first))
        while (true) {
            if (at('@') && !isAnnotationClass()) { next(); result.notes.add(note()); continue }
            if (kind != WORD) return result
            val flag = when (text.substring(start, end)) {
                "public" -> Opcodes.ACC_PUBLIC
                "protected" -> Opcodes.ACC_PROTECTED
                "private" -> Opcodes.ACC_PRIVATE
                "static" -> Opcodes.ACC_STATIC
                "abstract" -> Opcodes.ACC_ABSTRACT
                "final" -> Opcodes.ACC_FINAL
                "native" -> Opcodes.ACC_NATIVE
                "synchronized", "strictfp" -> 0
                "transient" -> Opcodes.ACC_TRANSIENT
                "volatile" -> Opcodes.ACC_VOLATILE
                "default" -> { result.default = true; 0 }
                "sealed" -> if (peekWord()) { result.sealed = true; 0 } else return result
                "non" -> if (text.startsWith("-sealed", end)) { end += 7; 0 } else return result
                else -> return result
            }
            result.access = result.access or flag
            next()
        }
    }

    // ---- types ----

    private fun primitive(): Char? = when (text.substring(start, end)) {
        "int" -> 'I'; "long" -> 'J'; "short" -> 'S'; "byte" -> 'B'; "char" -> 'C'; "boolean" -> 'Z'; "float" -> 'F'; "double" -> 'D'; "void" -> 'V'
        else -> null
    }

    /** A type with its annotations. In front of an array they belong to the innermost element. */
    private fun type(): JavaType {
        val before = notes()
        if (kind != WORD) fail()
        val code = primitive()
        val element: JavaType
        if (code != null) { next(); element = JavaPrimitive(code) } else {
            val parts = ArrayList<JavaPart>(1)
            do {
                if (parts.isNotEmpty() && notes().isNotEmpty()) decline("annotation inside a Java type")
                val name = word()
                parts.add(JavaPart(name, if (at('<')) typeArguments() else null))
            } while (at('.') && !text.startsWith("..", end) && accept('.'))
            element = JavaNamed(parts)
        }
        element.notes = before
        return dimensions(element)
    }

    private fun dimensions(element: JavaType): JavaType {
        // The brackets are written from the outside in.
        val levels = ArrayList<List<JavaNote>>(0)
        while (true) {
            val notes = if (at('@') && !isAnnotationClass()) notes() else emptyList()
            if (!at('[')) { if (notes.isNotEmpty()) decline("annotation inside a Java type"); break }
            next()
            expect(']')
            levels.add(notes)
        }
        var type = element
        for (notes in levels.asReversed()) type = JavaArray(type).also { it.notes = notes }
        return type
    }

    private fun typeArguments(): List<JavaType> {
        expect('<')
        val result = ArrayList<JavaType>(2)
        if (accept('>')) decline("Java diamond in a type")
        do {
            val notes = if (at('@')) notes() else emptyList()
            if (accept('?')) {
                val wildcard = if (acceptWord("extends")) JavaWildcard('+', type()) else if (acceptWord("super")) JavaWildcard('-', type()) else JavaWildcard('*', null)
                wildcard.notes = notes
                result.add(wildcard)
            } else result.add(type().also { if (notes.isNotEmpty()) element(it).notes = notes })
        } while (accept(','))
        expect('>')
        return result
    }

    private fun element(t: JavaType): JavaType = if (t is JavaArray) element(t.element) else t

    private fun typeParameters(): List<JavaTypeParam> {
        if (!accept('<')) return emptyList()
        val result = ArrayList<JavaTypeParam>(2)
        do {
            if (notes().isNotEmpty()) decline("annotation of a Java type parameter")
            val name = word()
            val bounds = ArrayList<JavaType>(1)
            if (acceptWord("extends")) do bounds.add(type()) while (accept('&'))
            result.add(JavaTypeParam(name, bounds))
        } while (accept(','))
        expect('>')
        return result
    }

    private fun types(): List<JavaType> {
        val result = ArrayList<JavaType>(2)
        do result.add(type()) while (accept(','))
        return result
    }

    // ---- declarations ----

    /** The class that starts here, or null if this is another member. */
    private fun declaration(m: Modifiers, outer: JavaDeclaration?): JavaDeclaration? {
        val kind = when {
            isAnnotationClass() -> { next(); JavaDeclaration.Kind.ANNOTATION }
            isWord("class") -> JavaDeclaration.Kind.CLASS
            isWord("interface") -> JavaDeclaration.Kind.INTERFACE
            isWord("enum") -> JavaDeclaration.Kind.ENUM
            isWord("record") && isRecord() -> JavaDeclaration.Kind.RECORD
            else -> return null
        }
        next()
        val name = word()
        var access = m.access
        if (outer != null) {
            if (outer.isInterface) access = access or Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC
            if (kind != JavaDeclaration.Kind.CLASS) access = access or Opcodes.ACC_STATIC
        }
        when (kind) {
            JavaDeclaration.Kind.INTERFACE -> access = access or Opcodes.ACC_INTERFACE or Opcodes.ACC_ABSTRACT
            JavaDeclaration.Kind.ANNOTATION -> access = access or Opcodes.ACC_INTERFACE or Opcodes.ACC_ABSTRACT or Opcodes.ACC_ANNOTATION
            JavaDeclaration.Kind.RECORD -> access = access or Opcodes.ACC_FINAL
            JavaDeclaration.Kind.ENUM -> access = access or Opcodes.ACC_ENUM
            JavaDeclaration.Kind.CLASS -> Unit
        }
        val c = JavaDeclaration(this, name, outer, kind, access, m.notes)
        c.sealed = m.sealed
        c.typeParams = typeParameters()
        if (kind == JavaDeclaration.Kind.RECORD) c.components = parameters()
        if (acceptWord("extends")) if (c.isInterface) c.interfaces = types() else c.superclass = type()
        if (acceptWord("implements")) c.interfaces = types()
        if (acceptWord("permits")) c.permits = types()
        expect('{')
        if (kind == JavaDeclaration.Kind.ENUM) entries(c)
        while (!accept('}')) if (!accept(';')) member(c)
        return c
    }

    /** `record` is a name too, for example of a type or a method. */
    private fun isRecord(): Boolean {
        var i = skipBlank(text, end)
        if (i >= text.length || !Character.isJavaIdentifierStart(text[i])) return false
        while (i < text.length && Character.isJavaIdentifierPart(text[i])) i++
        i = skipBlank(text, i)
        return i < text.length && (text[i] == '(' || text[i] == '<')
    }

    private fun entries(c: JavaDeclaration) {
        while (!at(';') && !at('}')) {
            val notes = notes()
            val name = word()
            if (at('(')) skipGroup()
            if (at('{')) skipGroup()
            c.fields.add(JavaField(name, Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL or Opcodes.ACC_ENUM, notes, null, -1))
            if (!accept(',')) break
        }
        if (!at('}')) expect(';')
    }

    private fun member(c: JavaDeclaration) {
        val m = modifiers()
        if (at('{')) { skipGroup(); return }
        declaration(m, c)?.let { c.nested.add(it); return }
        val typeParams = typeParameters()
        if (isWord(c.name) && (peek() == '(' || peek() == '{')) {
            val constructor = word()
            if (at('{')) {
                if (c.kind != JavaDeclaration.Kind.RECORD) fail()
                c.compact = m.access
                skipGroup()
                return
            }
            val params = parameters()
            behind()
            c.methods.add(JavaMethod(constructor, m.access, m.notes, typeParams, params, null, false))
            return
        }
        val type = type()
        val name = word()
        if (at('(')) {
            val params = parameters()
            val result = dimensions(type)
            var access = m.access
            if (c.isInterface) {
                if (access and Opcodes.ACC_PRIVATE == 0) access = access or Opcodes.ACC_PUBLIC
                if (!m.default && access and (Opcodes.ACC_STATIC or Opcodes.ACC_PRIVATE) == 0) access = access or Opcodes.ACC_ABSTRACT
            }
            if (params.lastOrNull()?.vararg == true) access = access or Opcodes.ACC_VARARGS
            if (c.isInterface && access and Opcodes.ACC_ABSTRACT != 0 && at('{')) fail()
            val default = behind()
            c.methods.add(JavaMethod(name, access, m.notes, typeParams, params, result, default))
            return
        }
        val access = if (c.isInterface) m.access or Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL else m.access
        var field = name
        while (true) {
            val own = dimensions(type)
            var from = -1
            if (at('=')) {
                from = end
                skipInitializer()
            }
            c.fields.add(JavaField(field, access, m.notes, own, from))
            if (!accept(',')) break
            field = word()
        }
        expect(';')
    }

    private fun parameters(): List<JavaParam> {
        expect('(')
        if (accept(')')) return emptyList()
        val result = ArrayList<JavaParam>(4)
        do {
            val m = modifiers()
            var type = type()
            var vararg = false
            if (at('@')) decline("annotation inside a Java type")
            if (at('.')) { repeat(3) { expect('.') }; vararg = true; type = JavaArray(type) }
            // The receiver is no parameter.
            if (isWord("this") || peek() == '.') { while (!at(',') && !at(')')) next(); continue }
            val name = word()
            result.add(JavaParam(name, dimensions(type), m.notes, vararg))
        } while (accept(','))
        expect(')')
        return result
    }

    /** Skips what stands behind the parameters. Returns whether the method of an annotation has a default. */
    private fun behind(): Boolean {
        if (acceptWord("throws")) types()
        val default = isWord("default")
        if (default) { skipInitializer(); expect(';'); return true }
        if (at('{')) skipGroup() else expect(';')
        return false
    }

    /** Moves to the comma in front of the next variable, or to the semicolon. */
    private fun skipInitializer() {
        var angles = 0
        next()
        while (true) {
            when (kind) {
                '(', '[', '{' -> { skipGroup(); continue }
                ';' -> return
                '<' -> angles++
                '>' -> if (text[start - 1] != '-') angles--
                ',' -> {
                    // A comma can also separate type arguments, and nothing assigns to those.
                    var i = skipBlank(text, end)
                    while (i < text.length && Character.isJavaIdentifierPart(text[i])) i++
                    i = skipBlank(text, i)
                    if (angles <= 0 || i < text.length && text[i] == '=') return
                }
                EOF, ')', ']', '}' -> fail()
            }
            next()
        }
    }
}

private const val EOF = '\u0000'
private const val WORD = 'a'
private const val LITERAL = '0'

/** The first place at or after [from] that is neither white space nor in a comment. */
internal fun skipBlank(text: String, from: Int): Int {
    var i = from
    while (i < text.length) {
        val c = text[i]
        if (c <= ' ') i++
        else if (c == '/' && text.startsWith("//", i)) {
            i = text.indexOf('\n', i)
            if (i < 0) return text.length
        } else if (c == '/' && text.startsWith("/*", i)) {
            i = text.indexOf("*/", i + 2) + 2
            if (i < 2) decline("Java comment without an end")
        } else break
    }
    return i
}

/** The place behind the character, string or text block that starts at [from]. */
internal fun skipQuoted(text: String, from: Int): Int {
    val quote = text[from]
    if (text.startsWith("\"\"\"", from)) {
        var i = from + 3
        while (i < text.length) if (text[i] == '\\') i += 2 else if (text.startsWith("\"\"\"", i)) return i + 3 else i++
        decline("Java string without an end")
    }
    var i = from + 1
    while (i < text.length && text[i] != '\n') if (text[i] == '\\') i += 2 else if (text[i] == quote) return i + 1 else i++
    decline("Java string without an end")
}

/** The place behind the bracket that closes the one at [from]. */
private fun skipGroup(text: String, from: Int): Int {
    var depth = 0
    var i = from
    while (i < text.length) {
        when (text[i]) {
            '(', '[', '{' -> depth++
            ')', ']', '}' -> if (--depth == 0) return i + 1
            '"', '\'' -> { i = skipQuoted(text, i); continue }
            '/' -> { val j = skipBlank(text, i); if (j > i) { i = j; continue } }
        }
        i++
    }
    decline("Java bracket without an end")
}

private fun unescaped(source: String): String {
    val sb = StringBuilder(source.length)
    var i = 0
    while (i < source.length) {
        val c = source[i++]
        if (c != '\\' || i == source.length) { sb.append(c); continue }
        if (source[i] != 'u') { sb.append(c).append(source[i++]); continue }
        while (i < source.length && source[i] == 'u') i++
        val code = if (i + 4 <= source.length) source.substring(i, i + 4).toIntOrNull(16) else null
        val decoded = (code ?: decline("Java escape")).toChar()
        // Such a character would be read once more as the start of something.
        if (decoded == '\\' || decoded == '"' || decoded == '\'' || decoded == '\n' || decoded == '\r') decline("Java escape")
        sb.append(decoded)
        i += 4
    }
    return sb.toString()
}
