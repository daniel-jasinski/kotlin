package org.jetbrains.kotlin.direct

import java.util.concurrent.ConcurrentHashMap

/** What an argument turned out to be. A constructor call of a functional interface on a lambda is that lambda. */
internal val Expr.real: Expr get() = when (this) {
    is Deferred -> actual?.real ?: decline("argument is not resolved")
    is SamOrLambda -> {
        val lambda = value.real as? LambdaExpr
        if (lambda == null) this else lambda.also { if (it.sam == null) { it.sam = settled(type).classType; it.type = type } }
    }
    else -> this
}

/**
 * Something the JVM runs or allocates separately from the code around it: a
 * method, the method of a lambda or local function, or a local class. What it
 * captures becomes parameters or fields.
 */
internal class Body(val kind: Kind, val parent: Body?, val cls: SourceClass?) {
    enum class Kind { METHOD, LAMBDA, FUNCTION, CLASS }
    val captures = LinkedHashSet<Local>()

    /** The names of the fields for [captures]. The inliner of K2 finds what it has to replace by them. */
    val captureNames: Map<Local, String> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val used = HashSet<String>()
        captures.associateWith { l ->
            val base = if (l.name.startsWith("\$this\$")) "\$this_" + l.name.removePrefix("\$this\$") else "$" + l.name
            generateSequence(0) { it + 1 }.map { if (it == 0) base else base + "$" + it }.first(used::add)
        }
    }
    var usesThis = false

    /** The class whose constructor made this before calling its super constructor. No code in here can use that instance. */
    var early: SourceClass? = null
}

/**
 * Finds what every lambda, local function and local class captures, and which
 * variables need a heap cell because two bodies share them. Runs over whole
 * files after their bodies are resolved, since a local function can be called
 * before the variables it reaches are all known. No code of another file can
 * reach what is local.
 */
