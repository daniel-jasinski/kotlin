package org.jetbrains.kotlin.direct

import org.jetbrains.kotlin.codegen.AbstractClassBuilder
import org.jetbrains.kotlin.codegen.coroutines.CoroutineTransformerMethodVisitor
import org.jetbrains.kotlin.codegen.state.JvmBackendConfig
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.org.objectweb.asm.MethodVisitor
import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.Type as AsmType
import org.jetbrains.org.objectweb.asm.tree.AbstractInsnNode
import org.jetbrains.org.objectweb.asm.tree.MethodNode

internal const val CONTINUATION = "Lkotlin/coroutines/Continuation;"

/** Marks a function object as one of a suspend function. */
internal const val SUSPEND_FUNCTION = "kotlin/coroutines/jvm/internal/SuspendFunction"
private const val RUNTIME = "kotlin/coroutines/jvm/internal/"

/** `SuspendFunctionN`. For the JVM it is a `FunctionN+1` whose last parameter is the continuation. */
internal val ClassSymbol.isSuspendFunction: Boolean get() = this is FunctionClass && suspends

internal val FunctionSymbol.isIntercepted: Boolean get() = origin == Origin.KOTLIN && name == "suspendCoroutineUninterceptedOrReturn" && pack == "kotlin/coroutines/intrinsics"
internal val PropertySymbol.isCoroutineContext: Boolean get() = origin == Origin.KOTLIN && name == "coroutineContext" && pack == "kotlin/coroutines"

/** The class of a coroutine scope whose code can only suspend through the scope itself. */
internal fun restricts(type: Type): Boolean = when (val t = settled(type)) {
    is ClassType -> t.symbol.ancestry.keys.any { it.restrictsSuspension }
    is ParamType -> t.param.bounds.any(::restricts)
    is FlexType -> restricts(t.upper)
    is CapturedType -> restricts(t.upper)
    is InterType -> t.parts.any(::restricts)
    else -> false
}

/**
 * Decides whether the code of a frame can suspend. [frame] is the suspend
 * function or lambda whose continuation is at hand, null outside of one.
 */
internal class Suspension(private val frame: Frame?) {
    /** How many calls of `withLock` are around the code at hand. The one for `synchronized` shows in the method. */
    var locks = 0

    fun call(e: Call) {
        val f = e.fn
        val function = e.dispatch?.let { settled(it.type).classType?.symbol } as? FunctionClass
        val receivers = if (f.owner is FunctionClass) (if (function != null && !settled(e.dispatch.type).classType!!.ext) emptyList() else listOf(e.args.getOrNull(settled(e.dispatch!!.type).classType!!.contexts))) else listOf(e.dispatch, e.receiver)
        check(receivers.filterNotNull())
    }

    fun check(receivers: List<Expr>) {
        if (frame == null) decline("suspend call outside a coroutine")
        if (locks > 0) decline("suspend call in a monitor")
        frame.awaits = true
        val own = frame.receiver
        fun isOwn(e: Expr): Boolean = e.real.let { it is GetLocal && it.local === own || it is ThisRef && !frame.isLambda && it.owner === frame.symbol?.owner }
        for (r in receivers) if (restricts(r.type) && !isOwn(r)) decline("restricted suspend call")
        if (own != null && restricts(own.type) && receivers.none { r -> r.real.let { it is GetLocal && it.local === own } && restricts(r.type) }) decline("restricted suspend call")
    }
}

/**
 * Splits a method at its suspension points. That is the transformer of K2
 * itself: the emitter marks the points as K2 does and the transformer turns
 * the method into a state machine, or leaves it if every point is a tail call.
 */
internal object Coroutines {
    /** The defaults of K2. Only what they say about coroutines has a use here. */
    @OptIn(CompilerConfiguration.Internals::class)
    private val config by lazy(LazyThreadSafetyMode.PUBLICATION) { JvmBackendConfig(CompilerConfiguration()) }

    fun split(to: MethodVisitor, access: Int, name: String, desc: String, signature: String?, owner: ClassGen, split: Splitting, inMonitor: () -> Unit): MethodVisitor =
        CoroutineTransformerMethodVisitor(
            Tidy(to, access, name, desc, signature), access, name, desc, signature, null, owner.name,
            obtainClassBuilderForCoroutineState = { split.state().let { gen -> object : AbstractClassBuilder.Concrete(gen.cw) { override fun getThisName() = gen.name } } },
            isForNamedFunction = split.function,
            reportSuspensionPointInsideMonitor = { inMonitor() },
            lineNumber = split.line,
            sourceFile = java.io.File(owner.file.ast.file).name,
            config = config,
            needDispatchReceiver = split.instance,
            internalNameForDispatchReceiver = owner.name,
            initialVarsCountByType = split.fields,
        )
}

