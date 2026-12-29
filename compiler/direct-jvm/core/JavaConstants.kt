package org.jetbrains.kotlin.direct

import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.Type as AsmType

/** The value of a constant that K2 can compute in a way that this compiler does not follow. Using it is refused. */
internal object Unsure

/** Computes the constant expressions of a Java source, as K2 does it where that differs from Java. */
internal class JavaConstants(private val file: JavaFile, private val owner: JavaDeclaration?, private val scope: JavaScope, private val sources: JavaSources) {
    private class NotConstant : RuntimeException(null, null, false, false)
    private class Entry(val desc: String, val name: String)

    private val text = file.text
    private var at = 0
    private var enums: HashMap<String, String>? = null

    private fun fail(): Nothing = throw NotConstant()

    /** The value of the field as its class file has it, null without one, or [Unsure]. */
    fun initializer(f: JavaField, desc: String): Any? {
        at = f.start
        val value = try {
            binary(0).also { if (peek() != ';' && peek() != ',') fail() }
        } catch (_: NotConstant) {
            return null
        }
        if (value is Entry || value == null) return null
        if (value === Unsure) return Unsure
        return when (desc) {
            "Ljava/lang/String;" -> value as? String ?: Unsure
            "Z" -> (value as? Boolean)?.let { if (it) 1 else 0 } ?: Unsure
            "C" -> code(value)?.toChar()?.code ?: Unsure
            "B" -> code(value)?.toByte()?.toInt() ?: Unsure
            "S" -> code(value)?.toShort()?.toInt() ?: Unsure
            "I" -> code(value) ?: Unsure
            else -> convert(value, desc[0])
        }
    }

    private fun code(v: Any?): Int? = when (v) { is Char -> v.code; is Int, is Byte, is Short -> v.toInt(); else -> null }

    /** The arguments of an annotation from behind its bracket on. The classes of enum entries go to [enums]. */
    fun arguments(from: Int, enums: HashMap<String, String>): Map<String, Any?> {
        this.enums = enums
        at = from
        val result = LinkedHashMap<String, Any?>()
        while (peek() != ')') {
            var name = "value"
            if (Character.isJavaIdentifierStart(peek())) {
                val start = at
                val word = word()
                if (peek() == '=' && text.getOrNull(at + 1) != '=') { at++; name = word } else at = start
            }
            result[name] = value(name)
            if (peek() == ',') at++ else if (peek() != ')') decline("Java annotation argument")
        }
        return result
    }

    private fun value(name: String): Any? {
        if (peek() == '@') return nested()
        if (peek() == '{') {
            at++
            val list = ArrayList<Any?>()
            while (peek() != '}') {
                list.add(value(name))
                if (peek() == ',') at++ else if (peek() != '}') decline("Java annotation argument")
            }
            at++
            return list
        }
        val v = try {
            binary(0)
        } catch (_: NotConstant) {
            decline("Java annotation argument")
        }
        if (v === Unsure) decline("Java annotation argument")
        if (v !is Entry) return v
        enums!![name] = v.desc
        return v.name
    }

    private fun nested(): AnnotationData {
        at++
        val name = arrayListOf(word())
        while (peek() == '.') { at++; name.add(word()) }
        val data = AnnotationData("L${scope.resolve(name) ?: decline("missing Java annotation")};")
        if (peek() != '(') return data
        val around = enums
        data.read.putAll(arguments(at + 1, data.enums))
        at++
        enums = around
        return data
    }

    // ---- expressions ----

    private fun peek(): Char {
        at = skipBlank(text, at)
        return if (at < text.length) text[at] else ' '
    }

    private fun word(): String {
        peek()
        val start = at
        while (at < text.length && Character.isJavaIdentifierPart(text[at])) at++
        if (at == start) fail()
        return text.substring(start, at)
    }

    private fun operator(): String? {
        peek()
        return operators.firstOrNull { text.startsWith(it, at) }
    }

    private fun level(op: String): Int = when (op) {
        "||" -> 1
        "&&" -> 2
        "|" -> 3
        "^" -> 4
        "&" -> 5
        "==", "!=" -> 6
        "<", ">", "<=", ">=" -> 7
        "<<", ">>", ">>>" -> 8
        "+", "-" -> 9
        else -> 10
    }

