package org.jetbrains.kotlin.direct

import org.jetbrains.org.objectweb.asm.Label
import org.jetbrains.org.objectweb.asm.MethodVisitor
import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.tree.AbstractInsnNode
import org.jetbrains.org.objectweb.asm.tree.IincInsnNode
import org.jetbrains.org.objectweb.asm.tree.IntInsnNode
import org.jetbrains.org.objectweb.asm.tree.JumpInsnNode
import org.jetbrains.org.objectweb.asm.tree.LabelNode
import org.jetbrains.org.objectweb.asm.tree.LineNumberNode
import org.jetbrains.org.objectweb.asm.tree.LookupSwitchInsnNode
import org.jetbrains.org.objectweb.asm.tree.MethodInsnNode
import org.jetbrains.org.objectweb.asm.tree.MethodNode
import org.jetbrains.org.objectweb.asm.tree.TableSwitchInsnNode
import org.jetbrains.org.objectweb.asm.tree.TypeInsnNode
import org.jetbrains.org.objectweb.asm.tree.VarInsnNode

private const val INTRINSICS = "kotlin/coroutines/intrinsics/IntrinsicsKt"
private const val BOXING = "kotlin/coroutines/jvm/internal/Boxing"
private const val INTERNAL = "kotlin/coroutines/jvm/internal/"
private const val COMPLETION = "\$completion"
private val CALLS = setOf(Opcodes.INVOKESTATIC, Opcodes.INVOKEVIRTUAL, Opcodes.INVOKEINTERFACE)

/** The methods that box a value in a coroutine, by the class of the box. */
private val boxings = hashMapOf(
    "java/lang/Boolean" to "boxBoolean", "java/lang/Character" to "boxChar", "java/lang/Byte" to "boxByte", "java/lang/Short" to "boxShort",
    "java/lang/Integer" to "boxInt", "java/lang/Long" to "boxLong", "java/lang/Float" to "boxFloat", "java/lang/Double" to "boxDouble",
)

/** A set of variables. */
internal fun LongArray.has(i: Int) = i shr 6 < size && this[i shr 6] and (1L shl i) != 0L

/** A call between two marks where the coroutine can be suspended. [begin] is the first instruction of the mark before it, [end] the last of that behind. */
internal class Point(val begin: Int, val end: Int) {
    /** The types of the variables before it. */
    var types = IntArray(0)

    /** The variables that the code behind it reads. */
    var live = LongArray(0)

    /** The variables that another point keeps later, if no store comes between. */
    var wanted = LongArray(0)
    var locked = false
    var inTry = false

    /** The line of the call, and whether it has to be told once more here. */
    var line = -1
    var repeats = false

    /** The next line and its instruction, and whether there is no call or branch before it. */
    var next = -1
    var nextAt = -1
    var certain = false

    /** The last instruction of those behind it that take a value out of its box. They only run when the coroutine goes on. */
    var unboxed = -1

    val references = ArrayList<Kept>()
    val primitives = ArrayList<Kept>()

    /** Variables that get a first value when the coroutine goes on, for a later point that keeps them. */
    val fresh = ArrayList<Kept>(0)

    fun kept(slot: Int): Kept? = references.firstOrNull { it.slot == slot } ?: primitives.firstOrNull { it.slot == slot }

    /** How many fields hold references here, and at most at the points right before, or -1 if there is none. */
    var used = 0
    var before = -1

    val resume = Label()
    val tryEnd = Label()
    val tryStart = Label()
}

/** A variable that is kept over a suspension in [field], which is null for one that only holds null. One that is not [live] is only there for a debugger. */
internal class Kept(val slot: Int, val type: Int, val field: String?, val live: Boolean) {
    var name: String? = null

    /** Where a debugger shows the variable again. */
    var again: Label? = null
}

/** The name that a debugger shows for a variable, from the instruction [start] to [end]. */
private class Shown(val name: String, val desc: String, val signature: String?, val slot: Int, val start: Int, var end: Int, var from: Label, var to: Label)

