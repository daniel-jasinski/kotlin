package org.jetbrains.kotlin.direct

private const val RUNTIME = "androidx/compose/runtime"
internal const val COMPOSABLE_FUNCTION = "$RUNTIME/internal/ComposableFunction"

/** How many parameters one word of a composable function describes, and how many defaults one of its masks. */
internal const val SLOTS = 10
internal const val MASK = 31

/** How many words tell a composable function what its caller knows about [slots] parameters. */
internal fun changeWords(slots: Int): Int = maxOf(1, (slots + SLOTS - 1) / SLOTS)

/** What the annotations [names] of a composable function or getter ask of the code for it. */
internal class Composition(private val names: Collection<String> = emptyList()) {
    val restarts = "$RUNTIME/NonRestartableComposable" !in names
    val skips = "$RUNTIME/NonSkippableComposable" !in names
    val remembers = "$RUNTIME/DontMemoize" !in names

    /** Only reads the composition, and puts no groups in it. */
    val reads = "$RUNTIME/ReadOnlyComposable" in names

    /** Makes its groups itself. */
    val explicit = "$RUNTIME/ExplicitGroupsComposable" in names

    /** The function with the parameters for the composer and what comes with it, and the parameters of the source. */
    @Volatile
    var full: FunctionSymbol? = null
    var given: List<Param> = emptyList()

    /** The function that gives the parameters their defaults and calls this one, which others can override. */
    @Volatile
    var defaults: FunctionSymbol? = null

    /** Whether the function only gives another one its defaults. */
    var forwards = false

    /** The same for another function. */
    fun copy(): Composition = Composition(names)

    companion object {
        fun of(names: Collection<String>): Composition? = if (COMPOSABLE in names) Composition(names) else null
        fun of(annotations: List<AnnotationData>): Composition? = if (annotations.any { it.name == COMPOSABLE }) Composition(annotations.map { it.name }) else null
    }
}

/** How many parameters of a composable function its words describe. The instance comes last. */
internal fun slots(f: CallableSymbol, given: List<Param>): Int = given.size + (if (f.receiver != null) 1 else 0) + if (f.owner == null || f.isStatic || f.owner is FunctionClass) 0 else 1

/** Whether the defaults of a composable function are in a function of their own, because others can override this one. */
internal val CallableSymbol.defaultsApart: Boolean get() =
    this is FunctionSymbol && composition != null && modality != Modality.FINAL && !isOverride && visibility != Visibility.LOCAL && owner !is FunctionClass && params.any { it.default }

/** A copy of [f] that nothing overrides, and that gives its parameters their defaults. */
private fun withDefaults(f: FunctionSymbol): FunctionSymbol = FunctionSymbol(f.name).also { n ->
    n.owner = f.owner; n.pack = f.pack; n.origin = f.origin; n.visibility = f.visibility; n.jvmOwner = f.jvmOwner; n.typeParams = f.typeParams
    n.receiver = f.receiver; n.contexts = f.contexts; n.file = f.file; n.node = f.node; n.scope = f.scope; n.result = f.result
    n.params = f.params.map { p -> Param(p.name, p.type, p.default, p.vararg, p.crossinline, p.noinline).also { it.node = p.node; it.expected = p.expected; it.silent = p.silent } }
    n.composition = f.composition!!.copy().also { it.forwards = true }
}

/** The function that gives the defaults for the function [f] of the module. */
internal fun defaultsOf(f: FunctionSymbol): FunctionSymbol = f.composition!!.let { c -> c.defaults ?: synchronized(c) { c.defaults ?: withDefaults(f).also { c.defaults = it } } }

/** The static method of a class of its own by which other modules call [defaultsOf] a function. The instance and the receivers come last. */
internal fun defaultsMethod(f: FunctionSymbol): FunctionSymbol = FunctionSymbol(f.name + "\$default").also { n ->
    val owner = f.owner!!
    n.pack = f.pack; n.origin = f.origin; n.visibility = f.visibility; n.isStatic = true; n.jvmOwner = owner.jvmName + "\$ComposeDefaultImpls"
    n.typeParams = owner.params + f.typeParams; n.result = f.result; n.file = f.file
    fun given(p: Param) = Param(p.name, p.type, p.default, p.vararg, p.crossinline, p.noinline)
    n.params = f.params.drop(f.contexts).map(::given) + Param("\$this", owner.plain(false)) + f.params.take(f.contexts).map(::given) + listOfNotNull(f.receiver?.let { Param("\$receiver", it) })
    n.composition = f.composition!!.copy()
}

