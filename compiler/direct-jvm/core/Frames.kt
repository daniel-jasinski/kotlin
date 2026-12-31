package org.jetbrains.kotlin.direct

import org.jetbrains.kotlin.direct.ConstantPool.Companion.ARRAY
import org.jetbrains.kotlin.direct.ConstantPool.Companion.BOOLEAN
import org.jetbrains.kotlin.direct.ConstantPool.Companion.BYTE
import org.jetbrains.kotlin.direct.ConstantPool.Companion.CHAR
import org.jetbrains.kotlin.direct.ConstantPool.Companion.DOUBLE
import org.jetbrains.kotlin.direct.ConstantPool.Companion.EARLY_THIS
import org.jetbrains.kotlin.direct.ConstantPool.Companion.FLOAT
import org.jetbrains.kotlin.direct.ConstantPool.Companion.INT
import org.jetbrains.kotlin.direct.ConstantPool.Companion.LONG
import org.jetbrains.kotlin.direct.ConstantPool.Companion.MADE
import org.jetbrains.kotlin.direct.ConstantPool.Companion.NULL
import org.jetbrains.kotlin.direct.ConstantPool.Companion.OBJECT_TYPE
import org.jetbrains.kotlin.direct.ConstantPool.Companion.SHORT
import org.jetbrains.kotlin.direct.ConstantPool.Companion.TOP

/** The code from [start] to [end] whose exceptions of the class [type] go to [handler]. All three are numbers of places. */
internal class Range(val start: Int, val end: Int, val handler: Int, val constant: Int, val type: Int)

/**
 * Finds the types of variables and stack where branches of a method meet,
 * which the JVM wants to be told.
 *
 * It follows the finished code from place to place. A place is an offset
 * that a jump goes to or where the range of a handler starts or ends. The
 * types at a place are what all ways there have in common. When a jump back
 * changes them, the code from there is followed once more. Code that no way
 * leads to is overwritten, since the JVM wants types for that as well.
 */
internal class Frames(private val pool: ConstantPool, private val common: (String, String) -> String) {
    /** The offsets of the places in the code, in order, and [Frames.size] at the end. */
    var offsets = IntArray(32)
        private set
    private var flags = ByteArray(32)
    private var count = 0

    /** Where the types at a place are in [kept], or -1: the number of variables, the size of the stack, the variables and the stack. */
    private var at = IntArray(32)
    private var kept = IntArray(1024)
    private var used = 0

    /** How far the code was followed from a place. */
    private var followed = IntArray(32)
    private var waiting = BooleanArray(32)

    /** The number of the place at an offset that has one. */
    private var places = IntArray(256)

    private var code = ByteArray(0)
    private var size = 0
    private var ranges: List<Range> = emptyList()
    private var active = IntArray(4)
    private var actives = 0

    private var locals = IntArray(64)
    private var known = 0
    private var stack = IntArray(256)
    private var depth = 0

    /** Whether a handler around the code at hand does not know all the variables have been. */
    private var changed = false
    private val joined = HashMap<Long, Int>(0)

    /** The variables of the last frame that was written, and of the one that comes next. */
    private var before = IntArray(32)
    private var now = IntArray(32)

    var maxStack = 0
        private set
    val table = Bytes(256)
    var entries = 0
        private set

    /** Parts of the code that nothing reaches, as starts and ends. */
    val dead = ArrayList<Int>(0)

    fun begin() { count = 0; place(0, 0) }

    /** Adds a place behind all others, or [flag] to the last one if it is at the same [offset], and returns its number. */
    fun place(offset: Int, flag: Int): Int {
        if (count > 0 && offsets[count - 1] == offset) { flags[count - 1] = (flags[count - 1].toInt() or flag).toByte(); return count - 1 }
        if (count + 1 >= offsets.size) {
            offsets = offsets.copyOf(count * 2 + 2)
            flags = flags.copyOf(offsets.size)
            at = IntArray(offsets.size)
            followed = IntArray(offsets.size)
            waiting = BooleanArray(offsets.size)
        }
        flags[count] = flag.toByte()
        offsets[count] = offset
        return count++
    }

