package org.jetbrains.kotlin.direct

import org.jetbrains.kotlin.metadata.ProtoBuf
import org.jetbrains.kotlin.metadata.deserialization.VersionRequirement
import org.jetbrains.kotlin.metadata.jvm.JvmProtoBuf
import org.jetbrains.kotlin.metadata.jvm.deserialization.JvmNameResolverBase
import org.jetbrains.kotlin.metadata.jvm.deserialization.bytesToStrings
import org.jetbrains.kotlin.protobuf.Internal
import java.nio.ByteBuffer

/**
 * A message of Protocol Buffers in the making, as the metadata of a class
 * consists of. A field has the number that the generated classes give for it.
 * A repeated field is set once for each of its values. They are written in the
 * order of their numbers, in which the generated classes write them too.
 */
internal class Message {
    /** The number and the kind of each field, as a message has them in front of its value. Without them, the values make a list. */
    private var tags = IntArray(6)
    private var values = LongArray(6)
    private var parts: Array<Message?>? = null
    private var count = 0
    private var size = 0

    val isEmpty: Boolean get() = count == 0

    private fun put(tag: Int, v: Long): Int {
        if (count == tags.size) {
            tags = tags.copyOf(count * 2)
            values = values.copyOf(count * 2)
            parts = parts?.copyOf(count * 2)
        }
        var at = count++
        while (at > 0 && tags[at - 1] ushr 3 > tag ushr 3) {
            tags[at] = tags[at - 1]
            values[at] = values[at - 1]
            parts?.let { it[at] = it[at - 1]; it[at - 1] = null }
            at--
        }
        tags[at] = tag
        values[at] = v
        return at
    }

    operator fun set(field: Int, v: Int) { put(field shl 3, v.toLong()) }
    operator fun set(field: Int, v: Boolean) { put(field shl 3, if (v) 1 else 0) }
    operator fun set(field: Int, v: Internal.EnumLite) { put(field shl 3, v.number.toLong()) }
    operator fun set(field: Int, v: Message) {
        val at = put(field shl 3 or LENGTH, 0)
        (parts ?: arrayOfNulls<Message>(tags.size).also { parts = it })[at] = v
    }

    /** A field of the type `sint64`. */
    fun signed(field: Int, v: Long) { put(field shl 3, v shl 1 xor (v shr 63)) }
    fun float(field: Int, v: Float) { put(field shl 3 or FOUR_BYTES, v.toRawBits().toLong()) }
    fun double(field: Int, v: Double) { put(field shl 3 or EIGHT_BYTES, v.toRawBits()) }

    /** One more value of the list that this is. */
    fun add(v: Int) { put(0, v.toLong()) }

    /** The value of a field that is a number. */
    fun number(field: Int): Int? { for (i in 0 until count) if (tags[i] ushr 3 == field) return values[i].toInt(); return null }
    fun replace(field: Int, v: Int) { for (i in 0 until count) if (tags[i] ushr 3 == field) { values[i] = v.toLong(); return }; set(field, v) }
    operator fun contains(field: Int): Boolean = number(field) != null

    private fun measure(): Int {
        var n = 0
        for (i in 0 until count) {
            val tag = tags[i]
            if (tag != 0) n += length(tag.toLong())
            n += when (tag and 7) {
                LENGTH -> parts!![i]!!.measure().let { it + length(it.toLong()) }
                FOUR_BYTES -> 4
                EIGHT_BYTES -> 8
                else -> length(values[i])
            }
        }
        size = n
        return n
    }

    private fun write(to: Bytes) {
        for (i in 0 until count) {
            val tag = tags[i]
            if (tag != 0) to.number(tag.toLong())
            when (tag and 7) {
                LENGTH -> parts!![i]!!.let { to.number(it.size.toLong()); it.write(to) }
                FOUR_BYTES -> to.int(Integer.reverseBytes(values[i].toInt()))
                EIGHT_BYTES -> java.lang.Long.reverseBytes(values[i]).let { to.int((it ushr 32).toInt()); to.int(it.toInt()) }
                else -> to.number(values[i])
            }
        }
    }

    /** Writes the message, after its length if it is [delimited]. */
    fun writeTo(to: Bytes, delimited: Boolean) {
        measure()
        if (delimited) to.number(size.toLong())
        write(to)
    }

