package org.jetbrains.kotlin.direct

import org.jetbrains.org.objectweb.asm.ConstantDynamic
import org.jetbrains.org.objectweb.asm.Handle
import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.Type as AsmType

/** Bytes of a class file in the making. */
internal class Bytes(size: Int = 64) {
    var data = ByteArray(size)
        private set
    var size = 0
        private set

    /** Makes room for [n] more bytes and returns where they start. */
    private fun room(n: Int): Int {
        val at = size
        size = at + n
        if (size > data.size) data = data.copyOf(maxOf(data.size * 2, size))
        return at
    }

    fun clear() { size = 0 }
    fun byte(v: Int) { val at = room(1); data[at] = v.toByte() }
    fun short(v: Int) { val at = room(2); short(at, v) }
    fun int(v: Int) { val at = room(4); int(at, v) }

    /** An instruction [op] with an operand of two bytes. */
    fun wide(op: Int, v: Int) { val at = room(3); data[at] = op.toByte(); short(at + 1, v) }

    fun short(at: Int, v: Int) { data[at] = (v shr 8).toByte(); data[at + 1] = v.toByte() }
    fun int(at: Int, v: Int) { short(at, v shr 16); short(at + 2, v) }
    fun shortAt(at: Int): Int = (data[at].toInt() and 255 shl 8) or (data[at + 1].toInt() and 255)
    fun add(b: Bytes) = add(b, 0, b.size)
    fun add(b: Bytes, from: Int, to: Int) { val at = room(to - from); System.arraycopy(b.data, from, data, at, to - from) }

    /** The text in the form of class files, after its length. */
    fun text(s: String) {
        val n = s.length
        if (n > 65535) decline("long string constant")
        val start = room(n + 2)
        short(start, n)
        var at = start + 2
        for (i in 0 until n) {
            val c = s[i].code
            if (c == 0 || c > 127) return encoded(s, start)
            data[at++] = c.toByte()
        }
    }

    private fun encoded(s: String, start: Int) {
        size = start + 2
        for (ch in s) {
            val c = ch.code
            if (c in 1..127) byte(c)
            else {
                if (c > 0x7FF) { byte(0xE0 or (c shr 12)); byte(0x80 or (c shr 6 and 0x3F)) } else byte(0xC0 or (c shr 6))
                byte(0x80 or (c and 0x3F))
            }
        }
        if (size - start - 2 > 65535) decline("long string constant")
        short(start, size - start - 2)
    }
}

/**
 * The constants of one class. The index of a constant in the class file is
 * also its place in the arrays here, which keep what [Frames] asks about it.
 */
internal class ConstantPool {
    val out = Bytes(4096)
    var count = 1
        private set

    private var tags = ByteArray(FIRST)
    private var hashes = IntArray(FIRST)
    private var numbers = LongArray(FIRST)
    private var texts = arrayOfNulls<String>(FIRST * 3)
    private var table = IntArray(FIRST * 2)

    /** What the constant puts on the stack: the type of a field, a result or a loaded value, or the type that a class stands for. */
    var types = IntArray(FIRST)
        private set

    /** How much of the stack the arguments of a method take. */
    var arguments = IntArray(FIRST)
        private set

    /** The names of the classes that types of values speak of, by the number they have there. */
    var names = arrayOfNulls<String>(64)
        private set
    private var named = 0
    private var nameTable = IntArray(128)
    private var classes = IntArray(64)

    val bootstraps = Bytes(0)
    var bootstrapCount = 0
        private set
    private val bootstrapPlaces = HashMap<List<Int>, Int>(0)

    /** Finds a constant. Otherwise returns 0, and [add] with the same arguments makes it. */
    private fun find(tag: Int, hash: Int, a: String?, b: String?, c: String?, number: Long): Int {
        val mask = table.size - 1
        var at = hash xor (hash ushr 15) and mask
        while (true) {
            val i = table[at]
            if (i == 0) return 0
            if (hashes[i] == hash && tags[i].toInt() == tag && numbers[i] == number && same(texts[i * 3], a) && same(texts[i * 3 + 1], b) && same(texts[i * 3 + 2], c)) return i
            at = at + 1 and mask
        }
    }