/** The code from [start] to [end], whose exceptions go to [handler]. */
internal class Guard(val start: Int, val end: Int, val handler: Int, val type: String?)

/**
 * Splits the code of a suspend function or lambda at its suspension points.
 * The result does what K2 makes of it: a state machine that keeps its
 * variables in fields of the continuation, or the plain code if every point
 * is a tail call.
 *
 * For that it has to know the types of the variables at each point and which
 * of them are in use. [CodeFlow] follows the code once forward and twice back
 * and writes numbers into arrays. After that the code goes to the class file
 * in one pass, with all that is new. The transformer of K2 changes a list of
 * instructions in many steps and follows it with objects before each. That
 * was more than half of the time for a module full of coroutines.
 *
 * The emitter leaves nothing on the operand stack that has to outlive a
 * suspension or a `try`, which K2 has to repair here.
 */
internal class StateMachine(private val node: MethodNode, private val owner: ClassGen, private val split: Splitting) {
    private val insns = node.instructions.toArray()
    private val count = insns.size
    private val static = node.access and Opcodes.ACC_STATIC != 0
    private val parameters = ConstantPool.argumentSize(node.desc) + if (static) 0 else 1
    private val locals = maxOf(parameters, insns.maxOf(::extent), node.localVariables.maxOfOrNull { it.index + width(it.desc[0]) } ?: 0)

    /** The parameter of a function for the continuation of its caller. A lambda is its own continuation. */
    private val completion = if (split.function) parameters - 1 else -1
    private val data = if (split.function) locals else 1
    private val continuation = if (split.function) locals + 1 else 0
    private val points = ArrayList<Point>()
    private val shown = ArrayList<Shown>()

    /** Instructions that do not get into the class file. */
    private val gone = BooleanArray(count)
    private val marks = BooleanArray(count)
    private val guards = node.tryCatchBlocks.map { Guard(at(it.start), at(it.end), at(it.handler), it.type) }

    private fun at(n: AbstractInsnNode) = node.instructions.indexOf(n)
    private fun label(i: Int): Label = (insns[i] as LabelNode).label

    private fun extent(insn: AbstractInsnNode): Int = when (insn) {
        is VarInsnNode -> insn.`var` + when (insn.opcode) { Opcodes.LLOAD, Opcodes.DLOAD, Opcodes.LSTORE, Opcodes.DSTORE -> 2; else -> 1 }
        is IincInsnNode -> insn.`var` + 1
        else -> 0
    }

    private lateinit var flow: CodeFlow

    /** Where a function has its continuation, where also what it was given to go on, and the end of both. */
    private val go = Label()
    private val given = Label()
    private val stop = Label()

    fun write(to: MethodVisitor) {
        findPoints()
        flow = CodeFlow(node, owner.name, insns, locals, guards, points, gone)
        flow.forward()
        points.removeIf { !flow.reached[it.end] }
        if (points.any { it.locked }) decline("suspend call in a monitor")
        for (v in node.localVariables) {
            val start = at(v.start)
            val end = at(v.end)
            if ((start until end).any { insns[it].opcode >= 0 && flow.reached[it] }) shown.add(Shown(v.name, v.desc, v.signature, v.index, start, end, v.start.label, v.end.label))
        }
        flow.clean()
        findLines()
        if (split.function && points.all(::isTailCall)) return plain(to)
        for (p in points) p.inTry = guards.any { it.start < p.begin && p.begin < it.end }
        val creations = flow.creations(if (split.function) locals + 2 else locals)
        if (split.function) {
            shown.add(Shown("\$continuation", CONTINUATION, null, continuation, count, count, go, stop))
            shown.add(Shown("\$result", OBJECT, null, data, count, count, given, stop))
        }
        if (points.isNotEmpty()) keep()
        describe()
        machine(to, creations, flow.top)
    }

    // ---- points ----