    private fun binary(min: Int): Any? {
        var left = unary()
        while (true) {
            // K2 does not compute a condition.
            if (min == 0 && peek() == '?') fail()
            val op = operator() ?: return left
            val level = level(op)
            if (level <= min) return left
            at += op.length
            left = compute(left, op, binary(level))
        }
    }

    private fun unary(): Any? {
        val c = peek()
        when (c) {
            '-', '+', '~', '!' -> {
                at++
                if (peek() == c && (c == '-' || c == '+')) fail()
                if (c == '-' && text[at] in '0'..'9') return number(true)
                val v = unary()
                if (v === Unsure) return Unsure
                return when (c) {
                    '!' -> (v as? Boolean)?.not() ?: fail()
                    '+' -> if (v is Int || v is Long || v is Float || v is Double) v else Unsure
                    '~' -> when (v) { is Int -> v.inv(); is Long -> v.inv(); else -> Unsure }
                    else -> when (v) { is Int -> -v; is Long -> -v; is Float -> -v; is Double -> -v; else -> Unsure }
                }
            }
            '(' -> {
                at++
                val start = at
                if (Character.isJavaIdentifierStart(peek())) {
                    val code = casts[word()]
                    if (code != null && peek() == ')') {
                        at++
                        val v = unary()
                        if (v === Unsure) return Unsure
                        if (code == 'Z' || v is Boolean || v == null || v is String || v is Entry) fail()
                        return convert(v, code)
                    }
                    at = start
                }
                val v = binary(0)
                if (peek() != ')') fail()
                at++
                // A cast to a class, or a lambda.
                if (peek().let { it == '-' && text.startsWith("->", at) || it == '"' || it == '\'' || it == '(' || Character.isJavaIdentifierPart(it) }) return Unsure
                return v
            }
            '"' -> return string()
            '\'' -> {
                val s = quoted()
                return if (s.length == 1) s[0] else fail()
            }
        }
        if (c in '0'..'9' || c == '.') return number(false)
        if (Character.isJavaIdentifierStart(c)) return name()
        fail()
    }

    private fun name(): Any? {
        val parts = arrayListOf(word())
        when (parts[0]) {
            "true" -> return true
            "false" -> return false
            "null", "new", "this", "super", "switch" -> fail()
        }
        while (peek() == '.') {
            at++
            if (!Character.isJavaIdentifierStart(peek())) fail()
            val w = word()
            if (w == "class") return if (enums == null) fail() else classLiteral(parts)
            parts.add(w)
        }
        if (peek() == '[' && enums != null) decline("Java array class")
        if (peek() == '(' || peek() == '[' || peek() == ':' || text.startsWith("->", at)) fail()
        return if (parts.size == 1) simple(parts[0]) else qualified(parts)
    }

    private fun classLiteral(parts: List<String>): Any {
        val code = if (parts.size == 1) casts[parts[0]] ?: if (parts[0] == "void") 'V' else null else null
        if (code != null) return AsmType.getType(code.toString())
        return AsmType.getObjectType(scope.resolve(parts) ?: decline("unresolved Java type"))
    }

    private fun qualified(parts: List<String>): Any? {
        // A name that is no class can still be a file of Kotlin functions.
        val holder = scope.resolve(parts.dropLast(1)) ?: return Unsure
        return Found.of(field(holder, parts.last()) ?: return Unsure)
    }

    private fun simple(name: String): Any? {
        var c = owner
        while (c != null) {
            field(c.jvmName, name)?.let { return Found.of(it) }
            c = c.outer
        }
        for (static in listOf(false, true)) for (i in file.imports) if (i.static && i.star == static) {
            val path = if (static) i.path else if (i.path.substringAfterLast('/') == name) i.path.substringBeforeLast('/') else continue
            val holder = JavaScope(sources, file, null, emptyList()).resolve(path.split('/')) ?: return Unsure
            field(holder, name)?.let { return Found.of(it) }
        }
        return if (enums != null) decline("unresolved Java name") else Unsure
    }

