package org.jetbrains.kotlin.direct

import java.util.concurrent.ConcurrentHashMap
import org.jetbrains.org.objectweb.asm.ClassReader
import org.jetbrains.org.objectweb.asm.ClassVisitor
import org.jetbrains.org.objectweb.asm.MethodVisitor
import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.Type as AsmType
import org.jetbrains.org.objectweb.asm.tree.AbstractInsnNode
import org.jetbrains.org.objectweb.asm.tree.FieldInsnNode
import org.jetbrains.org.objectweb.asm.tree.IincInsnNode
import org.jetbrains.org.objectweb.asm.tree.InsnNode
import org.jetbrains.org.objectweb.asm.tree.IntInsnNode
import org.jetbrains.org.objectweb.asm.tree.InvokeDynamicInsnNode
import org.jetbrains.org.objectweb.asm.tree.JumpInsnNode
import org.jetbrains.org.objectweb.asm.tree.LabelNode
import org.jetbrains.org.objectweb.asm.tree.LdcInsnNode
import org.jetbrains.org.objectweb.asm.tree.LookupSwitchInsnNode
import org.jetbrains.org.objectweb.asm.tree.MethodInsnNode
import org.jetbrains.org.objectweb.asm.tree.MethodNode
import org.jetbrains.org.objectweb.asm.tree.TableSwitchInsnNode
import org.jetbrains.org.objectweb.asm.tree.TryCatchBlockNode
import org.jetbrains.org.objectweb.asm.tree.TypeInsnNode
import org.jetbrains.org.objectweb.asm.tree.VarInsnNode
import org.jetbrains.org.objectweb.asm.tree.analysis.Analyzer
import org.jetbrains.org.objectweb.asm.tree.analysis.BasicInterpreter
import org.jetbrains.org.objectweb.asm.tree.analysis.BasicValue
import org.jetbrains.org.objectweb.asm.tree.analysis.Frame as AsmFrame

/** How a call is expanded in place. [code] is the bytecode of a library function, null for one of the module. */
internal class Plan(val inlined: BooleanArray, val code: InlineCode?) {
    /** The classes of omitted lambdas in [code]. K2 copies their code, and nothing checks what they are given then. */
    var unchecked: Set<String> = emptySet()
}

/** A function parameter on the simulated stack or in a simulated local. */
internal class ParamValue(val slot: Int) : BasicValue(AsmType.getObjectType("java/lang/Object")) {
    override fun equals(other: Any?) = other is ParamValue && other.slot == slot
    override fun hashCode() = slot
}

/**
 * The bytecode of one library function, with the state of the operand stack
 * at every instruction. The analysis follows each function parameter from its
 * slot to its uses, so an expansion can put the body of a lambda where the
 * parameter is invoked. A parameter with any other use has to be an object.
 */
internal class InlineCode(val owner: String, val node: MethodNode) {
    val frames: Array<AsmFrame<BasicValue>?>
    val slots: IntArray

    /** Slots of parameters that are only invoked. */
    val direct = HashSet<Int>()
    val catches: Boolean get() = node.tryCatchBlocks.isNotEmpty()