    /** The number of the mark that ends at the instruction, or -1. */
    private fun mark(i: Int): Int {
        val insn = insns[i]
        if (insn.opcode != Opcodes.INVOKESTATIC || (insn as MethodInsnNode).owner != "kotlin/jvm/internal/InlineMarker" || insn.name != "mark") return -1
        val before = insns[i - 1]
        return if (before is IntInsnNode) before.operand else before.opcode - Opcodes.ICONST_0
    }

    private fun findPoints() {
        var begin = -1
        for (i in 1 until count) {
            val insn = insns[i]
            if (insn.opcode != Opcodes.INVOKESTATIC) continue
            insn as MethodInsnNode
            if (insn.name == "valueOf" && insn.desc[2] == ')') boxings[insn.owner]?.let { insn.owner = BOXING; insn.name = it }
            val kind = mark(i)
            if (kind < 0) continue
            for (k in i - 1..i) { gone[k] = true; marks[k] = true }
            when (kind) {
                // Of two points inside each other only the inner one is one.
                0 -> begin = i - 1
                1 -> { if (begin >= 0) points.add(Point(begin, i)); begin = -1 }
                8 -> if (points.lastOrNull()?.end != i - 2) decline("mark of a value class")
                9 -> { gone[i - 2] = true; points.last().unboxed = i }
                11, 12 -> {}
                else -> decline("mark $kind in a coroutine")
            }
        }
    }

    private fun findLines() {
        fun line(i: Int) = (insns[i] as? LineNumberNode)?.line?.takeIf { flow.reached[i] } ?: -1
        for ((n, p) in points.withIndex()) {
            val before = points.getOrNull(n - 1)
            var i = p.begin - 1
            while (i >= 0 && line(i) < 0) {
                if (i == before?.end && before.line >= 0) { p.repeats = true; break }
                i--
            }
            p.line = if (p.repeats) before!!.line else if (i >= 0) line(i) else -1
        }
        for ((n, p) in points.withIndex()) {
            val after = points.getOrNull(n + 1)?.takeIf { it.repeats }
            p.certain = true
            for (i in p.end + 1 until count) {
                if (i == after?.begin) { p.next = after.line; p.nextAt = i; break }
                if (!flow.reached[i]) continue
                if (line(i) >= 0) { p.next = line(i); p.nextAt = i; break }
                if (insns[i].let { it is MethodInsnNode || it is JumpInsnNode || it is TableSwitchInsnNode || it is LookupSwitchInsnNode }) p.certain = false
            }
            if (p.next < 0) p.certain = false
        }
    }

    // ---- tail calls ----

    /** The next instruction that does something, which can be behind a jump, or -1. */
    private fun follow(from: Int): Int {
        var i = from + 1
        for (step in 0..count) {
            if (i >= count) return -1
            val insn = insns[i]
            i = when {
                insn.opcode == Opcodes.NOP || insn.opcode < 0 || gone[i] -> i + 1
                insn.opcode == Opcodes.GOTO -> at((insn as JumpInsnNode).label)
                else -> return i
            }
        }
        return -1
    }

    private fun givesUnit(i: Int): Boolean {
        val next = follow(i)
        return next >= 0 && isUnit(insns[next]) && follow(next).let { it >= 0 && (insns[it].opcode == Opcodes.ARETURN || insns[it].opcode == Opcodes.POP && givesUnit(it)) }
    }