/** The transformer removes dead code and leaves the ranges of handlers around it, which can be empty then. The JVM accepts none of these. */
private class Tidy(private val to: MethodVisitor, access: Int, name: String, desc: String, signature: String?) : MethodNode(Opcodes.API_VERSION, access, name, desc, signature, null) {
    override fun visitEnd() {
        super.visitEnd()
        tryCatchBlocks.removeIf { b -> generateSequence(b.start as AbstractInsnNode?) { it.next }.takeWhile { it !== b.end }.none { it.opcode >= 0 } }
        accept(to)
    }
}

/** What a method needs to be split. [state] makes the class that keeps the state of a function. A lambda is such a class itself, which leaves [function] false. */
internal class Splitting(val line: Int, val function: Boolean, val instance: Boolean, val fields: Map<AsmType, Int> = emptyMap(), make: () -> ClassGen) {
    private val made by lazy(LazyThreadSafetyMode.NONE, make)
    fun state(): ClassGen = made
}

/** Fills in the class that keeps the state of a suspend function between two suspension points. [resume] calls the function on it. */
internal fun ClassGen.continuationClass(instance: String?, annotated: Boolean, resume: (MethodGen) -> Unit) {
    val parent = RUNTIME + "ContinuationImpl"
    cw.visitField(Opcodes.ACC_SYNTHETIC, "result", OBJECT, null, null).visitEnd()
    if (instance != null) cw.visitField(Opcodes.ACC_FINAL or Opcodes.ACC_SYNTHETIC, "this$0", "L$instance;", null, null).visitEnd()
    cw.visitField(0, "label", "I", null, null).visitEnd()
    method(0, "<init>", "(" + (if (instance != null) "L$instance;" else "") + CONTINUATION + ")V", null) { g ->
        if (instance != null) { g.load(OBJECT, 0); g.load(OBJECT, 1); g.mv.visitFieldInsn(Opcodes.PUTFIELD, name, "this$0", "L$instance;") }
        g.load(OBJECT, 0)
        g.load(OBJECT, if (instance != null) 2 else 1)
        g.special(parent, "<init>", "($CONTINUATION)V")
        g.ret(NONE)
    }
    method(Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL, "invokeSuspend", "($OBJECT)$OBJECT", null, header = if (annotated) Header(null, NULLABLE, listOf(NOT_NULL)) else null) { g ->
        g.load(OBJECT, 0)
        g.load(OBJECT, 1)
        g.mv.visitFieldInsn(Opcodes.PUTFIELD, name, "result", OBJECT)
        // The sign tells the function that it goes on, and does not call itself.
        g.load(OBJECT, 0)
        g.op(Opcodes.DUP)
        g.mv.visitFieldInsn(Opcodes.GETFIELD, name, "label", "I")
        g.int(Int.MIN_VALUE)
        g.op(Opcodes.IOR)
        g.mv.visitFieldInsn(Opcodes.PUTFIELD, name, "label", "I")
        resume(g)
        g.ret(OBJECT)
    }
}