    /** Whether K2 clears the operand stack for it: it catches, suspends or goes back. */
    val clears: Boolean by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val list = node.instructions
        fun back(from: AbstractInsnNode, to: LabelNode) = list.indexOf(to) < list.indexOf(from)
        catches || list.any { insn ->
            when (insn) {
                is JumpInsnNode -> back(insn, insn.label)
                is LookupSwitchInsnNode -> (insn.labels + listOfNotNull(insn.dflt)).any { back(insn, it) }
                is TableSwitchInsnNode -> (insn.labels + listOfNotNull(insn.dflt)).any { back(insn, it) }
                is MethodInsnNode -> isInlineMarker(insn) && !isFinallyMarker(insn)
                else -> false
            }
        }
    }

    /** The classes of expressions in the code. */
    val nameless = LinkedHashSet<String>()

    /** Why the code cannot run in another class, or null. */
    var problem: String? = null

    init {
        val params = paramDescs(node.desc)
        val static = node.access and Opcodes.ACC_STATIC != 0
        var at = if (static) 0 else 1
        slots = IntArray(params.size) { i -> at.also { at += sizeOf(params[i]) } }
        for ((i, p) in params.withIndex()) if (p.startsWith("Lkotlin/jvm/functions/Function")) direct.add(slots[i])
        frames = Analyzer(Tracker(direct.toSet())).analyzeAndComputeMaxs(owner, node)
        // The parameter is overwritten, or merges with something else.
        val count = node.instructions.size()
        for (i in 0 until count) {
            val frame = frames[i] ?: continue
            check(node.instructions[i], frame)
        }
    }

    /** The code of the `finally` block whose handler of all exceptions is [t]. K2 marks both ends of it. */
    fun finally(t: TryCatchBlockNode): IntRange {
        val list = node.instructions
        val start = (list.indexOf(t.handler) until list.size()).first { list[it].opcode >= 0 && list[it].opcode != Opcodes.ASTORE } + 1
        val depth = list[start - 1].constant
        if (!isFinallyMarker(list[start]) || depth == null) decline("finally block of an inline function")
        val end = (start until list.size()).firstOrNull { isFinallyMarker(list[it]) && (list[it] as MethodInsnNode).name == "finallyEnd" && list[it - 1].constant == depth } ?: decline("finally block of an inline function")
        return start + 1..end - 2
    }

    /** A test of some [bits] of a parameter, and how many instructions lie behind it up to its target. */
    class BitTest(val slot: Int, val bits: Int, val jumpsIfSet: Boolean, val over: Int)

    /**
     * The tests of parameters that never change, by their first instruction. A
     * caller that passes a constant knows which way they go. Nothing but such a
     * test jumps to the code that it can leave out.
     */
    val tests: Map<Int, BitTest> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val list = node.instructions.toArray()
        val own = slots.toSet() - list.mapNotNull { if (it is VarInsnNode && it.opcode >= Opcodes.ISTORE) it.`var` else (it as? IincInsnNode)?.`var` }
        val result = HashMap<Int, BitTest>()
        if (catches) return@lazy result
        val targets = HashMap<Int, MutableList<Int>>()
        for ((i, insn) in list.withIndex()) {
            val labels = when (insn) { is JumpInsnNode -> listOf(insn.label); is LookupSwitchInsnNode -> insn.labels + listOfNotNull(insn.dflt); is TableSwitchInsnNode -> insn.labels + listOfNotNull(insn.dflt); else -> continue }
            for (l in labels) targets.getOrPut(node.instructions.indexOf(l)) { ArrayList() }.add(i)
        }
        for ((i, insn) in list.withIndex()) {
            if (insn.opcode != Opcodes.ILOAD || (insn as VarInsnNode).`var` !in own || frames[i] == null) continue
            val bits = insn.next?.constant as? Int ?: continue
            val jump = insn.next.next?.takeIf { it.opcode == Opcodes.IAND }?.next as? JumpInsnNode ?: continue
            if (jump.opcode != Opcodes.IFEQ && jump.opcode != Opcodes.IFNE) continue
            val inside = i + 4 until node.instructions.indexOf(jump.label)
            if (inside.last < i || inside.any { k -> targets[k].orEmpty().any { it !in inside } }) continue
            result[i] = BitTest(insn.`var`, bits, jump.opcode == Opcodes.IFNE, inside.count { list[it].opcode >= 0 && frames[it] != null })
        }
        result
    }

    /** The parameters that only [tests] read. */
    val tested: Set<Int> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        tests.values.mapTo(HashSet()) { it.slot } - node.instructions.toArray().withIndex().mapNotNull { (i, insn) -> if (insn is VarInsnNode && insn.opcode == Opcodes.ILOAD && i !in tests) insn.`var` else null }.toSet()
    }

    /** The class of the lambda or reference that a `$default` method takes for the omitted parameter in [slot], or null if its default is something else. */
    fun defaultClass(slot: Int): String? {
        val list = node.instructions
        val store = list.singleOrNull { it is VarInsnNode && it.opcode == Opcodes.ASTORE && it.`var` == slot } ?: return null
        val value = generateSequence(store.previous) { it.previous }.first { it.opcode >= 0 && it.opcode != Opcodes.CHECKCAST }
        val name = (value as? FieldInsnNode)?.owner ?: (value as? MethodInsnNode)?.takeIf { it.name == "<init>" }?.owner
        return name?.takeIf { it in nameless }
    }

    private fun use(owner: String) {
        if (isNameless(owner)) nameless.add(owner) else if (isHelper(owner)) problem = "helper class in an inline function"
    }

    private fun escape(v: BasicValue?) { if (v is ParamValue) direct.remove(v.slot) }

    private fun check(insn: AbstractInsnNode, frame: AsmFrame<BasicValue>) {
        fun top(down: Int) = frame.getStack(frame.stackSize - 1 - down)
        when (insn) {
            is VarInsnNode -> if (insn.opcode == Opcodes.ASTORE) {
                val old = frame.getLocal(insn.`var`)
                if (insn.`var` in slots && top(0) != old) escape(old)
            }
            is MethodInsnNode -> {
                val count = AsmType.getArgumentCount(insn.desc)
                val self = if (insn.opcode == Opcodes.INVOKESTATIC) 0 else 1
                val invoked = insn.name == "invoke" && insn.owner.startsWith("kotlin/jvm/functions/Function")
                if (invoked && insn.desc == PACKED) decline("large function type")
                val checked = isParameterCheck(insn)
                for (i in 0 until count + self) {
                    val v = top(i)
                    if (invoked && i == count || checked && i == 1) continue
                    escape(v)
                }
                use(insn.owner)
            }
            is InvokeDynamicInsnNode -> {
                for (i in 0 until AsmType.getArgumentCount(insn.desc)) escape(top(i))
                if (insn.bsm.owner != "java/lang/invoke/StringConcatFactory") problem = "lambda in an inline function"
            }
            is FieldInsnNode -> {
                use(insn.owner)
                if (insn.opcode == Opcodes.PUTSTATIC || insn.opcode == Opcodes.PUTFIELD) escape(top(0))
            }
            is TypeInsnNode -> if (insn.opcode != Opcodes.NEW && insn.opcode != Opcodes.CHECKCAST) escape(top(0))
            else -> when (insn.opcode) {
                Opcodes.ARETURN, Opcodes.ATHROW, Opcodes.IFNULL, Opcodes.IFNONNULL, Opcodes.MONITORENTER, Opcodes.MONITOREXIT -> escape(top(0))
                Opcodes.IF_ACMPEQ, Opcodes.IF_ACMPNE -> { escape(top(0)); escape(top(1)) }
                Opcodes.AASTORE -> escape(top(0))
                Opcodes.DUP -> escape(top(0))
                Opcodes.DUP_X1, Opcodes.DUP2, Opcodes.SWAP -> for (i in 0 until minOf(2, frame.stackSize)) escape(top(i))
                Opcodes.DUP_X2, Opcodes.DUP2_X1, Opcodes.DUP2_X2 -> for (i in 0 until minOf(4, frame.stackSize)) escape(top(i))
            }
        }
    }

    private class Tracker(private val params: Set<Int>) : BasicInterpreter(Opcodes.API_VERSION) {
        override fun newParameterValue(instance: Boolean, local: Int, type: AsmType): BasicValue = if (local in params) ParamValue(local) else super.newParameterValue(instance, local, type)
        override fun copyOperation(insn: AbstractInsnNode, value: BasicValue): BasicValue = value
        override fun unaryOperation(insn: AbstractInsnNode, value: BasicValue): BasicValue? =
            if (insn.opcode == Opcodes.CHECKCAST && value is ParamValue) value else super.unaryOperation(insn, value)
        override fun merge(a: BasicValue, b: BasicValue): BasicValue = if (a == b) a else if (a is ParamValue || b is ParamValue) Mixed else super.merge(a, b)
    }

    private object Mixed : BasicValue(AsmType.getObjectType("java/lang/Object")) {
        private fun readResolve(): Any = Mixed
    }

    companion object {
        fun load(library: Library, owner: String, name: String, desc: String): InlineCode? =
            library.inlineCode.getOrPut("$owner.$name$desc") {
                var found: MethodNode? = null
                library.path.copy("$owner.class", name + desc)?.let { bytes ->
                    ClassReader(bytes).accept(object : ClassVisitor(Opcodes.API_VERSION) {
                        override fun visitMethod(access: Int, n: String, d: String, signature: String?, exceptions: Array<out String>?): MethodVisitor? =
                            if (n == name && d == desc) MethodNode(Opcodes.API_VERSION, access, n, d, signature, null).also { found = it } else null
                    }, ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES)
                }
                found?.let { InlineCode(owner, it) } ?: Unit
            } as? InlineCode
    }
}