    /** Whether the function does nothing with the result of the call but return it. */
    private fun isTailCall(p: Point): Boolean {
        if (guards.any { p.begin in it.start until it.end }) return false
        if ((p.begin + 2 until p.end).none { i -> insns[i].let { it is MethodInsnNode && mark(i) < 0 || it.opcode == Opcodes.INVOKEDYNAMIC } }) return true
        val unit = mark(p.begin + 3) == 11
        val seen = HashSet<Int>()
        val work = ArrayList<Int>()
        work.add(p.end)
        while (work.isNotEmpty()) {
            val i = work.removeLast()
            if (!seen.add(i)) continue
            val insn = insns[i]
            val op = insn.opcode
            if (op == Opcodes.ARETURN || unit && op == Opcodes.POP && !gone[i] && givesUnit(i)) { if (!flow.handed[i]) return false; continue }
            val harmless = op < 0 || gone[i] || op == Opcodes.NOP || op in Opcodes.POP..Opcodes.SWAP || op in Opcodes.IFEQ..Opcodes.GOTO || op == Opcodes.CHECKCAST ||
                insn is VarInsnNode && node.localVariables.none { it.index == insn.`var` && i in at(it.start)..at(it.end) }
            if (!harmless) return false
            if (insn is JumpInsnNode && !gone[i]) work.add(at(insn.label))
            if (op != Opcodes.GOTO || gone[i]) work.add(i + 1)
            for (g in guards) if (i in g.start until g.end) work.add(g.handler)
        }
        return true
    }

    /** The code of a function that needs no state. A continuation says for a debugger who waits for the result. */
    private fun plain(to: MethodVisitor) {
        val wraps = HashMap<Int, Point>()
        for (p in points) {
            var i = p.begin
            fun back() { do i-- while (i >= 0 && (insns[i].opcode < 0 || gone[i] && !marks[i])) }
            back()
            val call = insns[p.begin + if (marks[p.begin + 2]) 4 else 2]
            if (call is MethodInsnNode && call.name.endsWith("\$default")) for (d in paramDescs(call.desc).asReversed()) { if (d == CONTINUATION) break; back() }
            if (i >= 0 && insns[i].opcode == Opcodes.ALOAD && !gone[i]) wraps[i] = p
        }
        val points = HashMap<Int, Point>()
        for (p in this.points) { points[p.begin] = p; points[p.end] = p }
        to.visitCode()
        for (g in guards) if (written(g.start, g.end)) to.visitTryCatchBlock(label(g.start), label(g.end), label(g.handler), g.type)
        var unboxed = -1
        for (i in 0 until count) {
            val p = points[i]
            if (i == p?.begin) {
                if (p.repeats) to.line(p.line)
                if (p !in wraps.values) { wrap(to, p); to.visitVarInsn(Opcodes.ASTORE, completion) }
            }
            val wrapped = wraps[i]
            if (wrapped != null) wrap(to, wrapped) else if (!gone[i] && i > unboxed) insns[i].accept(to)
            if (i == p?.end) {
                unboxed = p.unboxed
                if (follow(i).let { it < 0 || insns[it].opcode != Opcodes.ARETURN }) {
                    val on = Label()
                    to.visitInsn(Opcodes.DUP)
                    to.suspended()
                    to.visitJumpInsn(Opcodes.IF_ACMPNE, on)
                    to.visitInsn(Opcodes.ARETURN)
                    to.visitLabel(on)
                }
            }
        }
        for (s in shown) to.visitLocalVariable(s.name, s.desc, s.signature, s.from, s.to, s.slot)
        to.visitMaxs(0, locals)
    }

    private fun wrap(to: MethodVisitor, p: Point) {
        val visible = shown.filter { it.name != COMPLETION && it.start < p.begin && p.begin < it.end }
        to.visitLdcInsn(owner.name.replace('/', '.'))
        to.visitLdcInsn(node.name)
        to.visitLdcInsn(source())
        to.int(maxOf(p.line, 0))
        to.int(visible.size * 2)
        to.visitTypeInsn(Opcodes.ANEWARRAY, "java/lang/Object")
        for ((n, s) in visible.withIndex()) {
            to.visitInsn(Opcodes.DUP)
            to.int(2 * n)
            to.visitLdcInsn(s.name)
            to.visitInsn(Opcodes.AASTORE)
            to.visitInsn(Opcodes.DUP)
            to.int(2 * n + 1)
            to.visitVarInsn(loadOf(s.desc[0]), s.slot)
            if (isPrimitive(s.desc)) boxOf(s.desc).let { to.visitMethodInsn(Opcodes.INVOKESTATIC, it, "valueOf", "(${s.desc})L$it;", false) }
            to.visitInsn(Opcodes.AASTORE)
        }
        to.visitVarInsn(Opcodes.ALOAD, completion)
        to.visitMethodInsn(Opcodes.INVOKESTATIC, INTERNAL + "TailCallAsyncStackTraceEntryKt", "wrapContinuation", "($STRING$STRING${STRING}I[$OBJECT$CONTINUATION)$CONTINUATION", false)
    }