    private companion object {
        const val EIGHT_BYTES = 1
        const val LENGTH = 2
        const val FOUR_BYTES = 5

        fun length(v: Long): Int = (70 - java.lang.Long.numberOfLeadingZeros(v or 1)) / 7

        fun Bytes.number(v: Long) {
            var rest = v
            while (rest and 127L.inv() != 0L) { byte(rest.toInt() and 127 or 128); rest = rest ushr 7 }
            byte(rest.toInt())
        }
    }
}

/** Messages that others speak of by number. The same one is only there once. */
internal class MessageTable(private val field: Int) {
    private val numbers = HashMap<ByteBuffer, Int>(0)
    private val all = Message()

    operator fun get(m: Message): Int {
        val bytes = Bytes()
        m.writeTo(bytes, false)
        return numbers.getOrPut(ByteBuffer.wrap(bytes.data, 0, bytes.size)) { all[field] = m; numbers.size }
    }

    fun message(): Message? = all.takeIf { !it.isEmpty }

    /** The number of the requirement that the compiler has this version at least. */
    fun compiler(major: Int, minor: Int, patch: Int): Int {
        val result = Message()
        VersionRequirement.Version(major, minor, patch).encode(
            { result[ProtoBuf.VersionRequirement.VERSION_FIELD_NUMBER] = it }, { result[ProtoBuf.VersionRequirement.VERSION_FULL_FIELD_NUMBER] = it },
        )
        result[ProtoBuf.VersionRequirement.VERSION_KIND_FIELD_NUMBER] = ProtoBuf.VersionRequirement.VersionKind.COMPILER_VERSION
        return get(result)
    }
}

/**
 * The strings of the metadata of one class, as K2's `JvmStringTable` makes
 * them. The name of a class is in there as its descriptor, which the constants
 * of the class are likely to have already, or as the number of a well known one.
 */
internal class MetadataStrings {
    val strings = ArrayList<String>()
    private val numbers = HashMap<String, Int>()
    private val locals = LinkedHashSet<Int>(0)

    /** How many strings in turn stand for themselves, [DESCRIPTOR], or how far a well known name is below it. */
    private var records = IntArray(16)
    private var count = 0

    private fun record(v: Int) {
        if (count == records.size) records = records.copyOf(count * 2)
        records[count++] = v
    }

    fun string(s: String): Int {
        numbers[s]?.let { return it }
        if (count > 0 && records[count - 1] > 0) records[count - 1]++ else record(1)
        return add(s, s)
    }

    private fun add(s: String, written: String): Int {
        val i = strings.size
        strings.add(written)
        numbers[s] = i
        return i
    }

    fun className(name: String, isLocal: Boolean = false): Int {
        numbers[name]?.let { if (isLocal == (it in locals)) return it }
        if (isLocal) locals.add(strings.size)
        if (isLocal || '$' in name) { record(1); return add(name, name) }
        val known = JvmNameResolverBase.getPredefinedStringIndex(name)
        record(if (known != null) DESCRIPTOR - 1 - known else DESCRIPTOR)
        return add(name, if (known != null) "" else "L${name.replace('.', '$')};")
    }

    private fun message(): Message {
        val result = Message()
        for (i in 0 until count) {
            val record = Message()
            val r = records[i]
            if (r > 1) record[JvmProtoBuf.StringTableTypes.Record.RANGE_FIELD_NUMBER] = r
            else if (r == DESCRIPTOR) record[JvmProtoBuf.StringTableTypes.Record.OPERATION_FIELD_NUMBER] = JvmProtoBuf.StringTableTypes.Record.Operation.DESC_TO_CLASS_ID
            else if (r < DESCRIPTOR) record[JvmProtoBuf.StringTableTypes.Record.PREDEFINED_INDEX_FIELD_NUMBER] = DESCRIPTOR - 1 - r
            result[JvmProtoBuf.StringTableTypes.RECORD_FIELD_NUMBER] = record
        }
        if (locals.isNotEmpty()) result[JvmProtoBuf.StringTableTypes.LOCAL_NAME_FIELD_NUMBER] = Message().also { for (l in locals) it.add(l) }
        return result
    }

    /** The [message] and what the strings mean in the form that an annotation can hold. */
    fun write(message: Message): List<String> {
        val out = Bytes(512)
        // It marks the encoding.
        out.byte(0)
        message().writeTo(out, true)
        message.writeTo(out, false)
        // A class file takes up to two bytes for each of these.
        return if (out.size < 32000) listOf(String(out.data, 0, out.size, Charsets.ISO_8859_1)) else bytesToStrings(out.data.copyOfRange(1, out.size)).asList()
    }

    private companion object {
        const val DESCRIPTOR = 0
    }
}