/** Whether the call checks that a parameter is not null, as Kotlin does it now or as it did before 1.4. */
internal fun isParameterCheck(call: MethodInsnNode): Boolean = call.owner == "kotlin/jvm/internal/Intrinsics" && isParameterCheck(call.name)
internal fun isParameterCheck(name: String): Boolean = name == "checkNotNullParameter" || name == "checkParameterIsNotNull"

/** The library functions whose bodies only say that the compiler replaces them. */
private val replaced = setOf("isInitialized", "typeOf", "startCoroutineUninterceptedOrReturn", "contract")

internal class InlinePlans(private val module: Module) {
    private val analyzed = HashMap<Frame, Boolean>()

    fun plan(e: Call): Plan? {
        val f = e.fn
        if (!f.isInline || f.intrinsic != null) return null
        for ((i, p) in f.params.withIndex()) copy(p, e.args[i])
        if (f.origin == Origin.SOURCE) return source(e, f)
        if (f.origin != Origin.KOTLIN) return null
        if (f.isTypeOf) return null
        if (f.isEnumEntries) return null
        if (f.isIntercepted) return if (e.args[0]?.real is LambdaExpr) Plan(BooleanArray(1) { true }, null) else null
        if (f.name in replaced && f.pack.startsWith("kotlin")) decline("intrinsic ${f.name}")
        val lambdas = BooleanArray(f.params.size) { i -> candidate(f.params[i], e.args[i]) }
        val out = f.params.indices.any { (e.args[it]?.real as? LambdaExpr)?.frame?.returnsOut == true }
        val reified = f.typeParams.any { it.reified }
        // The object that the library has for an omitted lambda checks what it is given, but not the copy of its code in K2.
        val unchecked = f.params.indices.filter { e.args[it] == null && f.params[it].default && inlines(f.params[it]) && refusesNull(f.params[it].type) }
        val must = f.inlineOnly || reified || out || handed(e) || unchecked.isNotEmpty()
        checkReified(f, e.typeArgs)
        val defaults = f.params.indices.any { e.args[it] == null && f.params[it].default && f.params[it].vararg == null }
        val desc = f.desc()
        // A suspend function that code can call has a copy without a state machine for other functions to take in.
        val code = when {
            defaults -> defaultCode(f, desc)
            f.isSuspend -> InlineCode.load(module.library.base, f.body!!, f.jvmName + if (f.inlineOnly || reified) "" else FOR_INLINE, raw(desc))
            else -> InlineCode.load(module.library.base, f.body!!, f.jvmName, raw(desc))
        }
        val problem = when {
            code == null && f.isSuspend -> "inline suspend function"
            code == null -> "inline body of ${f.name} is missing"
            code.problem != null -> code.problem
            else -> null
        }
        if (problem != null) { if (must) decline(problem) else return null }
        val shift = (if (f.receiver == null) 0 else 1) + if (f.onValue || defaults && !f.standsAlone) 1 else 0
        for (i in lambdas.indices) if (lambdas[i] && code.slots[i + shift] !in code!!.direct) {
            if ((e.args[i]?.real as? LambdaExpr)?.frame?.returnsOut == true) decline("return from a lambda that is not inlined")
            lambdas[i] = false
        }
        // Each copy of the code would need its own copy of the classes, and a call does as well.
        if (!must && lambdas.none { it } && (code!!.nameless.isNotEmpty() || f.isSuspend)) return null
        return Plan(lambdas, code).also { plan ->
            plan.unchecked = unchecked.mapTo(HashSet()) { code!!.defaultClass(code.slots[it + shift]) ?: decline("default lambda of an inline library function") }
        }
    }