    // ---- what is kept ----

    /** Whether the variable has a name again behind [i] without a store in between, as after a copy of a `finally` block. */
    private fun shownLater(slot: Int, i: Int): Boolean {
        val next = shown.filter { it.slot == slot && it.start > i }.minByOrNull { it.start } ?: return false
        for (k in i until next.start) if (!gone[k] && insns[k].let { it is VarInsnNode && it.opcode >= Opcodes.ISTORE && it.`var` == slot }) return false
        return (next.start until next.end).any { insns[it].opcode >= 0 && (!gone[it] || marks[it]) }
    }

    private fun keep() {
        flow.live()
        // The last number of a field for each kind of value.
        val last = LinkedHashMap<Char, Int>()
        val first = HashMap<Char, Int>()
        for ((t, n) in split.fields) { last[t.descriptor[0]] = n; first[t.descriptor[0]] = n + 1 }
        val numbers = LinkedHashMap<Char, Int>()
        for (p in points) {
            numbers.clear()
            for (slot in 0 until locals) {
                val t = p.types[slot]
                if (t == Types.TOP || slot == 0 && !static || slot == completion || slot == data) continue
                val name = shown.firstOrNull { it.slot == slot && it.start < p.begin && p.begin < it.end }?.name
                val live = p.live.has(slot)
                if (!live && name == null && !shownLater(slot, p.begin)) continue
                if (t == Types.NULL) { p.references.add(Kept(slot, t, null, live)); continue }
                val kind = flow.types.kind(t)
                val n = numbers[kind] ?: 0
                numbers[kind] = n + 1
                (if (kind == 'L') p.references else p.primitives).add(Kept(slot, t, "$kind$$n", live).also { it.name = name })
            }
            p.used = numbers['L'] ?: 0
            for ((kind, n) in numbers) last[kind] = maxOf(last[kind] ?: 0, n - 1)
        }
        flow.before()
        if (points.size > 1) flow.wanted()
        for (p in points) {
            for (slot in 0 until locals) if (p.wanted.has(slot) && p.kept(slot) == null) p.fresh.add(Kept(slot, flow.keeper(p, slot).kept(slot)!!.type, null, false))
            for (k in p.references + p.primitives) {
                val s = shown.firstOrNull { it.slot == k.slot && it.start <= p.begin && it.end > p.end } ?: continue
                val again = Label()
                k.again = again
                shown.add(Shown(s.name, s.desc, s.signature, s.slot, p.end, s.end, again, s.to))
                s.end = p.end
                s.to = p.resume
            }
        }
        for ((kind, n) in last) for (i in (first[kind] ?: 0)..n) split.state().cw.visitField(0, "$kind$$i", if (kind == 'L') OBJECT else kind.toString(), null, null).visitEnd()
    }

    // ---- the state machine ----

    private fun MethodVisitor.int(n: Int) = when (n) {
        in -1..5 -> visitInsn(Opcodes.ICONST_0 + n)
        in Byte.MIN_VALUE..Byte.MAX_VALUE -> visitIntInsn(Opcodes.BIPUSH, n)
        in Short.MIN_VALUE..Short.MAX_VALUE -> visitIntInsn(Opcodes.SIPUSH, n)
        else -> visitLdcInsn(n)
    }