/** How many words say which parameters take their default. */
internal fun masks(given: List<Param>, contexts: Int): Int = if (given.none { it.default }) 0 else (given.size - contexts + MASK - 1) / MASK

/** The descriptors of what the JVM passes to a composable function besides what the source [given] has. */
internal fun composedDesc(f: CallableSymbol, given: List<Param>): String = "L$COMPOSER_CLASS;" + "I".repeat(changeWords(slots(f, given)) + if (f.defaultsApart) 0 else masks(given, f.contexts))

/** The parts of the Compose runtime that compiled code calls, and the code for those calls. */
internal class ComposeRuntime(private val library: Library) {
    private val composer = library.classOrNull(COMPOSER_CLASS)!!
    private val composerType: Type = composer.plain(false)
    val givenComposer: Type = composer.plain(true)
    private val scope = library.classOrNull("$RUNTIME/ScopeUpdateScope") ?: decline("missing class ScopeUpdateScope")
    val scopeType: Type = scope.plain(true)

    private fun find(name: String, vararg types: Type): FunctionSymbol? = composer.functions(name).singleOrNull { f -> f.params.map { it.type } == types.toList() }
    private fun need(name: String, vararg types: Type): FunctionSymbol = find(name, *types) ?: decline("Compose runtime without $name")
    private fun top(name: String, pack: String = RUNTIME): FunctionSymbol? = library.packageScope(pack).functions(name).singleOrNull()
    private fun <T> late(make: () -> T) = lazy(LazyThreadSafetyMode.PUBLICATION, make)

    private val startRestart by late { need("startRestartGroup", Builtins.int) }
    private val endRestart by late { need("endRestartGroup") }
    private val startReplace by late { find("startReplaceGroup", Builtins.int) ?: need("startReplaceableGroup", Builtins.int) }
    private val endReplace by late { find("endReplaceGroup") ?: need("endReplaceableGroup") }
    private val startMovable by late { need("startMovableGroup", Builtins.int, Builtins.anyOrNull) }
    private val endMovable by late { need("endMovableGroup") }
    private val joinKey by late { need("joinKey", Builtins.anyOrNull, Builtins.anyOrNull) }
    private val skipToGroupEnd by late { need("skipToGroupEnd") }
    private val shouldExecute by late { find("shouldExecute", Builtins.boolean, Builtins.int) }
    private val startDefaults by late { need("startDefaults") }
    private val endDefaults by late { need("endDefaults") }
    private val rememberedValue by late { need("rememberedValue") }
    private val updateRememberedValue by late { need("updateRememberedValue", Builtins.anyOrNull) }
    private val changedAny by late { need("changed", Builtins.anyOrNull) }
    private val changedInstance by late { need("changedInstance", Builtins.anyOrNull) }
    private val changedPrimitive by late { composer.functions("changed").filter { it.params[0].type != Builtins.anyOrNull }.associateBy { it.params[0].type } }
    private val currentMarker by late { composer.properties("currentMarker").singleOrNull() }
    private val endToMarker by late { find("endToMarker", Builtins.int) }
    private val updateScope by late { scope.functions("updateScope").single() }
    private val updateChangedFlags by late { top("updateChangedFlags") }
    private val cache by late { top("cache") ?: decline("Compose runtime without cache") }
    private val lambdaInstance by late { top("composableLambdaInstance", "$RUNTIME/internal") ?: decline("Compose runtime without composableLambdaInstance") }
    private val lambda by late { top("composableLambda", "$RUNTIME/internal") ?: decline("Compose runtime without composableLambda") }
    private val rememberLambda by late { top("rememberComposableLambda", "$RUNTIME/internal") }

    /** Whether code can leave groups that only the runtime library knows. */
    val hasMarkers: Boolean by late { currentMarker != null && endToMarker != null }

    /** Whether what a caller knows about the parameters stays true when the function runs again. */
    val keepsFlags: Boolean get() = updateChangedFlags != null

    // ---- symbols ----