    /** Computes the frames of [bytes]. The first [variables] of [first] have the types of the parameters. */
    fun solve(bytes: Bytes, first: IntArray, variables: Int, maxLocals: Int, handlers: List<Range>, self: Int) {
        code = bytes.data
        size = bytes.size
        ranges = handlers
        if (places.size <= size) places = IntArray(size * 2)
        if (locals.size <= maxLocals) locals = IntArray(maxLocals * 2)
        if (active.size < handlers.size) active = IntArray(handlers.size)
        for (p in 0 until count) { places[offsets[p]] = p; at[p] = -1; waiting[p] = false }
        offsets[count] = size
        used = 0
        actives = 0
        maxStack = 0
        entries = 0
        table.clear()
        dead.clear()
        System.arraycopy(first, 0, locals, 0, variables)
        known = variables
        depth = 0
        meet(0, 0)
        before = shape(0, before)
        // The ways back are few, so that most methods are followed once.
        do {
            var again = false
            for (p in 0 until count) if (waiting[p]) { follow(p, self); again = true }
        } while (again)
        write()
    }

    /** Gets to the place [p] by a jump or an exception, for which the JVM needs a frame there. */
    private fun arrive(p: Int, caught: Int) {
        flags[p] = (flags[p].toInt() or REACHED).toByte()
        meet(p, caught)
    }

    /** Merges the types at hand into those at the place [p]. A handler finds the exception [caught] on the stack and nothing else. */
    private fun meet(p: Int, caught: Int) {
        val n = if (caught != 0) 1 else depth
        val start = at[p]
        if (start < 0) {
            val to = used
            used = to + 2 + known + n
            if (used > kept.size) kept = kept.copyOf(maxOf(kept.size * 2, used))
            at[p] = to
            kept[to] = known
            kept[to + 1] = n
            System.arraycopy(locals, 0, kept, to + 2, known)
            if (caught != 0) kept[to + 2 + known] = caught else System.arraycopy(stack, 0, kept, to + 2 + known, n)
            waiting[p] = true
            return
        }
        val kept = kept
        if (kept[start + 1] != n) decline("different stacks where branches meet")
        val variables = kept[start]
        var changed = false
        for (i in 0 until variables) {
            val old = kept[start + 2 + i]
            val new = if (i < known) locals[i] else TOP
            if (old != new && old != TOP) { val t = join(old, new); if (t != old) { kept[start + 2 + i] = t; changed = true } }
        }
        val under = start + 2 + variables
        for (i in 0 until n) {
            val old = kept[under + i]
            val new = if (caught != 0) caught else stack[i]
            if (old != new) { val t = join(old, new); if (t != old) { kept[under + i] = t; changed = true } }
        }
        if (changed) waiting[p] = true
    }

    /** The type of a value that is an [a] or a [b], which differ. */
    private fun join(a: Int, b: Int): Int {
        val dimsA = a ushr 24
        val dimsB = b ushr 24
        val objectA = a and OBJECT_TYPE != 0
        val objectB = b and OBJECT_TYPE != 0
        if (dimsA == 0 && !objectA) return if (a == NULL && (dimsB != 0 || objectB)) b else TOP
        if (b == NULL) return a
        if (dimsB == 0 && !objectB) return TOP
        if (dimsA == dimsB && objectA == objectB) {
            if (!objectA) return (dimsA - 1) * ARRAY + pool.typeOf("java/lang/Object")
            val x = a and NUMBER
            val y = b and NUMBER
            return dimsA * ARRAY + joined.getOrPut(if (x < y) (x.toLong() shl 32) or y.toLong() else (y.toLong() shl 32) or x.toLong()) { pool.typeOf(common(pool.names[y]!!, pool.names[x]!!)) }
        }
        // An array of numbers is an object, but its elements are not.
        return minOf(if (objectA) dimsA else dimsA - 1, if (objectB) dimsB else dimsB - 1) * ARRAY + pool.typeOf("java/lang/Object")
    }