    private fun defaultCode(f: FunctionSymbol, desc: String): InlineCode? =
        InlineCode.load(module.library.base, f.body!!, f.jvmName + "\$default", raw(defaultDesc(f, desc)))

    /** The getter of an inline library property. */
    fun getter(p: PropertySymbol): InlineCode? {
        if (!p.inlineOnly || p.origin != Origin.KOTLIN) return null
        val file = p.body ?: decline("inline property")
        val getter = p.getter!!
        return InlineCode.load(module.library.base, file, getter.name, getter.desc!!)?.also { it.problem?.let { why -> decline(why) } } ?: decline("inline body is missing")
    }

    /** Whether the call passes on a parameter that is itself expanded. K2 can only replace such a parameter where it is invoked. */
    private fun handed(e: Call): Boolean = e.args.any { a -> (a?.real as? GetLocal)?.local?.inlineable == true }

    private fun inlines(p: Param): Boolean = !p.noinline && !p.type.nullable && p.type.classType?.symbol is FunctionClass

    /** Whether a lambda of this type checks what it is given. One that can suspend never does. */
    private fun refusesNull(t: Type): Boolean = t.classType!!.symbol.let { it is FunctionClass && !it.suspends } && t.classType!!.args.dropLast(1).any { !admitsNull(it.type) && !isBare(descOf(it.type)) }

