package org.jetbrains.kotlin.direct

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.nio.ByteBuffer

/**
 * A class name can have parentheses, but a descriptor with such a name could
 * not be taken apart. Characters that no program uses stand in for them until
 * the class files are written.
 */
internal object Parentheses {
    private const val OPEN = '\uE000'
    private const val CLOSE = '\uE001'

    fun hide(name: String): String = if ('(' in name || ')' in name) name.replace('(', OPEN).replace(')', CLOSE) else name
    fun show(name: String): String = if (isHidden(name)) name.replace(OPEN, '(').replace(CLOSE, ')') else name
    fun isHidden(text: String): Boolean = OPEN in text || CLOSE in text

    /** The class file with its names as they are in the source. All of them are strings of the constant pool, to which the rest refers by number. */
    fun show(file: ByteArray): ByteArray {
        val from = ByteBuffer.wrap(file)
        val bytes = ByteArrayOutputStream(file.size)
        val to = DataOutputStream(bytes)
        fun copy(size: Int) { to.write(file, from.position(), size); from.position(from.position() + size) }
        copy(8)
        val count = from.getShort(from.position()).toInt() and 0xFFFF
        copy(2)
        var i = 1
        while (i < count) {
            val tag = from.get(from.position()).toInt()
            copy(1)
            when (tag) {
                1 -> {
                    val text = ByteArray(from.getShort().toInt() and 0xFFFF).also { from.get(it) }.toString(Charsets.ISO_8859_1)
                    val shown = text.replace(encoded(OPEN), "(").replace(encoded(CLOSE), ")").toByteArray(Charsets.ISO_8859_1)
                    to.writeShort(shown.size)
                    to.write(shown)
                }
                7, 8, 16, 19, 20 -> copy(2)
                15 -> copy(3)
                5, 6 -> { copy(8); i++ }
                else -> copy(4)
            }
            i++
        }
        copy(from.remaining())
        return bytes.toByteArray()
    }

    private fun encoded(c: Char) = c.toString().toByteArray().toString(Charsets.ISO_8859_1)
}