    private fun load(p: Int) {
        val start = at[p]
        known = kept[start]
        depth = kept[start + 1]
        System.arraycopy(kept, start + 2, locals, 0, known)
        if (depth > stack.size) stack = IntArray(depth * 2)
        System.arraycopy(kept, start + 2 + known, stack, 0, depth)
        while (known > 0 && locals[known - 1] == TOP) known--
        waiting[p] = false
    }

    private fun activate(offset: Int) {
        actives = 0
        for ((i, r) in ranges.withIndex()) if (offset >= offsets[r.start] && offset < offsets[r.end]) active[actives++] = i
    }

    private fun store(slot: Int, t: Int) {
        while (known < slot) locals[known++] = TOP
        locals[slot] = t
        if (t == LONG || t == DOUBLE) locals[slot + 1] = TOP
        if (slot >= known) known = slot + 1
        if (slot > 0) { val before = locals[slot - 1]; if (before == LONG || before == DOUBLE) locals[slot - 1] = TOP }
    }

    /** Replaces the instance [made] by one whose constructor has run. */
    private fun initialize(made: Int, t: Int) {
        for (i in 0 until depth) if (stack[i] == made) stack[i] = t
        for (i in 0 until known) if (locals[i] == made) { locals[i] = t; changed = true }
    }

    private fun push(t: Int) {
        if (t == 0) return
        stack[depth++] = t
        if (t == LONG || t == DOUBLE) stack[depth++] = TOP
    }

    /** Follows the code from the place [from] to where it ends or meets types that are known already. */
    private fun follow(from: Int, self: Int) {
        val code = code
        load(from)
        var p = from
        var last = from
        var pc = offsets[p]
        var next = offsets[p + 1]
        changed = false
        if (ranges.isNotEmpty()) { activate(pc); changed = true }
        if (depth > maxStack) maxStack = depth
        while (true) {
            // An exception can come from any instruction, with the variables as they are before it.
            if (changed) { for (i in 0 until actives) ranges[active[i]].let { arrive(it.handler, it.type) }; changed = false }
            if (depth + 8 > stack.size) stack = stack.copyOf(stack.size * 2)
            val op = code[pc].toInt() and 255
            val effect = EFFECTS[op]
            var length = effect and 7
            var ends = false
            when (effect ushr 16) {
                SIMPLE -> {
                    depth -= effect shr 3 and 7
                    push(effect shr 8 and 255)
                }
                LOAD -> push(locals[if (op == 25) code[pc + 1].toInt() and 255 else op - 42])
                STORE -> {
                    val slot = if (op < 59) code[pc + 1].toInt() and 255 else op - 59 and 3
                    val two = if (op < 59) op == 55 || op == 57 else op - 59 shr 2 and 1 != 0
                    depth -= if (two) 2 else 1
                    store(slot, stack[depth])
                    changed = true
                }
                CONSTANT -> push(pool.loaded(if (op == 18) code[pc + 1].toInt() and 255 else short(pc + 1)))
                ELEMENT -> { depth -= 2; val t = stack[depth]; stack[depth++] = if (t == NULL) t else t - ARRAY }
                COPY -> copy(op)
                JUMP -> { depth -= effect shr 3 and 7; arrive(places[pc + short(pc + 1).toShort()], 0) }
                GOTO -> { arrive(places[pc + if (op == 167) short(pc + 1).toShort().toInt() else int(pc + 1)], 0); ends = true }
                SWITCH -> { depth--; length = switch(pc); ends = true }
                END -> ends = true
                MEMBER -> member(op, pc, self)
                NEW -> push(MADE or pc)
                NEW_ARRAY -> stack[depth - 1] = ARRAY + ELEMENTS[code[pc + 1] - 4]
                OBJECT_ARRAY -> stack[depth - 1] = ARRAY + pool.types[short(pc + 1)]
                CAST -> stack[depth - 1] = pool.types[short(pc + 1)]
                MANY -> { depth -= code[pc + 3].toInt() and 255; push(pool.types[short(pc + 1)]) }
                WIDE -> {
                    val o = code[pc + 1].toInt() and 255
                    val slot = short(pc + 2)
                    if (o == 132) length = 6
                    else if (o < 54) push(when (o) { 21 -> INT; 22 -> LONG; 23 -> FLOAT; 24 -> DOUBLE; else -> locals[slot] })
                    else { depth -= if (o == 55 || o == 57) 2 else 1; store(slot, stack[depth]); changed = true }
                }
                else -> decline("instruction")
            }
            if (depth > maxStack) maxStack = depth
            pc += length
            if (ends) { followed[last] = pc; return }
            if (pc < next) continue
            p++
            if (p >= count) decline("code without an end")
            next = offsets[p + 1]
            if (flags[p].toInt() and TARGET != 0) {
                followed[last] = pc
                meet(p, 0)
                if (!waiting[p]) return
                load(p)
                last = p
            }
            if (ranges.isNotEmpty()) { activate(pc); changed = true }
        }
    }