    private fun copy(p: Param, arg: Expr?) {
        val x = arg?.real
        if (x is LambdaExpr && x.sam == null && inlines(p)) x.copied = true
    }

    private fun candidate(p: Param, arg: Expr?): Boolean {
        if (!inlines(p)) return false
        val x = arg?.real
        return x is LambdaExpr && x.sam == null || x is GetLocal && x.local.inlineable && !x.local.escapes
    }

    private fun source(e: Call, f: FunctionSymbol): Plan? {
        analyze(f)
        val frame = f.frame ?: decline("inline function without a body")
        val lambdas = BooleanArray(f.params.size) { i -> candidate(f.params[i], e.args[i] ?: frame.defaults[frame.params[i]]) && !frame.params[i].escapes }
        for (i in lambdas.indices) if (!lambdas[i] && (e.args[i]?.real as? LambdaExpr)?.frame?.returnsOut == true) decline("return from a lambda that is not inlined")
        val must = f.typeParams.any { it.reified } || handed(e) || lambdas.indices.any { lambdas[it] && e.args[it] != null }
        if (!must && classes.getOrPut(f) { frame.body?.let(::makesClass) == true }) return null
        checkReified(f, e.typeArgs)
        return Plan(lambdas, null)
    }

    private val classes = ConcurrentHashMap<FunctionSymbol, Boolean>()