    /** The function that the JVM sees in place of the composable function [f]. */
    fun full(f: FunctionSymbol): FunctionSymbol {
        val c = f.composition!!
        return c.full ?: synchronized(c) { c.full ?: make(f, c).also { c.full = it } }
    }

    private fun make(f: FunctionSymbol, c: Composition): FunctionSymbol {
        c.given = f.params
        (f.owner as? FunctionClass)?.let { o ->
            // The object that keeps a composable lambda implements no function of 22.
            if (o.packs || o.inputs == 22) decline("large composable function type")
            return library.classOrNull("kotlin/Function${o.inputs}")!!.functions("invoke").single()
        }
        val apart = f.defaultsApart
        // An older plugin left the defaults of a function that others can override to all of them.
        if (f.isOverride) for (i in f.params.indices) f.defaultSource(i)?.symbol?.let { if (it.origin == Origin.KOTLIN && it.composition != null) libraryDefaults(it) }
        val given = f.params
        val all = given.map { p -> Param(p.name, p.type, false, p.vararg, p.crossinline, p.noinline).also { it.notes = p.notes; it.silent = p.silent; it.local = p.local } } +
            Param("\$composer", givenComposer) + List(changeWords(slots(f, given))) { Param(numbered("\$changed", it), Builtins.int) } +
            List(if (apart) 0 else masks(given, f.contexts)) { Param(numbered("\$default", it), Builtins.int) }
        // Nothing but its own code can see a local function.
        if (f.visibility == Visibility.LOCAL) return f.also { it.params = all }
        val n = FunctionSymbol(f.name)
        n.owner = f.owner; n.pack = f.pack; n.origin = f.origin; n.visibility = f.visibility; n.modality = f.modality
        n.typeParams = f.typeParams; n.receiver = f.receiver; n.isStatic = f.isStatic; n.contexts = f.contexts; n.isInline = f.isInline
        n.jvmName = f.jvmName; n.explicitName = f.explicitName; n.jvmDesc = f.jvmDesc; n.body = f.body; n.jvmOwner = f.jvmOwner; n.inlineOnly = f.inlineOnly
        n.file = f.file; n.node = f.node; n.result = f.result; n.traits = f.traits; n.notes = f.notes; n.isOverride = f.isOverride; n.published = f.published
        n.params = all
        n.frame = f.frame
        return n
    }

    /** What gives the function [f] of a library its defaults. */
    fun libraryDefaults(f: FunctionSymbol): FunctionSymbol {
        val c = f.composition!!
        return c.defaults ?: synchronized(c) { c.defaults ?: makeDefaults(f).also { c.defaults = it } }
    }

    private fun makeDefaults(f: FunctionSymbol): FunctionSymbol {
        val own = raw(f.desc())
        if (f.modality != Modality.ABSTRACT) {
            // The class has a method for callers that do not know whether others can override the function.
            val desc = own.replace(")", "I".repeat(masks(f.params, f.contexts)) + ")")
            val name = compiled(f.jvmOwner, f.binaryName().substringBefore('-'), desc)
            return withDefaults(f).also { it.jvmName = name; it.explicitName = true; it.jvmDesc = desc; it.body = f.body }
        }
        val n = defaultsMethod(f)
        val descs = paramDescs(own)
        val given = descs.take(f.contexts + (if (f.receiver != null) 1 else 0))
        val inputs = given.size + f.params.size - f.contexts
        n.jvmDesc = "(" + descs.subList(given.size, inputs).joinToString("") + "L${f.jvmOwner};" + given.joinToString("") + composedDesc(n, n.params) + ")" + own.substringAfter(')')
        n.jvmName = compiled(n.jvmOwner, n.name, n.jvmDesc!!)
        n.explicitName = true
        n.origin = Origin.KOTLIN
        return n
    }

    /** The name of a method of the library class [owner], which can end with a hash. */
    private fun compiled(owner: String, name: String, desc: String): String =
        library.classFile(owner)?.methods?.singleOrNull { it.name.substringBefore('-') == name && it.desc == raw(desc) }?.name ?: decline("missing default method")

    fun numbered(name: String, i: Int): String = if (i == 0) name else name + i

    /** The getter of a composable property as a function. */
    fun getter(p: PropertySymbol): FunctionSymbol = synchronized(p.composition!!) { getters.getOrPut(p) { asFunction(p) } }
    private val getters = java.util.concurrent.ConcurrentHashMap<PropertySymbol, FunctionSymbol>()