    private fun short(i: Int): Int = (code[i].toInt() and 255 shl 8) or (code[i + 1].toInt() and 255)
    private fun int(i: Int): Int = (short(i) shl 16) or short(i + 2)

    /** Follows all ways out of a switch and returns its length. */
    private fun switch(pc: Int): Int {
        var i = pc + 4 and 3.inv()
        arrive(places[pc + int(i)], 0)
        val table = code[pc].toInt() and 255 == 170
        val n = if (table) int(i + 8) - int(i + 4) + 1 else int(i + 4)
        i += 12
        val step = if (table) 4 else 8
        for (k in 0 until n) arrive(places[pc + int(i + k * step)], 0)
        return (if (table) i + n * 4 else i - 4 + n * 8) - pc
    }

    private fun member(op: Int, pc: Int, self: Int) {
        val i = short(pc + 1)
        val t = pool.types[i]
        when (op) {
            178 -> push(t)
            179 -> depth -= if (t == LONG || t == DOUBLE) 2 else 1
            180 -> { depth--; push(t) }
            181 -> depth -= if (t == LONG || t == DOUBLE) 3 else 2
            else -> {
                depth -= pool.arguments[i]
                if (op < 184 || op == 185) {
                    val on = stack[--depth]
                    if (op == 183 && pool.isInit(i)) initialize(on, if (on == EARLY_THIS) self else pool.ownerType(i))
                }
                push(t)
            }
        }
    }

    private fun copy(op: Int) {
        val s = stack
        val d = depth
        when (op) {
            89 -> { s[d] = s[d - 1]; depth = d + 1 }
            90 -> { val a = s[d - 1]; s[d] = a; s[d - 1] = s[d - 2]; s[d - 2] = a; depth = d + 1 }
            91 -> { val a = s[d - 1]; s[d] = a; s[d - 1] = s[d - 2]; s[d - 2] = s[d - 3]; s[d - 3] = a; depth = d + 1 }
            92 -> { s[d] = s[d - 2]; s[d + 1] = s[d - 1]; depth = d + 2 }
            93 -> { val a = s[d - 1]; val b = s[d - 2]; s[d + 1] = a; s[d] = b; s[d - 1] = s[d - 3]; s[d - 2] = a; s[d - 3] = b; depth = d + 2 }
            94 -> { val a = s[d - 1]; val b = s[d - 2]; s[d + 1] = a; s[d] = b; s[d - 1] = s[d - 3]; s[d - 2] = s[d - 4]; s[d - 3] = a; s[d - 4] = b; depth = d + 2 }
            else -> { val a = s[d - 1]; s[d - 1] = s[d - 2]; s[d - 2] = a }
        }
    }