    /** Whether the code makes a class of its own. K2 gives each copy of the code another one, and a call does as well. */
    private fun makesClass(expr: Expr): Boolean {
        val e = expr.real
        if (e is DeclareClass || e is New && (e.ctor.owner as? SourceClass)?.anonymous == true || e is PropertyRef || e is LambdaExpr && (e.frame.suspends || e.frame.body?.let(::makesClass) == true)) return true
        if (e is SetLocal && e.local.name.endsWith("\$delegate")) return true
        e.children { if (makesClass(it)) return true }
        return false
    }

    private fun checkReified(f: FunctionSymbol, args: List<Type>) {
        for ((i, p) in f.typeParams.withIndex()) if (p.reified) {
            val t = settled(args[i])
            if (t is ParamType && !t.param.reified || t is InterType || t.isClass("kotlin/Nothing")) decline("type argument for a reified parameter")
        }
    }

    /**
     * Checks how an inline function uses its function parameters. One that a
     * lambda or class captures has to be an object. Any use as a value breaks
     * the rules of the language.
     */
    fun analyze(f: FunctionSymbol) { f.frame?.let(::analyze) }

    fun analyze(p: PropertySymbol) {
        if (p.isInline) p.getterFrame?.let(::analyze)
        if (p.setterInline) p.setterFrame?.let(::analyze)
    }

    private fun analyze(frame: Frame) {
        when (analyzed[frame]) {
            true -> return
            false -> decline("recursive inline function")
            null -> Unit
        }
        analyzed[frame] = false
        val around = travels
        travels = (frame.symbol ?: frame.accessor)?.let { !hidden(it) } == true
        for ((l, d) in frame.defaults) { l.param?.let { copy(it, d) }; visit(d, false) }
        frame.body?.let { visit(it, false) }
        travels = around
        analyzed[frame] = true
    }

    /** Whether the inline function that is being checked can be used outside its file. */
    private var travels = false

    private fun hidden(s: CallableSymbol): Boolean = s.visibility == Visibility.PRIVATE || generateSequence(s.owner) { it.outer }.any { it.visibility == Visibility.PRIVATE }

    /** The code of a private inline function that goes along with one others can use must not need a private class. */
    private fun carried(s: CallableSymbol, frame: Frame?) {
        if (travels && s.origin == Origin.SOURCE && frame != null && hidden(s) && exposing.getOrPut(frame) { frame.body?.let(::needsPrivate) == true || frame.defaults.values.any(::needsPrivate) }) decline("private class in an inline function")
    }

    private val exposing = ConcurrentHashMap<Frame, Boolean>()

    private fun needsPrivate(c: ClassSymbol?): Boolean = c != null && c.visibility == Visibility.PRIVATE

    private fun needsPrivate(t: Type): Boolean = t.classType?.let { needsPrivate(it.symbol) || it.args.any { a -> a.variance != Variance.STAR && needsPrivate(a.type) } } == true

    private fun needsPrivate(s: CallableSymbol): Boolean = needsPrivate(s.owner) || when (s) {
        is FunctionSymbol -> needsPrivate(s.result) || s.params.any { needsPrivate(it.type) } || s.receiver?.let(::needsPrivate) == true
        is PropertySymbol -> needsPrivate(s.type) || s.receiver?.let(::needsPrivate) == true
    }