    private fun asFunction(p: PropertySymbol): FunctionSymbol = FunctionSymbol(p.name).also { f ->
        f.owner = p.owner; f.pack = p.pack; f.origin = p.origin; f.modality = p.modality; f.visibility = p.visibility; f.receiver = p.receiver; f.typeParams = p.typeParams
        f.contexts = p.contexts; f.params = p.contextParams
        f.jvmName = p.getter!!.name; f.explicitName = true; f.jvmDesc = p.getter!!.desc ?: getterDesc(p); f.jvmOwner = p.jvmOwner; f.body = p.body ?: p.owner?.jvmName; f.isInline = p.isInline || p.inlineOnly
        f.composition = p.composition; f.result = p.type; f.file = p.file; f.frame = p.getterFrame; f.isOverride = p.isOverride
    }

    /** The mark of a class that says when the program runs whether it is stable. */
    fun mark(c: ClassSymbol): Expr = GetProp(PropertySymbol(STABLE_FIELD).also {
        it.owner = c; it.origin = Origin.JAVA; it.isStatic = true; it.type = Builtins.int
        it.hasField = true; it.fieldStatic = true; it.fieldName = STABLE_FIELD; it.fieldDesc = "I"; it.fieldOwner = c.jvmName; it.jvmOwner = c.jvmName
    }, null, null, Builtins.int)

    // ---- code ----

    fun get(l: Local): Expr = GetLocal(l, l.type)

    /** The composer that a parameter holds. Nothing checks that it is there. */
    fun on(composer: Local): Expr = GetLocal(composer, composerType)
    fun int(i: Int): Expr = Const(i, Builtins.int)
    fun declare(l: Local, value: Expr): Expr = SetLocal(l, value, declares = true)
    fun unit(all: List<Expr>): Expr = Block(all, Builtins.unit)
    fun call(f: FunctionSymbol, on: Expr?, vararg args: Expr, type: Type = f.result, types: List<Type> = emptyList()): Expr =
        Call(f, on, null, arrayOf(*args), type, types).also { c -> c.paramTypes = f.params.map { it.type } }

    private fun operator(type: Type, name: String) = late { type.classType!!.symbol.functions(name).single() }
    private val and by operator(Builtins.int, "and")
    private val or by operator(Builtins.int, "or")
    private val xor by operator(Builtins.int, "xor")
    private val shl by operator(Builtins.int, "shl")
    private val shr by operator(Builtins.int, "shr")
    private val either by operator(Builtins.boolean, "or")
    fun and(a: Expr, bits: Int): Expr = call(and, a, int(bits))
    fun or(a: Expr, b: Expr): Expr = call(or, a, b)
    fun xor(a: Expr, bits: Int): Expr = call(xor, a, int(bits))

    /** Moves the bits for the slot [from] to those for the slot [to] of another word. */
    fun move(a: Expr, from: Int, to: Int): Expr = (to % SLOTS - from % SLOTS).let { if (it == 0) a else if (it > 0) call(shl, a, int(it * 3)) else call(shr, a, int(-it * 3)) }

    /** Both tests run, because each has its place in the composition. */
    fun either(a: Expr, b: Expr): Expr = call(either, a, b)
    fun isZero(a: Expr): Expr = Equals(a, int(0), identity = false, negated = false)
    fun isSet(a: Expr): Expr = Equals(a, int(0), identity = false, negated = true)
    fun isEqual(a: Expr, b: Int, not: Boolean = false): Expr = Equals(a, int(b), identity = false, negated = not)

    fun startReplace(c: Local, key: Int) = call(startReplace, on(c), int(key))
    fun endReplace(c: Local) = call(endReplace, on(c))
    fun startRestart(c: Local, key: Int) = call(startRestart, on(c), int(key))
    fun startMovable(c: Local, key: Int, value: Expr) = call(startMovable, on(c), int(key), value)
    fun endMovable(c: Local) = call(endMovable, on(c))
    fun joinKey(c: Local, a: Expr, b: Expr) = call(joinKey, on(c), a, b)
    fun skipToGroupEnd(c: Local) = call(skipToGroupEnd, on(c))
    fun startDefaults(c: Local) = call(startDefaults, on(c))
    fun endDefaults(c: Local) = call(endDefaults, on(c))
    private fun flag(c: Local, name: String): Expr = GetProp(composer.properties(name).singleOrNull() ?: decline("Compose runtime without $name"), on(c), null, Builtins.boolean)
    fun defaultsInvalid(c: Local): Expr = flag(c, "defaultsInvalid")
    fun marker(c: Local): Expr = GetProp(currentMarker!!, on(c), null, Builtins.int)
    fun endToMarker(c: Local, marker: Local): Expr = call(endToMarker!!, on(c), get(marker))