    private fun MethodVisitor.line(n: Int) { val l = Label(); visitLabel(l); visitLineNumber(n, l) }
    private fun MethodVisitor.suspended() = visitMethodInsn(Opcodes.INVOKESTATIC, INTRINSICS, "getCOROUTINE_SUSPENDED", "()$OBJECT", false)
    private fun MethodVisitor.throwFailure() { visitVarInsn(Opcodes.ALOAD, data); visitMethodInsn(Opcodes.INVOKESTATIC, "kotlin/ResultKt", "throwOnFailure", "($OBJECT)V", false) }
    private fun MethodVisitor.state(op: Int, field: String, desc: String) = visitFieldInsn(op, split.state().name, field, desc)

    private fun loadOf(kind: Char) = when (kind) { 'J' -> Opcodes.LLOAD; 'F' -> Opcodes.FLOAD; 'D' -> Opcodes.DLOAD; 'L', '[' -> Opcodes.ALOAD; else -> Opcodes.ILOAD }
    private fun storeOf(kind: Char) = loadOf(kind) + Opcodes.ISTORE - Opcodes.ILOAD
    private fun written(start: Int, end: Int) = (start until end).any { !gone[it] && insns[it].opcode >= 0 }
    private fun source() = java.io.File(owner.file.ast.file).name

    private fun machine(to: MethodVisitor, creations: Map<Int, Creation>, top: Int) {
        val begin = Label()
        val end = Label()
        val unknown = Label()
        val first = Label()
        // Without a `try` around a point, one check for a failure in front of all is enough.
        val checksOnce = !split.function && points.none { it.inTry }
        to.visitCode()
        for (g in guards) if (written(g.start, g.end)) {
            var from = label(g.start)
            for (p in points) if (g.start < p.begin && p.begin < g.end) {
                to.visitTryCatchBlock(from, p.tryEnd, label(g.handler), g.type)
                from = p.tryStart
            }
            to.visitTryCatchBlock(from, label(g.end), label(g.handler), g.type)
        }
        to.visitLabel(begin)
        if (split.function) enter(to)
        to.suspended()
        to.line(split.line)
        to.visitVarInsn(Opcodes.ASTORE, top)
        if (checksOnce) to.throwFailure()
        to.visitVarInsn(Opcodes.ALOAD, continuation)
        to.state(Opcodes.GETFIELD, "label", "I")
        to.visitTableSwitchInsn(0, points.size, unknown, first, *Array(points.size) { points[it].resume })
        to.visitLabel(first)
        if (!checksOnce) to.throwFailure()
        var at = 0
        for ((n, p) in points.withIndex()) {
            code(to, at, p.begin, creations)
            leave(to, p, n)
            code(to, p.begin, p.end + 1, creations)
            at = resume(to, p, top, checksOnce, points.getOrNull(n + 1))
        }
        code(to, at, count, creations)
        to.visitLabel(stop)
        to.visitLabel(unknown)
        to.visitLineNumber(split.line, unknown)
        to.visitTypeInsn(Opcodes.NEW, "java/lang/IllegalStateException")
        to.visitInsn(Opcodes.DUP)
        to.visitLdcInsn("call to 'resume' before 'invoke' with coroutine")
        to.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/IllegalStateException", "<init>", "($STRING)V", false)
        to.visitInsn(Opcodes.ATHROW)
        to.visitLabel(end)
        val named = BooleanArray(parameters)
        for (s in shown) {
            if (s.slot >= parameters) to.visitLocalVariable(s.name, s.desc, s.signature, s.from, s.to, s.slot)
            else if (!named[s.slot]) { named[s.slot] = true; to.visitLocalVariable(s.name, s.desc, s.signature, begin, end, s.slot) }
        }
        to.visitMaxs(0, top + 1)
    }