    private fun needsPrivate(expr: Expr): Boolean {
        val e = expr.real
        val own = needsPrivate(e.type) || when (e) {
            is Call -> needsPrivate(e.fn) || e.typeArgs.any(::needsPrivate) || e.fn.isInline && e.fn.frame?.body?.let { b -> hidden(e.fn) && needsPrivate(b) } == true
            is New -> needsPrivate(e.ctor)
            is GetProp -> needsPrivate(e.prop) || e.prop.isInline && hidden(e.prop) && e.prop.getterFrame?.body?.let(::needsPrivate) == true
            is SetProp -> needsPrivate(e.prop) || e.prop.setterInline && hidden(e.prop) && e.prop.setterFrame?.body?.let(::needsPrivate) == true
            is Is -> needsPrivate(e.target)
            is Cast -> needsPrivate(e.target)
            is ClassLit -> e.of?.let(::needsPrivate) == true
            is SetLocal -> needsPrivate(e.local.type)
            is Try -> e.catches.any { needsPrivate(it.local.type) }
            is LambdaExpr -> e.frame.body?.let(::needsPrivate) == true
            is FunctionRef -> needsPrivate(e.fn)
            is PropertyRef -> needsPrivate(e.prop)
            else -> false
        }
        if (own) return true
        e.children { if (needsPrivate(it)) return true }
        return false
    }

    private fun use(l: Local, nested: Boolean) {
        if (!nested) return
        if (l.param?.crossinline != true) decline("inline parameter in a closure")
        l.escapes = true
    }

    private fun visit(expr: Expr, nested: Boolean) {
        val e = expr.real
        when (e) {
            is GetLocal -> if (e.local.inlineable) decline("inline parameter used as a value")
            is LambdaExpr -> below(e.frame, true)
            is DeclareFunction -> e.fn.frame?.let { below(it, true) }
            is DeclareClass -> classBodies(e.symbol)
            is New -> {
                (e.ctor.owner as? SourceClass)?.let { if (it.anonymous) classBodies(it) }
                // The code for the elements of an array stands in the loop that fills it.
                val init = e.args.getOrNull(1)?.real
                if (init is LambdaExpr && isArray(e.ctor.owner!!)) { visit(e.args[0]!!, nested); below(init.frame, nested) } else below(e, nested)
            }
            is Call -> {
                val plan = plan(e)
                if (e.fn.isInline) carried(e.fn, e.fn.frame)
                val callee = e.dispatch
                if (callee is GetLocal && callee.local.inlineable && e.fn.owner is FunctionClass) use(callee.local, nested) else callee?.let { visit(it, nested) }
                e.receiver?.let { visit(it, nested) }
                for ((i, a) in e.args.withIndex()) {
                    val x = a?.real ?: continue
                    if (x is GetLocal && x.local.inlineable) {
                        val p = e.fn.params[i]
                        if (!e.fn.isInline || p.noinline || p.type.classType?.symbol !is FunctionClass) decline("inline parameter used as a value")
                        use(x.local, nested)
                        if (plan?.inlined?.get(i) != true) x.local.escapes = true
                    } else if (x is LambdaExpr && plan?.inlined?.get(i) == true) below(x.frame, nested)
                    else visit(x, nested)
                }
            }
            is GetProp -> { if (e.prop.origin == Origin.SOURCE && e.prop.isInline) e.prop.getterFrame?.let { analyze(it); carried(e.prop, it) }; below(e, nested) }
            is SetProp -> { if (e.prop.origin == Origin.SOURCE && e.prop.setterInline) e.prop.setterFrame?.let { analyze(it); carried(e.prop, it) }; below(e, nested) }
            else -> below(e, nested)
        }
    }

    private fun below(e: Expr, nested: Boolean) = e.children { visit(it, nested) }

    private fun below(f: Frame, nested: Boolean) = f.children { visit(it, nested) }

    private fun classBodies(c: SourceClass) {
        for (f in c.writtenFunctions) f.frame?.children { visit(it, true) }
        for (p in c.allDeclaredProperties) {
            p.initial?.let { visit(it, true) }
            p.getterFrame?.children { visit(it, true) }
            p.setterFrame?.children { visit(it, true) }
        }
        c.initFrame?.children { visit(it, true) }
        c.superCall?.let { visit(it, true) }
    }
}

/**
 * The parameters of `f$default`, among them those of [f] from [at] on.
 *
 * An omitted argument is null there, so a parameter is a box where its type has
 * no null of its own. K2 leaves out plain primitives, for which it passes zero.
 */