    private fun same(a: String?, b: String?) = a === b || a != null && a == b

    private fun add(tag: Int, hash: Int, a: String?, b: String?, c: String?, number: Long, size: Int = 1): Int {
        val i = count
        count += size
        if (count > 65535) decline("class too large")
        if (count + 1 >= tags.size) grow()
        tags[i] = tag.toByte()
        hashes[i] = hash
        numbers[i] = number
        texts[i * 3] = a
        texts[i * 3 + 1] = b
        texts[i * 3 + 2] = c
        put(i, hash)
        return i
    }

    private fun put(i: Int, hash: Int) {
        val mask = table.size - 1
        var at = hash xor (hash ushr 15) and mask
        while (table[at] != 0) at = at + 1 and mask
        table[at] = i
    }

    private fun grow() {
        val n = tags.size * 2
        tags = tags.copyOf(n)
        hashes = hashes.copyOf(n)
        numbers = numbers.copyOf(n)
        texts = texts.copyOf(n * 3)
        types = types.copyOf(n)
        arguments = arguments.copyOf(n)
        table = IntArray(n * 2)
        // The second place of a long number stays empty.
        for (i in 1 until count) if (tags[i] != 0.toByte()) put(i, hashes[i])
    }

    fun text(s: String): Int {
        val h = s.hashCode() * 31 + TEXT
        find(TEXT, h, s, null, null, 0).let { if (it != 0) return it }
        out.byte(TEXT)
        out.text(s)
        return add(TEXT, h, s, null, null, 0)
    }

    /** A constant that is only a name for the text [s]. */
    private fun named(tag: Int, s: String): Int {
        val h = s.hashCode() * 31 + tag
        find(tag, h, s, null, null, 0).let { if (it != 0) return it }
        out.wide(tag, text(s))
        return add(tag, h, s, null, null, 0).also {
            types[it] = when (tag) { CLASS -> classType(s); STRING -> typeOf("java/lang/String"); METHOD_TYPE -> typeOf("java/lang/invoke/MethodType"); else -> 0 }
        }
    }

    fun classOf(name: String): Int = named(CLASS, name)

    fun nameAndType(name: String, desc: String): Int {
        val h = (name.hashCode() * 31 + desc.hashCode()) * 31 + NAME_AND_TYPE
        find(NAME_AND_TYPE, h, name, desc, null, 0).let { if (it != 0) return it }
        val n = text(name)
        val d = text(desc)
        out.wide(NAME_AND_TYPE, n)
        out.short(d)
        return add(NAME_AND_TYPE, h, name, desc, null, 0)
    }

    /** A field or method. [tag] is [FIELD], [METHOD] or [INTERFACE_METHOD]. */
    fun member(tag: Int, owner: String, name: String, desc: String): Int {
        val h = ((owner.hashCode() * 31 + name.hashCode()) * 31 + desc.hashCode()) * 31 + tag
        find(tag, h, name, desc, owner, 0).let { if (it != 0) return it }
        val o = classOf(owner)
        val n = nameAndType(name, desc)
        out.wide(tag, o)
        out.short(n)
        return add(tag, h, name, desc, owner, 0).also { if (tag == FIELD) types[it] = valueType(desc, 0) else shape(it, desc) }
    }

    private fun shape(i: Int, desc: String) {
        arguments[i] = argumentSize(desc)
        types[i] = valueType(desc, desc.indexOf(')') + 1)
    }

