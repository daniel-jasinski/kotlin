package org.jetbrains.kotlin.direct

import org.jetbrains.org.objectweb.asm.Handle
import org.jetbrains.org.objectweb.asm.Label
import org.jetbrains.org.objectweb.asm.MethodVisitor
import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.Type as AsmType
import org.jetbrains.org.objectweb.asm.tree.AbstractInsnNode
import org.jetbrains.org.objectweb.asm.tree.FieldInsnNode
import org.jetbrains.org.objectweb.asm.tree.IincInsnNode
import org.jetbrains.org.objectweb.asm.tree.IntInsnNode
import org.jetbrains.org.objectweb.asm.tree.InsnNode
import org.jetbrains.org.objectweb.asm.tree.InvokeDynamicInsnNode
import org.jetbrains.org.objectweb.asm.tree.JumpInsnNode
import org.jetbrains.org.objectweb.asm.tree.LabelNode
import org.jetbrains.org.objectweb.asm.tree.LdcInsnNode
import org.jetbrains.org.objectweb.asm.tree.LookupSwitchInsnNode
import org.jetbrains.org.objectweb.asm.tree.MethodInsnNode
import org.jetbrains.org.objectweb.asm.tree.MultiANewArrayInsnNode
import org.jetbrains.org.objectweb.asm.tree.TableSwitchInsnNode
import org.jetbrains.org.objectweb.asm.tree.TryCatchBlockNode
import org.jetbrains.org.objectweb.asm.tree.TypeInsnNode
import org.jetbrains.org.objectweb.asm.tree.VarInsnNode

internal fun refDesc(desc: String) = "Lkotlin/jvm/internal/Ref$" + raw(desc).let { if (isPrimitive(it)) kotlinName(it) else "Object" } + "Ref;"
internal fun kotlinName(p: String) = when (p) { "I" -> "Int"; "J" -> "Long"; "S" -> "Short"; "B" -> "Byte"; "C" -> "Char"; "Z" -> "Boolean"; "F" -> "Float"; else -> "Double" }

/** Where a variable lives. [field] names the field of the local class [holder] that captured it. */
internal class Slot(
    val index: Int, val desc: String, val cell: Boolean, val field: String? = null, val holder: ClassSymbol? = null,
    /** The property that has the value, for a parameter of a constructor in code outside of it. */
    val property: PropertySymbol? = null,
)

/** An instance at hand: `this`, or the receiver of a member function that is expanded in place. */
internal class Self(val cls: ClassSymbol, val slot: Int, val desc: String = "L${cls.jvmName};")
internal class InlineLambda(val lambda: LambdaExpr, val env: Env)

/**
 * Where a `return` goes when its function has no JVM method of its own. It
 * leaves its value on the stack, above the [held] values. The first [saved] of
 * those are in locals there.
 */
internal class Target(val end: Label, val desc: String, val held: Int, val saved: Int, val tries: Int)

internal class Env(val parent: Env?, val self: Self?, val types: Subst) {
    val slots = HashMap<Local, Slot>()
    val lambdas = HashMap<Local, InlineLambda>(0)
    val targets = HashMap<Frame, Target>(0)

    /** The class whose constructor made the closure at hand before its instance was there. */
    var early: SourceClass? = null
        get() = field ?: parent?.early

    /** Whether K2 would not know the elements of some array in [types]. See [hidesElements]. */
    var vague = false
        get() = field || parent?.vague == true

    /** What the only type parameter of the function at hand stands for. K2 follows no other one to find out that an inlined suspension point gives `Unit`. */
    var only: Pair<TypeParam, Type?>? = null
        get() = field ?: parent?.only

    /** What all type parameters of the inline function at hand stand for, by name. */
    var arguments: Map<String, Type> = emptyMap()
        get() = field.ifEmpty { parent?.arguments ?: field }

    /** Whether the code at hand is that of an inline function, whose variables are not those of the function that calls it. */
    var foreign: Boolean? = null
        get() = field ?: parent?.foreign

    /** The class of the member function that is expanded at hand, if it is one. */
    fun expanded(): ClassSymbol? = self?.takeIf { it.slot > 0 }?.cls ?: parent?.expanded()

    fun slot(l: Local): Slot? = slots[l] ?: parent?.slot(l)
    fun lambda(l: Local): InlineLambda? = lambdas[l] ?: if (l in slots) null else parent?.lambda(l)
    fun target(f: Frame): Target? = targets[f] ?: parent?.target(f)
}

/** Stands for the type parameters of a function that has none or several. */
private val NO_PARAMETER: Pair<TypeParam, Type?> = TypeParam("", Variance.INV) to null

/** One value that waits on the operand stack, or in a local while a `try` has the stack to itself. */
private class Held(val desc: String, val slot: Int = -1)

private class LoopLabels(val next: Label, val end: Label, val held: Int, val saved: Int, val tries: Int)

/** A `try` around the code being written. A jump out of it runs [finally], or [copied] where the `try` is in an inline function of a library. */
private class TryScope(val finally: Expr?, val env: Env, val copied: (() -> Unit)? = null) {
    val gaps = ArrayList<Pair<Mark, Mark>>()
    var open: Mark? = null
}

/** Counts instructions, because the labels of the packaged ASM do not tell their offsets. */
internal class Code(to: MethodVisitor) : MethodVisitor(Opcodes.API_VERSION, to) {
    private var count = 0

    /** The line of the next instruction. It waits, because a line cannot start at the end of the code. */
    var line = 0

    /** A cast that waits for the next instruction. An array checks what is stored in it, so that a cast before that is left out. */
    private var cast: String? = null
    private var reified = false

    /** The names that the classes of an inline function have in the code at hand, where it has copies of them. */
    val renamed = HashMap<String, String>(0)
    private val names = Copied.Names(renamed)
    private fun name(type: String) = names.mapType(type)
    private fun shape(descriptor: String) = raw(descriptor).let { if (it[0] == '(') names.mapMethodDesc(it) else names.mapDesc(it) }

    private fun flush() {
        cast?.let { cast = null; count++; mv.visitTypeInsn(Opcodes.CHECKCAST, name(it)) }
    }

    private fun next() {
        flush()
        if (line > 0) {
            val l = Mark()
            mv.visitLabel(l)
            mv.visitLineNumber(line, l)
            line = 0
        }
        count++
    }

    override fun visitLabel(label: Label) { flush(); if (label is Mark) label.offset = count; mv.visitLabel(label) }
    override fun visitInsn(opcode: Int) { if (opcode == Opcodes.AASTORE && !reified) cast = null; next(); mv.visitInsn(opcode) }
    override fun visitIntInsn(opcode: Int, operand: Int) { next(); mv.visitIntInsn(opcode, operand) }
    override fun visitVarInsn(opcode: Int, slot: Int) { next(); mv.visitVarInsn(opcode, slot) }
    override fun visitTypeInsn(opcode: Int, type: String) { next(); if (opcode == Opcodes.CHECKCAST) cast = type else mv.visitTypeInsn(opcode, name(type)) }
    override fun visitFieldInsn(opcode: Int, owner: String, name: String, descriptor: String) { next(); mv.visitFieldInsn(opcode, name(owner), name, shape(descriptor)) }
    override fun visitMethodInsn(opcode: Int, owner: String, name: String, descriptor: String, isInterface: Boolean) { next(); if (name == "reifiedOperationMarker") reified = true; mv.visitMethodInsn(opcode, name(owner), name, shape(descriptor), isInterface) }
    override fun visitInvokeDynamicInsn(name: String, descriptor: String, bootstrap: Handle, vararg arguments: Any) { next(); mv.visitInvokeDynamicInsn(name, shape(descriptor), bootstrap, *(if (renamed.isEmpty()) arguments else Array(arguments.size) { names.mapValue(arguments[it]) })) }
    override fun visitJumpInsn(opcode: Int, label: Label) { next(); mv.visitJumpInsn(opcode, label) }
    override fun visitLdcInsn(value: Any) {
        if (value is String && value.length > 21845 && value.toByteArray().size > 65535) decline("long string constant")
        next(); mv.visitLdcInsn(if (value is AsmType && renamed.isNotEmpty()) names.mapValue(value) else value) }
    override fun visitIincInsn(slot: Int, increment: Int) { next(); mv.visitIincInsn(slot, increment) }
    override fun visitTableSwitchInsn(min: Int, max: Int, default: Label, vararg labels: Label) { next(); mv.visitTableSwitchInsn(min, max, default, *labels) }
    override fun visitLookupSwitchInsn(default: Label, keys: IntArray, labels: Array<Label>) { next(); mv.visitLookupSwitchInsn(default, keys, labels) }
    override fun visitMultiANewArrayInsn(descriptor: String, dimensions: Int) { next(); mv.visitMultiANewArrayInsn(descriptor, dimensions) }
}

/** A variable of the source and the code where its slot holds it. */
private class Variable(val name: String, val desc: String, val slot: Int, val start: Mark) {
    var end: Mark? = null
}

/** The name of a variable for a debugger. The compiler makes some that have none. */
internal fun nameOf(l: Local): String? = if (l.name == "_") "<unused var>" else if (l.name[0] == '$' && !l.name.startsWith("\$this\$")) null else l.name

/** A label that knows how many instructions come before it. */
private class Mark : Label() {
    var offset = 0
}

/** Writes the code of one JVM method. */
internal class MethodGen(val cls: ClassGen, val mv: MethodVisitor, var env: Env, private var next: Int, val desc: String, val name: String) {
    /** The name in the source code, from which the names of classes in the method are made. */
    val plainName: String get() = name.removeSuffix(FOR_INLINE).trim('<', '>').let { n -> if (cls.shared == null) n else n.removeSuffix("\$" + cls.name.substringAfterLast('/')) }

    /** Whether the method reads or writes a property. */
    var accessor = false

    /** The name of what the source declares, which is `special` for all that has no name there. */
    val sourceName: String get() = if (accessor || name.startsWith("<")) "special" else plainName

    /** What a `return` of this method leaves on the stack. */
    var result = desc.substringAfter(')')
    private val out = cls.module
    private val held = ArrayList<Held>()
    private val loops = HashMap<Loop, LoopLabels>()
    private val tries = ArrayList<TryScope>()
    private var lastLine = -1

    /** Set while the arguments of a super constructor run, when `this` is not an object yet. */
    var early = false

    /** The slot of the continuation, in code that can suspend. */
    var continuation = -1
    private var handsOver = false

    /** Set for the body of an inline function, which other modules copy. */
    var inline = false

    /** Whether the code can end up in another module. See [ClassGen.travels]. */
    val travels: Boolean get() = inline || cls.travels

    /** How many `finally` blocks are being written, one inside another. */
    private var finallyDepth = 0

    fun desc(t: Type) = slotDesc(t)
    private fun reference(t: Type) = referenceDesc(t)

    /**
     * The type with what its reified parameters stand for. Only what asks for
     * the class of a parameter may use it, as a type test does. Elsewhere a
     * value of such a type is an object of any class, even in expanded code.
     */
    private fun given(t: Type) = env.types(settled(t))

    fun alloc(desc: String): Int = next.also { next += sizeOf(desc) }

    // ---- small instructions ----