    /** What a field holds, where null is a field without a constant. */
    private class Found(val value: Any?) {
        companion object {
            fun of(f: Found): Any? = f.value ?: throw NotConstant()
        }
    }

    private fun field(owner: String, name: String): Found? {
        if (sources.isKotlinSource(owner)) return Found(Unsure)
        val shape = sources.classFile(owner) ?: return null
        val d = sources.declaration(owner)
        if (d != null) {
            val f = d.fields.find { it.name == name }
            if (f != null) {
                if (f.type == null) return Found(Entry("L$owner;", name))
                if (f.access and Opcodes.ACC_FINAL == 0) return Found(null)
            }
        }
        val f = shape.fields.find { it.name == name }
        if (f != null) return Found(if (f.access and Opcodes.ACC_ENUM != 0) Entry(f.desc, name) else if (f.value == null) null else read(f))
        for (parent in shape.interfaces + listOfNotNull(shape.superName)) field(parent, name)?.let { return it }
        return null
    }

    private fun read(f: ClassFileField): Any = when (val v = f.value!!) {
        is Int -> when (f.desc) { "Z" -> v != 0; "C" -> v.toChar(); "B" -> v.toByte(); "S" -> v.toShort(); else -> v }
        else -> v
    }

    // ---- literals ----

    private fun number(negative: Boolean): Any {
        peek()
        val start = at
        val hex = text.startsWith("0x", at) || text.startsWith("0X", at)
        if (hex) at += 2
        while (at < text.length && (text[at].isLetterOrDigit() || text[at] == '_' || text[at] == '.' || !hex && (text[at] == '-' || text[at] == '+') && text[at - 1].let { it == 'e' || it == 'E' })) at++
        val raw = text.substring(start, at).replace("_", "")
        if (text.substring(start, at).endsWith("_")) fail()
        if (hex && raw.any { it == '.' || it == 'p' || it == 'P' }) return Unsure
        val last = raw.last()
        val sign = if (negative) "-" else ""
        if (!hex && raw.any { it == '.' || it == 'e' || it == 'E' || it == 'f' || it == 'F' || it == 'd' || it == 'D' }) {
            val body = sign + raw.trimEnd('f', 'F', 'd', 'D')
            return if (last == 'f' || last == 'F') body.toFloatOrNull() ?: fail() else body.toDoubleOrNull() ?: fail()
        }
        val long = last == 'l' || last == 'L'
        val digits = if (long) raw.dropLast(1) else raw
        val radix = if (hex) 16 else if (digits.startsWith("0b") || digits.startsWith("0B")) 2 else if (digits.length > 1 && digits[0] == '0') 8 else 10
        val body = digits.substring(if (radix == 16 || radix == 2) 2 else 0)
        if (radix == 10) return if (long) (sign + body).toLongOrNull() ?: fail() else (sign + body).toIntOrNull() ?: fail()
        val value = body.toULongOrNull(radix) ?: fail()
        if (long) return value.toLong().let { if (negative) -it else it }
        if (value > UInt.MAX_VALUE.toULong()) fail()
        return value.toInt().let { if (negative) -it else it }
    }

    private fun string(): Any {
        if (text.startsWith("\"\"\"", at)) { at = skipQuoted(text, at); return Unsure }
        return quoted()
    }

    /** The text in quotes, with its escapes replaced. */
    private fun quoted(): String {
        val end = skipQuoted(text, at)
        val sb = StringBuilder()
        var i = at + 1
        while (i < end - 1) {
            var c = text[i++]
            if (c == '\\') {
                c = text[i++]
                when (c) {
                    'n' -> c = '\n'
                    't' -> c = '\t'
                    'r' -> c = '\r'
                    'b' -> c = '\b'
                    'f' -> c = '\u000C'
                    's' -> c = ' '
                    in '0'..'7' -> {
                        var n = c - '0'
                        val most = if (c <= '3') 2 else 1
                        var taken = 0
                        while (taken < most && i < end - 1 && text[i] in '0'..'7') { n = n * 8 + (text[i++] - '0'); taken++ }
                        c = n.toChar()
                    }
                    '\\', '\'', '"' -> Unit
                    else -> fail()
                }
            }
            sb.append(c)
        }
        at = end
        return sb.toString()
    }