/** Writes the class of a suspend lambda, which is its own continuation. */
internal fun ClassGen.suspendLambda(e: LambdaExpr, b: Body, outer: ClassSymbol?, from: Env) {
    val f = e.frame
    val params = f.inputs
    val parent = suspendLambdaParent(f)
    val captured = capturedFields(b, outer)
    for ((n, d) in captured) cw.visitField(Opcodes.ACC_FINAL or Opcodes.ACC_SYNTHETIC, n, d, null, null).visitEnd()
    cw.visitField(0, "label", "I", null, null).visitEnd()
    // Parameters share the names of the fields that later keep variables.
    val counts = HashMap<AsmType, Int>()
    val descs = params.map { slotDesc(it.type) }
    // One that no code needs is not kept over a suspension.
    val fields = descs.mapIndexed { n, d ->
        if (!params[n].used && (f.awaits || params[n].name.let { it == "_" || it.startsWith("$") })) return@mapIndexed null
        val t = if (isPrimitive(raw(d))) raw(d) else OBJECT
        val i = counts.merge(AsmType.getType(t), 0) { old, _ -> old + 1 }!!
        ("${t[0]}$$i" to t).also { cw.visitField(Opcodes.ACC_SYNTHETIC, it.first, t, null, null).visitEnd() }
    }
    val made = "(" + captured.joinToString("") { it.second } + CONTINUATION + ")V"
    method(0, "<init>", made, null) { g ->
        var at = 1
        for ((n, d) in captured) { g.load(OBJECT, 0); g.load(d, at); g.mv.visitFieldInsn(Opcodes.PUTFIELD, name, n, d); at += sizeOf(d) }
        g.load(OBJECT, 0)
        g.int(params.size + 1)
        g.load(OBJECT, at)
        g.special(parent, "<init>", "(I$CONTINUATION)V")
        g.ret(NONE)
    }
    fun body(g: MethodGen) {
        g.named("\$result", OBJECT, 1)
        g.continuation = 0
        lambdaEnv(g, b, outer, from)
        for ((i, l) in params.withIndex()) {
            val (field, d) = fields[i] ?: continue
            g.load(OBJECT, 0)
            g.mv.visitFieldInsn(Opcodes.GETFIELD, name, field, d)
            if (d == OBJECT) g.coerce(OBJECT, descs[i].let { if (isMarked(it)) raw(it) else it })
            g.env.slots[l] = Slot(g.alloc(descs[i]).also { g.store(d, it) }, descs[i], false)
            nameOf(l)?.let { n -> g.named(if (l === f.receiver) "<this>" else n, raw(descs[i]), g.env.slots.getValue(l).index) }
        }
        run(g, f, OBJECT)
    }
    // K2 puts a lambda in the place of an inline parameter, which can add points where the coroutine is suspended.
    if (travels && b.captures.any { it.inlineable }) method(Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL, "invokeSuspend$FOR_INLINE", "($OBJECT)$OBJECT", null, inline = true) { body(it) }
    method(Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL, "invokeSuspend", "($OBJECT)$OBJECT", null, split = Splitting(e.line, false, false, counts) { this }) { body(it) }

    /** Pushes a new instance for one run of the coroutine. The continuation is in [at], the arguments start at slot 1. */
    fun start(g: MethodGen, given: List<String>, at: Int) {
        g.type(Opcodes.NEW, name)
        g.op(Opcodes.DUP)
        for ((n, d) in captured) { g.load(OBJECT, 0); g.mv.visitFieldInsn(Opcodes.GETFIELD, name, n, d) }
        g.load(OBJECT, at)
        g.special(name, "<init>", made)
        val made = g.alloc(OBJECT)
        g.store(OBJECT, made)
        var slot = 1
        for ((i, d) in given.withIndex()) {
            val field = fields[i]
            if (field != null) {
                g.load(OBJECT, made)
                g.load(d, slot)
                // The field holds the plain value, and the argument is the box.
                if (field.second != OBJECT || isMarked(descs[i])) g.coerce(d, descs[i])
                g.mv.visitFieldInsn(Opcodes.PUTFIELD, name, field.first, field.second)
            }
            slot += sizeOf(d)
        }
        g.load(OBJECT, made)
    }

    delegatedClinit()
    val public = Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL
    val creates = params.size < 2
    val create = "(" + OBJECT.repeat(params.size) + CONTINUATION + ")" + CONTINUATION
    if (creates) method(public, "create", create, null) { g -> start(g, params.map { OBJECT }, params.size + 1); g.ret(OBJECT) }
    val typed = params.map { referenceDesc(it.type) }
    val invoke = "(" + typed.joinToString("") + CONTINUATION + ")" + OBJECT
    method(public, "invoke", invoke, null) { g ->
        if (creates) {
            for (i in 0..params.size + 1) g.load(OBJECT, i)
            g.virtual(name, "create", create)
            g.type(Opcodes.CHECKCAST, name)
        } else start(g, typed, params.size + 1)
        g.mv.visitFieldInsn(Opcodes.GETSTATIC, "kotlin/Unit", "INSTANCE", UNIT)
        g.virtual(name, "invokeSuspend", "($OBJECT)$OBJECT")
        g.ret(OBJECT)
    }
    method(Opcodes.ACC_PUBLIC or Opcodes.ACC_SYNTHETIC or Opcodes.ACC_BRIDGE, "invoke", "(" + OBJECT.repeat(params.size + 1) + ")" + OBJECT, null) { g ->
        g.load(OBJECT, 0)
        for ((i, d) in (typed + CONTINUATION).withIndex()) { g.load(OBJECT, i + 1); g.coerce(OBJECT, d) }
        g.virtual(name, "invoke", invoke)
        g.ret(OBJECT)
    }
}

internal fun suspendLambdaParent(f: Frame) = RUNTIME + if (f.receiver?.let { restricts(it.type) } == true) "RestrictedSuspendLambda" else "SuspendLambda"