    fun load(desc: String, slot: Int) = mv.visitVarInsn(when (raw(desc)) { "I", "S", "B", "C", "Z" -> Opcodes.ILOAD; "J" -> Opcodes.LLOAD; "F" -> Opcodes.FLOAD; "D" -> Opcodes.DLOAD; else -> Opcodes.ALOAD }, slot)
    fun store(desc: String, slot: Int) = mv.visitVarInsn(when (raw(desc)) { "I", "S", "B", "C", "Z" -> Opcodes.ISTORE; "J" -> Opcodes.LSTORE; "F" -> Opcodes.FSTORE; "D" -> Opcodes.DSTORE; else -> Opcodes.ASTORE }, slot)
    fun op(code: Int) = mv.visitInsn(code)
    fun ret(desc: String) = op(when (raw(desc)) { NONE -> Opcodes.RETURN; "I", "S", "B", "C", "Z" -> Opcodes.IRETURN; "J" -> Opcodes.LRETURN; "F" -> Opcodes.FRETURN; "D" -> Opcodes.DRETURN; else -> Opcodes.ARETURN })
    fun pop(desc: String) { when (sizeOf(desc)) { 1 -> op(Opcodes.POP); 2 -> op(Opcodes.POP2) } }
    fun dup(desc: String) = op(if (sizeOf(desc) == 2) Opcodes.DUP2 else Opcodes.DUP)
    fun static(owner: String, name: String, desc: String, itf: Boolean = false) = mv.visitMethodInsn(Opcodes.INVOKESTATIC, owner, name, desc, itf)
    fun virtual(owner: String, name: String, desc: String) = mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, owner, name, desc, false)
    fun iface(owner: String, name: String, desc: String) = mv.visitMethodInsn(Opcodes.INVOKEINTERFACE, owner, name, desc, true)
    fun special(owner: String, name: String, desc: String, itf: Boolean = false) = mv.visitMethodInsn(Opcodes.INVOKESPECIAL, owner, name, desc, itf)
    fun type(code: Int, name: String) = mv.visitTypeInsn(code, name)
    fun int(v: Int) = when (v) {
        in -1..5 -> op(Opcodes.ICONST_0 + v)
        in Byte.MIN_VALUE..Byte.MAX_VALUE -> mv.visitIntInsn(Opcodes.BIPUSH, v)
        in Short.MIN_VALUE..Short.MAX_VALUE -> mv.visitIntInsn(Opcodes.SIPUSH, v)
        else -> mv.visitLdcInsn(v)
    }
    private fun intrinsics(name: String, desc: String) = static("kotlin/jvm/internal/Intrinsics", name, desc)

    /** Runs [block] while a value waits on the stack. */
    fun beneath(desc: String, block: () -> Unit) = hold(desc, block)

    private inline fun <T> hold(desc: String, block: () -> T): T {
        held.add(Held(desc))
        val r = block()
        held.removeLast()
        return r
    }

    private inline fun scoped(block: () -> Unit) {
        val saved = next
        val count = variables.size
        val outermost = whole
        whole = false
        block()
        next = saved
        if (!outermost) close(count)
    }

    /** Set before the block that is the whole body of the method. Its variables are there until the method returns. */
    var whole = false

    // ---- variables ----

    private val variables = ArrayList<Variable>()
    private val first = here()

    /** The names of what arrives in a method for the code around it. */
    val arriving = HashMap<Local, String>(0)

    private fun here() = Mark().also(mv::visitLabel)

    /** Ends the variables from the number [first] on, which no code after this can see. */
    private fun close(first: Int) {
        if ((first until variables.size).none { variables[it].end == null }) return
        val end = here()
        for (i in first until variables.size) variables[i].let { if (it.end == null) it.end = end }
    }

    /** Tells that a slot has a variable of the source from here on. */
    fun named(name: String, desc: String, slot: Int) { variables.add(Variable(name, desc, slot, here())) }

    /** Tells a debugger about the variables of the method. The first [arrived] slots hold what it is called with. */
    fun variables(self: Pair<String, String>?, arrived: Int) {
        val end = here()
        for (v in variables) (v.end ?: end).let { if (it.offset > v.start.offset) mv.visitLocalVariable(v.name, v.desc, null, v.start, it, v.slot) }
        if (self != null) mv.visitLocalVariable(self.first, self.second, null, first, end, 0)
        if (continuation >= 0 && continuation == arrived - 1) mv.visitLocalVariable("\$completion", CONTINUATION, null, first, end, continuation)
        for ((l, s) in env.slots.entries.filter { it.value.index in 0 until arrived }.sortedBy { it.value.index })
            mv.visitLocalVariable(arriving[l] ?: nameOf(l) ?: continue, if (s.cell) refDesc(s.desc) else raw(s.desc), null, first, end, s.index)
    }

    // ---- conversions ----

    /** Converts what is on the stack from one JVM type to another. */
    fun coerce(from: String, to: String) {
        if (from == to) return
        if (to == NONE) return pop(from)
        if (from == NONE) {
            mv.visitFieldInsn(Opcodes.GETSTATIC, "kotlin/Unit", "INSTANCE", UNIT)
            if (isBare(to)) decline("Unit as a primitive")
            return cast(UNIT, to)
        }
        if (isMarked(from)) {
            if (isMarked(to)) { if (markOf(from) != markOf(to)) decline("value class conversion"); return }
            if (isPrimitive(to)) decline("value class as a primitive")
            wrap(from)
            return cast(boxed(from), to)
        }
        if (isMarked(to)) {
            if (isPrimitive(from)) decline("primitive as a value class")
            cast(from, boxed(to))
            return unwrap(to)
        }
        if (isPrimitive(from)) {
            if (isPrimitive(to)) decline("primitive conversion")
            box(from)
            return cast(boxed(from), to)
        }
        if (isPrimitive(to)) return unbox(from, to)
        cast(from, to)
    }

    /** Casts to a supertype as well: whoever inlines this code computes its frames anew, and takes what two classes have in common for `Object`. */
    private fun cast(from: String, to: String) {
        if (to != OBJECT && to != from) type(Opcodes.CHECKCAST, internalName(to))
    }

    /** Boxes the unboxed value on the stack. The null of a nullable type stays null. */
    private fun wrap(d: String) = orNull(d) { static(markOf(d), "box-impl", "(${raw(d)})L${markOf(d)};") }
    private fun unwrap(d: String) = orNull(d) { virtual(markOf(d), "unbox-impl", "()${raw(d)}") }

    private inline fun orNull(d: String, change: () -> Unit) {
        if (!marksNull(d)) return change()
        val some = Mark()
        val end = Mark()
        op(Opcodes.DUP)
        mv.visitJumpInsn(Opcodes.IFNONNULL, some)
        op(Opcodes.POP)
        op(Opcodes.ACONST_NULL)
        mv.visitJumpInsn(Opcodes.GOTO, end)
        mv.visitLabel(some)
        change()
        mv.visitLabel(end)
    }

    fun box(desc: String) = static(boxOf(desc), "valueOf", "($desc)L${boxOf(desc)};")

    private fun unbox(from: String, to: String) {
        val holder = when (to) { "Z" -> "java/lang/Boolean"; "C" -> "java/lang/Character"; else -> "java/lang/Number" }
        if (unboxedOf(from) != to) cast(from, "L$holder;")
        val owner = if (unboxedOf(from) == to) boxOf(to) else holder
        val method = when (to) { "I" -> "intValue"; "J" -> "longValue"; "S" -> "shortValue"; "B" -> "byteValue"; "C" -> "charValue"; "Z" -> "booleanValue"; "F" -> "floatValue"; else -> "doubleValue" }
        virtual(owner, method, "()$to")
    }

    fun convert(from: String, to: String) {
        if (from == to) return
        val a = if (from in "SBCZ") "I" else from
        when (a + to) {
            "IJ" -> op(Opcodes.I2L); "IF" -> op(Opcodes.I2F); "ID" -> op(Opcodes.I2D)
            "IB" -> op(Opcodes.I2B); "IS" -> op(Opcodes.I2S); "IC" -> op(Opcodes.I2C); "II" -> Unit
            "JI" -> op(Opcodes.L2I); "JF" -> op(Opcodes.L2F); "JD" -> op(Opcodes.L2D)
            "FI" -> op(Opcodes.F2I); "FJ" -> op(Opcodes.F2L); "FD" -> op(Opcodes.F2D)
            "DI" -> op(Opcodes.D2I); "DJ" -> op(Opcodes.D2L); "DF" -> op(Opcodes.D2F)
            else -> { convert(a, "I"); convert("I", to) }
        }
    }

    private fun kotlinNothing() {
        op(Opcodes.POP)
        type(Opcodes.NEW, "kotlin/KotlinNothingValueException")
        op(Opcodes.DUP)
        special("kotlin/KotlinNothingValueException", "<init>", "()V")
        op(Opcodes.ATHROW)
    }

    // ---- expressions ----

    fun line(e: Expr) {
        if (e.line <= 0 || e.line == lastLine) return
        lastLine = e.line
        (mv as Code).line = e.line
    }

    /** Returns to the line of a call after its arguments, which can be on other lines. */
    private fun back(line: Int) {
        if (line <= 0 || line == lastLine) return
        lastLine = line
        (mv as Code).line = line
    }

    /** Puts what follows on a line. */
    fun at(line: Int) = back(line)

    /** Evaluates an expression and leaves a value of exactly the JVM type [to], or nothing. */
    fun gen(expr: Expr, to: String) {
        val e = expr.real
        line(e)
        when (e) {
            is If, is Block, is Try -> {
                // The branches meet in the type of the whole expression, or a literal would box as the wrong number.
                val t = settled(e.type)
                if (to != NONE && !isUnit(t) && !(t is ClassType && t.symbol === Builtins.nothing.symbol)) {
                    val own = desc(t)
                    if (own != to && !isPrimitive(to) && !(t is LitType && (unboxedOf(to) != null || isMarked(boxless(to)))) && (isBare(own) || unboxedOf(own) != null)) {
                        joined(e, own)
                        return coerce(own, to)
                    }
                }
                joined(e, to)
            }
            is Const -> const(e, to)
            is SetLocal -> { setLocal(e); coerce(NONE, to) }
            is SetProp -> { unchecked(e.receiver); setProp(e); coerce(NONE, to) }
            is SetField -> {
                val by = caller(e.prop, e.prop.setterVisibility, e.dispatch)
                if (instance(e.dispatch, e.prop.fieldStatic) != null) gen(e.dispatch!!, "L${by?.jvmName ?: e.prop.fieldOwner};")
                val d = fieldDesc(e.prop)
                if (e.prop.fieldStatic) arg(e.value, e.prop.type, d) else hold(OBJECT) { arg(e.value, e.prop.type, d) }
                field(e.prop, true, by)
                coerce(NONE, to)
            }
            is Discard -> { gen(e.value, NONE); coerce(NONE, to) }
            is Loop -> { loop(e); coerce(NONE, to) }
            is Jump -> jump(e)
            is Return -> ret(e)
            is Throw -> { gen(e.value, "Ljava/lang/Throwable;"); op(Opcodes.ATHROW) }
            is NoMatch -> {
                val exception = if (e.subject == null) "kotlin/NoWhenBranchMatchedException" else "kotlin/KotlinNothingValueException"
                e.subject?.let {
                    gen(it, OBJECT)
                    static("kotlin/internal/ThrowNoWhenBranchMatchedExceptionKt", "throwNoWhenBranchMatchedException", "($OBJECT)Ljava/lang/Void;")
                    op(Opcodes.POP)
                }
                type(Opcodes.NEW, exception)
                op(Opcodes.DUP)
                special(exception, "<init>", "()V")
                op(Opcodes.ATHROW)
            }
            is DeclareClass -> { out.localClass(e.symbol, this); coerce(NONE, to) }
            is DeclareFunction -> { cls.localFunction(e.fn, this); coerce(NONE, to) }
            is Not, is Logic, is Equals, is Compare, is Is -> condition(e, to)
            else -> {
                if (e is Call && e.written && rangeCheck(e) != null) return condition(e, to)
                val from = if (e is Call && e.fn.isPolymorphic) polymorphic(e, if (to == NONE) NONE else OBJECT) else value(e)
                if (from == null) return
                val t = settled(e.type)
                if (t.isClass("kotlin/Nothing") && !t.nullable) { if (from == NONE) op(Opcodes.ACONST_NULL); return kotlinNothing() }
                if (e is Call && isUnit(t) && from == OBJECT) { op(Opcodes.POP); return coerce(NONE, to) }
                coerce(from, to)
            }
        }
    }

    private fun condition(e: Expr, to: String) {
        val no = Mark()
        val end = Mark()
        branch(e, no, false)
        int(1)
        mv.visitJumpInsn(Opcodes.GOTO, end)
        mv.visitLabel(no)
        int(0)
        mv.visitLabel(end)
        coerce("Z", to)
    }

    private fun joined(e: Expr, to: String) {
        when (e) {
            is If -> conditional(e, to)
            is Block -> scoped {
                val saved = env
                val t = inside
                inside = null
                env = Env(env, env.self, env.types)
                val unit = isUnit(settled(e.type)) || e.body.isEmpty()
                for ((i, s) in e.body.withIndex()) if (i == e.body.lastIndex && !unit) part(s, t, to) else gen(s, NONE)
                env = saved
                if (unit) coerce(NONE, to)
            }
            else -> tryCatch(e as Try, to)
        }
    }

    /**
     * Evaluates an argument for a parameter of the Kotlin type [t] whose JVM
     * type is [phys]. A null from Java gets through when the type admits it as
     * it is [declared], before the call replaced its type parameters.
     */
    fun arg(e: Expr, t: Type, phys: String, declared: Type = t) {
        val wanted = settled(t)
        val x = e.real
        val strict = out.module.options.checksResults && x !== receiver && !isBare(phys) && !admitsNull(wanted) && wanted !is FlexType && (declared === t || !admitsNull(declared))
        if (strict && (x is If && x.asked || x is Try && x.asked || x is Block && x.body.lastOrNull()?.real.let { it is If && it.asked || it is Try && it.asked }) && foreign(x)) { inside = t; return gen(e, phys) }
        val checked = strict && settled(e.type) is FlexType
        // The value of Java is checked in its box.
        if (isPrimitive(phys) && wanted !is FlexType && !admitsNull(wanted) && settled(e.type) is FlexType && out.module.options.checksResults && x !== receiver) codeOf(x)?.let { text ->
            gen(e, boxed(phys))
            checkResult(text)
            return coerce(boxed(phys), phys)
        }
        if (!isPrimitive(phys) && isPrimitive(desc(wanted)) && (boxedByJava(x) || x is Call && settled(x.fn.result) is ParamType || resumes(x) && desc(x.type) == desc(wanted))) return gen(e, phys)
        val own = if (isUnit(wanted)) UNIT else desc(wanted)
        if (!isPrimitive(phys) && (isPrimitive(own) || unboxedOf(own) != null || boxless(own).let { isMarked(it) && it != phys })) { gen(e, own); coerce(own, phys) }
        else gen(e, phys)
        if (checked) {
            op(Opcodes.DUP)
            val text = codeOf(x)
            if (text == null) intrinsics("checkNotNull", "($OBJECT)V") else refuseNull(text)
        }
    }

    /** What the message about a null from Java calls the code that gave it. */
    private fun codeOf(x: Expr): String? = when (x) {
        is Call -> x.fn.name + "(...)"
        is GetProp -> x.prop.javaGetter?.let { it.name + "(...)" } ?: if (x.prop.getter != null && !(x.prop.hasField && x.prop.closed && !x.prop.customGetter && x.prop.fieldOwner == cls.name)) "<get-${x.prop.name}>(...)" else x.prop.name
        else -> null
    }

    /** Throws if the value on top is null, with the code [text] that gave it in the message. */
    private fun refuseNull(text: String) {
        mv.visitLdcInsn(if (text.length > 50) text.take(23) + "..." + text.takeLast(24) else text)
        intrinsics("checkNotNullExpressionValue", "(${OBJECT}Ljava/lang/String;)V")
    }

    /** Checks the result of a method on top of the stack, which stays there. */
    fun checkResult(text: String) {
        if (!out.module.options.checksResults) return
        op(Opcodes.DUP)
        refuseNull(text)
    }

    /** The type that the branches of the next expression have to have, see [If.asked]. */
    private var inside: Type? = null

    /** Whether Java gives the value or that of a branch. */
    private fun foreign(e: Expr): Boolean = when (val x = e.real) {
        is If -> x.asked && (foreign(x.then) || x.otherwise?.let(::foreign) == true)
        is Try -> x.asked && (foreign(x.body) || x.catches.any { foreign(it.body) })
        is Block -> x.body.lastOrNull()?.let(::foreign) == true
        else -> settled(x.type) is FlexType
    }

    /** A branch of an expression of which the place around it asks for a value of the type [t]. */
    private fun part(e: Expr, t: Type?, to: String) = if (t == null || to == NONE) gen(e, to) else arg(e, t, to)

    /** Whether a Java method gives an object for what the program takes for a primitive. It stays one until the code needs the primitive, and can be null. */
    private fun boxedByJava(e: Expr): Boolean = isPrimitive(desc(e.type)) && when (e) {
        is Call -> e.fn.origin == Origin.JAVA && !isBare(e.fn.desc().substringAfter(')'))
        is GetProp -> e.prop.javaGetter.let { g -> if (g == null) e.prop.origin == Origin.JAVA && !isBare(fieldDesc(e.prop)) else g.origin == Origin.JAVA && !isBare(g.desc().substringAfter(')')) }
        else -> false
    }

    /** Whether a primitive comes as an object, so that the class of the value is that of the object. */
    private fun comesBoxed(e: Expr): Boolean = isPrimitive(desc(e.type)) && when (e) {
        is NotNull, is Cast -> true
        is GetLocal -> !isPrimitive(desc(e.local.type))
        is GetProp -> e.declared?.let { !isPrimitive(desc(it)) } == true || boxedByJava(e)
        is Call -> settled(e.fn.result) is ParamType || boxedByJava(e)
        else -> false
    }

    /** The JVM type of a value where nothing converts it. */
    private fun physical(e: Expr): String = desc(e.type).let { if (boxedByJava(e)) boxed(it) else it }

    private fun const(e: Const, to: String) {
        val v = e.value
        if (to == NONE) return
        if (v === Undefined) return default(to)
        if (v == null) {
            op(Opcodes.ACONST_NULL)
            // The branch of a safe call that a non-null receiver never takes.
            if (isPrimitive(to) || isMarked(to) && !marksNull(to)) coerce(OBJECT, to)
            return
        }
        val own = desc(e.type)
        if (isMarked(boxless(own))) {
            // A literal takes the type of its place.
            val d = boxless(to).takeIf { it in unsigned.values } ?: boxless(own)
            val bits = (v as? Number ?: decline("constant type")).toLong()
            when (raw(d)) { "B" -> int(bits.toByte().toInt()); "S" -> int(bits.toShort().toInt()); "I" -> int(bits.toInt()); else -> push(bits, "J") }
            return coerce(d, to)
        }
        if (v is String) { mv.visitLdcInsn(v); return cast("Ljava/lang/String;", to) }
        val p = if (isPrimitive(to)) to else unboxedOf(to) ?: desc(e.type).let { unboxedOf(it) ?: it }
        push(v, p)
        if (!isPrimitive(to)) { box(p); cast(boxed(p), to) }
    }

    /** The unboxed form of an unsigned number that can be null. */
    private fun boxless(d: String): String = unsigned[d] ?: d

    fun push(v: Any, desc: String) {
        when (desc) {
            "Z" -> int(if (v as Boolean) 1 else 0)
            "C" -> int(if (v is Char) v.code else decline("constant type"))
            "J" -> (v as Number).toLong().let { if (it == 0L || it == 1L) op(Opcodes.LCONST_0 + it.toInt()) else mv.visitLdcInsn(it) }
            "F" -> mv.visitLdcInsn(v as? Float ?: decline("constant type"))
            "D" -> mv.visitLdcInsn(v as? Double ?: decline("constant type"))
            else -> int((v as? Number ?: decline("constant type")).toInt())
        }
    }

    fun default(desc: String) = when (raw(desc)) {
        "I", "S", "B", "C", "Z" -> op(Opcodes.ICONST_0)
        "J" -> op(Opcodes.LCONST_0)
        "F" -> op(Opcodes.FCONST_0)
        "D" -> op(Opcodes.DCONST_0)
        else -> op(Opcodes.ACONST_NULL)
    }

    /** The receiver of the extension that is being called, if no code has to refuse a null there. */
    private var receiver: Expr? = null
    private fun unchecked(e: Expr?) { if (!out.module.options.checksReceivers) receiver = e?.real }

    /** Evaluates an operation and returns the JVM type of what it left, or null when it cannot complete. */
    private fun value(e: Expr): String? = when (e) {
        is GetLocal -> getLocal(e.local).also { if (e.local.lateinit) lateinitCheck(e.local.name) }
        is ThisRef -> self(e.owner)
        is SuperRef -> self(e.owner)
        is ObjectRef -> objectRef(e.symbol)
        is GetProp -> { unchecked(e.receiver); getProp(e) }
        is GetField -> {
            val by = caller(e.prop, e.prop.visibility, e.dispatch)
            if (instance(e.dispatch, e.prop.fieldStatic) != null) gen(e.dispatch!!, "L${by?.jvmName ?: e.prop.fieldOwner};")
            field(e.prop, false, by)
            fieldDesc(e.prop)
        }
        is Call -> { unchecked(e.receiver); call(e) }
        is New -> new(e)
        is ArrayOf -> arrayOf(e)
        is Cast -> cast(e)
        is NotNull -> {
            // The value keeps the type its own code leaves, so that a wrong unchecked cast fails where the value is used.
            val x = e.value.real
            var d = reference(x.type)
            val own = if (x is Call && d != OBJECT && !settled(x.type).isClass("kotlin/Nothing")) { line(x); value(x) } else { gen(x, d); d }
            if (own == null) return null
            if (own == NONE || isBare(own)) coerce(own, d) else d = own
            op(Opcodes.DUP)
            intrinsics("checkNotNull", "($OBJECT)V")
            d
        }
        is Concat -> concat(e)
        is Step -> {
            val d = desc(e.value.type)
            gen(e.value, d)
            if (d == "J") { mv.visitLdcInsn(e.by.toLong()); op(Opcodes.LADD) } else { int(e.by); op(Opcodes.IADD); convert("I", d) }
            d
        }
        is LambdaExpr -> lambda(e)
        is FunctionRef -> functionRef(e)
        is PropertyRef -> propertyRef(e)
        is SamWrap -> samWrap(e.value, e.type)
        is SuspendWrap -> suspendWrap(e)
        is HeldOnce -> cls.single(e)?.let { (name, desc) -> mv.visitFieldInsn(Opcodes.GETSTATIC, cls.name, name, desc); desc } ?: value(e.value)
        is SamOrLambda -> samWrap(e.value, e.type)
        is ClassLit -> classLit(e)
        else -> decline("no code for ${e.javaClass.simpleName}")
    }

    // ---- variables ----

    private fun elementDesc(desc: String) = raw(desc).let { if (isPrimitive(it)) it else OBJECT }

    /** The JVM type under which a captured variable travels. */
    private fun travel(l: Local): String = out.travel(l)

    /** Loads a variable as a closure takes it: the cell itself, or the value. A lambda may have got a value class in its box. */
    private fun hand(l: Local): String {
        loadRaw(l)
        val to = travel(l)
        val slot = env.slot(l)!!
        if (!slot.cell) coerce(slot.desc, to)
        return to
    }

    /** Loads the cell of a variable, or the value of one without a cell. */
    fun loadRaw(l: Local) {
        val s = env.slot(l) ?: decline("variable out of reach")
        if (s.property != null) return gen(GetProp(s.property, ThisRef(s.property.owner!!, s.property.owner!!.self), null, s.property.type), s.desc)
        // K2 would expand the lambda before the call of the super constructor, on an object that is not ready.
        if (early && travels && l.inlineable) decline("inline parameter in super constructor arguments")
        val d = if (s.cell) refDesc(s.desc) else s.desc
        if (s.field != null) {
            if (s.holder != null) self(s.holder) else load(OBJECT, 0)
            mv.visitFieldInsn(Opcodes.GETFIELD, s.holder?.jvmName ?: cls.name, s.field, d)
        } else load(d, s.index)
    }

    private fun getLocal(l: Local): String {
        val s = env.slot(l) ?: decline("variable out of reach")
        loadRaw(l)
        if (s.cell) {
            mv.visitFieldInsn(Opcodes.GETFIELD, internalName(refDesc(s.desc)), "element", elementDesc(s.desc))
            raw(s.desc).let { if (!isPrimitive(it)) cast(OBJECT, it) }
        }
        return s.desc
    }

    /** Gives a variable a slot. The value is on the stack. */
    fun define(l: Local, desc: String) {
        val cell = out.closures.isCell(l)
        if (cell) {
            val ref = internalName(refDesc(desc))
            val value = alloc(desc)
            store(desc, value)
            type(Opcodes.NEW, ref)
            op(Opcodes.DUP)
            special(ref, "<init>", "()V")
            op(Opcodes.DUP)
            load(desc, value)
            mv.visitFieldInsn(Opcodes.PUTFIELD, ref, "element", elementDesc(desc))
        }
        val index = alloc(if (cell) OBJECT else desc)
        env.slots[l] = Slot(index, desc, cell)
        store(if (cell) OBJECT else desc, index)
        if (env.foreign != true && l.name != "_") nameOf(l)?.let { named(it, if (cell) refDesc(desc) else raw(desc), index) }
    }

    private fun setLocal(e: SetLocal) {
        val l = e.local
        if (e.declares) {
            l.delegates?.let { cls.declares(it, generateSequence(l.owner as Frame?) { f -> f.parent }.last().owner) }
            val d = desc(l.type)
            arg(e.value, l.type, d)
            define(l, d)
            return
        }
        // The default of a parameter that has its lambda here.
        if (l.inlineable && env.lambda(l) != null) return
        val s = env.slot(l) ?: decline("variable out of reach")
        if (s.cell) {
            loadRaw(l)
            hold(OBJECT) { arg(e.value, l.type, s.desc) }
            mv.visitFieldInsn(Opcodes.PUTFIELD, internalName(refDesc(s.desc)), "element", elementDesc(s.desc))
        } else {
            arg(e.value, l.type, s.desc)
            store(s.desc, s.index)
        }
    }

    /** Loads the instance of [owner] by way of the outer instances of the one at hand. */
    fun self(owner: ClassSymbol): String {
        val self = env.self
        if (owner.isObject && self?.cls !== owner) return objectRef(owner)
        var c = self?.cls ?: env.early ?: decline("instance out of reach")
        if (c === owner) {
            if (early || self == null) decline("instance used before super constructor")
            load(self.desc, self.slot)
            return self.desc
        }
        var loaded = false
        while (c !== owner) {
            val s = c as? SourceClass ?: decline("instance out of reach")
            // A constructor has the outer instance as a parameter, and so do closures made before the super constructor call.
            val from = if (env.slot(out.closures.outer(s)) != null) s else out.closures.of(s)?.early
            val up = out.closures.enclosing(from ?: s) ?: decline("instance out of reach")
            if (from != null) {
                if (loaded) op(Opcodes.POP)
                loadRaw(out.closures.outer(from))
            } else {
                if (!loaded) { load(self!!.desc, self.slot); coerce(self.desc, "L${self.cls.jvmName};") }
                mv.visitFieldInsn(Opcodes.GETFIELD, s.jvmName, "this$0", "L${up.jvmName};")
            }
            loaded = true
            c = up
        }
        return "L${owner.jvmName};"
    }

    private fun objectRef(c: ClassSymbol): String {
        val d = "L${c.jvmName};"
        if (c.origin == Origin.BUILTIN && c.companionObject) {
            val holder = "kotlin/jvm/internal/${c.outer!!.name}CompanionObject"
            mv.visitFieldInsn(Opcodes.GETSTATIC, holder, "INSTANCE", "L$holder;")
            return "L$holder;"
        }
        // The interface receives its companion only after the companion's own initializer.
        if (c.companionObject && c.outer!!.isInterface && generateSequence(cls.symbol) { (it.outer ?: it.home?.owner) as SourceClass? }.any { it === c }) mv.visitFieldInsn(Opcodes.GETSTATIC, c.jvmName, "$\$INSTANCE", d)
        else if (c.companionObject) {
            val outer = c.outer!!
            val isHidden = !out.nests && c.visibility == Visibility.PRIVATE && c.origin == Origin.SOURCE && !outer.isInterface && outer.jvmName != cls.name
            if (isHidden) through(outer.jvmName, false, Access(Opcodes.GETSTATIC, outer.jvmName, c.name, d, "()$d", suffix = "\$p"))
            else mv.visitFieldInsn(Opcodes.GETSTATIC, outer.jvmName, c.name, d)
        }
        else mv.visitFieldInsn(Opcodes.GETSTATIC, c.jvmName, "INSTANCE", d)
        return d
    }

    // ---- properties ----

    private fun getProp(e: GetProp): String {
        val p = e.prop
        Constants.entryName(e)?.let { mv.visitLdcInsn(it); return "Ljava/lang/String;" }
        p.constantValue()?.let { v ->
            if (p.isConst || p.origin == Origin.JAVA) {
                e.dispatch?.let { if (it !is ObjectRef) gen(it, NONE) }
                if (v is String) { mv.visitLdcInsn(v); return "Ljava/lang/String;" }
                val d = desc(p.type)
                push(v, raw(d))
                return d
            }
        }
        if (p.jvmOwner == "kotlin/jvm/JvmClassMappingKt") mappedClass(e)?.let { return it }
        p.javaGetter?.let { return invoke(it, e.dispatch, null, emptyArray(), null, e.viaSuper, emptyList(), null) }
        checkInlined(p)
        if (p.isEntryList) return entryList(p.owner!!, called = false)
        val owner = p.owner
        if (owner != null && (owner.id == "kotlin/Array" || owner.id in primitiveArrays) && p.name == "size") {
            gen(e.dispatch!!, desc(e.dispatch.type))
            op(Opcodes.ARRAYLENGTH)
            return "I"
        }
        if (p.isCoroutineContext) {
            if (continuation < 0) decline("suspend call outside a coroutine")
            load(OBJECT, continuation)
            iface("kotlin/coroutines/Continuation", "getContext", "()Lkotlin/coroutines/CoroutineContext;")
            return "Lkotlin/coroutines/CoroutineContext;"
        }
        val at = lastLine
        out.plans.getter(p)?.let { code ->
            val receiver = listOfNotNull(e.dispatch) + e.contexts + listOfNotNull(e.receiver)
            val types = listOfNotNull(e.dispatch?.type) + p.inputs
            return expand(code, getterDesc(p), receiver, types, null, null, p.typeParams, emptyList())
        }
        if (p.isUnderlying()) { gen(e.dispatch!!, selfDesc(owner!!)); return descOf(p.type) }
        val getter = p.getter
        if (getter == null) {
            val by = caller(p, p.visibility, e.dispatch)
            instance(e.dispatch, p.fieldStatic)
            if (!p.fieldStatic) gen(e.dispatch ?: decline("field without an instance"), "L${holder(p, p.visibility, e.dispatch)?.jvmName ?: p.fieldOwner};")
            back(at)
            field(p, false, by)
            if (p.isLateinit) lateinitCheck(p.name)
            return fieldDesc(p)
        }
        val d = getterDesc(p)
        val self = instance(e.dispatch, p.staticHolder(setter = false) != null)
        dispatch(self, p)
        val start = held.size
        if (self != null) held.add(Held(dispatchDesc(p)))
        inputs(p, e.contexts, e.receiver, paramDescs(d))
        while (held.size > start) held.removeLast()
        back(at)
        invokeMember(p, getter.name, d, self, e.viaSuper)
        if (owner?.kind == ClassKind.ANNOTATION) when (d) {
            "()Ljava/lang/Class;" -> { static("kotlin/jvm/internal/Reflection", "getOrCreateKotlinClass", "(Ljava/lang/Class;)Lkotlin/reflect/KClass;"); return "Lkotlin/reflect/KClass;" }
            "()[Ljava/lang/Class;" -> { static("kotlin/jvm/internal/Reflection", "getOrCreateKotlinClasses", "([Ljava/lang/Class;)[Lkotlin/reflect/KClass;"); return "[Lkotlin/reflect/KClass;" }
        }
        return d.substringAfter(')')
    }

    /** Whether a property has no accessor to call. K2 puts the code of one with a reified type parameter in place. */
    private fun checkInlined(p: PropertySymbol) { if (p.origin == Origin.KOTLIN && p.typeParams.any { it.reified }) decline("reified property of a library") }

    fun lateinitCheck(name: String) {
        val fine = Mark()
        op(Opcodes.DUP)
        mv.visitJumpInsn(Opcodes.IFNONNULL, fine)
        mv.visitLdcInsn(name)
        intrinsics("throwUninitializedPropertyAccessException", "(Ljava/lang/String;)V")
        mv.visitLabel(fine)
    }

    /** The expression with the instance that a method takes. A static one takes none, and all that is left of the expression is what it does. */
    private fun instance(e: Expr?, static: Boolean): Expr? {
        if (e == null || !static) return e
        if (e.real.let { it !is ObjectRef && it !is ThisRef }) gen(e, NONE)
        return null
    }

    private fun dispatch(e: Expr?, s: CallableSymbol, visibility: Visibility = s.visibility) {
        if (e == null) return
        val owner = s.owner!!
        if (s.onValue) return gen(e, selfDesc(owner))
        val c = if (e is SuperRef) e.owner else holder(s, visibility, e) ?: receiverClass(e, owner)
        gen(e, if (isArray(owner)) desc(e.type) else "L${c.jvmName};")
    }

    /** What [dispatch] leaves on the stack. */
    private fun dispatchDesc(s: CallableSymbol): String = if (s.onValue) selfDesc(s.owner!!) else OBJECT

    private fun invokeMember(s: CallableSymbol, name: String, desc: String, dispatch: Expr?, viaSuper: Boolean) {
        val owner = s.owner
        val setter = s is PropertySymbol && desc.endsWith(")V")
        val visibility = if (s is PropertySymbol && setter) s.setterVisibility else s.visibility
        val static = s.staticHolder(setter)
        val caller = caller(s, visibility, dispatch, static ?: owner)
        val holder = if (owner == null && visibility == Visibility.PRIVATE) s.home else s.jvmOwner
        fun call(opcode: Int, holder: String, itf: Boolean, by: ClassSymbol?) {
            if (owner == null && hidden(s, visibility)) through(s.home, false, Access(opcode, holder, name, desc, desc))
            else if (by == null || by === cls.symbol) {
                // Before there were nests, this was the only way to call a private method.
                val isOwn = !out.nests && visibility == Visibility.PRIVATE && opcode != Opcodes.INVOKESTATIC && s.origin == Origin.SOURCE
                if (isOwn) special(cls.name, name, desc, itf) else mv.visitMethodInsn(opcode, holder, name, desc, itf)
            }
            else through(by.jvmName, by.isInterface, Access(opcode, holder, name, desc, if (opcode == Opcodes.INVOKESTATIC) desc else "(L${by.jvmName};" + desc.substring(1), itf))
        }
        if (static != null) return call(Opcodes.INVOKESTATIC, static.jvmName, static.isInterface, caller)
        if (owner is FunctionClass && owner.packs) {
            pack(owner.inputs)
            return iface(owner.functions("invoke").single().jvmOwner, name, PACKED)
        }
        if (dispatch == null || owner == null || s.onValue) return call(Opcodes.INVOKESTATIC, holder, owner?.isInterface == true, caller)
        if (viaSuper) {
            val parent = (dispatch as SuperRef).parent.symbol
            // The superclass has a method of its own for what it inherits from an interface.
            if (owner.isInterface && !parent.isInterface) cls.inheritedMethod(parent, s, desc.endsWith(")V") && s is PropertySymbol)?.let { (n, d) -> if (d != desc) {
                arguments(paramDescs(desc), paramDescs(d))
                special(parent.jvmName, n, d)
                return coerce(d.substringAfter(')'), desc.substringAfter(')'))
            } }
            if (owner.isInterface && defaultImpls(s, name, desc)) return static("${owner.jvmName}\$DefaultImpls", name, "(L${owner.jvmName};" + desc.substring(1))
            val cloneable = parent.id == "kotlin/Cloneable"
            call(Opcodes.INVOKESPECIAL, if (cloneable) "java/lang/Object" else parent.jvmName, parent.isInterface && !cloneable, dispatch.owner)
        } else if (owner.id == "kotlin/Cloneable") call(Opcodes.INVOKEVIRTUAL, "java/lang/Object", false, caller)
        else if (owner.id == "kotlin/Array" || owner.id in primitiveArrays) call(Opcodes.INVOKEVIRTUAL, "java/lang/Object", false, caller)
        else (if (caller != null) owner else receiverClass(dispatch, owner)).let { c -> call(if (c.isInterface) Opcodes.INVOKEINTERFACE else Opcodes.INVOKEVIRTUAL, c.jvmName, c.isInterface, caller) }
    }

    /** Puts the [count] objects on the stack into an array. */
    private fun pack(count: Int) {
        val slots = IntArray(count)
        for (i in slots.indices.reversed()) { slots[i] = alloc(OBJECT); store(OBJECT, slots[i]) }
        int(count)
        type(Opcodes.ANEWARRAY, "java/lang/Object")
        for (i in slots.indices) { op(Opcodes.DUP); int(i); load(OBJECT, slots[i]); op(Opcodes.AASTORE) }
    }

    /** Changes the arguments on the stack from the types of one method to those of another. */
    private fun arguments(have: List<String>, want: List<String>) {
        val from = have.indices.firstOrNull { have[it] != want[it] } ?: return
        val slots = IntArray(have.size)
        for (i in have.indices.reversed()) if (i >= from) { slots[i] = alloc(have[i]); store(have[i], slots[i]) }
        for (i in from until have.size) { load(have[i], slots[i]); coerce(have[i], want[i]) }
    }

    /** The class to name in a call, which is that of the receiver. The class that declares the member can be out of reach here. */
    private fun receiverClass(e: Expr, owner: ClassSymbol): ClassSymbol {
        if (owner.origin == Origin.BUILTIN || owner.origin == Origin.JAVA && owner.visibility == Visibility.PUBLIC) return owner
        val type = settled(e.type)
        return (type as? ClassType ?: (type as? FlexType)?.lower as? ClassType)?.symbol?.takeIf { it.origin != Origin.BUILTIN && it.ancestry.containsKey(owner) } ?: owner
    }

    /**
     * The class that must use a private or protected member. The JVM lets a
     * class use the protected members of its superclasses on its own
     * instances, but not the classes inside it. Null when the class at hand
     * can do it itself.
     */
    private fun caller(s: CallableSymbol, visibility: Visibility, on: Expr?, owner: ClassSymbol? = s.owner): ClassSymbol? {
        if (owner == null) return null
        if (hidden(s, visibility)) return owner
        if (visibility != Visibility.PROTECTED) return null
        val from = cls.name.substringBeforeLast('/', "")
        if (owner.jvmName.substringBeforeLast('/', "") == from) return null
        // The code of an inline function has the rights of the class that declares it.
        val expanded = env.expanded()
        val of = if (on == null || on is SuperRef || on is ThisRef && expanded == null || s.isStatic) null else classesOf(settled(on.type))
        for (start in listOfNotNull(cls.symbol ?: cls.within ?: expanded ?: decline("protected member in a synthetic class"), expanded)) {
            var c: ClassSymbol? = start
            while (c != null) {
                if (c.ancestry.containsKey(owner) && (of == null || of.any { it.ancestry.containsKey(c) })) return c.takeIf { it !== cls.symbol }
                c = (c as? SourceClass)?.let { it.outer ?: out.closures.of(it)?.parent?.cls }
            }
        }
        decline("protected member in a nested class")
    }

    /** The class of which the receiver must be an instance, if it is not the one that has the member. */
    private fun holder(s: CallableSymbol, visibility: Visibility, on: Expr?): ClassSymbol? = caller(s, visibility, on)
        ?: cls.symbol?.takeIf { visibility == Visibility.PROTECTED && s.owner!!.jvmName.substringBeforeLast('/', "") != cls.name.substringBeforeLast('/', "") }

    /** Whether the member is private in another nest, or in another class if there are none. An inline function can have taken this code from another file. */
    private fun hidden(s: CallableSymbol, visibility: Visibility): Boolean {
        if (visibility != Visibility.PRIVATE || s.origin != Origin.SOURCE) return false
        if (!out.nests) return (if (s is PropertySymbol && s.hasField && s.getter == null) s.fieldOwner else s.owner?.jvmName ?: s.home) != cls.name
        return (s.file ?: (s.owner as? SourceClass)?.file) !== cls.file
    }

    private fun through(by: String, itf: Boolean, a: Access) = static(by, out.accessor(by, a), a.full, itf)

    /** Reads the private static field of another class in the same nest. */
    fun staticField(owner: String, field: String, desc: String) {
        if (out.nests) return mv.visitFieldInsn(Opcodes.GETSTATIC, owner, field, desc)
        through(owner, false, Access(Opcodes.GETSTATIC, owner, field, desc, "()$desc", suffix = "\$cp"))
    }

    /** Reads or writes a field, whose instance is on the stack. [by] is the class that has to do it. */
    fun field(p: PropertySymbol, write: Boolean, by: ClassSymbol? = null) {
        val d = fieldDesc(p)
        val opcode = if (p.fieldStatic) if (write) Opcodes.PUTSTATIC else Opcodes.GETSTATIC else if (write) Opcodes.PUTFIELD else Opcodes.GETFIELD
        // The field of a property in a companion object can be in the class around it.
        val isApart = !out.nests && p.origin == Origin.SOURCE && p.fieldOwner != cls.name && !p.isConst && !p.jvmField && !(p.isLateinit && p.setterVisibility != Visibility.PRIVATE)
        val hidden = isApart || hidden(p, if (write) p.setterVisibility else p.visibility)
        val holder = if (hidden) p.fieldOwner else by?.jvmName
        if (holder == null || holder == cls.name) return mv.visitFieldInsn(opcode, p.fieldOwner, p.fieldName, d)
        if (hidden && p.owner?.isInterface == true) decline("private field of an interface")
        val self = if (p.fieldStatic) "" else "L$holder;"
        val suffix = if (p.owner != null && p.owner!!.jvmName != p.fieldOwner) "\$cp" else "\$p"
        through(holder, false, Access(opcode, p.fieldOwner, p.fieldName!!, d, "($self${if (write) d else ""})" + if (write) "V" else d, suffix = suffix))
    }

    /** Whether the body of an interface member is in a separate class, as compilers before JVM defaults wrote it. */
    private fun defaultImpls(s: CallableSymbol, name: String, desc: String): Boolean =
        s.origin == Origin.KOTLIN && out.classFile(s.owner!!.jvmName)?.method(name, desc)?.let { it.access and Opcodes.ACC_ABSTRACT != 0 } == true

    /** Pushes the context values and the receiver of a property, whose places end [descs]. */
    private fun inputs(p: PropertySymbol, contexts: List<Expr>, receiver: Expr?, descs: List<String>) {
        val values = contexts + listOfNotNull(receiver)
        val from = descs.size - values.size
        for ((i, t) in p.inputs.withIndex()) { arg(values[i], t, descs[from + i]); held.add(Held(descs[from + i])) }
    }

    private fun setProp(e: SetProp) {
        val p = e.prop
        val at = lastLine
        p.javaSetter?.let { f ->
            val d = f.desc()
            dispatch(e.dispatch, f)
            hold(OBJECT) { arg(e.value, f.params[0].type, paramDescs(d)[0]) }
            back(at)
            invokeMember(f, f.binaryName(), d, e.dispatch, e.viaSuper)
            pop(d.substringAfter(')'))
            return
        }
        checkInlined(p)
        val setter = p.setter
        if (setter == null) {
            val by = caller(p, p.setterVisibility, e.dispatch)
            instance(e.dispatch, p.fieldStatic)
            if (p.fieldStatic) { arg(e.value, p.type, fieldDesc(p)); return field(p, true, by) }
            if (p.onValue) decline("write to a value class")
            gen(e.dispatch ?: decline("field without an instance"), "L${holder(p, p.setterVisibility, e.dispatch)?.jvmName ?: p.fieldOwner};")
            hold(OBJECT) { arg(e.value, p.type, fieldDesc(p)) }
            return field(p, true, by)
        }
        val d = setterDesc(p)
        val params = paramDescs(d)
        val self = instance(e.dispatch, p.staticHolder(setter = true) != null)
        dispatch(self, p, p.setterVisibility)
        val start = held.size
        if (self != null) held.add(Held(dispatchDesc(p)))
        inputs(p, e.contexts, e.receiver, params.dropLast(1))
        arg(e.value, p.type, params.last())
        while (held.size > start) held.removeLast()
        back(at)
        invokeMember(p, setter.name, d, self, e.viaSuper)
    }

    // ---- calls ----

    private fun call(e: Call): String? {
        e.tail?.let { return again(e, it) }
        intrinsic(e)?.let { return it }
        if (e.fn.name == "assert" && e.fn.pack == "kotlin" && e.fn.origin == Origin.KOTLIN && out.module.options.assertions != Assertions.LEGACY) return assertion(e)
        if (e.fn.isPolymorphic) return polymorphic(e, OBJECT)
        if (e.fn.isTypeOf) {
            if (env.vague) decline("typeOf of an array of a type parameter")
            TypeOf(this).write(e.typeArgs[0])
            return "Lkotlin/reflect/KType;"
        }
        trimmed(e)?.let { mv.visitLdcInsn(it); return "Ljava/lang/String;" }
        val f = e.fn
        val callee = e.dispatch
        if (callee is GetLocal && f.owner is FunctionClass) env.lambda(callee.local)?.let { return expandLambda(it, e) }
        if (f.isIntercepted) return intercepted(e)
        val plan = out.plans.plan(e)
        if (plan != null) return if (plan.code != null) expandLibrary(e, plan) else expandSource(e, plan)
        if (f.inlineOnly) decline("inline function outside a call")
        return invoke(f, e.dispatch, e.receiver, e.args, e.order, e.viaSuper, e.paramTypes, e.receiverType, e.type)
    }

    /** Calls a method with a descriptor of the types at hand. [result] is what the call is cast to, if the method returns any object. */
    private fun polymorphic(e: Call, result: String): String {
        if (e.viaSuper) decline("super call of a polymorphic method")
        val values = when (val a = e.args[0]?.real) {
            null -> emptyList()
            is ArrayOf -> if (a.spread.any { it }) decline("spread argument of a polymorphic method") else a.items
            else -> decline("array argument of a polymorphic method")
        }
        dispatch(e.dispatch, e.fn)
        held.add(Held(OBJECT))
        val descs = values.map { raw(descOf(it.type)) }
        for ((v, d) in values zip descs) { gen(v, descOf(v.type)); held.add(Held(d)) }
        repeat(values.size + 1) { held.removeLast() }
        val own = e.fn.desc().substringAfter(')')
        val returned = if (own == OBJECT) result else own
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, e.fn.jvmOwner, e.fn.jvmName, descs.joinToString("", "(", ")") + raw(returned), false)
        return returned
    }

    /** Whether the value can be that of a polymorphic call in a branch, which would get the type of a cast around it. */
    private fun branchIsPolymorphic(expr: Expr): Boolean = when (val e = expr.real) {
        is If, is Try, is Block -> { e.children { if (it.real.let { c -> c is Call && c.fn.isPolymorphic } || branchIsPolymorphic(it)) return true }; false }
        else -> false
    }

    // ---- suspension points ----

    /**
     * Writes a call where the coroutine can be suspended. The operand stack is
     * empty around it, because nothing of it would be there when it goes on.
     */
    private inline fun suspends(result: Type, prepare: () -> Unit, call: () -> Unit): String {
        if (continuation < 0 || handsOver) decline("suspend call outside a coroutine")
        isolated(OBJECT) {
            prepare()
            mark(0)
            val known = told(result)
            if (known != null) mark(if (isUnit(known)) 11 else 12)
            call()
            mark(1)
        }
        return finished(result)
    }

    /** `Unit`, or a type parameter that the caller of this inline function may use for `Unit`. */
    private fun told(t: Type): Type? {
        val s = settled(t)
        return if (isUnit(s)) s else (s as? ParamType)?.let { p -> env.only?.takeIf { it.first === p.param } }?.second
    }

    /** What is on the stack after a suspension point. The coroutine can go on with any value where the source sees `Unit`. */
    private fun finished(result: Type): String {
        if (!isUnit(settled(result))) return OBJECT
        op(Opcodes.POP)
        return NONE
    }

    /** Boxes what a suspend function gave its own continuation, unless it is suspended again. */
    fun boxFinished(d: String) = unlessSuspended {
        cast(OBJECT, raw(d))
        coerce(d, OBJECT)
    }

    /** Runs [change] on the result of a suspend function, but not if that says that the coroutine is suspended. */
    private inline fun unlessSuspended(change: () -> Unit) {
        val suspended = Mark()
        op(Opcodes.DUP)
        static("kotlin/coroutines/intrinsics/IntrinsicsKt", "getCOROUTINE_SUSPENDED", "()$OBJECT")
        mv.visitJumpInsn(Opcodes.IF_ACMPEQ, suspended)
        change()
        mv.visitLabel(suspended)
    }

    /** Returns what the suspend function returns, which gets the continuation in the slot. That can be that the coroutine is suspended, whatever the type says. */
    fun handOver(call: Expr, slot: Int) {
        continuation = slot
        handsOver = true
        value(call)
        ret(OBJECT)
    }

    /** A coroutine goes on with a value in its box, even where the function itself leaves the box out. The code between the marks runs only then. */
    private fun unboxResumed(d: String) {
        mark(8)
        cast(OBJECT, boxed(d))
        unwrap(d)
        type(Opcodes.CHECKCAST, "java/lang/Object")
        mark(9)
    }

    /** Tells the inliner of K2 which class will keep the state of its copy of this method. */
    fun nameState(state: String, instance: String) {
        mark(4)
        type(Opcodes.NEW, state)
        op(Opcodes.DUP)
        load(OBJECT, 0)
        load(OBJECT, continuation)
        special(state, "<init>", "(L$instance;$CONTINUATION)V")
        mark(5)
        op(Opcodes.POP)
    }

    private fun mark(kind: Int) {
        int(kind)
        static("kotlin/jvm/internal/InlineMarker", "mark", "(I)V")
    }

    /** `suspendCoroutineUninterceptedOrReturn` hands the continuation to its lambda, which says whether the coroutine is suspended. */
    private fun intercepted(e: Call): String {
        val block = e.args[0]!!.real
        val lambda = (block as? LambdaExpr)?.let { InlineLambda(it, env) } ?: (block as? GetLocal)?.let { env.lambda(it.local) }
        val function = "kotlin/jvm/functions/Function1"
        var slot = -1
        return suspends(e.type, { if (lambda == null) { gen(block, "L$function;"); slot = alloc(OBJECT); store(OBJECT, slot) } }) {
            if (lambda == null) load(OBJECT, slot)
            load(OBJECT, continuation)
            if (lambda != null) coerce(expandInline(lambda, listOf(CONTINUATION)), OBJECT) else iface(function, "invoke", "($OBJECT)$OBJECT")
            val runs = Mark()
            op(Opcodes.DUP)
            static("kotlin/coroutines/intrinsics/IntrinsicsKt", "getCOROUTINE_SUSPENDED", "()$OBJECT")
            mv.visitJumpInsn(Opcodes.IF_ACMPNE, runs)
            load(OBJECT, continuation)
            static("kotlin/coroutines/jvm/internal/DebugProbesKt", "probeCoroutineSuspended", "($CONTINUATION)V")
            mv.visitLabel(runs)
        }
    }

    /** Where a `tailrec` function starts again, and the environment that has its parameters. */
    private var start: Pair<Label, Env>? = null

    fun repeatable(frame: Frame) {
        TailCalls(frame.symbol!!).mark()
        start = Label().also { mv.visitLabel(it) } to env
    }

    /** Gives the parameters of the function at hand new values and jumps to its start. */
    private fun again(e: Call, frame: Frame): String {
        val (label, outer) = start!!
        val f = e.fn
        val params = frame.params
        val fresh = Env(outer, outer.self, outer.types)
        fun keep(l: Local, value: (String) -> Unit) {
            val d = outer.slot(l)!!.desc
            value(d)
            fresh.slots[l] = Slot(alloc(d).also { store(d, it) }, d, false)
        }
        frame.receiver?.let { r -> keep(r) { d -> arg(e.receiver!!, e.receiverType ?: r.type, d) } }
        for (i in e.order?.takeIf { it.isNotEmpty() } ?: params.indices.toList().toIntArray()) e.args[i]?.let { a -> keep(params[i]) { d -> arg(a, e.paramTypes.getOrNull(i) ?: params[i].type, d, params[i].type) } }
        val here = env
        env = fresh
        for ((i, l) in params.withIndex()) if (e.args[i] == null) {
            if (!f.params[i].default) keep(l) { d -> omitted(f.params[i], null, e.paramTypes.getOrNull(i), d) }
            else {
                val value = frame.defaults[l]!!
                if (closes(value)) decline("closure in the default of a tailrec function")
                keep(l) { d -> arg(value, l.type, d) }
            }
        }
        env = here
        leave(0) {
            unwind(0, 0)
            for (l in listOfNotNull(frame.receiver) + params) { val s = fresh.slot(l)!!; load(s.desc, s.index); store(s.desc, outer.slot(l)!!.index) }
            mv.visitJumpInsn(Opcodes.GOTO, label)
        }
        val d = f.desc().substringAfter(')')
        if (d != NONE) default(d)
        return d
    }

    /** `trimIndent` and `trimMargin` of a constant are constants too. */
    private fun trimmed(e: Call): String? {
        val f = e.fn
        if (f.pack != "kotlin/text" || f.origin == Origin.SOURCE || f.name != "trimIndent" && f.name != "trimMargin") return null
        val text = Constants.value(e.receiver ?: return null) as? String ?: return null
        if (f.name == "trimIndent") return text.trimIndent()
        val margin = e.args[0]?.let { Constants.value(it) as? String ?: return null } ?: "|"
        return if (margin.isBlank()) null else text.trimMargin(margin)
    }

    /** Pushes arguments in parameter order, evaluating them in the order they are written. */
    private fun arguments(args: Array<Expr?>, order: IntArray?, types: List<Type>, descs: List<String>, symbols: List<Param>, from: Int = 0) {
        val start = held.size
        if (order != null && order.isNotEmpty()) {
            val saved = IntArray(args.size) { -1 }
            for (i in order) {
                val a = if (i < from) continue else args[i] ?: continue
                arg(a, types[i], descs[i], symbols[i].type)
                saved[i] = alloc(descs[i])
                store(descs[i], saved[i])
            }
            for (i in from until args.size) if (saved[i] >= 0) load(descs[i], saved[i]) else omitted(symbols[i], args[i], types.getOrNull(i), descs[i])
            return
        }
        for (i in from until args.size) {
            val a = args[i]
            if (a == null) omitted(symbols[i], null, types.getOrNull(i), descs[i]) else arg(a, types.getOrNull(i) ?: symbols[i].type, descs[i], symbols[i].type)
            held.add(Held(descs[i]))
        }
        while (held.size > start) held.removeLast()
    }

    private fun omitted(p: Param, a: Expr?, type: Type?, desc: String) {
        if (a != null) return arg(a, type ?: p.type, desc, p.type)
        if (p.vararg != null && !p.default) {
            int(0)
            newArrayOf(type ?: p.type, type?.let { desc(it) } ?: desc)
        } else default(desc)
    }

    /** One mask bit for each parameter that takes its default. */
    private fun masks(args: Array<Expr?>, symbols: List<Param>) {
        for (word in 0 until (symbols.size + 31) / 32) {
            var mask = 0
            for (i in word * 32 until minOf(symbols.size, word * 32 + 32)) if (args[i] == null && symbols[i].default) mask = mask or (1 shl (i - word * 32))
            int(mask)
        }
    }

    private fun invoke(
        f: FunctionSymbol, dispatch: Expr?, receiver: Expr?, args: Array<Expr?>, order: IntArray?, viaSuper: Boolean, types: List<Type>, receiverType: Type?, result: Type = f.result,
    ): String {
        if (!f.isSuspend) return invoke(f, dispatch, receiver, args, order, viaSuper, types, receiverType) { it() }
        if (continuation < 0) decline("suspend call outside a coroutine")
        val unboxed = f.unboxedResult()
        if (handsOver) {
            invoke(f, dispatch, receiver, args, order, viaSuper, types, receiverType) { it() }
            if (unboxed != null) boxFinished(unboxed) else if (isUnit(settled(f.result))) unlessSuspended { op(Opcodes.POP); coerce(NONE, OBJECT) }
            return OBJECT
        }
        isolated(OBJECT) {
            invoke(f, dispatch, receiver, args, order, viaSuper, types, receiverType) { call ->
                // The caller of the inline function has to replace the call, and marks it if it does not.
                val replaced = inline && f.owner is FunctionClass && (dispatch!!.real as? GetLocal)?.local?.inlineable == true
                if (!replaced) mark(0)
                if (!replaced && isUnit(settled(result))) mark(11)
                call()
                if (!replaced) mark(1)
                if (unboxed != null) unboxResumed(unboxed)
            }
        }
        if (unboxed == null) return finished(result)
        cast(OBJECT, raw(unboxed))
        return unboxed
    }

    private inline fun invoke(
        f: FunctionSymbol, dispatch: Expr?, receiver: Expr?, args: Array<Expr?>, order: IntArray?, viaSuper: Boolean, types: List<Type>, receiverType: Type?,
        point: (() -> Unit) -> Unit,
    ): String {
        val desc = f.desc()
        val name = f.binaryName()
        val descs = if (f.onValue) paramDescs(desc).drop(1) else paramDescs(desc)
        val start = held.size
        val at = lastLine
        val defaults = f.params.indices.any { args[it] == null && f.params[it].default }
        var self = dispatch
        if (f.frame?.isLocalFunction == true) {
            val b = out.closures.of(f)
            if (b.usesThis) { val d = self(b.cls!!); coerce(d, "L${b.cls.jvmName};"); held.add(Held(OBJECT)) }
            for (l in b.captures) held.add(Held(hand(l)))
        } else if (dispatch != null && !f.isStatic) {
            self = instance(dispatch, if (defaults) f.isFree() else f.staticHolder(setter = false) != null)
            if (self != null) {
                dispatch(self, f)
                held.add(Held(dispatchDesc(f)))
            }
        }
        // Context arguments stand before the receiver. They are values at hand, so nothing can tell when they are read.
        val before = if (receiver != null) f.contexts else 0
        for (i in 0 until before) { arg(args[i]!!, types[i], descs[i], f.params[i].type); held.add(Held(descs[i])) }
        if (receiver != null) { arg(receiver, receiverType ?: f.receiver!!, descs[before]); held.add(Held(descs[before])) }
        val own = if (receiver == null) descs else descs.take(before) + descs.drop(before + 1)
        if (args.any { it != null && it.type is FlexType } && f.origin == Origin.SOURCE && f.owner != null && cls.asked(f)) decline("value of Java for a member that Java asks about any object")
        arguments(args, order, types, if (defaults) carried(own, 0, f) else own, f.params, before)
        while (held.size > start) held.removeLast()
        back(at)
        if (f.isSuspend) load(OBJECT, continuation)
        if (f.frame?.isLocalFunction == true) {
            val full = out.localDesc(f)
            if (defaults) {
                masks(args, f.params)
                op(Opcodes.ACONST_NULL)
                point { static(cls.functionHome(f), cls.localName(f) + "\$default", "(" + paramDescs(full).let { carried(it, f.firstParam(it.size), f) }.joinToString("") + "I".repeat((f.params.size + 31) / 32) + OBJECT + ")" + full.substringAfter(')'), out.isInterface(cls.functionHome(f))) }
            } else point { static(cls.functionHome(f), cls.localName(f), full, out.isInterface(cls.functionHome(f))) }
            return desc.substringAfter(')')
        }
        if (defaults) {
            if (viaSuper) decline("super call with defaults")
            masks(args, f.params)
            op(Opcodes.ACONST_NULL)
            val (holder, top) = defaultOwner(f, dispatch)
            val d = defaultDesc(top, top.desc())
            val itf = out.isInterface(holder)
            point { if (hidden(f, f.visibility)) through(holder, itf, Access(Opcodes.INVOKESTATIC, holder, "$name\$default", d, d, itf)) else static(holder, "$name\$default", d, itf) }
            return top.desc().substringAfter(')')
        }
        point { invokeMember(f, name, desc, if (f.isStatic) null else self, viaSuper) }
        return desc.substringAfter(')')
    }

    /** The class that has the `$default` method. An override takes its defaults from what it overrides. */
    private fun defaultOwner(f: FunctionSymbol, dispatch: Expr?): Pair<String, FunctionSymbol> {
        if (f.origin == Origin.SOURCE) return f.jvmOwner to f
        if (f.origin != Origin.KOTLIN) decline("default of a foreign function")
        val name = "${f.jvmName}\$default"
        val desc = raw(defaultDesc(f, f.desc()))
        if (out.classFile(f.jvmOwner)?.method(name, desc) != null) return f.jvmOwner to f
        if (dispatch != null && out.classFile("${f.jvmOwner}\$DefaultImpls")?.method(name, desc) != null) return "${f.jvmOwner}\$DefaultImpls" to f
        // The facade of a multifile class inherits from its parts.
        val part = f.body
        if (part != null && out.classFile(part)?.method(name, desc) != null) return f.jvmOwner to f
        decline("missing default method")
    }

    private fun new(e: New): String {
        val c = e.ctor.owner!!
        if (c.id == "kotlin/Array" || c.id in primitiveArrays) return newArray(e)
        if (c.value) return newValue(e, c)
        if (c.kind == ClassKind.ANNOTATION) return annotation(e, c)
        val name = c.jvmName
        if (c is SourceClass && c.anonymous) {
            if (env.types === Subst.NONE) out.localClass(c, this) else (mv as? Code ?: decline("local class in an inline function with reified parameters")).renamed[name] = out.copyOf(c, this)
            reify((mv as? Code)?.renamed?.get(name) ?: name)
        }
        if ((e.args.asList() + e.outer).any { it != null && clears(it) }) {
            constructorArgs(e, emptyList(), late = true)
            return "L$name;"
        }
        type(Opcodes.NEW, name)
        op(Opcodes.DUP)
        held.add(Held(OBJECT))
        held.add(Held(OBJECT))
        constructorArgs(e, emptyList())
        held.removeLast()
        held.removeLast()
        return "L$name;"
    }

    /**
     * Whether K2 empties the operand stack somewhere in the expression. It
     * creates an object after such arguments and not before them, which a
     * program can tell from when the class is initialized.
     */
    private fun clears(e: Expr): Boolean {
        when (e) {
            is Try, is Loop, is Jump -> return true
            is Return -> if (env.target(e.target) != null) return true
            is Call -> {
                if (e.fn.isSuspend) return true
                val callee = e.dispatch
                if (callee is GetLocal && e.fn.owner is FunctionClass && env.lambda(callee.local) != null) return true
                if (e.fn.isInline) out.plans.plan(e)?.let { plan ->
                    if (plan.inlined.any { it } || plan.code?.clears ?: (e.fn.frame?.body?.let { clears(it) } == true)) return true
                }
            }
            else -> Unit
        }
        e.children { if (clears(it)) return true }
        return false
    }

    /** Kotlin code can call the constructor of an annotation class, which stands for one that implements it. */
    private fun annotation(e: New, c: ClassSymbol): String {
        if (travels) decline("annotation instance in an inline function")
        val f = e.ctor
        val missing = f.params.indices.filter { e.args[it] == null && f.params[it].default }
        val args = e.args.copyOf()
        for (i in missing) args[i] = constant(f.params[i].constant ?: out.module.library.defaultOf(c, f.params[i]) ?: decline("default of a compiled annotation class"), f.params[i].type)
        val name = cls.annotationInstance(c)
        type(Opcodes.NEW, name)
        op(Opcodes.DUP)
        held.add(Held(OBJECT))
        held.add(Held(OBJECT))
        val descs = f.params.map { descOf(it.type) }
        arguments(args, e.order?.let { it + missing }, e.paramTypes, descs, f.params)
        held.removeLast()
        held.removeLast()
        special(name, "<init>", "(" + descs.joinToString("") + ")V")
        type(Opcodes.CHECKCAST, c.jvmName)
        return "L${c.jvmName};"
    }

    /** Turns an array of Kotlin classes in a slot into one of Java classes. */
    fun javaClasses(slot: Int) {
        val at = alloc("I")
        val to = alloc(OBJECT)
        val loop = Label()
        val end = Label()
        load(OBJECT, slot)
        op(Opcodes.ARRAYLENGTH)
        type(Opcodes.ANEWARRAY, "java/lang/Class")
        store("[Ljava/lang/Class;", to)
        int(0)
        store("I", at)
        mv.visitLabel(loop)
        load("I", at)
        load(OBJECT, slot)
        op(Opcodes.ARRAYLENGTH)
        mv.visitJumpInsn(Opcodes.IF_ICMPGE, end)
        load("[Ljava/lang/Class;", to)
        load("I", at)
        load(OBJECT, slot)
        load("I", at)
        op(Opcodes.AALOAD)
        static("kotlin/jvm/JvmClassMappingKt", "getJavaClass", "(Lkotlin/reflect/KClass;)Ljava/lang/Class;")
        op(Opcodes.AASTORE)
        mv.visitIincInsn(at, 1)
        mv.visitJumpInsn(Opcodes.GOTO, loop)
        mv.visitLabel(end)
        load("[Ljava/lang/Class;", to)
    }

    /** The expression for the value of an annotation argument. */
    /** Pushes an instance of an annotation. */
    fun note(n: Note) = gen(constant(n, n.symbol!!.plain(false)), OBJECT)

    private fun constant(v: Any, type: Type): Expr = when (v) {
        is UnsignedValue -> Const(v.number, type)
        is EntryValue -> GetProp(v.enum.staticProperties(v.name).single(), null, null, type)
        is ClassValue -> ClassLit(v.type, null, type)
        is List<*> -> {
            val element = (type as ClassType).let { if (it.symbol.id == "kotlin/Array") it.args[0].type else out.module.library.classOrNull(it.symbol.id.removeSuffix("Array"))!!.plain(false) }
            ArrayOf(element, v.map { constant(it!!, element) }, BooleanArray(v.size), type)
        }
        is Note -> v.symbol!!.constructors.single().let { f ->
            val given = v.args.toMap()
            New(f, null, Array(f.params.size) { i -> given[f.params[i].name]?.let { constant(it, f.params[i].type) } }, type).also { n -> n.paramTypes = f.params.map { it.type } }
        }
        else -> Const(v, type)
    }

    /** The constructor of a value class is a static method that checks the value and leaves it without a box. */
    private fun newValue(e: New, c: ClassSymbol): String {
        val f = e.ctor
        val desc = f.desc()
        val defaults = f.params.indices.any { e.args[it] == null && f.params[it].default }
        arguments(e.args, e.order, e.paramTypes, paramDescs(desc).let { if (defaults) carried(it, 0, f) else it }, f.params)
        if (defaults) {
            masks(e.args, f.params)
            op(Opcodes.ACONST_NULL)
            static(c.jvmName, "constructor-impl\$default", defaultDesc(f, desc))
        } else valueConstructor(f)
        return desc.substringAfter(')')
    }

    /** Calls a constructor of a value class with the arguments on the stack. */
    fun valueConstructor(f: FunctionSymbol) {
        val holder = f.owner!!.jvmName
        val desc = f.desc()
        if (hidden(f, f.visibility)) through(holder, false, Access(Opcodes.INVOKESTATIC, holder, "constructor-impl", desc, desc)) else static(holder, "constructor-impl", desc)
    }

    /** Pushes the arguments of a constructor and invokes it. The uninitialized instance is already on the stack. */
    fun constructorArgs(e: New, leading: List<Pair<String, () -> Unit>>, late: Boolean = false) {
        fun invoke(owner: String, desc: String) {
            if (late) {
                val slots = paramDescs(desc).map { d -> d to alloc(d) }
                for ((d, slot) in slots.asReversed()) store(d, slot)
                type(Opcodes.NEW, owner)
                op(Opcodes.DUP)
                for ((d, slot) in slots) load(d, slot)
            }
            special(owner, "<init>", desc)
        }
        val f = e.ctor
        val c = f.owner!!
        val desc = out.constructorDesc(f)
        val start = held.size
        val at = lastLine
        for ((d, load) in leading) { load(); held.add(Held(d)) }
        val outerDesc = if (c.inner) "L${c.outer!!.jvmName};" else null
        if (outerDesc != null) { gen(e.outer ?: decline("inner class without an outer instance"), outerDesc); held.add(Held(outerDesc)) }
        val source = c as? SourceClass
        if (source != null && source.needsThis && source.home != null) { val k = out.closures.of(source)!!.parent!!.cls!!; coerce(self(k), "L${k.jvmName};"); held.add(Held(OBJECT)) }
        // A library lists the marker of a constructor that takes value classes, and source code does not.
        val given = if (source == null && f.isHiddenConstructor) f.desc().replace(MARKER, "") else f.desc()
        val descs = paramDescs(given).drop((if (outerDesc != null) 1 else 0) + if (c.kind == ClassKind.ENUM && source != null) 2 else 0)
        val defaults = f.params.indices.any { e.args[it] == null && f.params[it].default }
        val taken = if (defaults) carried(descs, 0, f) else descs
        arguments(e.args, e.order, e.paramTypes, taken, f.params)
        for (d in taken) held.add(Held(d))
        if (source != null && source.home != null) out.closures.of(source)?.captures?.forEach { held.add(Held(hand(it))) }
        while (held.size > start) held.removeLast()
        back(at)
        if (defaults) {
            masks(e.args, f.params)
            op(Opcodes.ACONST_NULL)
            val all = paramDescs(desc.replace(MARKER, ""))
            val at = paramDescs(given).size - descs.size + if (source != null && source.needsThis && !c.inner) 1 else 0
            invoke(c.jvmName, "(" + carried(all, at, f).joinToString("") + "I".repeat((f.params.size + 31) / 32) + MARKER + ")V")
        } else if (f.isHiddenConstructor || source != null && source.modality == Modality.SEALED && f.visibility != Visibility.PRIVATE && !cls.sameNest(source)) {
            op(Opcodes.ACONST_NULL)
            invoke(c.jvmName, desc.replace(MARKER, "").substringBefore(')') + MARKER + ")V")
        } else if (hidden(f, f.visibility)) {
            val open = desc.substringBefore(')') + MARKER + ")V"
            out.accessor(c.jvmName, Access(Opcodes.INVOKESPECIAL, c.jvmName, "<init>", desc, open))
            op(Opcodes.ACONST_NULL)
            invoke(c.jvmName, open)
        } else invoke(c.jvmName, desc)
    }

    // ---- arrays ----

    fun newArray(element: String) {
        val code = when (element) { "Z" -> Opcodes.T_BOOLEAN; "C" -> Opcodes.T_CHAR; "F" -> Opcodes.T_FLOAT; "D" -> Opcodes.T_DOUBLE; "B" -> Opcodes.T_BYTE; "S" -> Opcodes.T_SHORT; "I" -> Opcodes.T_INT; "J" -> Opcodes.T_LONG; else -> -1 }
        if (code >= 0) mv.visitIntInsn(Opcodes.NEWARRAY, code) else type(Opcodes.ANEWARRAY, internalName(element))
    }

    private fun arrayStore(element: String) = op(when (element) { "Z", "B" -> Opcodes.BASTORE; "C" -> Opcodes.CASTORE; "S" -> Opcodes.SASTORE; "I" -> Opcodes.IASTORE; "J" -> Opcodes.LASTORE; "F" -> Opcodes.FASTORE; "D" -> Opcodes.DASTORE; else -> Opcodes.AASTORE })
    private fun arrayLoad(element: String) = op(when (element) { "Z", "B" -> Opcodes.BALOAD; "C" -> Opcodes.CALOAD; "S" -> Opcodes.SALOAD; "I" -> Opcodes.IALOAD; "J" -> Opcodes.LALOAD; "F" -> Opcodes.FALOAD; "D" -> Opcodes.DALOAD; else -> Opcodes.AALOAD })

    /** Marks a new array with the elements [t] if a reified parameter of the function being written decides what they are. */
    private fun markElement(t: Type) {
        var inner = settled(t)
        var depth = 0
        while (inner is ClassType && inner.symbol.id == "kotlin/Array") {
            inner = settled(inner.args[0].takeIf { it.variance != Variance.STAR }?.type ?: return)
            depth++
        }
        if (inner is ParamType && inner.param.reified) marker(0, "[".repeat(depth) + inner.param.name + if (settled(t).nullable) "?" else "")
    }

    /** A new array whose element type can be a reified parameter of the function being written. */
    private fun newArrayOf(array: Type, desc: String) {
        val t = given(array)
        val element = t.classType?.args?.singleOrNull()?.type
        if (element != null) markElement(element)
        newArray(raw(if (t === settled(array)) desc else desc(t)).substring(1))
    }

    /** Pushes the Java class of a type, which is that of a primitive where the value is one. */
    fun javaClass(t: ClassType) {
        val d = if (isUnit(t)) UNIT else if (t.symbol.id == "kotlin/Nothing") VOID else descOf(t).let { if (isMarked(it)) boxed(it) else it }
        if (isPrimitive(d)) mv.visitFieldInsn(Opcodes.GETSTATIC, boxOf(d), "TYPE", "Ljava/lang/Class;") else mv.visitLdcInsn(AsmType.getType(d))
    }

    fun marker(kind: Int, t: ParamType) = marker(kind, t.param.name + if (t.nullable) "?" else "")

    private fun marker(kind: Int, name: String) {
        if (cls.travels) cls.reifies = true
        int(kind)
        mv.visitLdcInsn(name)
        intrinsics("reifiedOperationMarker", "(ILjava/lang/String;)V")
    }

    /** A class that uses a reified parameter is written anew for every call of the inline function. */
    private fun reify(name: String) {
        if (out.reifies(name)) needsReification()
    }

    private fun needsReification() {
        if (cls.travels) cls.reifies = true
        intrinsics("needClassReification", "()V")
    }

    private fun arrayOf(e: ArrayOf): String {
        val d = desc(e.type)
        val element = raw(d).substring(1)
        // The items of an array of unsigned numbers are stored without their boxes.
        val item = if (isMarked(d)) desc(e.element) else element
        // K2 stores them without their boxes.
        if (isGenericValue(e.element)) decline("array of a type parameter bounded by a value class")
        if (e.spread.none { it }) {
            int(e.items.size)
            newArrayOf(e.type, d)
            for ((i, x) in e.items.withIndex()) {
                dup(OBJECT)
                int(i)
                hold(OBJECT) { hold(OBJECT) { hold("I") { arg(x, e.element, item, e.taken) } } }
                arrayStore(element)
            }
            return d
        }
        if (e.items.size == 1) {
            gen(e.items[0], d)
            op(Opcodes.DUP)
            op(Opcodes.ARRAYLENGTH)
            if (isPrimitive(element)) static("java/util/Arrays", "copyOf", "([${element}I)[$element")
            else { static("java/util/Arrays", "copyOf", "([${OBJECT}I)[$OBJECT"); cast("[$OBJECT", d) }
            return d
        }
        val builder = "kotlin/jvm/internal/" + if (isPrimitive(element)) kotlinName(element) + "SpreadBuilder" else "SpreadBuilder"
        type(Opcodes.NEW, builder)
        op(Opcodes.DUP)
        int(e.items.size)
        special(builder, "<init>", "(I)V")
        for ((i, x) in e.items.withIndex()) {
            op(Opcodes.DUP)
            hold(OBJECT) { hold(OBJECT) { if (e.spread[i]) gen(x, if (isMarked(d)) d else OBJECT) else arg(x, e.element, if (isPrimitive(element)) item else OBJECT, e.taken) } }
            virtual(builder, if (e.spread[i]) "addSpread" else "add", if (e.spread[i] || !isPrimitive(element)) "($OBJECT)V" else "($element)V")
        }
        if (isPrimitive(element)) { virtual(builder, "toArray", "()$d"); return d }
        op(Opcodes.DUP)
        virtual(builder, "size", "()I")
        newArrayOf(e.type, d)
        virtual(builder, "toArray", "([$OBJECT)[$OBJECT")
        cast("[$OBJECT", d)
        return d
    }

    /** `Array(n) { }`: a counted loop around the initializer. */
    private fun newArray(e: New): String {
        val d = desc(e.type)
        val element = d.substring(1)
        gen(e.args[0]!!, "I")
        val init = e.args.getOrNull(1)?.real
        if (init == null) { newArrayOf(e.type, d); return d }
        val size = alloc("I")
        store("I", size)
        var function = -1
        val inlined = init as? LambdaExpr
        if (inlined == null) { gen(init, "Lkotlin/jvm/functions/Function1;"); function = alloc(OBJECT); store(OBJECT, function) }
        val array = alloc(OBJECT)
        load("I", size)
        newArrayOf(e.type, d)
        store(OBJECT, array)
        val i = alloc("I")
        int(0)
        store("I", i)
        val start = Mark()
        val end = Mark()
        mv.visitLabel(start)
        load("I", i)
        load("I", size)
        mv.visitJumpInsn(Opcodes.IF_ICMPGE, end)
        load(OBJECT, array)
        load("I", i)
        hold(OBJECT) {
            hold("I") {
                if (inlined != null) {
                    load("I", i)
                    val from = expandInline(InlineLambda(inlined, env), listOf("I"))
                    coerce(from, element)
                } else {
                    load(OBJECT, function)
                    load("I", i)
                    box("I")
                    iface("kotlin/jvm/functions/Function1", "invoke", "($OBJECT)$OBJECT")
                    coerce(OBJECT, element)
                }
            }
        }
        arrayStore(element)
        mv.visitIincInsn(i, 1)
        mv.visitJumpInsn(Opcodes.GOTO, start)
        mv.visitLabel(end)
        load(OBJECT, array)
        // A reified element type can turn out to be one that is not the bound of the parameter.
        if (isReified((settled(e.type)).classType?.args?.singleOrNull()?.type)) return OBJECT
        cast(OBJECT, d)
        return d
    }

    private fun isReified(t: Type?): Boolean = t is ParamType && t.param.reified

    // ---- type tests ----

    private fun mutable(id: String): String? = if (id.startsWith("kotlin/collections/Mutable")) id.substringAfterLast('/').removePrefix("MutableMap.") else null

    /** Replaces the reference on the stack by whether it is an instance of the type. Null is handled before. */
    private fun instanceOf(t: Type) {
        if (t is ParamType && t.param.reified) { marker(3, t); return type(Opcodes.INSTANCEOF, internalName(reference(t))) }
        val c = t.classType
        if (c != null) {
            val m = mutable(c.symbol.id)
            if (m != null) return static("kotlin/jvm/internal/TypeIntrinsics", "is" + if (m == "MutableEntry") "MutableMapEntry" else m, "($OBJECT)Z")
            if (c.symbol is FunctionClass) {
                if (c.symbol.reflective) return type(Opcodes.INSTANCEOF, c.symbol.jvmName)
                val no = Mark()
                val end = Mark()
                if (c.symbol.suspends) {
                    op(Opcodes.DUP)
                    type(Opcodes.INSTANCEOF, SUSPEND_FUNCTION)
                    mv.visitJumpInsn(Opcodes.IFEQ, no)
                }
                int(c.symbol.inputs)
                static("kotlin/jvm/internal/TypeIntrinsics", "isFunctionOfArity", "(${OBJECT}I)Z")
                if (c.symbol.suspends) {
                    mv.visitJumpInsn(Opcodes.GOTO, end)
                    mv.visitLabel(no)
                    op(Opcodes.POP)
                    int(0)
                    mv.visitLabel(end)
                }
                return
            }
            if (c.symbol === Builtins.nothing.symbol) { op(Opcodes.POP); return int(0) }
        }
        type(Opcodes.INSTANCEOF, internalName(reference(t)))
    }

    private fun cast(e: Cast): String {
        val t = given(e.target)
        val d = if (isUnit(t)) UNIT else reference(t)
        if (t is ParamType && t.param.reified) {
            gen(e.value, OBJECT)
            marker(if (e.safe) 2 else 1, t)
            type(Opcodes.CHECKCAST, internalName(d))
            return d
        }
        val c = t.classType
        if (c != null && c.symbol === Builtins.nothing.symbol && !t.nullable) decline("cast to Nothing")
        val mutable = c?.let { mutable(it.symbol.id) }
        val function = c?.symbol as? FunctionClass
        val own = desc(e.value.type)
        if (branchIsPolymorphic(e.value)) decline("cast of a polymorphic call in a branch")
        (e.value.real as? Call)?.takeIf { it.fn.isPolymorphic && it.fn.desc().endsWith(OBJECT) }?.let { call ->
            if (e.safe || isMarked(descOf(t))) decline("cast of a polymorphic call")
            val result = if (isUnit(t)) NONE else descOf(t)
            return polymorphic(call, result)
        }
        // The value of a generic call can be anything until the test.
        if (boxed(own) == d && !(e.safe && own == d)) gen(e.value, d) else gen(e.value, OBJECT)
        if (e.safe) {
            safely(t)
            return d
        }
        if (!admitsNull(t) && (admitsNull(settled(e.value.type)) || e.value.real.let { it is Call || it is GetProp } && !isBare(own))) {
            op(Opcodes.DUP)
            mv.visitLdcInsn("null cannot be cast to non-null type ${kotlinText(t)}")
            intrinsics("checkNotNull", "(${OBJECT}Ljava/lang/String;)V")
        }
        if (mutable != null || function != null || own != d) castObject(t)
        return d
    }

    /** Replaces the object on the stack by null if it is not a [t]. */
    private fun safely(t: Type) {
        val d = if (isUnit(t)) UNIT else reference(t)
        val fine = Mark()
        op(Opcodes.DUP)
        instanceOf(t.with(false))
        mv.visitJumpInsn(Opcodes.IFNE, fine)
        op(Opcodes.POP)
        op(Opcodes.ACONST_NULL)
        mv.visitLabel(fine)
        if (d != OBJECT) type(Opcodes.CHECKCAST, internalName(d))
    }

    /** Casts the object on the stack. Java cannot tell the collections of Kotlin or the arity of a function apart. */
    private fun castObject(t: Type) {
        val d = if (isUnit(t)) UNIT else reference(t)
        val mutable = t.classType?.let { mutable(it.symbol.id) }
        val function = t.classType?.symbol as? FunctionClass
        if (mutable != null) static("kotlin/jvm/internal/TypeIntrinsics", "as" + if (mutable == "MutableEntry") "MutableMapEntry" else mutable, "($OBJECT)$d")
        else {
            if (function != null && !function.reflective && !function.suspends) {
                int(function.arity)
                static("kotlin/jvm/internal/TypeIntrinsics", "beforeCheckcastToFunctionOfArity", "(${OBJECT}I)$OBJECT")
            }
            if (d != OBJECT) type(Opcodes.CHECKCAST, internalName(d))
        }
    }

    private fun kotlinText(t: Type): String = when (t) {
        is ClassType -> t.symbol.id.removePrefix("/").replace('/', '.') + (if (t.args.isEmpty()) "" else t.args.joinToString(", ", "<", ">") { a ->
            when (a.variance) { Variance.STAR -> "*"; Variance.IN -> "in " + kotlinText(a.type); Variance.OUT -> "out " + kotlinText(a.type); else -> kotlinText(a.type) }
        }) + if (t.nullable) "?" else ""
        is ParamType -> t.param.name + if (t.nullable) "?" else ""
        else -> t.toString()
    }

    private fun classLit(e: ClassLit): String {
        javaClass(e)
        val kClass = "Lkotlin/reflect/KClass;"
        static("kotlin/jvm/internal/Reflection", "getOrCreateKotlinClass", "(Ljava/lang/Class;)$kClass")
        return kClass
    }

    /** Pushes the Java class of a class literal. For a type argument it is that of the box. */
    private fun javaClass(e: ClassLit, box: Boolean = false) {
        val of = e.of?.let { given(it) }
        fun push(d: String) = if (isPrimitive(d) && !box) mv.visitFieldInsn(Opcodes.GETSTATIC, boxOf(d), "TYPE", "Ljava/lang/Class;") else mv.visitLdcInsn(AsmType.getType(boxed(d)))
        if (of != null) {
            if (of is ParamType) { marker(4, of); mv.visitLdcInsn(AsmType.getType(reference(of))) }
            else {
                val d = if (isUnit(of)) UNIT else descOf(of).let { if (isMarked(it) || settled(e.of) is ParamType) boxed(it) else it }
                push(d)
            }
        } else {
            val value = e.value!!.real
            val d = desc(value.type).let { if (isMarked(it) || comesBoxed(value)) boxed(it) else it }
            if (isPrimitive(d) || box && unboxedOf(d) != null) { gen(e.value, NONE); push(d) }
            else { gen(e.value, if (isUnit(settled(e.value.type))) UNIT else d); virtual("java/lang/Object", "getClass", "()Ljava/lang/Class;") }
        }
    }

    /** The properties by which a Kotlin class or value gives its Java class are written out where the class is known. */
    private fun mappedClass(e: GetProp): String? {
        val receiver = e.receiver?.real ?: return null
        val result = "Ljava/lang/Class;"
        if (e.prop.name == "javaClass") {
            val d = desc(receiver.type).let { if (isMarked(it) || comesBoxed(receiver)) boxed(it) else it }
            if (isPrimitive(d)) { gen(receiver, NONE); mv.visitFieldInsn(Opcodes.GETSTATIC, boxOf(d), "TYPE", result) }
            else { gen(receiver, if (isUnit(settled(receiver.type))) UNIT else d); virtual("java/lang/Object", "getClass", "()$result") }
            return result
        }
        if (receiver !is ClassLit) return null
        when (e.prop.name) {
            "java" -> javaClass(receiver)
            "javaObjectType" -> javaClass(receiver, box = true)
            "javaPrimitiveType" -> {
                val t = receiver.of ?: receiver.value!!.type
                if (settled(t) is ParamType) return null
                val d = if (isUnit(settled(t))) UNIT else descOf(given(t))
                val known = d == VOID || isPrimitive(d) || unboxedOf(d) != null
                if (!known && receiver.of == null) return null
                receiver.value?.let { gen(it, NONE) }
                if (known) mv.visitFieldInsn(Opcodes.GETSTATIC, if (d == VOID) "java/lang/Void" else boxOf(unboxedOf(d) ?: d), "TYPE", result) else op(Opcodes.ACONST_NULL)
            }
            else -> return null
        }
        return result
    }

    // ---- strings ----

    /**
     * Joins strings as K2 does: nested templates, sums of strings and calls of
     * `toString` in them become one list. Every part is computed before the
     * first is turned into text, which programs can observe.
     */
    private fun concat(e: Expr): String {
        val parts = ArrayList<Expr>()
        flatten(e, parts)
        if (e is Concat && e.parts.size == 1 && parts.size == 1 && Constants.value(parts[0]) == null && desc(parts[0].type).let { !isBare(it) && !isMarked(it) && unboxedOf(it) == null }) {
            // Only Java has an object whose text is null, and this keeps the null.
            gen(parts[0], OBJECT)
            static("java/lang/String", "valueOf", "($OBJECT)Ljava/lang/String;")
            return "Ljava/lang/String;"
        }
        val text = StringBuilder()
        val recipe = StringBuilder()
        val constants = ArrayList<Any>()
        val params = StringBuilder()
        var slots = 0
        val start = held.size
        // The recipe is a constant of the class file too, which has a limit.
        fun flush() {
            if (text.none { it == '\u0001' || it == '\u0002' } && text.length < 1000 && recipe.length < 20000) recipe.append(text)
            else for (part in text.chunked(21000)) { recipe.append('\u0002'); constants.add(part) }
            text.clear()
        }
        // The pieces are computed and added one by one.
        fun append(d: String) = virtual(BUILDER, "append", "($d)L$BUILDER;")
        fun add() {
            if (text.length == 1) { int(text[0].code); append("C") } else for (part in text.chunked(21000)) { mv.visitLdcInsn(part); append("Ljava/lang/String;") }
            text.clear()
        }
        fun start() {
            type(Opcodes.NEW, BUILDER)
            op(Opcodes.DUP)
            special(BUILDER, "<init>", "()V")
            held.add(Held("L$BUILDER;"))
        }
        if (!out.joins && parts.any { !(it is Const && it.value == null) && Constants.value(it) == null }) start()
        fun join() {
            if (constants.size > 200) decline("long string constant")
            val bootstrap = Handle(Opcodes.H_INVOKESTATIC, "java/lang/invoke/StringConcatFactory", "makeConcatWithConstants",
                "(Ljava/lang/invoke/MethodHandles\$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;Ljava/lang/String;[$OBJECT)Ljava/lang/invoke/CallSite;", false)
            mv.visitInvokeDynamicInsn("makeConcatWithConstants", "($params)Ljava/lang/String;", bootstrap, recipe.toString(), *constants.toTypedArray())
            while (held.size > start) held.removeLast()
        }
        for (x in parts) {
            val value = if (x is Const && x.value == null) "null" else Constants.value(x)
            if (value != null) { text.append(value); continue }
            // K2 loses the class of the value and shows what it wraps.
            if (x is Cast && isMarked(desc(x.value.type))) decline("cast of a value class in a string")
            if (out.joins) flush() else add()
            val t = settled(x.type)
            // K2 shows what the value wraps, as if there were no class.
            val bare = isGenericValue(t) && valueType(t)?.symbol?.id !in unsignedIntegers
            if (bare && t !is ParamType) decline("type parameter bounded by a value class in a string")
            val own = if (isUnit(t)) UNIT else physical(x).let { if (bare) raw(it) else it }
            if (bare) gen(x, desc(t))
            var d = if (isPrimitive(own) || own == "Ljava/lang/String;") own else OBJECT
            if (bare) Unit else if (d == OBJECT && unboxedOf(own) != null) gen(x, own) else gen(x, d)
            // The text of a value class comes from a function of the class, which runs at once.
            if (isMarked(own) && t.classType?.symbol?.id !in unsignedIntegers) { static("java/lang/String", "valueOf", "($OBJECT)Ljava/lang/String;"); d = "Ljava/lang/String;" }
            params.append(d)
            if (!out.joins) { append(if (d == "B" || d == "S") "I" else d); continue }
            recipe.append('\u0001')
            held.add(Held(d))
            slots += sizeOf(d)
            if (slots >= 199 && x !== parts.last()) {
                join()
                params.setLength(0); params.append("Ljava/lang/String;")
                recipe.setLength(0); recipe.append('\u0001')
                constants.clear()
                held.add(Held("Ljava/lang/String;"))
                slots = 1
            }
        }
        if (params.isEmpty() && (text.length <= 21845 || text.toString().toByteArray().size <= 65535)) mv.visitLdcInsn(text.toString())
        else if (out.joins) { flush(); join() }
        else { if (params.isEmpty()) start(); add(); virtual(BUILDER, "toString", "()Ljava/lang/String;"); held.removeLast() }
        return "Ljava/lang/String;"
    }

    private fun flatten(e: Expr, into: MutableList<Expr>) {
        val x = e.real
        when {
            x is Concat -> for (p in x.parts) flatten(p, into)
            x is Call && isStringPlus(x) -> { flatten(x.dispatch ?: x.receiver!!, into); flatten(x.args[0]!!, into) }
            x is Call && isToString(x) && !isGenericValue((x.dispatch ?: x.receiver!!).type) -> flatten(x.dispatch ?: x.receiver!!, into)
            else -> into.add(x)
        }
    }

    private fun isStringPlus(e: Call): Boolean = e.fn.name == "plus" && e.fn.origin == Origin.BUILTIN && (e.fn.owner?.id == "kotlin/String" || e.fn.owner == null && e.fn.intrinsic == "plus")

    private fun isToString(e: Call): Boolean = e.fn.name == "toString" && !e.viaSuper && e.fn.params.isEmpty() && settled(e.fn.result).let { (if (it is FlexType) it.lower else it) == Builtins.string } &&
        (e.dispatch != null && e.fn.receiver == null && !e.fn.isStatic || e.receiver != null && e.fn.owner == null && e.fn.intrinsic == "toString")

    // ---- conditions ----

    /** Jumps to [to] when the condition equals [on], and falls through otherwise. */
    fun branch(expr: Expr, to: Label, on: Boolean) {
        val e = expr.real
        line(e)
        if (e is Call && e.written) rangeCheck(e)?.let { return within(it, to, on) }
        when {
            e is Const && e.value is Boolean -> if (e.value == on) mv.visitJumpInsn(Opcodes.GOTO, to)
            e is Not -> branch(e.value, to, !on)
            e is Logic -> {
                // `a && b` is false as soon as `a` is, `a || b` is true as soon as `a` is.
                if (e.and != on) { branch(e.left, to, on); branch(e.right, to, on) }
                else {
                    val skip = Mark()
                    branch(e.left, skip, !on)
                    branch(e.right, to, on)
                    mv.visitLabel(skip)
                }
            }
            e is Equals -> equality(e, to, on != e.negated)
            e is Compare -> comparison(e, to, on)
            e is Is -> {
                val t = given(e.target)
                val positive = on != e.negated
                gen(e.value, OBJECT)
                if (t.isClass("kotlin/Nothing")) { if (t.nullable) mv.visitJumpInsn(if (positive) Opcodes.IFNULL else Opcodes.IFNONNULL, to) else { op(Opcodes.POP); if (!positive) mv.visitJumpInsn(Opcodes.GOTO, to) }; return }
                if (admitsNull(t) && !(t is ParamType && !t.nullable) && admitsNull(settled(e.value.type))) {
                    val some = Mark()
                    val end = Mark()
                    op(Opcodes.DUP)
                    mv.visitJumpInsn(Opcodes.IFNONNULL, some)
                    op(Opcodes.POP)
                    mv.visitJumpInsn(Opcodes.GOTO, if (positive) to else end)
                    mv.visitLabel(some)
                    instanceOf(t.with(false))
                    mv.visitJumpInsn(if (positive) Opcodes.IFNE else Opcodes.IFEQ, to)
                    mv.visitLabel(end)
                } else {
                    instanceOf(if (t is ParamType && t.param.reified) t else t.with(false))
                    mv.visitJumpInsn(if (positive) Opcodes.IFNE else Opcodes.IFEQ, to)
                }
            }
            else -> {
                gen(e, "Z")
                mv.visitJumpInsn(if (on) Opcodes.IFNE else Opcodes.IFEQ, to)
            }
        }
    }

    private fun isNull(e: Expr) = e is Const && e.value == null

    /** Whether the JVM holds the value as an object although its type says it is a primitive. An unchecked cast can have left null there. */
    private fun stored(e: Expr): Boolean = e is GetLocal && !isBare(env.slot(e.local)?.desc ?: "I")

    private fun equality(e: Equals, to: Label, on: Boolean) {
        val a = e.left.real
        val b = e.right.real
        if (isNull(a) || isNull(b)) {
            val other = if (isNull(b)) a else b
            val d = desc(other.type)
            if ((isPrimitive(d) || isMarked(d) && !marksNull(d)) && !stored(other)) { gen(other, NONE); if (!on) mv.visitJumpInsn(Opcodes.GOTO, to); return }
            gen(other, if (marksNull(d)) d else OBJECT)
            return mv.visitJumpInsn(if (on) Opcodes.IFNULL else Opcodes.IFNONNULL, to)
        }
        // A type parameter compares as an object, whatever it stands for here.
        val generic = settled(a.type) is ParamType || settled(b.type) is ParamType
        fun known(t: Type) = if (generic) slotDesc(settled(t)).let { d -> if (d == "D" || d == "F" || unboxedOf(d) == "D" || unboxedOf(d) == "F") d else OBJECT } else if (isUnit(settled(t))) UNIT else desc(t)
        val x = known(a.type).let { if (boxedByJava(a)) boxed(it) else it }
        val y = known(b.type).let { if (boxedByJava(b)) boxed(it) else it }
        if (e.identity && !(isPrimitive(x) && x == y)) {
            gen(a, OBJECT)
            hold(OBJECT) { gen(b, OBJECT) }
            return mv.visitJumpInsn(if (on) Opcodes.IF_ACMPEQ else Opcodes.IF_ACMPNE, to)
        }
        if (isPrimitive(x) && x == y) {
            if (b is Const && (b.value == 0 || b.value == false)) { gen(a, x); return mv.visitJumpInsn(if (on) Opcodes.IFEQ else Opcodes.IFNE, to) }
            gen(a, x)
            hold(x) { gen(b, y) }
            when (x) {
                "J" -> op(Opcodes.LCMP)
                "F" -> op(Opcodes.FCMPL)
                "D" -> op(Opcodes.DCMPL)
                else -> return mv.visitJumpInsn(if (on) Opcodes.IF_ICMPEQ else Opcodes.IF_ICMPNE, to)
            }
            return mv.visitJumpInsn(if (on) Opcodes.IFEQ else Opcodes.IFNE, to)
        }
        if (isMarked(x) && x == y && !marksNull(x)) {
            gen(a, x)
            hold(x) { gen(b, y) }
            static(markOf(x), "equals-impl0", "($x$y)Z")
            return mv.visitJumpInsn(if (on) Opcodes.IFNE else Opcodes.IFEQ, to)
        }
        val p = if (isPrimitive(x)) x else unboxedOf(x)
        val q = if (isPrimitive(y)) y else unboxedOf(y)
        if (p == q && (p == "D" || p == "F")) {
            // Statically known floating point numbers compare as IEEE 754 demands, even when one can be null.
            gen(a, x)
            hold(x) { gen(b, y) }
            back(e.line)
            intrinsics("areEqual", "($x$y)Z")
        } else if (a.type.symbol?.kind == ClassKind.ENUM || b.type.symbol?.kind == ClassKind.ENUM) {
            gen(a, OBJECT)
            hold(OBJECT) { gen(b, OBJECT) }
            return mv.visitJumpInsn(if (on) Opcodes.IF_ACMPEQ else Opcodes.IF_ACMPNE, to)
        } else {
            gen(a, OBJECT)
            hold(OBJECT) { gen(b, OBJECT) }
            back(e.line)
            intrinsics("areEqual", "($OBJECT$OBJECT)Z")
        }
        mv.visitJumpInsn(if (on) Opcodes.IFNE else Opcodes.IFEQ, to)
    }

    /** `item in low..high`, where [open] leaves out `high` itself and [down] says that `high` is written first. */
    private class RangeCheck(val item: Expr, val low: Expr, val high: Expr, val open: Boolean = false, val down: Boolean = false)

    /** What the call compares if it asks a range that is written right there. K2 makes no object for such a range. */
    private fun rangeCheck(e: Call): RangeCheck? {
        val f = e.fn
        if (f.name != "contains" || (f.owner == null && f.pack != "kotlin/ranges") || f.origin == Origin.SOURCE) return null
        val item = e.args.singleOrNull()?.real ?: return null
        if (admitsNull(settled(item.type)) && settled(item.type).let { it !is ParamType || it.nullable }) return null
        val range = (e.dispatch ?: e.receiver)?.real
        if (range is GetProp && range.prop.name == "indices" && range.prop.owner == null && range.prop.origin != Origin.SOURCE && (range.prop.pack == "kotlin/collections" || range.prop.pack == "kotlin/text")) {
            val of = range.receiver ?: return null
            val c = settled(range.prop.receiver ?: return null).classType?.symbol ?: return null
            val size = c.allProperties(if (range.prop.pack == "kotlin/text") "length" else "size").singleOrNull { it.symbol.receiver == null } ?: return null
            return RangeCheck(item, Const(0, Builtins.int), GetProp(size.symbol, of, null, Builtins.int).also { it.declared = Builtins.int; it.owner = size.owner; it.line = range.line }, open = true)
        }
        if (range !is Call || range.fn.origin == Origin.SOURCE) return null
        val a = range.dispatch ?: range.receiver ?: return null
        val b = range.args.singleOrNull() ?: return null
        val known = if (range.fn.owner != null) range.fn.owner!!.id.let { it in primitives || it in unsignedIntegers } else range.fn.pack == "kotlin/ranges"
        return if (!known) null else when (range.fn.name) {
            "rangeTo" -> RangeCheck(item, a, b)
            "rangeUntil" -> if (range.fn.owner == null) null else RangeCheck(item, a, b, open = true)
            "until" -> RangeCheck(item, a, b, open = true)
            "downTo" -> RangeCheck(item, b, a, down = true)
            else -> null
        }
    }

    private fun kindOf(e: Expr): String? = settled(e.type).let { if (it is LitType) it.default() else it }.let { it.classType ?: valueType(it) }?.symbol?.id

    /** Whether K2 takes the expression for one that it can evaluate later, more than once or not at all. */
    private fun plain(e: Expr): Boolean = when (e) {
        is GetLocal -> e.local.delegate == null && e.type == e.local.type
        is ThisRef, is ObjectRef -> true
        else -> Constants.value(e) != null && !late(e, true)
    }

    /** Whether K2 has not computed the constant [e] by the time it looks at ranges. */
    private fun late(e: Expr, whole: Boolean): Boolean {
        val x = e.real
        if (x is GetProp && (x.prop.origin == Origin.JAVA && !whole || x.prop.name == "length" || x.prop.name == "code")) return true
        if (x is Call && (x.fn.name == "lowercase" || x.fn.name == "uppercase")) return true
        if (x is Concat && x.parts.any { p -> p.real.let { it is Const && it.value == null } }) return true
        x.children { if (late(it, false)) return true }
        return false
    }

    /** Whether K2 converts the number [e] before it compares it with others of the type [d]. */
    private fun converted(e: Expr, d: String): Boolean = (kindOf(e) in unsignedIntegers || isPrimitive(desc(e.type))) && jvmKind(e) != d && (kindOf(e) in unsignedIntegers || Constants.value(e) == null) || settled(e.type) is FlexType && d.length == 1

    /** The primitive that holds the number, where the smaller unsigned ones have a letter of their own. */
    private fun jvmKind(e: Expr): String = when (kindOf(e)) { "kotlin/UInt" -> "I"; "kotlin/ULong" -> "J"; "kotlin/UByte", "kotlin/UShort" -> "U"; else -> desc(e.type) }

    /** Pushes an unsigned number as an Int or a Long that has the same value. */
    private fun unsigned(e: Expr, to: String) {
        gen(e, desc(e.type))
        when (kindOf(e)) { "kotlin/UByte" -> { int(0xFF); op(Opcodes.IAND) }; "kotlin/UShort" -> { int(0xFFFF); op(Opcodes.IAND) } }
        if (to == "J" && kindOf(e) != "kotlin/ULong") { op(Opcodes.I2L); push(0xFFFFFFFFL, "J"); op(Opcodes.LAND) }
    }

    /**
     * Compares in the order of K2, which can be seen where an operand does
     * more than give a value. It does not evaluate the upper bound at all when
     * the lower one has decided and neither that nor the item does anything.
     */
    private fun within(c: RangeCheck, to: Label, on: Boolean) = scoped {
        fun kept(e: Expr): Expr = if (plain(e.real)) e.real else Local("\$tmp", e.type.let { if (it is LitType) it.default() else it }, false).let { l -> gen(SetLocal(l, e, declares = true), NONE); GetLocal(l, l.type) }
        var low = c.low.real
        var high = c.high.real
        var item = c.item
        var highFirst = false
        val all = listOf(low, high, item).map(::jvmKind)
        val d = if (kindOf(item) in unsignedIntegers) if ("J" in all) "J" else "I" else if (all.all(::isPrimitive)) if (all.all { it == all[0] && it != "B" && it != "S" }) all[0] else all.reduce(::wider) else ""
        if (!plain(item) || converted(item, d)) {
            if (c.down) { high = kept(high); low = kept(low) } else { low = kept(low); high = kept(high) }
            item = kept(item)
        } else if (!plain(low) && !plain(high)) if (c.down) high = kept(high) else { low = kept(low); highFirst = true }
        val skip = Mark()
        fun side(upper: Boolean, target: Label, on: Boolean) = if (upper) bounded(item, if (c.open) LT else LTEQ, high, target, on) else bounded(item, GTEQ, low, target, on)
        side(highFirst, if (on) skip else to, false)
        side(!highFirst, to, on)
        mv.visitLabel(skip)
    }

    /** Compares the [item] of a range with one of its bounds. */
    private fun bounded(item: Expr, op: Int, bound: Expr, to: Label, on: Boolean) {
        val x = desc(item.type)
        val y = desc(bound.type)
        val number = kindOf(item)
        if (isBare(x) && isBare(y) && number !in unsignedIntegers) {
            val d = wider(x, y)
            // The lower bound comes before the item.
            if (op == GTEQ) { numeric(bound, y, d); hold(d) { numeric(item, x, d) } } else { numeric(item, x, d); hold(d) { numeric(bound, y, d) } }
            return compared(d, if (op == GTEQ) LTEQ else op, to, on)
        }
        if (number in unsignedIntegers) {
            val w = if (number == "kotlin/ULong" || kindOf(bound) == "kotlin/ULong") "J" else "I"
            unsigned(item, w)
            hold(w) { unsigned(bound, w) }
            static(if (w == "J") "java/lang/Long" else "java/lang/Integer", "compareUnsigned", "($w$w)I")
        } else {
            gen(item, COMPARABLE)
            hold(COMPARABLE) { gen(bound, OBJECT) }
            mv.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/lang/Comparable", "compareTo", "($OBJECT)I", true)
        }
        compared("", op, to, on)
    }

    private fun comparison(e: Compare, to: Label, on: Boolean) {
        var a = e.left.real
        var b = e.right.real
        var d = desc(a.type)
        // A mixed comparison such as `1 < 2L` arrives as a call of compareTo.
        if (e.byCall && a is Call && a.fn.owner?.id in primitives && a.args.size == 1) {
            val p = primitives.getValue(a.fn.owner!!.id)
            val q = desc(a.fn.params[0].type)
            d = wider(p, q)
            val c = a
            numeric(c.dispatch!!, p, d)
            hold(d) { numeric(c.args[0]!!, q, d) }
        } else {
            gen(a, d)
            hold(d) { gen(b, d) }
        }
        back(e.line)
        a = b
        b = a
        compared(d, e.op, to, on)
    }

    /** Jumps by the comparison of two values of the type [d], or of the result of a `compareTo` with zero where that is empty. */
    private fun compared(d: String, op: Int, to: Label, on: Boolean) {
        val code = when (op) {
            LT -> if (on) Opcodes.IFLT else Opcodes.IFGE
            LTEQ -> if (on) Opcodes.IFLE else Opcodes.IFGT
            GT -> if (on) Opcodes.IFGT else Opcodes.IFLE
            else -> if (on) Opcodes.IFGE else Opcodes.IFLT
        }
        when (d) {
            "" -> Unit
            "J" -> op(Opcodes.LCMP)
            // Any comparison with NaN is false.
            "F" -> op(if (op == LT || op == LTEQ) Opcodes.FCMPG else Opcodes.FCMPL)
            "D" -> op(if (op == LT || op == LTEQ) Opcodes.DCMPG else Opcodes.DCMPL)
            else -> return mv.visitJumpInsn(code + (Opcodes.IF_ICMPEQ - Opcodes.IFEQ), to)
        }
        mv.visitJumpInsn(code, to)
    }

    private fun wider(a: String, b: String): String = when {
        a == "D" || b == "D" -> "D"
        a == "F" || b == "F" -> "F"
        a == "J" || b == "J" -> "J"
        else -> "I"
    }

    /** Evaluates a number of the primitive type [own] and widens it. */
    private fun numeric(e: Expr, own: String, to: String) { gen(e, own); convert(own, to) }

    private fun conditional(e: If, to: String) {
        val otherwise = Mark()
        val end = Mark()
        val t = inside
        inside = null
        branch(e.condition, otherwise, false)
        val value = if (e.otherwise == null) NONE else to
        scoped { part(e.then, t, value) }
        if (e.otherwise != null) mv.visitJumpInsn(Opcodes.GOTO, end)
        mv.visitLabel(otherwise)
        e.otherwise?.let { scoped { part(it, t, value) } }
        mv.visitLabel(end)
        if (e.otherwise == null) coerce(NONE, to)
    }

    // ---- loops, jumps and try ----

    private fun loop(e: Loop) = scoped {
        val labels = LoopLabels(Mark(), Mark(), held.size, saved(), tries.size)
        val before = loops.put(e, labels)
        val saved = env
        env = Env(env, env.self, env.types)
        val start = Mark()
        mv.visitLabel(start)
        if (!e.postTest) e.test?.let { branch(it, labels.end, false) }
        if (e.postTest) {
            // The condition can use variables of the body.
            val body = e.body
            if (body is Block) for (s in body.body) gen(s, NONE) else gen(body, NONE)
            mv.visitLabel(labels.next)
            branch(e.test!!, start, true)
        } else {
            gen(e.body, NONE)
            mv.visitLabel(labels.next)
            e.step?.let { gen(it, NONE) }
            mv.visitJumpInsn(Opcodes.GOTO, start)
        }
        mv.visitLabel(labels.end)
        env = saved
        if (before != null) loops[e] = before else loops.remove(e)
    }

    private fun jump(e: Jump) {
        val labels = loops[e.loop] ?: decline("jump target")
        leave(labels.tries) {
            unwind(labels.held, labels.saved)
            mv.visitJumpInsn(Opcodes.GOTO, if (e.next) labels.next else labels.end)
        }
    }

    /** How many of the values below are in locals and not on the operand stack. They are always the first ones. */
    private fun saved(): Int = held.indexOfFirst { it.slot < 0 }.let { if (it < 0) held.size else it }

    /** Brings the operand stack to its first [count] values before a jump to where only the first [saved] of them are in locals. */
    private fun unwind(count: Int, saved: Int) {
        val here = saved()
        if (here in saved + 1 until count) decline("jump over a partly saved stack")
        for (i in held.lastIndex downTo maxOf(count, here)) pop(held[i].desc)
        for (i in saved until minOf(count, here)) load(held[i].desc, held[i].slot)
    }

    /** Runs the `finally` blocks between here and the [depth]-th `try`, then [exit]. */
    private inline fun leave(depth: Int, exit: () -> Unit) {
        if (tries.size == depth) return exit()
        val saved = ArrayList(tries)
        while (tries.size > depth) {
            val t = tries.removeLast()
            t.open = Mark().also { mv.visitLabel(it) }
            if (t.finally != null) {
                val here = env
                env = t.env
                finally { gen(t.finally, NONE) }
                env = here
            }
            t.copied?.let { finally(it) }
        }
        exit()
        val end = Mark()
        mv.visitLabel(end)
        for (t in saved.drop(depth)) {
            t.gaps.add(t.open!! to end)
            t.open = null
        }
        tries.addAll(saved.drop(depth))
    }

    /**
     * Writes a `finally` block. In an inline function K2 has to find each copy,
     * because a lambda that returns from its caller runs the block too.
     */
    private fun finally(code: () -> Unit) = scoped {
        finallyDepth++
        finallyMarker("finallyStart", finallyDepth)
        code()
        finallyMarker("finallyEnd", finallyDepth)
        finallyDepth--
    }

    private fun finallyMarker(name: String, depth: Int) {
        if (!inline) return
        int(depth)
        static("kotlin/jvm/internal/InlineMarker", name, "(I)V")
    }

    /** Whether the value is what a suspend call gives, which is a box. */
    private fun resumes(e: Expr): Boolean = when (val x = e.real) {
        is Call -> x.fn.isSuspend && continuation >= 0 && x.fn.unboxedResult() == null
        is If -> x.otherwise != null && (resumes(x.then) || resumes(x.otherwise))
        is Block -> x.body.isNotEmpty() && resumes(x.body.last())
        else -> false
    }

    /** The code that returns the value of [e] as [r] does. */
    private fun returned(e: Expr, r: Return): Expr = when (val x = e.real) {
        is If -> if (x.otherwise == null) Return(r.target, e) else If(x.condition, returned(x.then, r), returned(x.otherwise, r), Builtins.nothing)
        is Block -> if (x.body.isEmpty()) Return(r.target, e) else Block(x.body.dropLast(1) + returned(x.body.last(), r), Builtins.nothing)
        else -> Return(r.target, e)
    }.also { it.line = if (it is Return) r.line else e.line }

    private fun ret(e: Return) {
        val target = env.target(e.target)
        val d = target?.desc ?: result
        val depth = target?.tries ?: 0
        val type = e.target.result ?: Builtins.unit
        // Each branch returns on its own, so that a suspend call at its end can be the last thing the function does.
        if (target == null && tries.isEmpty() && d == OBJECT && e.value?.real.let { it is If || it is Block } && isPrimitive(desc(type)) && resumes(e.value!!)) return gen(returned(e.value, e), NONE)
        if (e.value != null) {
            if (d == NONE) gen(e.value, NONE) else if (isUnit(settled(type))) { gen(e.value, NONE); coerce(NONE, d) } else arg(e.value, type, d)
        } else if (d != NONE) coerce(NONE, d)
        // A lambda without a result returns at its closing brace.
        back(if (target == null && e.value != null && e.target.isLambda && isUnit(settled(type))) e.target.end else e.line)
        if (target != null) {
            val direct = d == NONE || tries.size == depth && held.size == target.held && saved() == target.saved
            val slot = if (direct) -1 else alloc(d).also { store(d, it) }
            leave(depth) {
                unwind(target.held, target.saved)
                if (!direct) load(d, slot)
                mv.visitJumpInsn(Opcodes.GOTO, target.end)
            }
        } else if (tries.isEmpty()) ret(d)
        else {
            val saved = if (d == NONE) -1 else alloc(d).also { store(d, it) }
            leave(0) {
                if (d != NONE) load(d, saved)
                ret(d)
            }
        }
    }

    /** Clears the operand stack around code that can catch, because a handler starts with an empty one. */
    private inline fun isolated(to: String, block: () -> Unit) {
        val first = saved()
        val saved = ArrayList(held)
        for (i in held.lastIndex downTo first) {
            val slot = alloc(held[i].desc)
            store(held[i].desc, slot)
            held[i] = Held(held[i].desc, slot)
        }
        block()
        if (first < held.size) {
            var value = -1
            if (to != NONE) { value = alloc(to); store(to, value) }
            for (i in first until held.size) load(held[i].desc, held[i].slot)
            if (to != NONE) load(to, value)
        }
        held.clear()
        held.addAll(saved)
    }

    private fun tryCatch(e: Try, to: String) = isolated(to) {
        val slot = if (to == NONE) -1 else alloc(to)
        val done = Mark()
        val scope = TryScope(e.finally, env)
        val t = inside
        inside = null
        val start = Mark()
        val bodyEnd = Mark()
        tries.add(scope)
        mv.visitLabel(start)
        op(Opcodes.NOP)
        scoped { part(e.body, t, to) }
        if (to != NONE) store(to, slot)
        mv.visitLabel(bodyEnd)
        val bodyGaps = scope.gaps.size
        tries.removeLast()
        fun finish() {
            e.finally?.let { finally { gen(it, NONE) } }
            mv.visitJumpInsn(Opcodes.GOTO, done)
        }
        finish()
        // The handlers of the catch clauses run under the same finally block.
        val covered = ArrayList<Pair<Mark, Mark>>()
        covered.addAll(ranges(start, bodyEnd, scope.gaps.subList(0, bodyGaps)))
        val handlers = ArrayList<Pair<Mark, Mark>>()
        for (c in e.catches) {
            val handler = Mark()
            mv.visitLabel(handler)
            val type = internalName(reference(c.local.type))
            for ((a, b) in covered) mv.visitTryCatchBlock(a, b, handler, type)
            val gaps = scope.gaps.size
            tries.add(scope)
            val outer = env
            env = Env(env, env.self, env.types)
            scoped {
                define(c.local, "L$type;")
                part(c.body, t, to)
                if (to != NONE) store(to, slot)
            }
            env = outer
            tries.removeLast()
            val end = Mark()
            mv.visitLabel(end)
            handlers.addAll(ranges(handler, end, scope.gaps.subList(gaps, scope.gaps.size)))
            finish()
        }
        if (e.finally != null) {
            val handler = Mark()
            mv.visitLabel(handler)
            for ((a, b) in covered + handlers) mv.visitTryCatchBlock(a, b, handler, null)
            val ex = alloc(OBJECT)
            store(OBJECT, ex)
            if (inline) {
                // The inliner of K2 finds the end of a block by the next range with the same handler.
                val stored = Mark()
                mv.visitLabel(stored)
                mv.visitTryCatchBlock(handler, stored, handler, null)
            }
            finally { gen(e.finally, NONE) }
            load(OBJECT, ex)
            op(Opcodes.ATHROW)
        }
        mv.visitLabel(done)
        if (to != NONE) load(to, slot)
    }

    private fun ranges(start: Mark, end: Mark, gaps: List<Pair<Mark, Mark>>): List<Pair<Mark, Mark>> {
        val result = ArrayList<Pair<Mark, Mark>>()
        var at = start
        for ((a, b) in gaps) {
            if (a.offset < at.offset) { if (b.offset > at.offset) at = b; continue }
            if (a.offset > at.offset) result.add(at to a)
            at = b
        }
        if (end.offset > at.offset) result.add(at to end)
        return result
    }

    // ---- lambdas ----

    /** Lets the JVM make the object that implements [method] of the interface [t] by the static method [name] of this class. */
    private fun implement(t: ClassType, method: String, erased: String, captured: String, name: String, impl: String, instance: String) {
        val made = Implemented(method, "($captured)L${t.symbol.jvmName};", raw(erased), Handle(Opcodes.H_INVOKESTATIC, cls.name, name, raw(impl), cls.isInterface), raw(instance), t.symbol.ancestry.keys.any { it.id == "java/io/Serializable" })
        if (made.serializable) cls.serialized.add(made)
        made.write(mv)
    }

    /** What a functional interface asks of its implementation: the interface, the method name and its erased descriptor. */
    private fun shape(t: ClassType): Triple<String, String, FunctionSymbol> {
        val c = t.symbol
        if (c is FunctionClass) return Triple(c.jvmName, "invoke", c.functions("invoke").single())
        val m = single(c) ?: decline("functional interface")
        return Triple(c.jvmName, m.symbol.binaryName(), m.symbol)
    }

    private fun suspendLambda(e: LambdaExpr): String {
        val body = out.closures.of(e)
        val outer = if (body.usesThis) body.cls ?: env.self!!.cls else null
        val name = out.suspendLambda(cls, this, e, body, outer)
        type(Opcodes.NEW, name)
        op(Opcodes.DUP)
        if (outer != null) coerce(self(outer), "L${outer.jvmName};")
        for (l in body.captures) hand(l)
        op(Opcodes.ACONST_NULL)
        special(name, "<init>", "(" + cls.capturedFields(body, outer).joinToString("") { it.second } + CONTINUATION + ")V")
        return "L$name;"
    }

    private fun lambda(e: LambdaExpr): String {
        val suspends = e.frame.suspends
        if (suspends && e.sam == null) return suspendLambda(e)
        val target = e.sam ?: settled(e.type).classType!!
        val (owner, method, symbol) = shape(target)
        val erased = symbol.desc()
        val f = e.frame
        val params = f.inputs
        val result = settled(f.result!!)
        val body = out.closures.of(e)
        if (env.types !== Subst.NONE && body.captures.any { (it.type.classType?.symbol as? SourceClass)?.anonymous == true }) decline("local class in an inline function with reified parameters")
        // A result the interface wants as an object comes back boxed by the runtime, but not Unit.
        val back = if (suspends) OBJECT else if (erased.endsWith(")V")) NONE else if (isUnit(result)) UNIT else desc(result).let { if (isMarked(it) && !isMarked(erased.substringAfter(')'))) boxed(it) else it }
        val erasedParams = paramDescs(erased)
        // The interface passes an object where its own type is a type parameter. A value class arrives in its box.
        val own = params.indices.map { i -> descOf(params[i].type).let { if (isMarked(it) && !isMarked(erasedParams[i])) boxed(it) else it } }
        val heavy = e.sam == null && out.module.options.lambdaClasses
        val packs = (target.symbol as? FunctionClass)?.packs == true
        if (suspends && symbol.unboxedResult() != null) decline("suspend functional interface")
        if (suspends || travels || heavy || packs || e.sam != null && out.module.options.samClasses) {
            val spec = "(${own.joinToString("")}" + (if (suspends) CONTINUATION else "") + ")" + if (suspends) back else if (isUnit(result)) NONE else if (e.sam == null) { if (result.isClass("kotlin/Nothing")) VOID else boxed(back) } else back
            val outer = if (body.usesThis) body.cls ?: env.self!!.cls else null
            val fields = body.captures.map { travel(it) }
            val signature = if (e.sam == null) SignatureWriter().functionClass(if (heavy) LAMBDA else "java/lang/Object", (settled(e.type) as ClassType).let { t -> if (isUnit(f.given)) ClassType(t.symbol, t.args.dropLast(1) + Arg(Variance.INV, Builtins.unit), t.nullable) else t }).takeIf { '<' in it } else null
            val name = out.lambdaClass(cls, this, if (heavy) LAMBDA else "java/lang/Object", owner, method, erased, spec, e, body, outer, signature)
            reify(name)
            if (outer == null && fields.isEmpty()) mv.visitFieldInsn(Opcodes.GETSTATIC, name, "INSTANCE", "L$name;")
            else {
                type(Opcodes.NEW, name)
                op(Opcodes.DUP)
                if (outer != null) coerce(self(outer), "L${outer.jvmName};")
                for (l in body.captures) hand(l)
                special(name, "<init>", "(" + (if (outer == null) "" else "L${outer.jvmName};") + fields.joinToString("") + ")V")
            }
            return "L$owner;"
        }
        val captured = StringBuilder()
        if (body.usesThis) { val k = body.cls ?: env.self!!.cls; coerce(self(k), "L${k.jvmName};"); captured.append("L${k.jvmName};") }
        for (l in body.captures) captured.append(hand(l))
        val impl = "($captured${own.joinToString("")})$back"
        val name = cls.lambdaMethod(this.name, cls.around[this.name + this.desc] ?: (this.name to this.desc), impl, own, e, body, back, env)
        // An override with a narrower result needs the interface's own bridges.
        implement(target, method, erased, captured.toString(), name, impl, instance(erased, params.map { it.type }, back))
        return "L$owner;"
    }

    /** What the method of an interface takes and returns for the types that take the place of its type parameters. */
    private fun instance(erased: String, params: List<Type>, back: String): String {
        val given = paramDescs(erased)
        return "(" + params.indices.joinToString("") { i -> if (isBare(given[i])) given[i] else reference(params[i]) } + ")" +
            erased.substringAfter(')').let { r -> if (r == NONE || isBare(r)) r else if (back == UNIT) UNIT else if (isPrimitive(back)) "L${boxOf(back)};" else back }
    }

    /** Wraps a function value in a functional interface. Null stays null. */
    private fun samWrap(value: Expr, type: Type): String {
        val t = settled(type).classType!!
        val (owner, method, symbol) = shape(t)
        val erased = symbol.desc()
        val arity = paramDescs(erased).size
        val function = "kotlin/jvm/functions/Function$arity"
        if (admitsNull(settled(value.type))) decline("nullable functional interface argument")
        // Two wrappers of one function are equal, which the runtime's own wrappers are not.
        if (t.symbol.origin != Origin.JAVA || travels || out.module.options.samClasses) {
            val wrapper = out.samClass(t.symbol, function, method, arity, erased, cls, this)
            // The inliner of K2 takes no code between the start of an instance and its constructor call.
            val slot = alloc("L$function;")
            gen(value, "L$function;")
            store("L$function;", slot)
            type(Opcodes.NEW, wrapper)
            op(Opcodes.DUP)
            load("L$function;", slot)
            special(wrapper, "<init>", "(L$function;)V")
            return "L$wrapper;"
        }
        (value.real as? FunctionRef)?.let { f -> if (!f.suspends) asked(t, symbol, erased)?.let { return implementedBy(f, t, it, captures(f)) } }
        gen(value, "L$function;")
        val name = cls.samMethod(function, arity, erased)
        val impl = "(L$function;" + erased.substring(1)
        // Libraries read from a serializable lambda which class a property reference is about.
        val instance = if (value.real is PropertyRef) asked(t, symbol, erased) ?: erased else erased
        implement(t, method, erased, "L$function;", name, impl, instance)
        return "L$owner;"
    }

    private fun suspendWrap(e: SuspendWrap): String {
        val function = "kotlin/jvm/functions/Function${settled(e.type).classType!!.args.size}"
        val wrapper = out.suspendConversion(e, cls, this)
        reify(wrapper)
        if (!admitsNull(settled(e.value.type))) {
            type(Opcodes.NEW, wrapper)
            op(Opcodes.DUP)
            hold(OBJECT) { hold(OBJECT) { gen(e.value, OBJECT) } }
            special(wrapper, "<init>", "($OBJECT)V")
            return "L$wrapper;"
        }
        val none = Mark()
        val end = Mark()
        val slot = alloc(OBJECT)
        gen(e.value, OBJECT)
        store(OBJECT, slot)
        load(OBJECT, slot)
        mv.visitJumpInsn(Opcodes.IFNULL, none)
        type(Opcodes.NEW, wrapper)
        op(Opcodes.DUP)
        load(OBJECT, slot)
        special(wrapper, "<init>", "($OBJECT)V")
        mv.visitJumpInsn(Opcodes.GOTO, end)
        mv.visitLabel(none)
        op(Opcodes.ACONST_NULL)
        mv.visitLabel(end)
        type(Opcodes.CHECKCAST, function)
        return "L$function;"
    }

    /** What the local function of a reference captures, if anything. */
    private fun captures(e: FunctionRef): Body? =
        if (e.fn.frame?.isLocalFunction == true) out.closures.of(e.fn).takeIf { it.usesThis || it.captures.isNotEmpty() } else null

    private fun functionRef(e: FunctionRef): String {
        val body = captures(e)
        e.sam?.let { sam -> if (!e.suspends && !travels && !out.module.options.samClasses) shape(sam).third.let { asked(sam, it, it.desc()) }?.let { return implementedBy(e, sam, it, body) } }
        val outer = if (body?.usesThis == true) body.cls ?: env.self!!.cls else null
        val name = out.functionReference(e, cls, this, body, outer)
        val result = if (e.sam != null) "L${e.sam!!.symbol.jvmName};" else "L$name;"
        reify(name)
        if (e.bound == null && body == null) { mv.visitFieldInsn(Opcodes.GETSTATIC, name, "INSTANCE", "L$name;"); return result }
        type(Opcodes.NEW, name)
        op(Opcodes.DUP)
        if (body != null && e.bound != null && e.bound.real !is GetLocal && e.bound.real !is Const) decline("receiver beside captured variables")
        if (outer != null) coerce(self(outer), "L${outer.jvmName};")
        if (body != null) for (l in body.captures) hand(l)
        if (e.bound != null) hold(OBJECT) { hold(OBJECT) { bound(e.bound, e.receiver!!.type) } }
        special(name, "<init>", "(" + (if (body == null) "" else cls.capturedFields(body, outer).joinToString("") { it.second }) + (if (e.bound == null) "" else OBJECT) + ")V")
        return result
    }

    /** What [method] takes and returns in the very interface [t], or null if that has no class of its own. */
    private fun asked(t: ClassType, method: FunctionSymbol, erased: String): String? {
        val owner = single(t.symbol)!!.owner
        val subst = substOf(owner).then(Subst.of(t.symbol.params, t.args.map { if (it.variance == Variance.STAR) Builtins.anyOrNull else it.type }))
        val given = method.params.map { settled(subst(it.type)) }
        val result = settled(subst(method.result))
        if ((given + result).any { p -> (if (p is FlexType) p.lower else p).let { it is InterType || it is CapturedType } }) return null
        return instance(erased, given, reference(result))
    }

    /** A functional interface of Java whose method calls a function. [body] has what a local function captures. */
    private fun implementedBy(e: FunctionRef, sam: ClassType, instance: String, body: Body?): String {
        val (owner, method, symbol) = shape(sam)
        val erased = symbol.desc()
        val erasedParams = paramDescs(erased)
        val types = e.inputs.map { settled(it.type) }
        fun arrives(d: String, erased: String) = if (isMarked(d) && !isMarked(erased)) boxed(d) else d
        val own = types.indices.map { i -> arrives(descOf(types[i]), erasedParams[i]) }
        val result = settled(e.call.type)
        val back = if (erased.endsWith(")V")) NONE else if (isUnit(result)) UNIT else arrives(desc(result), erased.substringAfter(')'))
        val captured = StringBuilder()
        if (body != null) {
            if (e.bound != null && e.bound.real !is GetLocal && e.bound.real !is Const) decline("receiver beside captured variables")
            if (body.usesThis) { val k = body.cls ?: env.self!!.cls; coerce(self(k), "L${k.jvmName};"); captured.append("L${k.jvmName};") }
            for (l in body.captures) captured.append(hand(l))
        }
        val receiver = e.receiver?.let { descOf(settled(it.type)) }
        if (receiver != null) { bound(e.bound!!, e.receiver.type, receiver); captured.append(receiver) }
        val impl = "($captured${own.joinToString("")})$back"
        val name = cls.referenceMethod(this, impl, own, receiver, e, body, back)
        implement(sam, method, erased, captured.toString(), name, impl, instance)
        return "L$owner;"
    }

    /** A value from Java must not be null when the function does not take null. */
    private fun bound(e: Expr, taken: Type, desc: String = OBJECT) = if (taken === e.type) gen(e, desc) else arg(e, taken, desc)

    private fun propertyRef(e: PropertyRef): String {
        val name = out.propertyReference(e, cls, this)
        if (name == null) return cls.delegatedProperty(e.prop, this)
        reify(name)
        if (e.bound == null) { mv.visitFieldInsn(Opcodes.GETSTATIC, name, "INSTANCE", "L$name;"); return "L$name;" }
        type(Opcodes.NEW, name)
        op(Opcodes.DUP)
        hold(OBJECT) { hold(OBJECT) { bound(e.bound, e.taken ?: e.bound.type) } }
        special(name, "<init>", "($OBJECT)V")
        return "L$name;"
    }

    // ---- expansion in place ----

    /** Runs the body of a lambda where an inline function invokes it. */
    private fun expandLambda(lambda: InlineLambda, e: Call): String {
        val f = lambda.lambda.frame
        val descs = f.inputs.map { descOf(it.type) }
        val start = held.size
        for (i in descs.indices) {
            arg(e.args[i]!!, e.paramTypes.getOrNull(i) ?: e.fn.params[i].type, descs[i], e.fn.params[i].type)
            held.add(Held(descs[i]))
        }
        while (held.size > start) held.removeLast()
        return expandInline(lambda, descs)
    }

    private fun lambdaBody(f: Frame, inner: Env): String {
        val t = settled(f.result!!)
        val d = if (isUnit(t)) NONE else descOf(t)
        val end = Mark()
        inner.targets[f] = Target(end, d, held.size, saved(), tries.size)
        val body = f.body!!
        gen(body, NONE)
        if (d != NONE && !body.type.isClass("kotlin/Nothing")) coerce(NONE, d)
        lastLine = -1
        mv.visitLabel(end)
        return d
    }

    /**
     * K2 copies a class once more if a parameter of the inline function around
     * it gets there. The class suspends nowhere in a call of a parameter that
     * may be inlined, so K2 has to know the lambda of every such parameter.
     */
    private fun checkHanded(e: Call, plan: Plan, captured: (Int) -> Boolean) {
        for ((i, a) in e.args.withIndex()) if (plan.inlined[i]) {
            val l = a?.real as? LambdaExpr ?: continue
            // K2 mixes up such a value and its box where it puts the lambda into the code around it.
            if (settled(l.type).classType!!.args.any { isGenericValue(it.type) }) decline("inlined lambda with a type parameter bounded by a value class")
        }
        if (!travels || !e.args.any { a -> (a?.real as? GetLocal)?.local.let { it != null && it.inlineable && env.lambda(it) == null } }) return
        for ((i, p) in e.fn.params.withIndex()) {
            if (plan.inlined[i] || p.noinline || p.type.classType?.symbol?.isSuspendFunction != true || !captured(i)) continue
            if ((e.args[i]?.real as? GetLocal)?.local?.inlineable != true) decline("suspend lambda beside an inline parameter")
        }
    }

    private fun expandSource(e: Call, plan: Plan): String {
        val f = e.fn
        val frame = f.frame!!
        checkHanded(e, plan) { frame.params[it].escapes }
        val saved = env
        var self: Self? = null
        if (e.dispatch != null) {
            val d = if (f.onValue) selfDesc(f.owner!!) else "L${f.owner!!.jvmName};"
            gen(e.dispatch, d)
            val slot = alloc(d)
            store(d, slot)
            self = Self(f.owner!!, slot, d)
        }
        // The body is erased as in its own method. See `given` for the reified arguments.
        val reified = f.typeParams.indices.filter { f.typeParams[it].reified }
        val types = Subst.of(reified.map { f.typeParams[it] }, reified.map { given(settled(e.typeArgs[it]).let { t -> if (t is FlexType && t.lower is ParamType) t.lower else t }) })
        val inner = Env(null, self, types)
        inner.foreign = true
        inner.only = f.typeParams.singleOrNull()?.let { it to told(e.typeArgs[0]) } ?: NO_PARAMETER
        inner.vague = env.vague || reified.any { hidesElements(e.typeArgs[it]) }
        if (reified.isNotEmpty()) inner.arguments = f.typeParams.indices.associate { f.typeParams[it].name to given(settled(e.typeArgs[it])) }
        val renamed = (mv as? Code)?.renamed
        val outside = renamed?.toMap().orEmpty()
        fun place(l: Local, a: Expr, t: Type, declared: Type = t) {
            val d = descOf(l.type)
            arg(a, t, d, declared)
            val slot = alloc(d)
            store(d, slot)
            inner.slots[l] = Slot(slot, d, false)
        }
        frame.receiver?.let { place(it, e.receiver!!, e.receiverType ?: f.receiver!!) }
        for (i in e.order?.toList() ?: f.params.indices.toList()) {
            val a = e.args[i]?.real
            val l = frame.params[i]
            if (a == null) {
                if (f.params[i].vararg != null && !f.params[i].default) {
                    val d = descOf(l.type)
                    int(0)
                    env = inner
                    newArrayOf(l.type, d)
                    env = saved
                    val slot = alloc(d)
                    store(d, slot)
                    inner.slots[l] = Slot(slot, d, false)
                }
                continue
            }
            if (plan.inlined[i]) {
                if (a is LambdaExpr) { inner.lambdas[l] = InlineLambda(a, saved); continue }
                env.lambda((a as GetLocal).local)?.let { inner.lambdas[l] = it; return@let } ?: place(l, a, e.paramTypes[i], f.params[i].type)
                continue
            }
            place(l, a, e.paramTypes[i], f.params[i].type)
        }
        env = inner
        for ((i, l) in frame.params.withIndex()) if (l !in inner.slots && l !in inner.lambdas) {
            if (!f.params[i].default) {
                // The code of a composable function gives it its default.
                if (e.args.size != f.params.size || f.params.none { it.name == "\$composer" }) decline("missing argument")
                val d = desc(l.type)
                default(d)
                val slot = alloc(d)
                store(d, slot)
                inner.slots[l] = Slot(slot, d, false)
                continue
            }
            if (plan.inlined[i]) { inner.lambdas[l] = InlineLambda(frame.defaults.getValue(l).real as LambdaExpr, inner); continue }
            val d = desc(l.type)
            arg(frame.defaults.getValue(l), l.type, d)
            val slot = alloc(d)
            store(d, slot)
            inner.slots[l] = Slot(slot, d, false)
        }
        // A parameter that a closure shares and changes cannot occur, because parameters are values.
        val d = lambdaBody(frame, inner)
        env = saved
        renamed?.run { clear(); putAll(outside) }
        return d
    }

    private fun expandLibrary(e: Call, plan: Plan): String? {
        val f = e.fn
        val code = plan.code!!
        checkHanded(e, plan) { code.nameless.isNotEmpty() }
        val arguments = ArrayList<Expr?>()
        val types = ArrayList<Type?>()
        if (e.dispatch != null) { arguments.add(e.dispatch); types.add(null) }
        val before = if (e.receiver != null) f.contexts else 0
        val shift = arguments.size + if (e.receiver != null) 1 else 0
        fun place(i: Int) = if (i < before) i + shift - 1 else i + shift
        for (i in f.params.indices) {
            if (i == before && e.receiver != null) { arguments.add(e.receiver); types.add(e.receiverType ?: f.receiver) }
            arguments.add(e.args[i])
            types.add(e.paramTypes.getOrNull(i) ?: f.params[i].type)
        }
        if (e.receiver != null && before == f.params.size) { arguments.add(e.receiver); types.add(e.receiverType ?: f.receiver) }
        // K2 takes the boxes in the array for what they wrap.
        for (t in types) if (t != null && (settled(t) as? ClassType)?.let { it.symbol.id == "kotlin/Array" && isGenericValue(it.args[0].type) } == true) decline("array of a type parameter bounded by a value class")
        val inlined = BooleanArray(arguments.size) { it >= shift && plan.inlined[it - shift] }
        val defaults = f.params.indices.any { e.args[it] == null && f.params[it].default }
        if (f.isSuspend) {
            if (continuation < 0) decline("suspend call outside a coroutine")
            // The code calls a function object of its caller as any other, which would hide that this can suspend.
            for (i in f.params.indices) if (f.params[i].type.classType?.symbol?.isSuspendFunction == true && !(inlined[i + shift] && e.args[i]!!.real.let { it is LambdaExpr || it is GetLocal && env.lambda(it.local) != null })) decline("suspend function object in an inline suspend function")
            if (f.unboxedResult() != null) decline("inline suspend function with a value class result")
            isolated(OBJECT) { expand(code, if (defaults) defaultDesc(f, f.desc()) else f.desc(), arguments, types, inlined, if (defaults) e else null, f.typeParams, e.typeArgs, e.order?.map(::place), f.params, suspends = true) }
            return OBJECT
        }
        return expand(code, if (defaults) defaultDesc(f, f.desc()) else f.desc(), arguments, types, inlined, if (defaults) e else null, f.typeParams, e.typeArgs, e.order?.map(::place), f.params, unchecked = plan.unchecked)
    }

    /** Copies the bytecode of a library function here, with [inlined] arguments expanded where it invokes them. */
    private fun expand(
        code: InlineCode, shape: String, arguments: List<Expr?>, types: List<Type?>, inlined: BooleanArray?, defaults: Call?, params: List<TypeParam>, typeArgs: List<Type>,
        order: List<Int>? = null, symbols: List<Param> = emptyList(), suspends: Boolean = false, unchecked: Set<String> = emptySet(),
    ): String {
        val here = lastLine
        val node = code.node
        val static = node.access and Opcodes.ACC_STATIC != 0
        if (raw(shape) != node.desc) decline("shape of an inline function")
        val descs = (if (static) emptyList() else listOf("L${code.owner};")) + paramDescs(shape)
        val base = next
        next += node.maxLocals
        val offsets = IntArray(descs.size)
        var at = 0
        for (i in descs.indices) { offsets[i] = at; at += sizeOf(descs[i]) }
        val lambdas = HashMap<Int, InlineLambda>()
        val handed = HashSet<Int>()
        val constants = HashMap<Int, Int>()

        /** Whether the code can do without the parameter [i], because it only tests bits of the constant [value]. */
        fun known(i: Int, value: Any?): Boolean {
            if (value !is Int || raw(descs[i]) != "I" || code.tests.values.none { it.slot == offsets[i] }) return false
            constants[offsets[i]] = value
            return offsets[i] in code.tested
        }
        val shift = arguments.size - symbols.size
        for (i in order ?: arguments.indices.toList()) {
            val a = arguments[i]?.real
            if (a == null) continue
            if (inlined?.get(i) == true) {
                val lambda = if (a is LambdaExpr) InlineLambda(a, env) else env.lambda((a as GetLocal).local)
                if (lambda != null) { lambdas[offsets[i]] = lambda; continue }
            }
            if (a is GetLocal && a.local.inlineable) handed.add(offsets[i])
            if (a is Const && known(i, a.value)) continue
            val t = types[i]
            if (t == null) gen(a, descs[i]) else arg(a, t, descs[i], symbols.getOrNull(i - shift)?.type ?: t)
            store(descs[i], base + offsets[i])
        }
        if (order != null) for (i in arguments.indices) if (i !in order) {
            val a = arguments[i] ?: continue
            val t = types[i]
            if (t == null) gen(a, descs[i]) else arg(a, t, descs[i], symbols.getOrNull(i - shift)?.type ?: t)
            store(descs[i], base + offsets[i])
        }
        for (i in arguments.indices) if (arguments[i] == null) {
            omitted(symbols[i - shift], null, types[i], descs[i])
            store(descs[i], base + offsets[i])
        }
        if (defaults != null) {
            for (word in 0 until (symbols.size + 31) / 32) {
                var mask = 0
                for (i in word * 32 until minOf(symbols.size, word * 32 + 32)) if (defaults.args[i] == null && symbols[i].default) mask = mask or (1 shl (i - word * 32))
                val place = arguments.size + (if (suspends) 1 else 0) + word
                if (known(place, mask)) continue
                int(mask)
                store("I", base + offsets[place])
            }
            op(Opcodes.ACONST_NULL)
            store(OBJECT, base + offsets.last())
        }
        back(here)
        val result = shape.substringAfter(')')
        val reified = HashMap<String, Type>()
        for ((i, p) in params.withIndex()) if (p.reified) reified[p.name] = given(typeArgs[i])
        val copies = if (code.nameless.isEmpty()) emptyMap() else {
            val given = params.indices.associate { params[it].name to given(typeArgs[it]) }
            out.copies(code.nameless, unchecked, node.name.removeSuffix(FOR_INLINE).let { if (!suspends) it.removeSuffix("\$default") else it }, cls, this, given, reified)
        }
        val copy = Copy(code, base, lambdas, constants, handed, reified, copies, result, if (suspends) offsets[arguments.size] else -1)
        if (code.catches) isolated(result) { copy.write() } else copy.write()
        lastLine = -1
        return result
    }

    /**
     * Puts the [code] of an inline function of a library in place. The
     * parameters in [handed] are parameters of the inline function around this
     * one. It has checked them, and K2 allows them no other use than a call.
     */
    private inner class Copy(
        private val code: InlineCode, private val base: Int, private val lambdas: Map<Int, InlineLambda>, private val constants: Map<Int, Int>, private val handed: Set<Int>,
        private val reified: Map<String, Type>, copies: Map<String, String>, private val result: String,
        /** The parameter of a suspend function for its continuation, or -1. Its code runs in the coroutine at hand. */
        private val own: Int,
    ) {
        private val renames = Copied.Names(copies)
        private val reifies = copies.values.any(out::reifies)
        private val node = code.node
        private val count = node.instructions.size()
        private val last = (count - 1 downTo 0).first { node.instructions[it].opcode >= 0 && code.frames[it] != null }
        private val end = Mark()

        /** What a lambda has to do to leave each `try` of the function. */
        private val scopes = node.tryCatchBlocks.map { t -> TryScope(null, env, if (t.type != null) null else ({ finallyOf(t) })) }

        /** Runs the `finally` block of [t] once more. */
        private fun finallyOf(t: TryCatchBlockNode) {
            val inside = code.finally(t)
            val labels = HashMap<LabelNode, Mark>()
            part(inside.first, inside.last + 1, labels)
            fun label(n: LabelNode) = labels[n] ?: decline("try in a finally block of an inline function")
            for (b in node.tryCatchBlocks) if (node.instructions.indexOf(b.start) in inside) mv.visitTryCatchBlock(label(b.start), label(b.end), label(b.handler), b.type)
        }

        fun write() {
            val labels = HashMap<LabelNode, Mark>()
            part(0, count, labels)
            mv.visitLabel(end)
            // The JVM takes the first block that fits, and those of the expanded lambdas are inside.
            for ((t, scope) in node.tryCatchBlocks.zip(scopes)) for ((a, b) in ranges(labels.getValue(t.start), labels.getValue(t.end), scope.gaps)) mv.visitTryCatchBlock(a, b, labels.getValue(t.handler), t.type)
        }

        /** Runs [expand] inside the `try` blocks around the instruction [at], from the outermost to the innermost. */
        private inline fun within(at: Int, expand: () -> Unit) {
            val around = node.tryCatchBlocks.indices.reversed().map { it to node.tryCatchBlocks[it] }
                .filter { (k, t) -> at >= node.instructions.indexOf(t.start) && at < node.instructions.indexOf(t.end) && scopes[k] !in tries }.map { scopes[it.first] }
            tries.addAll(around)
            expand()
            for (scope in around) tries.removeLast()
        }

        private fun part(from: Int, until: Int, labels: HashMap<LabelNode, Mark>) {
            fun label(n: LabelNode) = labels.getOrPut(n) { Mark() }
            val outer = held.size
            var pending: Type? = null
            var kind = -1
            var skip = 0
            for (i in from until until) {
                    val insn = node.instructions[i]
                    if (insn is LabelNode) { mv.visitLabel(label(insn)); continue }
                    val frame = code.frames[i]
                    if (insn.opcode < 0 || frame == null) continue
                    if (skip > 0) { skip--; continue }
                    if (constants.isNotEmpty()) {
                        val test = code.tests[i]
                        val value = test?.let { constants[it.slot] }
                        if (value != null) { skip = 3 + if (value and test.bits != 0 == test.jumpsIfSet) test.over else 0; continue }
                    }
                    if (inline && isFinallyMarker(insn.next)) {
                        finallyMarker((insn.next as MethodInsnNode).name, finallyDepth + (insn.constant as? Int ?: decline("finally marker")))
                        skip = 1
                        continue
                    }
                    fun top(down: Int) = frame.getStack(frame.stackSize - 1 - down)
                    fun gone(v: Any?) = v is ParamValue && v.slot in lambdas
                    if (kind == 6 && pending != null && insn.opcode == Opcodes.ACONST_NULL) {
                        reifiedOperation(6, pending, insn.opcode)
                        pending = null
                        continue
                    }
                    val target = pending
                    if (kind == 5 && target != null) {
                        val after = insn.next
                        val call = after?.next
                        if (insn.opcode == Opcodes.ICONST_0 && after?.opcode == Opcodes.ANEWARRAY) { reifiedOperation(5, target, Opcodes.ANEWARRAY); skip = 1 }
                        else if (insn.opcode == Opcodes.ACONST_NULL && after?.opcode == Opcodes.ALOAD && call is MethodInsnNode && call.name == "valueOf") {
                            reifiedOperation(5, target, Opcodes.INVOKESTATIC, base + (after as VarInsnNode).`var`)
                            skip = 2
                        } else decline("reified operation 5")
                        pending = null
                        continue
                    }
                    if (pending != null && insn !is TypeInsnNode && insn !is LdcInsnNode) decline("reified operation $kind")
                    when (insn) {
                        is VarInsnNode -> {
                            if (insn.opcode == Opcodes.ALOAD && gone(frame.getLocal(insn.`var`))) continue
                            if (insn.opcode == Opcodes.ALOAD && insn.`var` in handed && (insn.next?.next as? MethodInsnNode)?.let(::isParameterCheck) == true) { skip = 2; continue }
                            if (insn.opcode == Opcodes.ASTORE && gone(top(0))) continue
                            if (insn.`var` == own) { if (insn.opcode != Opcodes.ALOAD) decline("continuation of an inline function"); load(OBJECT, continuation); continue }
                            mv.visitVarInsn(insn.opcode, base + insn.`var`)
                        }
                        is IincInsnNode -> mv.visitIincInsn(base + insn.`var`, insn.incr)
                        is InsnNode -> when (insn.opcode) {
                            in Opcodes.IRETURN..Opcodes.RETURN -> {
                                for (k in 0 until frame.stackSize - (if (result == NONE) 0 else 1)) if (!gone(frame.getStack(k))) decline("inline body returns with a loaded stack")
                                if (until != count) decline("return from a finally block of an inline function")
                                if (i != last) mv.visitJumpInsn(Opcodes.GOTO, end)
                            }
                            Opcodes.POP -> if (!gone(top(0))) op(Opcodes.POP)
                            else -> op(insn.opcode)
                        }
                        is MethodInsnNode -> {
                            if (isInlineMarker(insn)) {
                                if (own >= 0) when (insn.name) {
                                    "mark" -> when (node.instructions[i - 1].constant) {
                                        0, 1, 11, 12 -> { mv.visitMethodInsn(insn.opcode, insn.owner, insn.name, insn.desc, insn.itf); continue }
                                        // Kotlin before 1.4 says so that the call before gives `Unit`, whatever it hands over when it resumes.
                                        2 -> { op(Opcodes.POP); mark(1); op(Opcodes.POP); coerce(NONE, OBJECT); skip = 2; continue }
                                        3 -> { op(Opcodes.POP); load(OBJECT, continuation); skip = 1; continue }
                                        else -> decline("mark ${node.instructions[i - 1].constant} in the inline suspend function ${node.name}")
                                    }
                                    // What waits on the stack would have to survive the suspension.
                                    "beforeInlineCall" -> for (k in 0 until frame.stackSize) if (!gone(frame.getStack(k))) decline("loaded stack in an inline suspend function")
                                }
                                val args = AsmType.getArgumentTypes(insn.desc)
                                for (k in args.indices) op(Opcodes.POP)
                                continue
                            }
                            if (insn.owner == "kotlin/jvm/internal/Intrinsics") {
                                if (insn.name == "reifiedOperationMarker") {
                                    val name = node.instructions[i - 1].constant as? String ?: decline("reified marker")
                                    kind = node.instructions[i - 2].constant as? Int ?: decline("reified marker")
                                    pending = out.module.library.marked(name, kind, reified) ?: decline("reified marker")
                                    op(Opcodes.POP2)
                                    val call = if (kind == 6 && out.serialization != null) serializerCall(insn) else null
                                    if (call != null && isErased(pending)) decline("serializer of an erased type")
                                    val push = if (call != null) out.serialization!!.direct(pending) else null
                                    if (call != null && push != null) {
                                        // A module that is asked is below, and has nothing to add for these.
                                        if (call.size == 2 && (call[1] as MethodInsnNode).desc.startsWith("(Lkotlinx/")) op(Opcodes.POP)
                                        push(this@MethodGen)
                                        pending = null
                                        skip = call.size
                                    }
                                    continue
                                }
                                if (insn.name == "needClassReification") { if (reifies) needsReification(); continue }
                                if (isParameterCheck(insn) && gone(top(1))) { op(Opcodes.POP); continue }
                            }
                            if (insn.name == "invoke" && insn.owner.startsWith("kotlin/jvm/functions/Function")) {
                                if (insn.desc == PACKED) decline("large function type")
                                val arity = AsmType.getArgumentCount(insn.desc)
                                val callee = top(arity)
                                if (gone(callee)) {
                                    for (k in 0 until frame.stackSize - arity - 1) if (!gone(frame.getStack(k))) held.add(Held(stackDesc(frame.getStack(k).type)))
                                    val lambda = lambdas.getValue((callee as ParamValue).slot)
                                    if (until != count && node.tryCatchBlocks.any { i in node.instructions.indexOf(it.start) until node.instructions.indexOf(it.end) && node.instructions.indexOf(it.start) >= from }) decline("call of a parameter within a try in a finally block")
                                    within(i) { if (lambda.lambda.frame.suspends) { op(Opcodes.POP); invokeExpanded(lambda, arity - 1) } else invokeExpanded(lambda, arity) }
                                    while (held.size > outer) held.removeLast()
                                    continue
                                }
                            }
                            mv.visitMethodInsn(insn.opcode, renames.mapType(insn.owner), insn.name, renames.mapMethodDesc(insn.desc), insn.itf)
                        }
                        is TypeInsnNode -> {
                            if (insn.opcode == Opcodes.CHECKCAST && gone(top(0))) continue
                            val t = pending
                            if (t != null && insn.opcode != Opcodes.NEW) {
                                pending = null
                                reifiedOperation(kind, t, insn.opcode)
                            } else mv.visitTypeInsn(insn.opcode, renames.mapType(insn.desc))
                        }
                        is LdcInsnNode -> {
                            val t = pending
                            if (t != null) {
                                if (kind != 4 || insn.cst !is AsmType) decline("reified operation $kind")
                                pending = null
                                if (t is ParamType && t.param.reified) { marker(kind, t); mv.visitLdcInsn(AsmType.getType(reference(t))) }
                                else reifiedOperation(kind, t, insn.opcode)
                            } else mv.visitLdcInsn(renames.mapValue(insn.cst))
                        }
                        is JumpInsnNode -> mv.visitJumpInsn(insn.opcode, label(insn.label))
                        is FieldInsnNode -> if (insn.name == ASSERTIONS_DISABLED && insn.opcode == Opcodes.GETSTATIC) cls.assertionsDisabled(mv) else mv.visitFieldInsn(insn.opcode, renames.mapType(insn.owner), insn.name, renames.mapDesc(insn.desc))
                        is IntInsnNode -> mv.visitIntInsn(insn.opcode, insn.operand)
                        is InvokeDynamicInsnNode -> mv.visitInvokeDynamicInsn(insn.name, renames.mapMethodDesc(insn.desc), insn.bsm, *Array(insn.bsmArgs.size) { renames.mapValue(insn.bsmArgs[it]) })
                        is TableSwitchInsnNode -> mv.visitTableSwitchInsn(insn.min, insn.max, label(insn.dflt), *insn.labels.map { label(it) }.toTypedArray())
                        is LookupSwitchInsnNode -> mv.visitLookupSwitchInsn(label(insn.dflt), insn.keys.toIntArray(), insn.labels.map { label(it) }.toTypedArray())
                        is MultiANewArrayInsnNode -> mv.visitMultiANewArrayInsn(renames.mapDesc(insn.desc), insn.dims)
                        else -> decline("instruction in an inline function")
                    }
                }
            if (pending != null) decline("reified marker")
        }
    }

    private fun stackDesc(t: AsmType): String = if (t.sort == AsmType.OBJECT || t.sort == AsmType.ARRAY) OBJECT else t.descriptor

    /** The operation of the marker [kind] on [t]. Of those on an enum class, `valueOf` finds the name of the entry in the variable [slot] or, without one, on the stack. */
    fun reifiedOperation(kind: Int, t: Type, opcode: Int, slot: Int = -1) {
        if (kind == 5) return enumOperation(t, opcode, slot)
        if (t is ParamType && t.param.reified) {
            if (kind == 6) return TypeOf(this).write(t)
            marker(kind, t)
            val name = internalName(reference(t))
            return if (opcode == Opcodes.LDC) mv.visitLdcInsn(AsmType.getObjectType(name)) else type(opcode, name)
        }
        when (kind) {
            0 -> { markElement(t); newArray(reference(t)) }
            1 -> {
                if (!admitsNull(t)) {
                    op(Opcodes.DUP)
                    mv.visitLdcInsn("null cannot be cast to non-null type ${kotlinText(t)}")
                    intrinsics("checkNotNull", "(${OBJECT}Ljava/lang/String;)V")
                }
                castObject(t)
            }
            2 -> safely(t)
            3 -> if (admitsNull(t)) {
                val some = Mark()
                val end = Mark()
                op(Opcodes.DUP)
                mv.visitJumpInsn(Opcodes.IFNONNULL, some)
                op(Opcodes.POP)
                int(1)
                mv.visitJumpInsn(Opcodes.GOTO, end)
                mv.visitLabel(some)
                instanceOf(t.with(false))
                mv.visitLabel(end)
            } else instanceOf(t)
            4 -> mv.visitLdcInsn(AsmType.getType(if (isUnit(t)) UNIT else reference(t)))
            6 -> {
                if (env.vague || hidesElements(t)) decline("typeOf of an array of a type parameter")
                TypeOf(this).write(t)
            }
            else -> decline("reified operation $kind")
        }
    }

    private fun enumOperation(t: Type, opcode: Int, slot: Int) {
        if (t is ParamType) {
            if (!t.param.reified) decline("enum operation on a type parameter")
            marker(5, t)
            val name = internalName(reference(t))
            if (opcode == Opcodes.ANEWARRAY) { int(0); return type(opcode, name) }
            if (name != "java/lang/Enum") decline("enum operation on a type parameter with another bound")
            op(Opcodes.ACONST_NULL)
            load(STRING, slot)
            return static(name, "valueOf", "(Ljava/lang/Class;$STRING)L$name;")
        }
        val c = (t as? ClassType)?.symbol?.takeIf { it.kind == ClassKind.ENUM }?.jvmName ?: decline("enum operation on another type")
        if (opcode == Opcodes.ANEWARRAY) return static(c, "values", "()[L$c;")
        if (slot >= 0) load(STRING, slot)
        static(c, "valueOf", "($STRING)L$c;")
    }

    /** The boxed arguments of `FunctionN.invoke` are on the stack. The caller expects a boxed result. */
    private fun invokeExpanded(lambda: InlineLambda, arity: Int) {
        val from = expandInline(lambda, List(arity) { OBJECT })
        coerce(from, OBJECT)
    }

    /** Runs the body of a lambda on arguments that are on the stack. */
    private fun expandInline(lambda: InlineLambda, given: List<String>): String {
        val f = lambda.lambda.frame
        val saved = env
        val inner = Env(lambda.env, lambda.env.self, lambda.env.types)
        val params = f.inputs
        if (params.size != given.size) decline("lambda arity")
        env = inner
        val count = variables.size
        for (i in params.indices.reversed()) {
            val d = descOf(params[i].type)
            coerce(given[i], d)
            define(params[i], d)
        }
        val d = lambdaBody(f, inner)
        close(count)
        env = saved
        return d
    }

    /** An `assert` that does not ask the library whether to check. */
    private fun assertion(e: Call): String {
        val mode = out.module.options.assertions
        if (mode == Assertions.ALWAYS_DISABLE) return NONE
        val done = Mark()
        if (mode == Assertions.JVM) {
            cls.assertionsDisabled(mv)
            mv.visitJumpInsn(Opcodes.IFNE, done)
        }
        val text = e.args.getOrNull(1)?.real
        val literal = if (text is LambdaExpr) InlineLambda(text, env) else (text as? GetLocal)?.let { env.lambda(it.local) }
        val function = "Lkotlin/jvm/functions/Function0;"
        val held = if (text == null || literal != null) -1 else alloc(function).also { gen(text, function); store(function, it) }
        branch(e.args[0]!!, done, true)
        if (text == null) mv.visitLdcInsn("Assertion failed")
        else if (literal != null) invokeExpanded(literal, 0)
        else { load(function, held); iface("kotlin/jvm/functions/Function0", "invoke", "()$OBJECT") }
        val message = alloc(OBJECT)
        store(OBJECT, message)
        type(Opcodes.NEW, "java/lang/AssertionError")
        op(Opcodes.DUP)
        load(OBJECT, message)
        special("java/lang/AssertionError", "<init>", "($OBJECT)V")
        op(Opcodes.ATHROW)
        mv.visitLabel(done)
        return NONE
    }

    // ---- intrinsics ----

    private fun intrinsic(e: Call): String? {
        val f = e.fn
        val owner = f.owner
        if (owner == null) {
            if (f.jvmOwner == "kotlin/jvm/JvmClassMappingKt" && f.name == "isArrayOf") {
                gen(e.receiver!!, OBJECT)
                instanceOf(ClassType(out.module.library.classOrNull("kotlin/Array")!!, listOf(Arg(Variance.INV, e.typeArgs[0])), false))
                return "Z"
            }
            if (f.isEnumEntries) {
                val c = (given(e.typeArgs[0]) as? ClassType)?.symbol?.takeIf { it.kind == ClassKind.ENUM } ?: decline("intrinsic enumEntries")
                val all = c.staticProperties("entries").singleOrNull() ?: decline("intrinsic enumEntries")
                return if (all.isEntryList) entryList(c, called = true) else getProp(GetProp(all, null, null, e.type))
            }
            val name = f.intrinsic ?: return null
            return topLevel(e, name)
        }
        if (owner.origin != Origin.BUILTIN) return null
        primitives[owner.id]?.let { return primitive(e, it) }
        if (owner.id == "kotlin/Array" || owner.id in primitiveArrays) return array(e)
        if (owner.id == "kotlin/String" && f.name == "plus") {
            return concat(e)
        }
        return null
    }

    /** Pushes the list of the constants of an enum class that has none itself. */
    private fun entryList(c: ClassSymbol, called: Boolean): String {
        val (holder, field) = out.entryList(c, cls, called)
        mv.visitFieldInsn(Opcodes.GETSTATIC, holder, field, ENTRY_LIST)
        return ENTRY_LIST
    }

    private fun topLevel(e: Call, name: String): String {
        when (name) {
            "arrayOf", "intArrayOf", "longArrayOf", "shortArrayOf", "byteArrayOf", "charArrayOf", "booleanArrayOf", "floatArrayOf", "doubleArrayOf" -> {
                val d = desc(e.type)
                val a = e.args[0]
                if (a == null) { int(0); newArrayOf(e.type, d) } else {
                    a.type = e.type
                    gen(a, d)
                }
                return d
            }
            "emptyArray" -> { int(0); val d = desc(e.type); newArrayOf(e.type, d); return d }
            "arrayOfNulls" -> { gen(e.args[0]!!, "I"); val d = desc(e.type); newArrayOf(e.type, d); return d }
            "toString" -> {
                val d = desc(e.receiver!!.type)
                val p = when (d) { "S", "B" -> "I"; "I", "J", "C", "Z", "F", "D" -> d; else -> OBJECT }
                gen(e.receiver, if (isPrimitive(p)) d else OBJECT)
                static("java/lang/String", "valueOf", "($p)Ljava/lang/String;")
                return "Ljava/lang/String;"
            }
            "plus" -> return concat(e)
            "enumValues" -> {
                val t = given(e.typeArgs[0])
                reifiedOperation(5, t, Opcodes.ANEWARRAY)
                return "[" + reference(t)
            }
            "enumValueOf" -> {
                val t = given(e.typeArgs[0])
                gen(e.args[0]!!, STRING)
                val name = if (t is ParamType) alloc(STRING).also { store(STRING, it) } else -1
                reifiedOperation(5, t, Opcodes.INVOKESTATIC, name)
                return reference(t)
            }
            else -> decline("intrinsic $name")
        }
    }

    private fun array(e: Call): String? {
        val d = desc(e.dispatch!!.type)
        val element = d.substring(1)
        when (e.fn.name) {
            "get" -> {
                gen(e.dispatch, d)
                hold(d) { gen(e.args[0]!!, "I") }
                arrayLoad(element)
                return element
            }
            "set" -> {
                gen(e.dispatch, d)
                hold(d) {
                    gen(e.args[0]!!, "I")
                    hold("I") { arg(e.args[1]!!, e.paramTypes.getOrNull(1) ?: e.fn.params[1].type, element, e.fn.params[1].type) }
                }
                arrayStore(element)
                return NONE
            }
            "iterator" -> {
                gen(e.dispatch, d)
                if (isPrimitive(element)) {
                    val r = "Lkotlin/collections/${kotlinName(element)}Iterator;"
                    static("kotlin/jvm/internal/ArrayIteratorsKt", "iterator", "($d)$r")
                    return r
                }
                static("kotlin/jvm/internal/ArrayIteratorKt", "iterator", "([$OBJECT)Ljava/util/Iterator;")
                return "Ljava/util/Iterator;"
            }
        }
        return null
    }

    private fun primitive(e: Call, p: String): String {
        val f = e.fn
        val self = e.dispatch!!
        val name = f.name
        val r = returnDesc(f.result)
        val calc = if (p in "SBC") "I" else p
        if (f.params.isEmpty()) {
            when (name) {
                "toString" -> {
                    gen(self, p)
                    static("java/lang/String", "valueOf", "(${if (p in "SB") "I" else p})Ljava/lang/String;")
                    return "Ljava/lang/String;"
                }
                "hashCode" -> { gen(self, p); static(boxOf(p), "hashCode", "($p)I"); return "I" }
            }
            gen(self, p)
            when (name) {
                "unaryPlus" -> { convert(p, r); return r }
                "unaryMinus" -> { convert(p, r); op(when (r) { "J" -> Opcodes.LNEG; "F" -> Opcodes.FNEG; "D" -> Opcodes.DNEG; else -> Opcodes.INEG }); return r }
                "inc", "dec" -> {
                    when (calc) { "J" -> op(Opcodes.LCONST_1); "F" -> op(Opcodes.FCONST_1); "D" -> op(Opcodes.DCONST_1); else -> op(Opcodes.ICONST_1) }
                    op(arithmetic(if (name == "inc") "plus" else "minus", calc))
                    if (calc == "I") convert("I", p)
                    return p
                }
                "inv" -> { if (p == "J") { mv.visitLdcInsn(-1L); op(Opcodes.LXOR) } else { int(-1); op(Opcodes.IXOR) }; return r }
                "not" -> { int(1); op(Opcodes.IXOR); return "Z" }
            }
            if (name.startsWith("to")) { convert(p, r); return r }
            decline("primitive member $name")
        }
        val a = e.args[0]!!
        val q = descOf(f.params[0].type)
        when (name) {
            "plus", "minus", "times", "div", "rem" -> {
                if (p == "C") { gen(self, "C"); hold("I") { gen(a, q) }; op(arithmetic(name, "I")); convert("I", r); return r }
                numeric(self, p, r)
                hold(r) { numeric(a, q, r) }
                op(arithmetic(name, r))
                return r
            }
            "and", "or", "xor" -> {
                gen(self, p)
                hold(p) { gen(a, q) }
                op(when (name) { "and" -> Opcodes.IAND; "or" -> Opcodes.IOR; else -> Opcodes.IXOR } + if (p == "J") 1 else 0)
                return r
            }
            "shl", "shr", "ushr" -> {
                gen(self, p)
                hold(p) { gen(a, "I") }
                op(when (name) { "shl" -> Opcodes.ISHL; "shr" -> Opcodes.ISHR; else -> Opcodes.IUSHR } + if (p == "J") 1 else 0)
                return r
            }
            "compareTo" -> {
                val w = wider(p, q)
                numeric(self, p, w)
                hold(w) { numeric(a, q, w) }
                when (w) { "F" -> static("java/lang/Float", "compare", "(FF)I"); "D" -> static("java/lang/Double", "compare", "(DD)I"); else -> intrinsics("compare", "($w$w)I") }
                return "I"
            }
            "equals" -> {
                gen(self, "L${boxOf(p)};")
                hold(OBJECT) { gen(a, OBJECT) }
                virtual("java/lang/Object", "equals", "($OBJECT)Z")
                return "Z"
            }
            "rangeTo", "rangeUntil" -> {
                val c = f.result.symbol!!.jvmName
                val w = when (c.substringAfterLast('/')) { "IntRange" -> "I"; "LongRange" -> "J"; "CharRange" -> "C"; else -> decline("range type") }
                if (name == "rangeUntil") {
                    gen(self, p)
                    hold(p) { gen(a, q) }
                    static("kotlin/ranges/RangesKt", "until", "($p$q)L$c;")
                    return "L$c;"
                }
                type(Opcodes.NEW, c)
                op(Opcodes.DUP)
                hold(OBJECT) { hold(OBJECT) { numeric(self, p, w); hold(w) { numeric(a, q, w) } } }
                special(c, "<init>", "($w$w)V")
                return "L$c;"
            }
        }
        decline("primitive member $name")
    }

    private fun arithmetic(name: String, d: String): Int = when (name) {
        "plus" -> Opcodes.IADD
        "minus" -> Opcodes.ISUB
        "times" -> Opcodes.IMUL
        "div" -> Opcodes.IDIV
        else -> Opcodes.IREM
    } + when (d) { "J" -> 1; "F" -> 2; "D" -> 3; else -> 0 }
}

/** Whether nothing at run time tells what a part of the type is. */
private fun isErased(t: Type): Boolean = t is ParamType && !t.param.reified || t is ClassType && t.args.any { it.variance == Variance.STAR || isErased(it.type) }

/** The instructions behind a marker that ask for the serializer of the type it marks. K2 leaves a hint among them for the plugin. */
private fun serializerCall(marker: AbstractInsnNode): List<AbstractInsnNode>? {
    fun after(n: AbstractInsnNode) = generateSequence(n.next) { it.next }.firstOrNull { it.opcode >= 0 }
    val all = ArrayList<AbstractInsnNode>()
    var at = after(marker)
    while (at != null && all.size < 6) {
        all.add(at)
        if (at is MethodInsnNode && at.name == "serializer") return all.takeIf { at.owner == SERIALIZATION + "SerializersKt" && at.desc.endsWith("Lkotlin/reflect/KType;)L$KSERIALIZER;") }
        val known = at.opcode == Opcodes.ACONST_NULL || at.opcode == Opcodes.ALOAD || at.opcode == Opcodes.SWAP || at.constant is String || at is MethodInsnNode && at.name == "voidMagicApiCall"
        if (!known) return null
        at = after(at)
    }
    return null
}