    /** Whether the code runs, by whether its parameters are [different]. An older runtime library cannot pause. */
    fun runs(c: Local, different: Expr, word: Local): Expr =
        shouldExecute?.let { call(it, on(c), different, and(get(word), 1)) } ?: Logic(false, different, Not(flag(c, "skipping")))

    /** Asks the composer whether [value] is another one than last time: another object if it is not [same] otherwise, or an unequal one. */
    fun changed(c: Local, value: Expr, same: Boolean): Expr = call(changedPrimitive[value.type] ?: if (same) changedInstance else changedAny, on(c), value)

    fun updated(word: Expr): Expr = updateChangedFlags?.let { call(it, null, word) } ?: word

    /** Ends the group of a function and tells the composition how to run it [again]. */
    fun endRestart(c: Local, frame: Frame, again: Expr): Expr {
        val kept = Local("\$scope", scopeType, false).also { it.owner = frame }
        val present = scopeType.with(false)
        return unit(listOf(
            declare(kept, call(endRestart, on(c))),
            If(Equals(get(kept), Const(null, scopeType), identity = false, negated = true), call(updateScope, Cast(get(kept), present, false, present), again), null, Builtins.unit),
        ))
    }

    /** Gives the value that [make] gave the last time, unless there is none or it is [invalid]. */
    fun cached(c: Local, invalid: Expr?, make: Expr, frame: Frame): Expr {
        val old = Local("\$old", Builtins.anyOrNull, false).also { it.owner = frame }
        val new = Local("\$new", make.type, false).also { it.owner = frame }
        val companion = composer.companion!!
        val empty = GetProp(companion.properties("Empty").single(), ObjectRef(companion), null, Builtins.any)
        val isEmpty = Equals(get(old), empty, identity = true, negated = false)
        val fresh = Block(listOf(declare(new, make), call(updateRememberedValue, on(c), get(new)), get(new)), make.type)
        val test = if (invalid == null) isEmpty else {
            val before = Local("\$invalid", Builtins.boolean, false).also { it.owner = frame }
            return Block(listOf(declare(before, invalid), declare(old, call(rememberedValue, on(c))), If(Logic(false, get(before), isEmpty), fresh, Cast(get(old), make.type, false, make.type), make.type)), make.type)
        }
        return Block(listOf(declare(old, call(rememberedValue, on(c))), If(test, fresh, Cast(get(old), make.type, false, make.type), make.type)), make.type)
    }

    /** The same for the code of a `remember`. */
    fun cache(c: Local, invalid: Expr?, calculation: Expr, type: Type): Expr =
        Call(cache, null, on(c), arrayOf(invalid ?: Const(false, Builtins.boolean), calculation), type, listOf(type)).also { it.paramTypes = listOf(Builtins.boolean, calculation.type); it.receiverType = composerType }

    /** Makes the object for a composable lambda, which the composition keeps if there is one. It [changes] if the code captures something. */
    fun lambda(c: Local?, key: Int, changes: Boolean, e: Expr, wanted: Type): Expr {
        val tracked = Const(changes, Builtins.boolean)
        if (c == null) return call(lambdaInstance, null, int(key), tracked, e, type = wanted)
        val remembering = rememberLambda ?: return call(lambda, null, on(c), int(key), tracked, e, type = wanted)
        // All but the code are constants.
        return call(full(remembering), null, int(key), tracked, e, on(c), int(54), type = wanted)
    }

    fun functionType(inputs: List<Type>, result: Type): ClassType = ClassType(library.classOrNull("kotlin/Function${inputs.size}") ?: decline("large composable lambda"), (inputs + result).map { Arg(Variance.INV, it) }, false)
}