    private fun code(to: MethodVisitor, from: Int, until: Int, creations: Map<Int, Creation>) {
        for (i in from until until) if (!gone[i]) {
            val insn = insns[i]
            if (creations.isNotEmpty()) creations[i]?.let { c ->
                var slot = c.slot
                for (k in c.kinds.asReversed()) { to.visitVarInsn(storeOf(k), slot); slot += width(k) }
                to.visitTypeInsn(Opcodes.NEW, c.type)
                to.visitInsn(Opcodes.DUP)
                for (k in c.kinds) { slot -= width(k); to.visitVarInsn(loadOf(k), slot) }
            }
            if (split.function && insn is VarInsnNode && insn.`var` == completion) to.visitVarInsn(insn.opcode, continuation) else insn.accept(to)
        }
    }

    /** Takes the state from the continuation if the function goes on, which the sign of its label says. Any other call starts with a new one. */
    private fun enter(to: MethodVisitor) {
        val state = split.state().name
        val create = Label()
        to.visitVarInsn(Opcodes.ALOAD, completion)
        to.visitTypeInsn(Opcodes.INSTANCEOF, state)
        to.visitJumpInsn(Opcodes.IFEQ, create)
        to.visitVarInsn(Opcodes.ALOAD, completion)
        to.visitTypeInsn(Opcodes.CHECKCAST, state)
        to.visitVarInsn(Opcodes.ASTORE, continuation)
        to.visitVarInsn(Opcodes.ALOAD, continuation)
        to.state(Opcodes.GETFIELD, "label", "I")
        to.int(Int.MIN_VALUE)
        to.visitInsn(Opcodes.IAND)
        to.visitJumpInsn(Opcodes.IFEQ, create)
        to.visitVarInsn(Opcodes.ALOAD, continuation)
        to.visitInsn(Opcodes.DUP)
        to.state(Opcodes.GETFIELD, "label", "I")
        to.int(Int.MIN_VALUE)
        to.visitInsn(Opcodes.ISUB)
        to.state(Opcodes.PUTFIELD, "label", "I")
        to.visitJumpInsn(Opcodes.GOTO, go)
        to.visitLabel(create)
        to.visitTypeInsn(Opcodes.NEW, state)
        to.visitInsn(Opcodes.DUP)
        if (split.instance) to.visitVarInsn(Opcodes.ALOAD, 0)
        to.visitVarInsn(Opcodes.ALOAD, completion)
        to.visitMethodInsn(Opcodes.INVOKESPECIAL, state, "<init>", "(" + (if (split.instance) "L${owner.name};" else "") + "$CONTINUATION)V", false)
        to.visitVarInsn(Opcodes.ASTORE, continuation)
        to.visitLabel(go)
        to.visitVarInsn(Opcodes.ALOAD, continuation)
        to.state(Opcodes.GETFIELD, "result", OBJECT)
        to.visitVarInsn(Opcodes.ASTORE, data)
        to.visitLabel(given)
    }

    /** Puts the variables into the continuation. */
    private fun leave(to: MethodVisitor, p: Point, number: Int) {
        if (p.repeats) to.line(p.line)
        fun put(k: Kept) {
            val field = k.field ?: return
            to.visitVarInsn(Opcodes.ALOAD, continuation)
            to.visitVarInsn(loadOf(field[0]), k.slot)
            // It gives null, unless a debugger that is there wants to see the value.
            if (!k.live && field[0] == 'L') to.visitMethodInsn(Opcodes.INVOKESTATIC, INTERNAL + "SpillingKt", "nullOutSpilledVariable", "($OBJECT)$OBJECT", false)
            to.state(Opcodes.PUTFIELD, field, if (field[0] == 'L') OBJECT else field.substring(0, 1))
        }
        p.references.forEach(::put)
        for (i in p.used until if (p.before < 0) split.fields.entries.firstOrNull { it.key.descriptor == OBJECT }?.value ?: 0 else p.before) {
            to.visitVarInsn(Opcodes.ALOAD, continuation)
            to.visitInsn(Opcodes.ACONST_NULL)
            to.state(Opcodes.PUTFIELD, "L$$i", OBJECT)
        }
        p.primitives.forEach(::put)
        to.visitVarInsn(Opcodes.ALOAD, continuation)
        to.int(number + 1)
        to.state(Opcodes.PUTFIELD, "label", "I")
    }