    /** Puts the types at [p] into [to], or a larger array, without the second half of long values. The number of variables comes first. */
    private fun shape(p: Int, old: IntArray): IntArray {
        val start = at[p] + 2
        var n = 0
        var last = 0
        var i = 0
        val variables = kept[start - 2]
        val to = if (old.size > variables) old else IntArray(variables * 2 + 8)
        while (i < variables) {
            val t = kept[start + i]
            to[++n] = t
            if (t != TOP) last = n
            i += if (t == LONG || t == DOUBLE) 2 else 1
        }
        to[0] = last
        return to
    }

    private fun write() {
        var end = 0
        var offset = -1
        for (p in 0 until count) {
            if (at[p] < 0) continue
            val here = offsets[p]
            if (here > end) { offset = unreached(end, here, offset); before[0] = 0 }
            end = maxOf(end, followed[p])
            if (flags[p].toInt() and REACHED == 0) continue
            now = shape(p, now)
            frame(p, here - offset - 1)
            offset = here
            now = before.also { before = now }
        }
        if (end < size) unreached(end, size, offset)
    }

    /** Writes the frame with [now] after the one with [before]. */
    private fun frame(p: Int, delta: Int) {
        entries++
        val start = at[p] + 2 + kept[at[p]]
        val values = kept[at[p] + 1]
        val old = before[0]
        val new = now[0]
        var same = 0
        while (same < old && same < new && before[same + 1] == now[same + 1]) same++
        val one = values == 1 || values == 2 && kept[start].let { it == LONG || it == DOUBLE }
        when {
            same < minOf(old, new) || values > 0 && (!one || old != new) || new - old !in -3..3 -> {
                table.wide(255, delta)
                table.short(new)
                for (i in 1..new) pool.write(now[i], table)
                var n = 0
                var i = 0
                while (i < values) { n++; i += if (kept[start + i].let { it == LONG || it == DOUBLE }) 2 else 1 }
                table.short(n)
                i = 0
                while (i < values) { val t = kept[start + i]; pool.write(t, table); i += if (t == LONG || t == DOUBLE) 2 else 1 }
            }
            values > 0 -> { if (delta < 64) table.byte(64 + delta) else table.wide(247, delta); pool.write(kept[start], table) }
            old == new -> if (delta < 64) table.byte(delta) else table.wide(251, delta)
            else -> { table.wide(251 + new - old, delta); for (i in old + 1..new) pool.write(now[i], table) }
        }
    }

    /** Makes the code from [start] to [end] throw what is on the stack. Returns the offset of its frame. */
    private fun unreached(start: Int, end: Int, offset: Int): Int {
        for (i in start until end - 1) code[i] = 0
        code[end - 1] = 191.toByte()
        entries++
        table.wide(255, start - offset - 1)
        table.short(0)
        table.short(1)
        pool.write(pool.typeOf("java/lang/Throwable"), table)
        dead.add(start)
        dead.add(end)
        if (maxStack == 0) maxStack = 1
        return start
    }