    private fun number(tag: Int, v: Long, type: Int): Int {
        val h = (v xor (v ushr 32)).toInt() * 31 + tag
        find(tag, h, null, null, null, v).let { if (it != 0) return it }
        out.byte(tag)
        val long = tag == LONG_NUMBER || tag == DOUBLE_NUMBER
        if (long) out.int((v ushr 32).toInt())
        out.int(v.toInt())
        return add(tag, h, null, null, null, v, if (long) 2 else 1).also { types[it] = type }
    }

    fun int(v: Int): Int = number(INT_NUMBER, v.toLong(), INT)

    private fun handle(h: Handle): Int {
        val field = h.tag <= Opcodes.H_PUTSTATIC
        val m = member(if (field) FIELD else if (h.isInterface) INTERFACE_METHOD else METHOD, h.owner, h.name, h.desc)
        val number = (h.tag.toLong() shl 32) or m.toLong()
        val hash = m * 31 + h.tag
        find(HANDLE, hash, null, null, null, number).let { if (it != 0) return it }
        out.byte(HANDLE)
        out.byte(h.tag)
        out.short(m)
        return add(HANDLE, hash, null, null, null, number).also { types[it] = typeOf("java/lang/invoke/MethodHandle") }
    }

    /** What the JVM asks [bootstrap] for. [tag] is [DYNAMIC] for a value and [CALL] for code to call. */
    fun dynamic(tag: Int, name: String, desc: String, bootstrap: Handle, arguments: Array<out Any?>): Int {
        val parts = ArrayList<Int>(arguments.size + 1)
        for (a in arguments) parts.add(value(a!!))
        parts.add(0, handle(bootstrap))
        val b = bootstrapPlaces.getOrPut(parts) {
            bootstraps.short(parts[0])
            bootstraps.short(arguments.size)
            for (k in 1 until parts.size) bootstraps.short(parts[k])
            bootstrapCount++
        }
        val h = ((name.hashCode() * 31 + desc.hashCode()) * 31 + b) * 31 + tag
        find(tag, h, name, desc, null, b.toLong()).let { if (it != 0) return it }
        val n = nameAndType(name, desc)
        out.wide(tag, b)
        out.short(n)
        return add(tag, h, name, desc, null, b.toLong()).also { if (tag == CALL) shape(it, desc) else types[it] = valueType(desc, 0) }
    }

    /** A constant that an instruction can load or a field can start with. */
    fun value(v: Any): Int = when (v) {
        is String -> named(STRING, v)
        is Int -> int(v)
        is Long -> number(LONG_NUMBER, v, LONG)
        is Double -> number(DOUBLE_NUMBER, v.toRawBits(), DOUBLE)
        is Float -> number(FLOAT_NUMBER, v.toRawBits().toLong(), FLOAT)
        is Boolean -> int(if (v) 1 else 0)
        is Char -> int(v.code)
        is Byte -> int(v.toInt())
        is Short -> int(v.toInt())
        is AsmType -> when (v.sort) { AsmType.OBJECT -> named(CLASS, v.internalName); AsmType.METHOD -> named(METHOD_TYPE, v.descriptor); else -> named(CLASS, v.descriptor) }
        is Handle -> handle(v)
        is ConstantDynamic -> dynamic(DYNAMIC, v.name, v.descriptor, v.bootstrapMethod, Array(v.bootstrapMethodArgumentCount) { v.getBootstrapMethodArgument(it) })
        else -> decline("constant")
    }

    /** The type of what the JVM loads for the constant. */
    fun loaded(i: Int): Int = if (tags[i].toInt() == CLASS) typeOf("java/lang/Class") else types[i]

    fun isInit(i: Int): Boolean = texts[i * 3]!![0] == '<'
    fun ownerType(i: Int): Int = typeOf(texts[i * 3 + 2]!!)

    // The types of values. A type has the number of its array dimensions from bit 24, and is a class if it has OBJECT.