internal class Closures private constructor(
    private val inliner: InlinePlans, private val outers: ConcurrentHashMap<SourceClass, Local>, private val outerOf: ConcurrentHashMap<Local, SourceClass>,
) {
    constructor(inliner: InlinePlans) : this(inliner, ConcurrentHashMap(), ConcurrentHashMap())

    private val homes = HashMap<Local, Body>()
    private val edges = ArrayList<Pair<Body, Any>>()
    private val classBodies = HashMap<SourceClass, Body>()
    private val functionBodies = HashMap<FunctionSymbol, Body>()
    private val lambdaBodies = HashMap<LambdaExpr, Body>()
    private var early: SourceClass? = null
    private var changed = false

    /** Whether the code at hand can suspend. */
    private var suspension = Suspension(null)

    fun of(c: SourceClass): Body? = classBodies[c]
    fun of(f: FunctionSymbol): Body = functionBodies.getValue(f)
    fun of(e: LambdaExpr): Body = lambdaBodies.getValue(e)

    /** The instance around [c], as its constructor receives it. */
    fun outer(c: SourceClass): Local = outers.getOrPut(c) {
        Local("this$0", (enclosing(c) ?: decline("instance out of reach")).plain(false), false).also { outerOf[it] = c }
    }
    fun enclosing(c: SourceClass): ClassSymbol? = if (c.inner) c.outer else classBodies[c]?.parent?.cls

    private fun body(kind: Body.Kind, parent: Body, cls: SourceClass?) = Body(kind, parent, cls).also { it.early = if (parent.kind == Body.Kind.METHOD) early else parent.early }

    /** Walks what runs before the super constructor call of [c]. */
    private inline fun before(c: SourceClass?, walk: () -> Unit) {
        val saved = early
        early = c
        walk()
        early = saved
    }

    /** Whether the variable lives in a `Ref` object. */
    fun isCell(l: Local): Boolean = l.crossed && (l.isVar || l.uninitialized)

    fun run(files: Collection<SourceFile>, crew: Crew) {
        for (part in crew.map(files.toList(), { it.ast.size }) { file -> Closures(inliner, outers, outerOf).also { it.run(file) } }) {
            classBodies.putAll(part.classBodies)
            functionBodies.putAll(part.functionBodies)
            lambdaBodies.putAll(part.lambdaBodies)
        }
    }

    private fun run(file: SourceFile) {
        val top = Body(Body.Kind.METHOD, null, null)
        for (f in file.functions) function(f, Body(Body.Kind.METHOD, null, null))
        for (p in file.properties) property(p, null, top)
        for (c in file.allClasses()) members(c, null)
        do {
            changed = false
            for ((b, target) in edges) link(b, target)
        } while (changed)
    }

    private fun link(b: Body, target: Any) {
        val needs = if (target is SourceClass) classBodies[target] ?: decline("local class is not declared") else functionBodies[target] ?: decline("local function is not declared")
        for (l in ArrayList(needs.captures)) use(l, b)
        if (target is SourceClass) { if (target.needsThis) needs.parent!!.cls?.let { useThis(b, it) } }
        else if (needs.usesThis) needs.cls?.let { useThis(b, it) }
    }

    private fun use(l: Local, from: Body) {
        outerOf[l]?.let { return useOuter(it, from) }
        val home = homes[l] ?: decline("variable without a home")
        l.used = true
        var b = from
        while (b !== home) {
            l.crossed = true
            // An inner class finds what its outer class captured there.
            if (b.kind != Body.Kind.CLASS || !b.cls!!.inner) if (b.captures.add(l)) changed = true
            b = b.parent ?: decline("capture out of reach")
        }
    }

    /** A closure made before the super constructor call takes the outer instance along, since it cannot go through `this`. */
    private fun useOuter(c: SourceClass, from: Body) {
        var b = from
        while (b.kind != Body.Kind.METHOD || b.cls !== c) {
            if (b.kind != Body.Kind.METHOD && !(b.kind == Body.Kind.CLASS && b.cls!!.inner) && b.captures.add(outer(c))) changed = true
            b = b.parent ?: decline("capture out of reach")
        }
    }

    private fun useThis(from: Body, owner: ClassSymbol) {
        var b = from
        while (true) {
            val before = b.early
            if (before != null && b.kind != Body.Kind.CLASS) {
                if (before === owner) decline("instance used before super constructor")
                useOuter(before, b)
                while (b.kind != Body.Kind.METHOD || b.cls !== before) b = b.parent!!
            }
            if (b.kind == Body.Kind.LAMBDA || b.kind == Body.Kind.FUNCTION) {
                if (!b.usesThis) { b.usesThis = true; changed = true }
                b = b.parent!!
                continue
            }
            var c = b.cls ?: decline("instance out of reach")
            while (c !== owner) {
                if (c.inner) { c = c.outer as SourceClass; continue }
                if (c.home == null) decline("instance out of reach")
                val made = classBodies.getValue(c)
                if (made.early != null) {
                    if (made.early === owner) decline("instance used before super constructor")
                    useOuter(made.early!!, b)
                    b = made.parent!!
                    while (b.kind != Body.Kind.METHOD || b.cls !== made.early) b = b.parent!!
                    break
                }
                if (!c.needsThis) { c.needsThis = true; changed = true }
                b = classBodies.getValue(c).parent!!
                break
            }
            if (c === owner) return
        }
    }

    // ---- declarations ----

    private fun params(f: Frame, b: Body, constructs: SourceClass?) {
        f.receiver?.let { homes[it] = b }
        for (l in f.params) homes[l] = b
        before(constructs) { for (e in f.defaults.values) walk(e, b) }
    }

    /** Walks a function. The defaults of a constructor of [constructs] run before the instance is there. */
    private fun frame(f: Frame?, b: Body, constructs: SourceClass? = null) {
        if (f == null) return
        val saved = suspension
        suspension = Suspension(null)
        params(f, b, constructs)
        suspension = Suspension(f.takeIf { it.suspends })
        f.body?.let { walk(it, b) }
        suspension = saved
    }

    private fun function(f: FunctionSymbol, b: Body) {
        val constructs = if (f.isConstructor) f.owner as? SourceClass else null
        frame(f.frame, b, constructs)
        before(constructs) { f.delegation?.let { walk(it, b) } }
    }

    private fun property(p: PropertySymbol, c: SourceClass?, init: Body) {
        val parent = c?.let { classBodies[it] }
        if (c == null) {
            p.initial?.let { walk(it, init) }
            p.delegateField?.initial?.let { walk(it, init) }
        }
        frame(p.getterFrame, Body(Body.Kind.METHOD, parent, c))
        frame(p.setterFrame, Body(Body.Kind.METHOD, parent, c))
    }

    private fun members(c: SourceClass, home: Body?) {
        val own = if (home == null) Body(Body.Kind.CLASS, null, c) else body(Body.Kind.CLASS, home, c)
        classBodies[c] = own
        before(null) { members(c, home, own) }
    }

    private fun members(c: SourceClass, home: Body?, own: Body) {
        fun method() = Body(Body.Kind.METHOD, own, c)
        val init = method()
        c.initFrame?.let { frame(it, init, c) }
        before(c) { c.superCall?.let { walk(it, init) } }
        before(c.takeIf { !it.isObject }) { for ((_, field) in c.delegates) if (field.param == null) walk(field.initial!!, init) }
        for (f in c.constructors) if (!f.primary) function(f, method())
        for (f in c.writtenFunctions) function(f, method())
        for (p in c.allDeclaredProperties) property(p, c, init)
        val static = method()
        for (e in c.entries) e.initial?.let { walk(it, static) }
        for (k in c.entryClasses.values) members(k, null)
        if (home != null) for (k in c.nestedList) members(k, own)
    }

    private fun declare(c: SourceClass, b: Body) {
        if (c in classBodies) return
        members(c, b)
    }

    // ---- expressions ----

    private fun walk(all: List<Expr>, b: Body) { for (e in all) walk(e, b) }
    private fun walk(all: Array<Expr?>, b: Body) { for (e in all) if (e != null) walk(e, b) }

    private fun walk(expr: Expr, b: Body) {
        if (expr !is ArrayOf && settled(expr.type).hasEmptyArray()) decline("array of Nothing")
        when (val e = expr.real) {
            is Const, is ObjectRef, is Jump -> Unit
            is NoMatch -> e.subject?.let { walk(it, b) }
            is GetLocal -> use(e.local, b)
            is SetLocal -> {
                walk(e.value, b)
                if (e.declares) homes[e.local] = b else {
                    use(e.local, b)
                    if (point != null && !within(e.local.owner as Frame, point!!)) e.local.crossed = true
                }
            }
            is ThisRef -> if (!e.owner.isObject) useThis(b, e.owner)
            is SuperRef -> if (!e.owner.isObject) useThis(b, e.owner)
            is GetProp -> { if (e.prop.isCoroutineContext) suspension.check(emptyList()); e.dispatch?.let { walk(it, b) }; e.contexts.forEach { walk(it, b) }; e.receiver?.let { walk(it, b) } }
            is SetProp -> { e.dispatch?.let { walk(it, b) }; e.contexts.forEach { walk(it, b) }; e.receiver?.let { walk(it, b) }; walk(e.value, b) }
            is GetField -> e.dispatch?.let { walk(it, b) }
            is SetField -> { e.dispatch?.let { walk(it, b) }; walk(e.value, b) }
            is Call -> {
                val holds = e.fn.name == "withLock" && e.fn.pack == "kotlin/concurrent"
                if (holds) suspension.locks++
                call(e, b)
                if (holds) suspension.locks--
            }
            is New -> {
                e.outer?.let { walk(it, b) }
                val init = e.args.getOrNull(1)?.real
                if (init is LambdaExpr && isArray(e.ctor.owner!!)) { walk(e.args[0]!!, b); inPlace(init.frame, b); return }
                walk(e.args, b)
                (e.ctor.owner as? SourceClass)?.let { c ->
                    if (c.home != null && !(c.inner && c.outer != null)) {
                        if (c.anonymous) declare(c, b)
                        edges.add(b to c)
                    }
                }
            }
            is ArrayOf -> walk(e.items, b)
            is Block -> walk(e.body, b)
            is If -> { walk(e.condition, b); walk(e.then, b); e.otherwise?.let { walk(it, b) } }
            is Loop -> { e.test?.let { if (!e.postTest) walk(it, b) }; walk(e.body, b); e.step?.let { walk(it, b) }; if (e.postTest) walk(e.test!!, b) }
            is Return -> e.value?.let { walk(it, b) }
            is Throw -> walk(e.value, b)
            is Try -> {
                walk(e.body, b)
                for (c in e.catches) { homes[c.local] = b; walk(c.body, b) }
                e.finally?.let { walk(it, b) }
            }
            is Is -> walk(e.value, b)
            is Cast -> walk(e.value, b)
            is NotNull -> walk(e.value, b)
            is Concat -> walk(e.parts, b)
            is Not -> walk(e.value, b)
            is Logic -> { walk(e.left, b); walk(e.right, b) }
            is Equals -> { walk(e.left, b); walk(e.right, b) }
            is Compare -> { walk(e.left, b); walk(e.right, b) }
            is Step -> walk(e.value, b)
            is Discard -> walk(e.value, b)
            is LambdaExpr -> lambda(e, b)
            is FunctionRef -> { e.bound?.let { walk(it, b) }; if (e.fn.frame?.isLocalFunction == true) edges.add(b to e.fn) }
            is PropertyRef -> e.bound?.let { walk(it, b) }
            is SamWrap -> walk(e.value, b)
            is SuspendWrap -> walk(e.value, b)
            is HeldOnce -> walk(e.value, b)
            is SamOrLambda -> walk(e.value, b)
            is ClassLit -> e.value?.let { walk(it, b) }
            is DeclareClass -> declare(e.symbol, b)
            is DeclareFunction -> {
                val own = body(Body.Kind.FUNCTION, b, b.cls)
                functionBodies[e.fn] = own
                function(e.fn, own)
            }
            is Qualifier, is Deferred -> decline("expression left unresolved")
        }
    }

    private fun lambda(e: LambdaExpr, b: Body) {
        if (e.frame.returnsOut) decline("return from a lambda that is not inlined")
        val own = body(Body.Kind.LAMBDA, b, b.cls)
        lambdaBodies[e] = own
        frame(e.frame, own)
    }

    /**
     * The lambda around this code that runs as part of a suspension point. The
     * coroutine saved its variables before the point, so one that this code
     * assigns has to be shared.
     */
    private var point: Frame? = null

    private fun within(f: Frame, outer: Frame): Boolean = generateSequence(f) { it.parent }.any { it === outer }

    /** Walks a lambda whose code replaces its call. It suspends where the code around it can, unless something may keep it for later. */
    private fun inPlace(f: Frame, b: Body, kept: Boolean = false, point: Boolean = false) {
        if (f.suspends || kept) {
            val saved = this.point
            if (point) this.point = f
            frame(f, b)
            this.point = saved
            return
        }
        params(f, b, null)
        f.body?.let { walk(it, b) }
    }

    private fun call(e: Call, b: Body) {
        val plan = inliner.plan(e)
        if (e.fn.isSuspend) suspension.call(e)
        // A call of an inlined parameter is no use of its value.
        val callee = e.dispatch
        if (callee is GetLocal && callee.local.inlineable && e.fn.owner is FunctionClass && homes[callee.local] === b) Unit
        else callee?.let { walk(it, b) }
        e.receiver?.let { walk(it, b) }
        for ((i, a) in e.args.withIndex()) {
            val x = a?.real ?: continue
            if (plan?.inlined?.get(i) == true) {
                if (x is LambdaExpr) { inPlace(x.frame, b, e.fn.params[i].crossinline, e.fn.isIntercepted || e.fn.isSuspend && e.fn.params[i].crossinline); continue }
                if (x is GetLocal && homes[x.local] === b) continue
            }
            walk(x, b)
        }
        if (e.fn.frame?.isLocalFunction == true) edges.add(b to e.fn)
    }
}

internal fun isArray(c: ClassSymbol) = c.id.endsWith("Array") && (c.id == "kotlin/Array" || c.id in primitiveArrays)
