package org.jetbrains.kotlin.direct

import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.Type as AsmType
import org.jetbrains.org.objectweb.asm.tree.AbstractInsnNode
import org.jetbrains.org.objectweb.asm.tree.FieldInsnNode
import org.jetbrains.org.objectweb.asm.tree.IincInsnNode
import org.jetbrains.org.objectweb.asm.tree.IntInsnNode
import org.jetbrains.org.objectweb.asm.tree.InvokeDynamicInsnNode
import org.jetbrains.org.objectweb.asm.tree.JumpInsnNode
import org.jetbrains.org.objectweb.asm.tree.LabelNode
import org.jetbrains.org.objectweb.asm.tree.LdcInsnNode
import org.jetbrains.org.objectweb.asm.tree.LookupSwitchInsnNode
import org.jetbrains.org.objectweb.asm.tree.MethodInsnNode
import org.jetbrains.org.objectweb.asm.tree.MethodNode
import org.jetbrains.org.objectweb.asm.tree.MultiANewArrayInsnNode
import org.jetbrains.org.objectweb.asm.tree.TableSwitchInsnNode
import org.jetbrains.org.objectweb.asm.tree.TypeInsnNode
import org.jetbrains.org.objectweb.asm.tree.VarInsnNode

/** The constructor call of an object whose reference was in a variable before. The object is made right before the call, with its arguments in variables from [slot] on. */
internal class Creation(val type: String, val kinds: List<Char>, val slot: Int)

/** Numbers for the types in the code of a method. */
internal class Types {
    private val names = ArrayList<String>()
    private val numbers = HashMap<String, Int>()
    private val calls = HashMap<String, Int>()

    init { for (d in listOf("", "I", "J", "F", "D", "Z", "C", "B", "S", "null", OBJECT)) add(d) }

    private fun add(desc: String): Int = names.size.also { names.add(desc); numbers[desc] = it }
    fun of(desc: String): Int = numbers[desc] ?: add(desc)
    fun named(name: String): Int = of(if (name[0] == '[') name else "L$name;")

    /** The number of parameters of a method, and the type that it returns or [NOTHING] shifted by 8. */
    fun call(desc: String): Int = calls[desc] ?: run {
        val back = desc.substring(desc.indexOf(')') + 1)
        (paramDescs(desc).size or ((if (back == "V") NOTHING else of(back)) shl 8)).also { calls[desc] = it }
    }

    /** `L` for a reference, or else the descriptor. */
    fun kind(t: Int): Char = if (t >= NULL) 'L' else names[t][0]

    /** The type as the operand of an instruction. */
    fun name(t: Int): String = names[t].let { if (it[0] == 'L') it.substring(1, it.length - 1) else it }

    fun element(t: Int): Int = names[t].let { if (it[0] == '[') of(it.substring(1)) else NULL }

    fun merge(a: Int, b: Int): Int = when {
        a == b -> a
        a == TOP || b == TOP -> TOP
        a >= NULL && b >= NULL -> if (a == NULL) b else if (b == NULL) a else arrays(names[a], names[b])
        a.isInt && b.isInt -> INT
        else -> TOP
    }

    private val Int.isInt get() = this == INT || this in BOOLEAN..SHORT

    private fun arrays(a: String, b: String): Int {
        var n = 0
        while (a[n] == '[' && b[n] == '[') n++
        if (n > 0 && (a[n] != 'L' && a[n] != '[' || b[n] != 'L' && b[n] != '[')) n--
        return if (n == 0) ANY else of("[".repeat(n) + OBJECT)
    }

    companion object {
        /** A variable without a value that can be read. */
        const val TOP = 0
        const val INT = 1
        const val LONG = 2
        const val FLOAT = 3
        const val DOUBLE = 4
        const val BOOLEAN = 5
        const val SHORT = 8
        const val NULL = 9
        const val ANY = 10
        const val NOTHING = 0xFFFF
    }
}

/**
 * Follows the code of a method for a [StateMachine].
 *
 * A value is the number of its type. For an object that no constructor was
 * called for yet and for a `Unit`, it is the number of the instruction that
 * made it, together with [MADE] or [PLAIN_UNIT]: these instructions can go away
 * with all that only move the value. [HANDED] says that a value can come from
 * the call at a point.
 */