    /** The type of an instance of the class [name], which is not an array. */
    fun typeOf(name: String): Int {
        val h = name.hashCode()
        var mask = nameTable.size - 1
        var at = h xor (h ushr 15) and mask
        while (true) {
            val i = nameTable[at]
            if (i == 0) break
            if (same(names[i], name)) return OBJECT_TYPE or i
            at = at + 1 and mask
        }
        val i = ++named
        if (i + 1 >= names.size) {
            names = names.copyOf(names.size * 2)
            classes = classes.copyOf(names.size)
            nameTable = IntArray(names.size * 2)
            mask = nameTable.size - 1
            for (k in 1 until i) placeName(names[k]!!, k)
        }
        names[i] = name
        placeName(name, i)
        return OBJECT_TYPE or i
    }

    private fun placeName(name: String, i: Int) {
        val mask = nameTable.size - 1
        val h = name.hashCode()
        var at = h xor (h ushr 15) and mask
        while (nameTable[at] != 0) at = at + 1 and mask
        nameTable[at] = i
    }

    private fun classType(name: String): Int = if (name[0] == '[') valueType(name, 0) else typeOf(name)

    /** The type of a value with the descriptor that starts at [start], or 0 for `V`. */
    fun valueType(desc: String, start: Int): Int {
        var at = start
        while (desc[at] == '[') at++
        val dims = at - start
        return dims * ARRAY + when (desc[at]) {
            'L' -> typeOf(desc.substring(at + 1, desc.indexOf(';', at)))
            'J' -> LONG
            'D' -> DOUBLE
            'F' -> FLOAT
            'V' -> 0
            'I' -> INT
            'Z' -> if (dims == 0) INT else BOOLEAN
            'C' -> if (dims == 0) INT else CHAR
            'B' -> if (dims == 0) INT else BYTE
            else -> if (dims == 0) INT else SHORT
        }
    }

    /** Writes [type] the way the frames of a class file have it. */
    fun write(type: Int, to: Bytes) {
        val dims = type ushr 24
        val i = type and 0xFFFFF
        when {
            dims != 0 -> to.wide(7, classOf("[".repeat(dims) + if (type and OBJECT_TYPE != 0) "L${names[i]};" else "?IFDJ??ZCBS"[i].toString()))
            type and OBJECT_TYPE != 0 -> { if (classes[i] == 0) classes[i] = classOf(names[i]!!); to.wide(7, classes[i]) }
            type and MADE != 0 -> to.wide(8, i)
            else -> to.byte(type)
        }
    }

    companion object {
        private const val FIRST = 256
        const val TEXT = 1
        const val INT_NUMBER = 3
        const val FLOAT_NUMBER = 4
        const val LONG_NUMBER = 5
        const val DOUBLE_NUMBER = 6
        const val CLASS = 7
        const val STRING = 8
        const val FIELD = 9
        const val METHOD = 10
        const val INTERFACE_METHOD = 11
        const val NAME_AND_TYPE = 12
        const val HANDLE = 15
        const val METHOD_TYPE = 16
        const val DYNAMIC = 17
        const val CALL = 18

        // The first ones are as in the frames of class files.
        const val TOP = 0
        const val INT = 1
        const val FLOAT = 2
        const val DOUBLE = 3
        const val LONG = 4
        const val NULL = 5
        const val EARLY_THIS = 6
        const val BOOLEAN = 7
        const val CHAR = 8
        const val BYTE = 9
        const val SHORT = 10
        const val OBJECT_TYPE = 1 shl 20

        /** An instance without a constructor call so far, with the place of the instruction that made it. */
        const val MADE = 1 shl 21
        const val ARRAY = 1 shl 24

        fun argumentSize(desc: String): Int {
            var n = 0
            var at = 1
            while (true) {
                val c = desc[at]
                if (c == ')') return n
                n += if (c == 'J' || c == 'D') 2 else 1
                while (desc[at] == '[') at++
                at = if (desc[at] == 'L') desc.indexOf(';', at) + 1 else at + 1
            }
        }
    }
}