    companion object {
        /** Says that a jump or a handler leads to a place. */
        const val TARGET = 1
        private const val REACHED = 2
        private const val NUMBER = 0xFFFFF
        private val ELEMENTS = intArrayOf(BOOLEAN, CHAR, FLOAT, DOUBLE, BYTE, SHORT, INT, LONG)

        private const val SIMPLE = 0
        private const val LOAD = 1
        private const val STORE = 2
        private const val CONSTANT = 3
        private const val ELEMENT = 4
        private const val COPY = 5
        private const val JUMP = 6
        private const val GOTO = 7
        private const val SWITCH = 8
        private const val END = 9
        private const val MEMBER = 10
        private const val NEW = 11
        private const val NEW_ARRAY = 12
        private const val OBJECT_ARRAY = 13
        private const val CAST = 14
        private const val MANY = 15
        private const val WIDE = 16
        private const val UNKNOWN = 17

        /** By opcode: the length, from bit 3 what it takes from the stack, from bit 8 the type it puts there, and from bit 16 which of the above it is. */
        private val EFFECTS = IntArray(256) { UNKNOWN shl 16 }.also { e ->
            fun all(ops: IntProgression, kind: Int, length: Int, takes: Int = 0, gives: Int = 0) { for (op in ops) e[op] = (kind shl 16) or (gives shl 8) or (takes shl 3) or length }
            all(0..0, SIMPLE, 1)
            all(1..1, SIMPLE, 1, 0, NULL)
            all(2..8, SIMPLE, 1, 0, INT)
            all(9..10, SIMPLE, 1, 0, LONG)
            all(11..13, SIMPLE, 1, 0, FLOAT)
            all(14..15, SIMPLE, 1, 0, DOUBLE)
            all(16..16, SIMPLE, 2, 0, INT)
            all(17..17, SIMPLE, 3, 0, INT)
            all(18..18, CONSTANT, 2)
            all(19..20, CONSTANT, 3)
            val kinds = intArrayOf(INT, LONG, FLOAT, DOUBLE)
            for (k in 0..3) {
                val two = k and 1
                all(21 + k..21 + k, SIMPLE, 2, 0, kinds[k])
                all(26 + 4 * k..29 + 4 * k, SIMPLE, 1, 0, kinds[k])
                all(46 + k..46 + k, SIMPLE, 1, 2, kinds[k])
                all(79 + k..79 + k, SIMPLE, 1, 3 + two)
                all(96 + k..112 + k step 4, SIMPLE, 1, 2 + 2 * two, kinds[k])
            }
            all(25..25, LOAD, 2)
            all(42..45, LOAD, 1)
            all(50..50, ELEMENT, 1)
            all(51..53, SIMPLE, 1, 2, INT)
            all(54..58, STORE, 2)
            all(59..78, STORE, 1)
            all(83..86, SIMPLE, 1, 3)
            all(87..87, SIMPLE, 1, 1)
            all(88..88, SIMPLE, 1, 2)
            all(89..95, COPY, 1)
            all(116..119, SIMPLE, 1)
            all(120..124 step 2, SIMPLE, 1, 2, INT)
            all(121..125 step 2, SIMPLE, 1, 3, LONG)
            all(126..130 step 2, SIMPLE, 1, 2, INT)
            all(127..131 step 2, SIMPLE, 1, 4, LONG)
            all(132..132, SIMPLE, 3)
            for ((op, takes, gives) in listOf(
                Triple(133, 1, LONG), Triple(134, 1, FLOAT), Triple(135, 1, DOUBLE), Triple(136, 2, INT), Triple(137, 2, FLOAT), Triple(138, 2, DOUBLE),
                Triple(139, 1, INT), Triple(140, 1, LONG), Triple(141, 1, DOUBLE), Triple(142, 2, INT), Triple(143, 2, LONG), Triple(144, 2, FLOAT),
            )) all(op..op, SIMPLE, 1, takes, gives)
            all(145..147, SIMPLE, 1)
            all(148..148, SIMPLE, 1, 4, INT)
            all(149..150, SIMPLE, 1, 2, INT)
            all(151..152, SIMPLE, 1, 4, INT)
            all(153..158, JUMP, 3, 1)
            all(159..166, JUMP, 3, 2)
            all(167..167, GOTO, 3)
            all(170..171, SWITCH, 1)
            all(172..177, END, 1)
            all(178..184, MEMBER, 3)
            all(185..186, MEMBER, 5)
            all(187..187, NEW, 3)
            all(188..188, NEW_ARRAY, 2)
            all(189..189, OBJECT_ARRAY, 3)
            all(190..190, SIMPLE, 1, 1, INT)
            all(191..191, END, 1)
            all(192..192, CAST, 3)
            all(193..193, SIMPLE, 3, 1, INT)
            all(194..195, SIMPLE, 1, 1)
            all(196..196, WIDE, 4)
            all(197..197, MANY, 4)
            all(198..199, JUMP, 3, 1)
            all(200..200, GOTO, 5)
        }
    }
}