    // ---- operations ----

    private fun convert(v: Any, code: Char): Any {
        val n: Number = when (v) { is Char -> v.code; is Number -> v; else -> return Unsure }
        // Java and Kotlin agree on these, but a fraction goes to a small type through an integer.
        val i: Number = if (n is Float) n.toInt() else if (n is Double) n.toInt() else n
        return when (code) {
            'I' -> n.toInt()
            'J' -> n.toLong()
            'F' -> n.toFloat()
            'D' -> n.toDouble()
            'C' -> i.toInt().toChar()
            'B' -> i.toByte()
            'S' -> i.toShort()
            else -> Unsure
        }
    }

    private fun compute(a: Any?, op: String, b: Any?): Any? {
        if (a === Unsure || b === Unsure) return Unsure
        if (a is Entry || b is Entry || a == null || b == null) fail()
        if (op == "+" && (a is String || b is String)) return if (a is Float || a is Double || b is Float || b is Double) Unsure else a.toString() + b.toString()
        if (a is Boolean && b is Boolean) return when (op) {
            "&&", "&" -> a && b
            "||", "|" -> a || b
            "==" -> a == b
            "!=", "^" -> a != b
            else -> fail()
        }
        // K2 has its own rules for characters, and for the operand of a shift.
        if (a !is Number || b !is Number) return Unsure
        if (op == "<<" || op == ">>" || op == ">>>") {
            if (a is Float || a is Double || b !is Int) return Unsure
            return if (a is Long) when (op) { "<<" -> a shl b; ">>" -> a shr b; else -> a ushr b }
            else a.toInt().let { when (op) { "<<" -> it shl b; ">>" -> it shr b; else -> it ushr b } }
        }
        if (a is Double || b is Double) return fraction(a.toDouble(), op, b.toDouble())
        if (a is Float || b is Float) {
            val x = a.toFloat()
            val y = b.toFloat()
            return when (op) { "+" -> x + y; "-" -> x - y; "*" -> x * y; "/" -> x / y; "%" -> x % y; else -> fraction(x.toDouble(), op, y.toDouble()) }
        }
        if ((op == "/" || op == "%") && b.toLong() == 0L) return Unsure
        if (a is Long || b is Long) {
            val x = a.toLong()
            val y = b.toLong()
            return when (op) { "+" -> x + y; "-" -> x - y; "*" -> x * y; "/" -> x / y; "%" -> x % y; "&" -> x and y; "|" -> x or y; "^" -> x xor y; else -> compared(x.compareTo(y), op) }
        }
        val x = a.toInt()
        val y = b.toInt()
        return when (op) { "+" -> x + y; "-" -> x - y; "*" -> x * y; "/" -> x / y; "%" -> x % y; "&" -> x and y; "|" -> x or y; "^" -> x xor y; else -> compared(x.compareTo(y), op) }
    }

    private fun fraction(x: Double, op: String, y: Double): Any = when (op) {
        "+" -> x + y
        "-" -> x - y
        "*" -> x * y
        "/" -> x / y
        "%" -> x % y
        // Comparing a number that is none, or two zeros, is left alone.
        else -> if (x.isNaN() || y.isNaN() || x == 0.0) Unsure else compared(x.compareTo(y), op)
    }

    private fun compared(order: Int, op: String): Any = when (op) {
        "==" -> order == 0
        "!=" -> order != 0
        "<" -> order < 0
        ">" -> order > 0
        "<=" -> order <= 0
        ">=" -> order >= 0
        else -> fail()
    }

    private companion object {
        val operators = listOf(">>>", "<<", ">>", "<=", ">=", "==", "!=", "&&", "||", "+", "-", "*", "/", "%", "<", ">", "&", "|", "^")
        val casts = mapOf("int" to 'I', "long" to 'J', "short" to 'S', "byte" to 'B', "char" to 'C', "boolean" to 'Z', "float" to 'F', "double" to 'D')
    }
}