internal fun carried(descs: List<String>, at: Int, f: FunctionSymbol): List<String> = descs.mapIndexed { i, d ->
    val p = f.params.getOrNull(i - at)
    when {
        p == null || !p.default -> d
        isMarked(d) && !marksNull(d) && !isPrimitive(raw(d)) && holdsNull(valueType(p.type)!!.symbol) -> boxed(d)
        p.type is ParamType && isPrimitive(d) -> "L${boxOf(d)};"
        else -> d
    }
}

/** `f$default` takes the instance, every parameter, one mask for each 32 of them and a marker. */
internal fun defaultDesc(f: FunctionSymbol, desc: String): String {
    f.defaults?.let { (of, known) -> if (of == desc) return known }
    return completed(f, desc).also { f.defaults = desc to it }
}

private fun completed(f: FunctionSymbol, desc: String): String {
    val masks = "I".repeat((f.params.size + 31) / 32)
    val params = paramDescs(desc).let { carried(it, f.firstParam(it.size), f) }.joinToString("")
    if (f.isConstructor) return "($params${masks}Lkotlin/jvm/internal/DefaultConstructorMarker;)" + resultOf(desc)
    val self = if (!f.standsAlone && !f.onValue) f.owner!!.reference else ""
    return "($self$params$masks$OBJECT)" + resultOf(desc)
}

/** Skips the instructions that only feed a check of an inlined lambda. */
/**
 * The class writer would cut dead code out of the ranges of exception
 * handlers, and K2 expects a `finally` block where a range ends.
 */
internal fun removeDeadCode(m: MethodNode) {
    val list = m.instructions
    val seen = BooleanArray(list.size())
    val work = ArrayList<AbstractInsnNode>()
    work.add(list.first)
    fun follow(start: AbstractInsnNode) {
        var insn: AbstractInsnNode? = start
        while (insn != null) {
            val i = list.indexOf(insn)
            if (seen[i]) return
            seen[i] = true
            when (insn) {
                is JumpInsnNode -> { work.add(insn.label); if (insn.opcode == Opcodes.GOTO) return }
                is TableSwitchInsnNode -> { work.addAll(insn.labels); work.add(insn.dflt); return }
                is LookupSwitchInsnNode -> { work.addAll(insn.labels); work.add(insn.dflt); return }
                else -> if (insn.opcode in Opcodes.IRETURN..Opcodes.RETURN || insn.opcode == Opcodes.ATHROW) return
            }
            insn = insn.next
        }
    }
    fun live(t: TryCatchBlockNode) = (list.indexOf(t.start) until list.indexOf(t.end)).any { seen[it] && list[it].opcode >= 0 }
    do {
        while (work.isNotEmpty()) follow(work.removeLast())
        for (t in m.tryCatchBlocks) if (!seen[list.indexOf(t.handler)] && live(t)) work.add(t.handler)
    } while (work.isNotEmpty())
    m.tryCatchBlocks.removeIf { !live(it) }
    for ((i, insn) in list.toArray().withIndex()) if (!seen[i] && insn !is LabelNode) list.remove(insn)
}

internal fun isFinallyMarker(insn: AbstractInsnNode?): Boolean = insn is MethodInsnNode && isInlineMarker(insn) && insn.name.startsWith("finally")
internal fun isInlineMarker(insn: AbstractInsnNode): Boolean = insn is MethodInsnNode && insn.owner == "kotlin/jvm/internal/InlineMarker"
internal val AbstractInsnNode.constant: Any? get() = when (this) {
    is LdcInsnNode -> cst
    is IntInsnNode -> if (opcode == Opcodes.NEWARRAY) null else operand
    is InsnNode -> if (opcode in Opcodes.ICONST_M1..Opcodes.ICONST_5) opcode - Opcodes.ICONST_0 else null
    else -> null
}