internal class CodeFlow(
    private val node: MethodNode, private val self: String, private val insns: Array<AbstractInsnNode>, private val locals: Int,
    private val guards: List<Guard>, private val points: List<Point>, private val gone: BooleanArray,
) {
    val types = Types()
    private val count = insns.size
    private val unit = types.of(UNIT)

    /** Whether any way leads to the instruction. */
    val reached = BooleanArray(count)

    /** Whether what an instruction takes from the top of the stack comes from the call at a point. */
    val handed = BooleanArray(count)

    /** The first variable that is free. */
    var top = 0
        private set

    /** The number of a place that several ways lead to plus one, by its instruction. */
    private val places = IntArray(count)
    private var placeCount = 0

    /** The point that an instruction begins, and whether it is part of one. */
    private val begins = arrayOfNulls<Point>(count)
    private val ends = arrayOfNulls<Point>(count)
    private val inPoint = BooleanArray(count)

    private var state = IntArray(locals + 32)
    private var depth = locals
    private var locks = 0

    /** What only moves the value of which instruction plus one, and the instructions whose value has another use. */
    private val moves = IntArray(count)
    private val used = BooleanArray(count)

    /** `Unit` values that can be in the same variable stay or go together. */
    private val same = HashMap<Int, Int>()
    private val calls = LinkedHashMap<Int, IntArray>()

    init {
        for (insn in insns) when (insn) {
            is JumpInsnNode -> place(insn.label)
            is TableSwitchInsnNode -> { place(insn.dflt); insn.labels.forEach(::place) }
            is LookupSwitchInsnNode -> { place(insn.dflt); insn.labels.forEach(::place) }
        }
        for (g in guards) if (places[g.handler] == 0) places[g.handler] = ++placeCount
        for (p in points) { begins[p.begin] = p; ends[p.end] = p; for (i in p.begin..p.end) inPoint[i] = true }
    }

    private fun at(n: AbstractInsnNode) = node.instructions.indexOf(n)
    private fun place(l: LabelNode) { val i = at(l); if (places[i] == 0) places[i] = ++placeCount }

    // ---- types ----

    private val known = arrayOfNulls<IntArray>(placeCount + 1)
    private val heights = IntArray(placeCount + 1)
    private val lockings = IntArray(placeCount + 1)
    private val waits = BooleanArray(count)
    private val work = ArrayList<Int>()

    fun forward() {
        var slot = 0
        fun parameter(t: Int) { state[slot++] = t; if (t == Types.LONG || t == Types.DOUBLE) slot++ }
        if (node.access and Opcodes.ACC_STATIC == 0) parameter(types.named(self))
        for (d in paramDescs(node.desc)) parameter(types.of(d))
        if (places[0] > 0) join(0, 0) else follow(0)
        while (work.isNotEmpty()) {
            val i = work.removeLast()
            waits[i] = false
            val n = places[i]
            val from = known[n]!!
            depth = locals + heights[n]
            room(1)
            from.copyInto(state, 0, 0, depth)
            locks = lockings[n]
            follow(i)
        }
    }

    private fun room(more: Int) { if (depth + more >= state.size) state = state.copyOf(state.size * 2 + more) }

    /** Follows the code from [start] until it ends or comes to a place where nothing is new. */
    private fun follow(start: Int) {
        var i = start
        // The variables have to be told to a handler again after each change.
        var changed = true
        while (true) {
            if (i == count) decline("coroutine without an end")
            if (i != start && places[i] > 0) { join(i, depth - locals); return }
            reached[i] = true
            val insn = insns[i]
            val op = insn.opcode
            if (op >= 0) {
                if (guards.isNotEmpty()) {
                    for (g in guards) if (i in g.start until g.end && (changed || i == start || !sameGuard(g, i))) handle(g)
                    changed = false
                }
                begins[i]?.let { p -> p.types = IntArray(locals) { plain(state[it]) }; p.locked = p.locked || locks > 0 }
                if (!execute(i, insn, op)) return
                if (op in Opcodes.ISTORE..Opcodes.ASTORE || op == Opcodes.IINC) changed = true
                if (ends[i] != null && depth != locals + 1) decline("loaded stack at a suspension")
            }
            i++
        }
    }

    /** Whether the instruction before [i] had the same handler. */
    private fun sameGuard(g: Guard, i: Int): Boolean {
        var k = i - 1
        while (k >= g.start) { if (insns[k].opcode >= 0) return reached[k]; k-- }
        return false
    }

    private fun handle(g: Guard) {
        val top = if (depth > locals) state[locals] else 0
        val height = depth
        room(1)
        state[locals] = types.named(g.type ?: "java/lang/Throwable")
        join(g.handler, 1)
        state[locals] = top
        depth = height
    }

    private fun join(i: Int, height: Int) {
        val n = places[i]
        val old = known[n]
        val size = locals + height
        if (old == null) {
            known[n] = state.copyOf(size)
            heights[n] = height
            lockings[n] = locks
        } else {
            if (heights[n] != height) decline("stacks of different heights in a coroutine")
            var changed = false
            for (k in 0 until size) if (old[k] != state[k]) {
                val m = merge(old[k], state[k])
                if (m != old[k]) { old[k] = m; changed = true }
            }
            if (!changed) return
        }
        if (!waits[i]) { waits[i] = true; work.add(i) }
    }

    private fun root(i: Int): Int { var r = i; while (true) r = same[r] ?: return r }

    private fun merge(a: Int, b: Int): Int {
        val handed = (a or b) and HANDED
        val x = a and HANDED.inv()
        val y = b and HANDED.inv()
        if (x == y) return x or handed
        if (x and PLAIN_UNIT != 0 && y and PLAIN_UNIT != 0) {
            val r = root(x and INDEX)
            val s = root(y and INDEX)
            if (r != s) { same[s] = r; if (used[s]) used[r] = true }
            return x or handed
        }
        if (x and MADE != 0 || y and MADE != 0) return Types.TOP or handed
        return types.merge(use(x), use(y)) or handed
    }

    /** The type of a value that has a use. */
    private fun use(v: Int): Int = if (v and PLAIN_UNIT != 0) { used[root(v and INDEX)] = true; unit } else v and HANDED.inv()

    /** The type of a value, or [Types.TOP] for one that no variable can keep over a suspension. */
    private fun plain(v: Int): Int = if (v and PLAIN_UNIT != 0) unit else if (v and MADE != 0) Types.TOP else v and HANDED.inv()

    private fun push(t: Int) { room(1); state[depth++] = t }
    private fun pop(): Int = use(state[--depth])
    private fun drop(n: Int) { for (k in 0 until n) pop() }

    /** What the instruction [i] does with a value that it copies. */
    private fun copy(i: Int, v: Int): Int {
        if (v and MADE != 0) { moves[i] = (v and INDEX) + 1; return v }
        return result(i, if (v and PLAIN_UNIT != 0) use(v) else v)
    }

    private fun result(i: Int, t: Int): Int = if (inPoint[i] && t and HANDED == 0 && t and MADE == 0 && t >= Types.NULL) t or HANDED else t
    private fun wide(v: Int) = v == Types.LONG || v == Types.DOUBLE

    /** Returns whether the code goes on behind the instruction. */
    private fun execute(i: Int, insn: AbstractInsnNode, op: Int): Boolean {
        fun give(t: Int) = push(result(i, t))
        when (op) {
            Opcodes.NOP -> {}
            Opcodes.ACONST_NULL -> give(Types.NULL)
            in Opcodes.ICONST_M1..Opcodes.ICONST_5, Opcodes.BIPUSH, Opcodes.SIPUSH -> give(Types.INT)
            Opcodes.LCONST_0, Opcodes.LCONST_1 -> give(Types.LONG)
            Opcodes.FCONST_0, Opcodes.FCONST_1, Opcodes.FCONST_2 -> give(Types.FLOAT)
            Opcodes.DCONST_0, Opcodes.DCONST_1 -> give(Types.DOUBLE)
            Opcodes.LDC -> give(when (val c = (insn as LdcInsnNode).cst) {
                is Int -> Types.INT
                is Long -> Types.LONG
                is Float -> Types.FLOAT
                is Double -> Types.DOUBLE
                is String -> types.of(STRING)
                is AsmType -> types.named(if (c.sort == AsmType.METHOD) "java/lang/invoke/MethodType" else "java/lang/Class")
                else -> decline("constant in a coroutine")
            })
            in Opcodes.ILOAD..Opcodes.ALOAD -> push(copy(i, state[(insn as VarInsnNode).`var`]))
            in Opcodes.ISTORE..Opcodes.ASTORE -> store(i, (insn as VarInsnNode).`var`)
            Opcodes.IINC -> state[(insn as IincInsnNode).`var`] = Types.INT
            Opcodes.IALOAD, Opcodes.BALOAD, Opcodes.CALOAD, Opcodes.SALOAD -> { drop(2); give(Types.INT) }
            Opcodes.LALOAD -> { drop(2); give(Types.LONG) }
            Opcodes.FALOAD -> { drop(2); give(Types.FLOAT) }
            Opcodes.DALOAD -> { drop(2); give(Types.DOUBLE) }
            Opcodes.AALOAD -> { pop(); give(types.element(pop())) }
            in Opcodes.IASTORE..Opcodes.SASTORE -> drop(3)
            Opcodes.POP -> {
                val v = state[--depth]
                handed[i] = v and HANDED != 0
                if (v and (MADE or PLAIN_UNIT) != 0) moves[i] = (v and INDEX) + 1
            }
            Opcodes.POP2 -> if (!wide(state[depth - 1])) drop(2) else drop(1)
            Opcodes.DUP -> { val v = state[depth - 1]; val c = copy(i, v); state[depth - 1] = kept(v); push(c) }
            Opcodes.DUP_X1 -> { val a = top(i); val b = pop(); push(copy(i, a)); push(b); push(a) }
            Opcodes.DUP_X2 -> {
                val a = top(i)
                val b = pop()
                if (wide(b)) { push(copy(i, a)); push(b); push(a) } else { val c = pop(); push(copy(i, a)); push(c); push(b); push(a) }
            }
            Opcodes.DUP2 -> {
                val a = top(i)
                if (wide(a)) { push(a); push(copy(i, a)) } else { val b = top(i); push(b); push(a); push(copy(i, b)); push(copy(i, a)) }
            }
            Opcodes.DUP2_X1 -> {
                val a = top(i)
                if (wide(a)) { val b = pop(); push(copy(i, a)); push(b); push(a) }
                else { val b = top(i); val c = pop(); push(copy(i, b)); push(copy(i, a)); push(c); push(b); push(a) }
            }
            Opcodes.DUP2_X2 -> {
                val a = top(i)
                val pair = if (wide(a)) intArrayOf(a) else intArrayOf(top(i), a)
                val c = pop()
                val under = if (wide(c)) intArrayOf(c) else intArrayOf(pop(), c)
                for (v in pair) push(copy(i, v))
                for (v in under) push(v)
                for (v in pair) push(v)
            }
            Opcodes.SWAP -> { val a = top(i); val b = top(i); push(copy(i, a)); push(copy(i, b)) }
            Opcodes.IADD, Opcodes.ISUB, Opcodes.IMUL, Opcodes.IDIV, Opcodes.IREM, Opcodes.ISHL, Opcodes.ISHR, Opcodes.IUSHR, Opcodes.IAND, Opcodes.IOR, Opcodes.IXOR,
            Opcodes.LCMP, Opcodes.FCMPL, Opcodes.FCMPG, Opcodes.DCMPL, Opcodes.DCMPG -> { drop(2); give(Types.INT) }
            Opcodes.LADD, Opcodes.LSUB, Opcodes.LMUL, Opcodes.LDIV, Opcodes.LREM, Opcodes.LSHL, Opcodes.LSHR, Opcodes.LUSHR, Opcodes.LAND, Opcodes.LOR, Opcodes.LXOR -> { drop(2); give(Types.LONG) }
            Opcodes.FADD, Opcodes.FSUB, Opcodes.FMUL, Opcodes.FDIV, Opcodes.FREM -> { drop(2); give(Types.FLOAT) }
            Opcodes.DADD, Opcodes.DSUB, Opcodes.DMUL, Opcodes.DDIV, Opcodes.DREM -> { drop(2); give(Types.DOUBLE) }
            Opcodes.INEG, Opcodes.L2I, Opcodes.F2I, Opcodes.D2I, Opcodes.I2B, Opcodes.I2C, Opcodes.I2S, Opcodes.ARRAYLENGTH, Opcodes.INSTANCEOF -> { pop(); give(Types.INT) }
            Opcodes.LNEG, Opcodes.I2L, Opcodes.F2L, Opcodes.D2L -> { pop(); give(Types.LONG) }
            Opcodes.FNEG, Opcodes.I2F, Opcodes.L2F, Opcodes.D2F -> { pop(); give(Types.FLOAT) }
            Opcodes.DNEG, Opcodes.I2D, Opcodes.L2D, Opcodes.F2D -> { pop(); give(Types.DOUBLE) }
            in Opcodes.IFEQ..Opcodes.IFLE, Opcodes.IFNULL, Opcodes.IFNONNULL -> { pop(); join(at((insn as JumpInsnNode).label), depth - locals) }
            in Opcodes.IF_ICMPEQ..Opcodes.IF_ACMPNE -> { drop(2); join(at((insn as JumpInsnNode).label), depth - locals) }
            Opcodes.GOTO -> { join(at((insn as JumpInsnNode).label), depth - locals); return false }
            Opcodes.TABLESWITCH -> { pop(); insn as TableSwitchInsnNode; for (l in insn.labels + insn.dflt) join(at(l), depth - locals); return false }
            Opcodes.LOOKUPSWITCH -> { pop(); insn as LookupSwitchInsnNode; for (l in insn.labels + insn.dflt) join(at(l), depth - locals); return false }
            in Opcodes.IRETURN..Opcodes.ARETURN -> { handed[i] = state[depth - 1] and HANDED != 0; pop(); return false }
            Opcodes.RETURN -> return false
            Opcodes.ATHROW -> { pop(); return false }
            Opcodes.GETSTATIC -> give(if (isUnit(insn) && !inPoint[i]) i or PLAIN_UNIT else types.of((insn as FieldInsnNode).desc))
            Opcodes.PUTSTATIC -> pop()
            Opcodes.GETFIELD -> { pop(); give(types.of((insn as FieldInsnNode).desc)) }
            Opcodes.PUTFIELD -> drop(2)
            in Opcodes.INVOKEVIRTUAL..Opcodes.INVOKEDYNAMIC -> call(i, insn, op)
            Opcodes.NEW -> push(i or MADE)
            Opcodes.NEWARRAY -> { pop(); give(types.of(PRIMITIVE_ARRAYS[(insn as IntInsnNode).operand - Opcodes.T_BOOLEAN])) }
            Opcodes.ANEWARRAY -> { pop(); give(types.of("[" + (insn as TypeInsnNode).desc.let { if (it[0] == '[') it else "L$it;" })) }
            Opcodes.CHECKCAST -> {
                val from = state[depth - 1] and HANDED
                val t = pop()
                push(if (from != 0) (if (t == Types.NULL) t else types.named((insn as TypeInsnNode).desc)) or HANDED else result(i, if (t == Types.NULL) t else types.named((insn as TypeInsnNode).desc)))
            }
            Opcodes.MONITORENTER -> { pop(); locks++ }
            Opcodes.MONITOREXIT -> { pop(); locks-- }
            Opcodes.MULTIANEWARRAY -> { insn as MultiANewArrayInsnNode; drop(insn.dims); give(types.of(insn.desc)) }
            else -> decline("instruction $op in a coroutine")
        }
        return true
    }

    /** The value on top, which other values are put under. */
    private fun top(i: Int): Int = state[--depth].let { if (it and MADE != 0) decline("new object under another value") else if (it and PLAIN_UNIT != 0) use(it) else it }

    /** What a copy leaves of a value. */
    private fun kept(v: Int) = if (v and PLAIN_UNIT != 0) unit else v

    private fun store(i: Int, slot: Int) {
        val v = state[--depth]
        val nameless = v and PLAIN_UNIT != 0 && node.localVariables.none { it.index == slot }
        if (nameless) moves[i] = (v and INDEX) + 1
        state[slot] = if (nameless) v else copy(i, v)
        if (wide(v)) state[slot + 1] = Types.TOP
        if (slot > 0 && wide(state[slot - 1])) state[slot - 1] = Types.TOP
    }

    private fun call(i: Int, insn: AbstractInsnNode, op: Int) {
        val call = types.call(if (insn is MethodInsnNode) insn.desc else (insn as InvokeDynamicInsnNode).desc)
        val n = call and 0xFF
        if (op == Opcodes.INVOKESPECIAL && (insn as MethodInsnNode).name == "<init>") {
            val v = state[depth - n - 1]
            if (v and MADE == 0) decline("constructor call in a coroutine")
            calls[i] = IntArray(n + 1) { if (it == 0) v else plain(state[depth - n - 1 + it]) }
            drop(n)
            depth -= 2
            push(result(i, types.named((insns[v and INDEX] as TypeInsnNode).desc)))
            return
        }
        drop(if (op == Opcodes.INVOKESTATIC || op == Opcodes.INVOKEDYNAMIC) n else n + 1)
        val t = call shr 8
        if (t != Types.NOTHING) push(result(i, t))
    }

    // ---- what goes away ----

    /** Leaves out code that no way leads to, and each `Unit` that only goes to a variable without a name or away. */
    fun clean() {
        for (i in 0 until count) {
            if (!reached[i]) { if (insns[i] !is LabelNode) gone[i] = true; continue }
            val m = if (isUnit(insns[i]) && !inPoint[i]) i else moves[i] - 1
            if (m >= 0 && isUnit(insns[m]) && !used[root(m)]) gone[i] = true
        }
    }

    /** Moves the instruction that makes an object to its constructor call where a variable had the object before. No field of a continuation can keep that. */
    fun creations(free: Int): Map<Int, Creation> {
        top = free
        if (calls.isEmpty()) return emptyMap()
        val uses = HashMap<Int, Int>()
        for (i in 0 until count) if (moves[i] > 0) uses[moves[i] - 1] = (uses[moves[i] - 1] ?: 0) + 1
        val result = HashMap<Int, Creation>()
        for (i in calls.keys.sorted()) {
            val c = calls.getValue(i)
            val made = c[0] and INDEX
            if ((uses[made] ?: 0) < 2) continue
            gone[made] = true
            for (k in 0 until count) if (moves[k] == made + 1) gone[k] = true
            val kinds = (1 until c.size).map { types.kind(c[it]) }
            result[i] = Creation((insns[made] as TypeInsnNode).desc, kinds, top)
            for (k in kinds) top += width(k)
        }
        return result
    }

    // ---- variables, from the end ----

    private val words = (locals + 63) shr 6

    /** The variables in use at each place. */
    private var needs = emptyArray<LongArray>()

    fun live() = backwards(false)

    /** Finds for each point what later points keep. */
    fun wanted() = backwards(true)

    private fun backwards(wanted: Boolean) {
        needs = Array(placeCount + 1) { LongArray(words) }
        val now = LongArray(words)
        fun add(i: Int) { val from = needs[places[i]]; for (w in 0 until words) now[w] = now[w] or from[w] }
        do {
            var changed = false
            now.fill(0)
            for (i in count - 1 downTo 0) {
                if (!reached[i]) { now.fill(0); continue }
                val insn = insns[i]
                val op = insn.opcode
                when {
                    op == Opcodes.GOTO -> { now.fill(0); add(at((insn as JumpInsnNode).label)) }
                    insn is JumpInsnNode -> add(at(insn.label))
                    op == Opcodes.TABLESWITCH -> { now.fill(0); insn as TableSwitchInsnNode; for (l in insn.labels) add(at(l)); add(at(insn.dflt)) }
                    op == Opcodes.LOOKUPSWITCH -> { now.fill(0); insn as LookupSwitchInsnNode; for (l in insn.labels) add(at(l)); add(at(insn.dflt)) }
                    op in Opcodes.IRETURN..Opcodes.RETURN || op == Opcodes.ATHROW -> now.fill(0)
                }
                for (g in guards) if (i in g.start until g.end) add(g.handler)
                if (!gone[i]) when (insn) {
                    is VarInsnNode -> {
                        val bit = 1L shl insn.`var`
                        val w = insn.`var` shr 6
                        if (op >= Opcodes.ISTORE) now[w] = now[w] and bit.inv() else if (!wanted) now[w] = now[w] or bit
                    }
                    is IincInsnNode -> {
                        val bit = 1L shl insn.`var`
                        val w = insn.`var` shr 6
                        now[w] = if (wanted) now[w] and bit.inv() else now[w] or bit
                    }
                }
                if (wanted) {
                    ends[i]?.let { it.wanted = now.copyOf(); now.fill(0) }
                    begins[i]?.let { p -> for (k in p.references) now[k.slot shr 6] = now[k.slot shr 6] or (1L shl k.slot); for (k in p.primitives) now[k.slot shr 6] = now[k.slot shr 6] or (1L shl k.slot) }
                } else begins[i]?.let { it.live = now.copyOf() }
                if (places[i] > 0) {
                    val old = needs[places[i]]
                    for (w in 0 until words) if (old[w] != now[w]) { old[w] = now[w]; changed = true }
                }
            }
        } while (changed)
    }

    /** A point that keeps the variable, to which a way leads from [p] without a store. */
    fun keeper(p: Point, slot: Int): Point {
        val seen = BooleanArray(count)
        val work = ArrayList<Int>()
        work.add(p.end + 1)
        while (work.isNotEmpty()) {
            val i = work.removeLast()
            if (seen[i]) continue
            seen[i] = true
            begins[i]?.let { q -> if (q.kept(slot) != null) return q }
            val insn = insns[i]
            if (!gone[i] && (insn is VarInsnNode && insn.opcode >= Opcodes.ISTORE && insn.`var` == slot || insn is IincInsnNode && insn.`var` == slot)) continue
            for (g in guards) if (i in g.start until g.end) work.add(g.handler)
            when {
                insn is JumpInsnNode -> { work.add(at(insn.label)); if (insn.opcode == Opcodes.GOTO) continue }
                insn is TableSwitchInsnNode -> { for (l in insn.labels + insn.dflt) work.add(at(l)); continue }
                insn is LookupSwitchInsnNode -> { for (l in insn.labels + insn.dflt) work.add(at(l)); continue }
                insn.opcode in Opcodes.IRETURN..Opcodes.RETURN || insn.opcode == Opcodes.ATHROW -> continue
            }
            work.add(i + 1)
        }
        error("no point keeps the variable")
    }

    /** Finds for each point how many fields the points right before it use at most. */
    fun before() {
        val most = IntArray(placeCount + 1) { -1 }
        fun reach(i: Int, n: Int): Boolean = (n > most[places[i]]).also { if (it) most[places[i]] = n }
        do {
            var changed = false
            var now = -1
            for (i in 0 until count) {
                if (!reached[i]) { now = -1; continue }
                if (places[i] > 0) now = maxOf(now, most[places[i]]).also { most[places[i]] = it }
                begins[i]?.let { it.before = now }
                ends[i]?.let { now = it.used }
                for (g in guards) if (i in g.start until g.end && reach(g.handler, now)) changed = true
                when (val insn = insns[i]) {
                    is JumpInsnNode -> { if (reach(at(insn.label), now)) changed = true; if (insn.opcode == Opcodes.GOTO) now = -1 }
                    is TableSwitchInsnNode -> { for (l in insn.labels + insn.dflt) if (reach(at(l), now)) changed = true; now = -1 }
                    is LookupSwitchInsnNode -> { for (l in insn.labels + insn.dflt) if (reach(at(l), now)) changed = true; now = -1 }
                    else -> if (insn.opcode in Opcodes.IRETURN..Opcodes.RETURN || insn.opcode == Opcodes.ATHROW) now = -1
                }
            }
        } while (changed)
    }

    companion object {
        const val HANDED = 1 shl 30
        const val PLAIN_UNIT = 1 shl 29
        const val MADE = 1 shl 28
        const val INDEX = MADE - 1
        private val PRIMITIVE_ARRAYS = arrayOf("[Z", "[C", "[F", "[D", "[B", "[S", "[I", "[J")
    }
}

/** How many variables a value of the kind takes. */
internal fun width(kind: Char): Int = if (kind == 'J' || kind == 'D') 2 else 1

internal fun isUnit(insn: AbstractInsnNode): Boolean = insn.opcode == Opcodes.GETSTATIC && (insn as FieldInsnNode).let { it.owner == "kotlin/Unit" && it.name == "INSTANCE" }