    /** Returns if the coroutine is suspended, and gets the variables back when it goes on. The result is where the code continues. */
    private fun resume(to: MethodVisitor, p: Point, top: Int, checksOnce: Boolean, after: Point?): Int {
        val on = Label()
        to.visitLabel(p.tryEnd)
        to.visitInsn(Opcodes.DUP)
        to.visitVarInsn(Opcodes.ALOAD, top)
        to.visitJumpInsn(Opcodes.IF_ACMPNE, on)
        to.line(split.line)
        to.visitVarInsn(Opcodes.ALOAD, top)
        to.visitInsn(Opcodes.ARETURN)
        to.visitLabel(p.resume)
        for (k in p.fresh.asReversed()) {
            val kind = flow.types.kind(k.type)
            to.visitInsn(when (kind) { 'L' -> Opcodes.ACONST_NULL; 'J' -> Opcodes.LCONST_0; 'F' -> Opcodes.FCONST_0; 'D' -> Opcodes.DCONST_0; else -> Opcodes.ICONST_0 })
            to.visitVarInsn(storeOf(kind), k.slot)
        }
        fun get(k: Kept) {
            val field = k.field
            if (field == null) to.visitInsn(Opcodes.ACONST_NULL) else {
                to.visitVarInsn(Opcodes.ALOAD, continuation)
                to.state(Opcodes.GETFIELD, field, if (field[0] == 'L') OBJECT else field.substring(0, 1))
                if (field[0] == 'L') flow.types.name(k.type).let { if (it != "java/lang/Object") to.visitTypeInsn(Opcodes.CHECKCAST, it) }
            }
            to.visitVarInsn(storeOf(field?.get(0) ?: 'L'), k.slot)
            k.again?.let(to::visitLabel)
        }
        p.primitives.asReversed().forEach(::get)
        p.references.asReversed().forEach(::get)
        to.visitLabel(p.tryStart)
        to.visitInsn(Opcodes.NOP)
        if (!checksOnce) to.throwFailure()
        to.visitVarInsn(Opcodes.ALOAD, data)
        for (i in p.end + 3..p.unboxed - 3) insns[i].accept(to)
        to.visitLabel(on)
        if (!p.certain) { if (p.line >= 0) to.visitLineNumber(p.line, on) }
        else {
            // A debugger that steps over the call stops at the next line, which starts here unless the code still uses the result.
            val first = (p.end + 1 until count).first { !gone[it] || marks[it] }
            if (after != null && after.repeats && first == after.begin || insns[first].opcode.let { it != Opcodes.ASTORE && it != Opcodes.CHECKCAST && it !in CALLS }) {
                to.visitLineNumber(p.next, on)
                if (p.nextAt == after?.begin) after.repeats = false else gone[p.nextAt] = true
            }
        }
        return maxOf(p.end, p.unboxed) + 1
    }

    /** Tells a debugger where the coroutine is and what its fields hold. */
    private fun describe() {
        val kept = points.flatMapIndexed { n, p -> (p.references + p.primitives).filter { it.name != null && it.field != null }.map { n to it } }
        val v = split.state().cw.visitAnnotation("L${INTERNAL}DebugMetadata;", true)
        v.visit("f", source())
        v.visit("l", IntArray(points.size) { points[it].line })
        v.visit("nl", IntArray(points.size) { points[it].next })
        v.visit("i", IntArray(kept.size) { kept[it].first })
        v.visitArray("s").run { for ((_, k) in kept) visit(null, k.field); visitEnd() }
        v.visitArray("n").run { for ((_, k) in kept) visit(null, k.name); visitEnd() }
        v.visit("m", node.name)
        v.visit("c", owner.name.replace('/', '.'))
        v.visit("v", 2)
        v.visitEnd()
    }
}
