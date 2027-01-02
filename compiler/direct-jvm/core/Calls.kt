package org.jetbrains.kotlin.direct

class LocalScope(parent: Scope) : Scope(parent) {
    val variables = HashMap<String, Local>(4)
    val functions = HashMap<String, ArrayList<FunctionSymbol>>(0)
    val classes = HashMap<String, SourceClass>(0)
    override fun classifier(name: String): Any? = classes[name]
}

/** The receiver of an extension or of a lambda with receiver. */
class ReceiverScope(val local: Local, val label: String?, parent: Scope) : Scope(parent)

/** The context parameters of a function or lambda. A receiver of the same function has the scope around this one. */
class ContextScope(val locals: List<Local>, parent: Scope) : Scope(parent)

class CallArg(val name: String?, val spread: Boolean, var expr: Expr, val trailing: Boolean = false, val node: Int = -1) {
    // Each use of a value captures its projections anew, so that two of one type have nothing to do with each other.
    init { apart(expr.type).let { if (it !== expr.type) expr.type = it } }

    /** Whether this is an array with elements for [p]. After a name the star can be left out. */
    fun spreads(p: Param): Boolean = p.vararg != null && (spread || name != null)
}

class Candidate(
    val fn: FunctionSymbol, val owner: ClassType?, val dispatch: Expr?, val receiver: Expr?, val viaSuper: Boolean = false,
    /** The value whose `invoke` this is, already part of [dispatch]. */
    val invoke: Boolean = false,
    /** The alias that names the class of a constructor. */
    val alias: AliasSymbol? = null,
    /** Whether the `invoke` is an extension. */
    val outer: Boolean = false,
)

/** The steps of a name lookup, innermost first. Those of the [locals] come before all others. */
internal class Tower(val locals: List<CallResolver.Step>, val outer: List<CallResolver.Step>) {
    val steps = ArrayList<CallResolver.Step>(locals.size + outer.size).also { it.addAll(locals); it.addAll(outer) }
}

/** A candidate with its arguments matched to parameters and its type parameters replaced by variables. */
class Applied(
    val candidate: Candidate, val slots: IntArray, val vars: List<InferVar>, val subst: Subst, val paramTypes: List<Type>, val defaults: Boolean,
    val typeArgs: List<Type>, val contexts: List<Expr>, private val file: SourceFile,
) {
    /** Only the chosen candidate needs its result, which can depend on the very body that has the call. */
    val result: Type by lazy(LazyThreadSafetyMode.NONE) {
        val type = subst(file.module.pairs?.result(candidate.fn, file) ?: candidate.fn.result)
        val alias = candidate.alias
        // K2 does not say so for an annotation.
        if (alias == null || type !is ClassType || type.symbol.kind == ClassKind.ANNOTATION) type
        else ClassType(type.symbol, type.args, type.nullable, type.ext, Written(alias, alias.params.indices.map { Arg(Variance.INV, typeArgs[it]) }, false, type.notes), type.contexts)
    }
}

private val NO_VARIABLES = ArrayList<InferVar>(0)

/** Stands for `_` among the type arguments of a call. */
internal val INFERRED: Type = InferVar(TypeParam("_", Variance.INV)).type

/** Overload resolution and type inference for the calls of one body. */
abstract class CallResolver(val module: Module, val file: SourceFile) {
    val infer = Infer()
    protected val ast = file.ast
    protected val library = module.library
    protected var flow = Flow.START
    protected lateinit var scope: Scope
    protected lateinit var frame: Frame

    /** A lambda or reference argument that waits for its parameter type. */
    protected inner class Postponed(val expr: Deferred, val wanted: Type, val scope: Scope, val flow: Flow, val inlined: Boolean, val inPlace: Boolean, val call: Any, val promises: Boolean) {
        val frame = this@CallResolver.frame
    }

    protected val postponed = ArrayList<Postponed>()

    /** Whether the code is in a lambda whose result has a type around a type variable of the call. */
    protected var promised = false

    /** Checks that wait until every type variable has its type. */
    private val afterwards = ArrayList<() -> Unit>()
    protected fun later(check: () -> Unit) { afterwards.add(check) }
    protected val open = ArrayList<InferVar>()

    protected abstract fun lambda(n: Int, inputs: List<Type>?, receiver: Boolean, contexts: Int, result: Type?, inlined: Boolean, inPlace: Boolean, kind: LambdaKind?): LambdaExpr
    protected abstract fun reference(n: Int, wanted: Type?): Expr?

    /** How a reference can stand where a type is asked for. */
    protected enum class Fit { NOT, AS_IS, IGNORES_RESULT, RESHAPED }
    /** Whether only one function or property that the reference [n] can name suits the type. */
    protected abstract fun single(n: Int, wanted: Type): Boolean
    protected abstract fun fits(n: Int, wanted: Type): Boolean
    protected abstract fun fit(n: Int, wanted: Type): Fit
    protected abstract fun convert(e: Expr, to: Type): Expr?
    protected abstract fun implicitThis(s: Scope): Expr?

    /** An extension property read on [receiver], or null when it does not accept that receiver. */
    protected abstract fun extensionValue(p: PropertySymbol, receiver: Expr): Expr?
    protected abstract fun readProperty(p: PropertySymbol, owner: ClassType?, dispatch: Expr?, receiver: Expr?, called: Boolean = false): Expr
    protected abstract fun readLocal(l: Local): Expr

    protected abstract fun callee(l: Local): Expr
    protected abstract fun canSee(s: CallableSymbol, dispatch: Expr?, visibility: Visibility = s.visibility): Boolean

    // ---- receivers and members ----

    /** The class types whose members a value of the type has. */
    fun memberTypes(t: Type): List<ClassType> = when (t) {
        is ClassType -> listOf(t)
        is FlexType -> memberTypes(t.lower)
        is ParamType -> t.param.bounds.flatMap { memberTypes(it) }.distinct()
        is CapturedType -> memberTypes(t.upper) + if (t.arg.variance == Variance.IN) emptyList() else emptyList()
        is InterType -> t.parts.flatMap { memberTypes(it) }.distinct()
        is LitType -> listOf(t.default() as ClassType)
        is VarType -> decline("receiver type is not inferred")
    }

    protected fun <S : CallableSymbol> members(t: Type, name: String, find: (ClassSymbol, String) -> List<Member<S>>): List<Pair<S, ClassType>> {
        if (t is ClassType && find(t.symbol, name).isEmpty()) return emptyList()
        val types = memberTypes(t)
        val result = ArrayList<Pair<S, ClassType>>()
        fun out(type: ClassType) = type.symbol.origin == Origin.JAVA && !module.visible(type.symbol, scope, file)
        val unseen = types.any(::out)
        if (unseen && types.size > 1) decline("member of an invisible class")
        for (type in types) {
            val subst = substOf(type)
            for (m in find(type.symbol, name)) {
                if (m.symbol.hidden) continue
                val found = m.symbol to subst(m.owner) as ClassType
                val same = result.firstOrNull { it.first === m.symbol }
                if (same != null) {
                    val (a, b) = listOf(same, found).map { (s, o) -> substOf(o)(if (s is PropertySymbol) s.type else (s as FunctionSymbol).result) }
                    if (a != b && !infer.check { infer.sub(a, b) } && !infer.check { infer.sub(b, a) }) decline("member of a class with two sets of arguments")
                    continue
                }
                if (unseen) decline("member of an invisible class")
                result.add(found)
            }
        }
        if (types.size > 1 && result.size > 1) {
            // The same member through two parts of an intersection: keep the overriding one, then the one with the narrower result.
            val kept = result.filter { (s, _) -> result.none { (o, _) -> o !== s && o.owner !== s.owner && o.owner!!.ancestry.containsKey(s.owner!!) && sameShape(o, s) } }
            return kept.filterIndexed { i, a -> kept.withIndex().none { (j, b) -> i != j && sameMember(b, a) && narrower(b, a) && (!narrower(a, b) || j < i) } }
        }
        return result
    }

    private fun sameShape(a: CallableSymbol, b: CallableSymbol) = a !is FunctionSymbol || b is FunctionSymbol && a.params.size == b.params.size

    private fun sameMember(a: Pair<CallableSymbol, ClassType>, b: Pair<CallableSymbol, ClassType>): Boolean {
        val (f, x) = a
        val (g, y) = b
        return if (f is FunctionSymbol) g is FunctionSymbol && f.typeParams.isEmpty() && overrides(f, substOf(x), g, substOf(y))
        else f.typeParams.isEmpty() && overridesProperty(f as PropertySymbol, substOf(x), g as PropertySymbol, substOf(y)) && f.isVar == g.isVar
    }

    private fun narrower(a: Pair<CallableSymbol, ClassType>, b: Pair<CallableSymbol, ClassType>): Boolean {
        fun result(m: Pair<CallableSymbol, ClassType>) = substOf(m.second)(m.first.let { if (it is FunctionSymbol) it.result else (it as PropertySymbol).type })
        return infer.check { infer.sub(result(a), result(b)) }
    }

    /** Whether code has to look for null before it uses a member. */
    protected fun mayBeNull(t: Type): Boolean = if (t is FlexType) admitsNull(t.lower) && t.lower !is ParamType else admitsNull(t)

    /** The static members of [c] that the code can see. */
    protected fun staticFunctions(c: ClassSymbol, name: String): List<FunctionSymbol> = c.staticFunctions(name).filter { canSee(it, null) }.also { if (it.isNotEmpty()) shown(c) }
    protected fun staticProperties(c: ClassSymbol, name: String): List<PropertySymbol> = c.staticProperties(name).filter { canSee(it, null) }.also { if (it.isNotEmpty()) shown(c) }

    private fun shown(c: ClassSymbol) { if (c.origin == Origin.JAVA && !module.visible(c, scope, file)) decline("static member of an invisible class") }

    protected fun memberFunctions(receiver: Expr, name: String, viaSuper: Boolean = false): List<Candidate> {
        val t = infer.zonk(receiver.type)
        if (mayBeNull(t)) return emptyList()
        return membersOf(receiver, t, name) { c, n -> c.allFunctions(n) }
            .filter { (f, _) -> f.receiver == null && canSee(f, receiver) }.map { (f, owner) -> Candidate(f, owner, receiver, null, viaSuper) }
    }

    /**
     * The steps of a name lookup, innermost first. All local scopes come before
     * any class around them. Outward from there, each class gives its instance,
     * then its statics and companion, then those of its superclasses. The file
     * comes last. A step that is a value also offers every extension that takes
     * it as the receiver before the lookup goes on to the next step.
     */
    internal sealed class Step
    internal class LocalStep(val scope: Scope) : Step()
    internal class SelfStep(val scope: Scope?, val companion: ClassSymbol?) : Step()
    internal class StaticStep(val owner: ClassSymbol) : Step()
    internal class FileStep(val scope: FileScope) : Step()

    private val getters = HashMap<String, String>()

    internal fun tower(): List<Step> = (scope.tower ?: tower(scope)).steps

    private fun tower(from: Scope): Tower {
        val around = from.parent
        // A scope that is no class sees the companions that the one around it sees.
        val built = if (from is LocalScope || from is FieldScope) (around?.let { it.tower ?: tower(it) }).let { Tower(listOf<Step>(LocalStep(from)) + it?.locals.orEmpty(), it?.outer.orEmpty()) } else {
            val locals = ArrayList<Step>()
            val outer = ArrayList<Step>()
            var s: Scope? = from
            while (s != null) {
                when (s) {
                    is LocalScope, is FieldScope -> locals.add(LocalStep(s))
                    is ReceiverScope -> outer.add(SelfStep(s, null))
                    is ClassScope -> {
                        val own = s.symbol
                        if (!s.static || own.isObject) outer.add(SelfStep(s, null))
                        for (c in generateSequence(own) { it.superclass }) {
                            outer.add(StaticStep(c))
                            val companion = c.companion?.takeIf { it !== own && (c === own || module.visible(it, from, file)) } ?: continue
                            if (c === own) outer.add(StaticStep(companion))
                            outer.add(SelfStep(null, companion))
                        }
                    }
                    is FileScope -> outer.add(FileStep(s))
                }
                s = s.parent
            }
            Tower(locals, outer)
        }
        from.tower = built
        return built
    }

    internal fun valueOf(s: SelfStep): Expr = (if (s.companion != null) objectRef(s.companion) else implicitThis(s.scope!!)!!).also {
        if (contextual || scopeMarkers(it.type).isNotEmpty()) unnamed.add(it)
    }

    /** Whether the code can see context parameters. */
    protected var contextual = false

    /** The receivers that no code names, as long as something can hide them. */
    private val unnamed: MutableSet<Expr> = java.util.Collections.newSetFromMap(java.util.IdentityHashMap())

    private fun scopeMarkers(t: Type): Set<String> {
        val own = memberTypes(infer.zonk(t))
        if (own.all { it.symbol.scopeMarkers.isEmpty() && it.written?.alias == null }) return emptySet()
        return own.flatMapTo(HashSet()) { c -> c.symbol.scopeMarkers + generateSequence(c.written?.alias) { (it.target as? ClassType)?.written?.alias }.flatMap { it.scopeMarkers } }
    }

    /**
     * Refuses a receiver that no code names when something closer hides it: a
     * context parameter that could be the receiver, or a value whose class has
     * the same marker of a scope.
     */
    protected fun reached(s: CallableSymbol, dispatch: Expr?, receiver: Expr?) {
        if (unnamed.isEmpty()) return
        if (dispatch in unnamed) reached(dispatch!!, (if (s is FunctionSymbol && s.isConstructor) s.owner!!.outer else s.owner)?.self)
        if (receiver in unnamed) reached(receiver!!, s.receiver)
    }

    private fun reached(e: Expr, wanted: Type?) {
        fun same(v: Expr) = when (v) {
            is GetLocal -> v.local === (e.real as? GetLocal)?.local
            is ThisRef -> v.owner === (e.real as? ThisRef)?.owner
            is ObjectRef -> v.symbol === (e.real as? ObjectRef)?.symbol
            else -> false
        }
        val markers = scopeMarkers(e.type)
        val classes = wanted?.let { memberTypes(it) }.orEmpty()
        for (group in contextValues()) {
            for (v in group) if (!same(v.real)) {
                if (scopeMarkers(v.type).any { it in markers }) decline("receiver of an outer scope")
                val local = (v.real as? GetLocal)?.local ?: continue
                if (wanted == null || (local.owner as? Frame)?.receiver === local) continue
                if (wanted !is ClassType && wanted !is FlexType || memberTypes(infer.zonk(v.type)).any { t -> classes.any { t.symbol.ancestry.containsKey(it.symbol) } }) decline("receiver hidden by a context parameter")
            }
            if (group.any { same(it.real) }) return
        }
    }

    protected fun implicits(): List<Expr> = tower().filterIsInstance<SelfStep>().map { valueOf(it) }

    private fun extensionsIn(self: Expr, name: String, receiver: Expr): List<Candidate> =
        membersOf(self, infer.zonk(self.type), name) { c, n -> c.allFunctions(n) }
            .filter { (f, _) -> f.receiver != null && canSee(f, self) }.map { (f, owner) -> Candidate(f, owner, self, receiver) }

    /** Members of a value, with the constructors of the inner classes it can create. */
    private fun ownFunctions(receiver: Expr, name: String): List<Candidate> {
        val t = infer.zonk(receiver.type)
        val inner = if (admitsNull(t)) null
        else memberTypes(t).firstNotNullOfOrNull { m -> m.symbol.innerOf(name) }
        return memberFunctions(receiver, name) + if (inner != null) innerConstructors(inner, receiver) else emptyList()
    }

    private fun takesReceiver(value: Expr): Boolean = infer.zonk(value.type).let { t -> t !is VarType && memberTypes(t).any { it.ext } }

    /** Gives the levels in the order the language tries them, until one is taken. Never gives an empty one. */
    protected fun interface Levels { fun each(take: Take): Boolean }
    protected fun interface Take { fun take(level: List<Candidate>): Boolean }

    protected fun levels(name: String, receiver: Expr?): Levels = if (receiver != null) Levels { explicit(name, receiver, it) } else Levels { implicit(name, it) }
    protected fun only(level: List<Candidate>): Levels = Levels { level.isNotEmpty() && it.take(level) }

    private fun calls(found: List<Expr>, values: ArrayList<Expr>, selves: List<Expr>, take: Take): Boolean {
        if (found.isEmpty()) return false
        if (give(invokes(found), take)) return true
        for (v in found) if (takesReceiver(v)) {
            for (self in selves) if (give(invokeOn(v, self), take)) return true
            values.add(v)
        }
        for (v in found) if (outer(v, take)) return true
        return false
    }

    protected fun give(level: List<Candidate>, take: Take): Boolean = level.isNotEmpty() && take.take(level)

    /** Whether the value surely has no member of this name. */
    protected fun without(value: Expr, name: String): Boolean {
        val t = infer.zonk(value.type)
        return t is ClassType && (t.nullable || t.symbol.lacks(name, module) && plainType(value).let { it !is ClassType || it.symbol === t.symbol || it.symbol.lacks(name, module) })
    }

    private fun implicit(name: String, take: Take): Boolean {
        val steps = tower()
        // Values of function types with receiver, and the instances that can be that receiver.
        val values = ArrayList<Expr>(0)
        val selves = ArrayList<Expr>(4)
        for (step in steps) when (step) {
            is LocalStep -> (step.scope as? LocalScope)?.let { s ->
                val f = s.functions[name]
                val c = s.classes[name]
                if (f != null || c != null) if (give(f.orEmpty().filter { it.receiver == null }.map { Candidate(it, null, null, null) } + constructors(c), take)) return true
                s.variables[name]?.let { if (calls(listOf(callee(it)), values, selves, take)) return true }
            }
            is SelfStep -> {
                val self = valueOf(step)
                if (hiding(name, self, take)) return true
                val lacks = without(self, name)
                if (!lacks && give(ownFunctions(self, name), take)) return true
                val own = if (lacks) emptyList() else memberProperties(self, name, called = true)
                if (own.isNotEmpty()) { if (give(invokes(own), take)) return true; own.filterTo(values) { takesReceiver(it) } }
                for (v in values) if (give(invokeOn(v, self), take)) return true
                for (v in own) if (outer(v, take)) return true
                selves.add(self)
                if (extensions(name, self, take)) return true
            }
            is StaticStep -> {
                val c = step.owner
                if (give(staticFunctions(c, name).map { Candidate(it, null, null, null) } + constructors(c.nested(name)?.takeIf { !it.inner } ?: c.alias(name)), take)) return true
                if (calls(staticProperties(c, name).map { readProperty(it, null, null, null) }, values, selves, take)) return true
                if (invokeObject(c.nested(name), take)) return true
            }
            is FileStep -> {
                val s = step.scope
                var found = s.classifier(name)
                var at = if (found == null) -1 else s.classifierLevel(name)
                val properties = s.propertyLevels(name)
                var i = 0
                for (level in s.functionLevels(name)) {
                    if (i == STARS && s.hides(name)) { if (give(constructors(found), take)) return true; decline("class hidden by one of the language") }
                    if (level.isNotEmpty() || i == at) if (give(level.filter { it.receiver == null }.map { extension(it, null) } + if (i == at) constructors(found) else emptyList(), take)) return true
                    if (properties[i].isNotEmpty()) if (calls(properties[i].filter { it.receiver == null && supplied(it, null) && !file.bodies.isInferring(it) }.map { topProperty(it) }, values, selves, take)) return true
                    if (i == at) {
                        if (invokeObject(found, take)) return true
                        s.behind(name, found, i)?.let { found = it; at = i + 1 }
                    }
                    i++
                }
                if (at >= i) { if (give(constructors(found), take)) return true; if (invokeObject(found, take)) return true }
            }
        }
        return false
    }

    private fun explicit(name: String, receiver: Expr, take: Take): Boolean {
        if (hiding(name, receiver, take)) return true
        if (without(receiver, name)) return extensions(name, receiver, take)
        if (give(ownFunctions(receiver, name), take)) return true
        val own = memberProperties(receiver, name, called = true)
        if (own.isNotEmpty()) {
            if (give(invokes(own), take)) return true
            for (v in own) if (outer(v, take)) return true
        }
        return extensions(name, receiver, take)
    }

    /** The library has extensions that win over the members Java gave its collections later. The language knows them by these names alone. */
    private fun hiding(name: String, receiver: Expr, take: Take): Boolean {
        if (name != "forEach" && name != "addSuppressed") return false
        for (s in tower()) if (s is FileStep) for (level in s.scope.functionLevels(name)) if (give(level.filter { it.hidesMembers && it.receiver != null }.map { extension(it, receiver) }, take)) return true
        return false
    }

    protected fun extensionLevels(name: String, receiver: Expr): List<List<Candidate>> = ArrayList<List<Candidate>>().also { all -> extensions(name, receiver) { all.add(it); false } }

    /** What can follow a dot after [receiver] without being its member. */
    protected fun extensions(name: String, receiver: Expr, take: Take): Boolean {
        val given = infer.zonk(receiver.type).let { if (it is LitType) it.default() else it }
        for (step in tower()) when (step) {
            is LocalStep -> (step.scope as? LocalScope)?.let { s ->
                s.functions[name]?.let { f -> if (give(f.filter { it.receiver != null }.map { Candidate(it, null, null, receiver) }, take)) return true }
                s.variables[name]?.let { v -> if (give(invokeOn(callee(v), receiver), take)) return true }
            }
            is SelfStep -> {
                val self = valueOf(step)
                if (admitsNull(infer.zonk(self.type)) || without(self, name)) continue
                if (give(extensionsIn(self, name, receiver), take)) return true
                val own = memberProperties(self, name, called = true)
                if (own.isNotEmpty()) if (give(own.flatMap { invokeOn(it, receiver) }, take)) return true
            }
            is StaticStep -> { val p = staticProperties(step.owner, name); if (p.isNotEmpty()) if (give(p.flatMap { invokeOn(readProperty(it, null, null, null), receiver) }, take)) return true }
            is FileStep -> {
                val properties = step.scope.propertyLevels(name)
                val functions = step.scope.functionLevels(name)
                for (i in functions.indices) {
                    val level = functions[i]
                    if (level.isNotEmpty()) if (give(level.filter { it.receiver?.let { r -> mayBe(given, r) } == true }.map { extension(it, receiver) }, take)) return true
                    if (properties[i].isEmpty()) continue
                    val values = properties[i].filter { it.receiver != null && !file.bodies.isInferring(it) }.mapNotNull { extensionValue(it, receiver) }
                    if (give(invokes(values), take)) return true
                    for (v in values) if (outer(v, take)) return true
                    if (give(properties[i].filter { it.receiver == null && !file.bodies.isInferring(it) }.flatMap { invokeOn(topProperty(it), receiver) }, take)) return true
                }
            }
        }
        return false
    }

    /** Whether a value of type [t] can be a receiver of type [wanted], judged by the classes alone. */
    private fun mayBe(t: Type, wanted: Type): Boolean {
        val class1 = when (t) { is ClassType -> t; is FlexType -> t.lower as? ClassType; else -> null } ?: return true
        val class2 = when (wanted) { is ClassType -> wanted; is FlexType -> wanted.upper as? ClassType; else -> null } ?: return true
        return class1.symbol === Builtins.nothing.symbol || class1.symbol.ancestry.containsKey(class2.symbol) || class2.symbol === Builtins.any.symbol
    }

    /** Calls the `invoke` of an object or companion named like a function. */
    protected fun invokeObject(found: Any?, take: Take): Boolean {
        if (found is SourceClass && !module.visible(found, scope, file)) decline("invisible class")
        val c = found as? ClassSymbol ?: return false
        val value = objectRef((if (c.isObject) c else c.companion) ?: return false)
        return give(invokeOn(value, null), take) || outer(value, take)
    }

    /** Calls through an operator `invoke` that is an extension of the value. */
    protected fun outer(value: Expr, take: Take): Boolean =
        if (infer.zonk(value.type).let { it is VarType || it.classType?.symbol is FunctionClass }) false
        else extensions("invoke", value) { level ->
            give(level.filter { it.fn.isOperator && !it.invoke }.map { Candidate(it.fn, it.owner, it.dispatch, it.receiver, invoke = true, outer = true) }, take)
        }

    /** Declines a call through an extension `invoke` when a function further out takes the call as well, or could. */
    protected fun checkOuterInvoke(chosen: Candidate, levels: Levels) {
        if (chosen.outer && levels.each { level -> level.any { !it.invoke } }) decline("extension invoke beside a function")
    }

    /** A property of a file, or one imported from an object. */
    protected fun topProperty(p: PropertySymbol): Expr {
        val (view, home) = holder(p) ?: return readProperty(p, null, null, null)
        return readProperty(p, view, home, null)
    }

    /** The object that a file imports a declaration from, and the class the object has it from. */
    protected fun holder(s: CallableSymbol): Pair<ClassType, Expr>? {
        val owner = s.owner
        if (owner == null || s.isStatic) return null
        if (owner.isObject) return owner.plain(false) to objectRef(owner)
        val (home, view) = file.scope.importedFrom(s)
        return view to objectRef(home)
    }

    /** The type that a value has without what the code before it has shown. */
    protected fun plainType(e: Expr): Type? = when (e) { is GetLocal -> e.local.type; is ThisRef -> e.owner.self; is GetProp -> e.declared; else -> null }

    /** Members of a value. Those of its own type that the class it turned out to be does not inherit count as well. */
    protected fun <S : CallableSymbol> membersOf(e: Expr, t: Type, name: String, find: (ClassSymbol, String) -> List<Member<S>>): List<Pair<S, ClassType>> {
        val found = members(t, name, find)
        val plain = plainType(e)?.takeIf { it is ClassType && it.symbol.origin == Origin.SOURCE && !it.nullable && it != t } ?: return found
        return found + members(plain, name, find).filter { m -> m.first.visibility == Visibility.PRIVATE && found.none { it.first === m.first || sameMember(it, m) } }
    }

    private fun extension(f: FunctionSymbol, receiver: Expr?): Candidate {
        // A function imported from an object keeps the object as its receiver.
        val (view, home) = holder(f) ?: return Candidate(f, null, null, receiver)
        return Candidate(f, view, home, receiver)
    }

    protected fun objectRef(c: ClassSymbol): Expr = ObjectRef(c)

    protected fun fileProperties(name: String): List<List<PropertySymbol>> = file.scope.propertyLevels(name)

    /** The properties of a value. K2 leaves out a property that is [called] while its own body gives it a type. */
    protected fun memberProperties(receiver: Expr, name: String, called: Boolean = false): List<Expr> {
        val t = infer.zonk(receiver.type)
        if (mayBeNull(t)) return emptyList()
        // A getter that overrides one of Java is a property to a call as well, so that its result takes part.
        if (called && name.isNotEmpty() && name[0] !in 'A'..'Z' && members(t, getters.getOrPut(name) { "get" + name.replaceFirstChar { it.uppercaseChar() } }) { c, n -> c.allFunctions(n) }.any { (f, _) -> f.implicit && f.isOverride && f.params.isEmpty() }) decline("call beside an inferred getter")
        return membersOf(receiver, t, name) { c, n -> c.allProperties(n) }.filter { (p, owner) -> p.receiver == null && canSee(p, receiver) && supplied(p, owner) && !(called && file.bodies.isInferring(p)) }
            .map { (p, owner) -> readProperty(p, owner, receiver, null, called) }
    }

    /** Whether the code has a value for each context parameter of a property. */
    protected fun supplied(p: PropertySymbol, owner: ClassType?): Boolean = p.contexts == 0 || p.typeParams.isNotEmpty() ||
        p.contextParams.all { c -> infer.check { contextValue(if (owner == null) c.type else substOf(owner)(c.type)) != null } }

    private fun invokes(values: List<Expr>): List<Candidate> = values.flatMap { invokeOn(it, null) }

    /** The literal before the last `?.`, which is an `Int` there. */
    protected var safeLiteral: Expr? = null

    /** Calls through a value. A function type with receiver can also take the receiver before the dot. */
    protected fun invokeOn(value: Expr, receiver: Expr?): List<Candidate> {
        val t = infer.zonk(value.type)
        if (t is VarType) return emptyList()
        if (receiver == null) {
            return memberFunctions(value, "invoke").filter { it.fn.isOperator }.map { Candidate(it.fn, it.owner, it.dispatch, null, invoke = true) }
        }
        val type = memberTypes(t).firstOrNull { it.ext } ?: return emptyList()
        // Before a dot a literal has the type that it has alone.
        infer.zonk(receiver.type).let { r -> if (r is LitType && !(receiver.real is Const && receiver !== safeLiteral && type.args[type.contexts].type.isClass("kotlin/Long") && !r.unsigned) && !infer.check { infer.sub(r.default(), type.args[type.contexts].type) }) return emptyList() }
        val call = memberFunctions(value, "invoke").firstOrNull() ?: return emptyList()
        return listOf(ReceiverInvoke.of(call, type, receiver))
    }

    private object ReceiverInvoke {
        /** The receiver becomes the first argument, which [CallResolver.apply] accounts for. */
        fun of(call: Candidate, type: ClassType, receiver: Expr) = Candidate(call.fn, type, call.dispatch, receiver, invoke = true)
    }

    protected fun constructors(found: Any?): List<Candidate> = when (found) {
        is ClassSymbol -> when {
            // Something visible of the same name takes the call, or nothing does.
            !module.visible(found, scope, file) -> emptyList()
            found.kind == ClassKind.ANNOTATION -> found.constructors.filter { !it.hidden }.map { Candidate(it, null, null, null) }
            found.isInterface -> if (found.functional) listOf(Candidate(samConstructor(found), null, null, null)) else emptyList()
            found.inner -> implicits().firstOrNull { e -> memberTypes(e.type).any { it.symbol.ancestry.containsKey(found.outer!!) } }?.let { self -> innerConstructors(found, self) }.orEmpty()
            else -> found.constructors.filter { !found.isObject && canSee(it, null) }.map { Candidate(it, null, null, null) }
        }
        is AliasSymbol -> {
            if (!module.visible(found, scope, file)) decline("invisible alias")
            val target = found.target as? ClassType
            if (target?.symbol?.inner == true) decline("alias of an inner class")
            if (target == null) emptyList()
            else if (target.args.any { it.variance != Variance.INV } || found.params.any { !mentions(target, it) }) decline("constructor through an alias with a projection")
            else constructors(target.symbol).map { through(it, found) }
        }
        else -> emptyList()
    }

    private fun through(c: Candidate, alias: AliasSymbol) = Candidate(c.fn, c.owner, c.dispatch, c.receiver, c.viaSuper, c.invoke, alias)

    /** The inner class of a name that a value can create. */
    protected fun ClassSymbol.innerNamed(name: String): ClassSymbol? {
        if ((alias(name)?.target as? ClassType)?.symbol?.inner == true) decline("alias of an inner class")
        return nested(name)?.takeIf { it.inner && module.visible(it, scope, file) }
    }

    /** The inner class of a name that a value of this class can create. A nested class hides one of a class above. */
    private fun ClassSymbol.innerOf(name: String): ClassSymbol? {
        for (c in ancestry.keys) {
            c.innerNamed(name)?.let { return it }
            if (!c.isInterface && c.nested(name)?.outer === c) return null
        }
        return null
    }

    protected fun innerConstructors(c: ClassSymbol, outer: Expr): List<Candidate> {
        val view = memberTypes(outer.type).firstNotNullOfOrNull { infer.view(it, c.outer!!) } ?: return emptyList()
        return c.constructors.filter { canSee(it, null) }.map { Candidate(it, view, outer, null) }
    }

    private val samConstructors = HashMap<ClassSymbol, FunctionSymbol>()
    protected fun samConstructor(c: ClassSymbol): FunctionSymbol = samConstructors.getOrPut(c) {
        val f = FunctionSymbol(c.name)
        f.origin = Origin.BUILTIN
        f.intrinsic = "sam"
        val params = c.params.map { TypeParam(it.name, Variance.INV) }
        val subst = Subst.of(c.params, params.map { it.type })
        for (i in params.indices) params[i].bounds = c.params[i].bounds.map { subst(it) }
        f.typeParams = params
        val self = if (params.isEmpty()) c.plain(false) else ClassType(c, params.map { Arg(Variance.INV, it.type) }, false)
        f.params = listOf(Param("function", samType(self) ?: decline("functional interface")))
        f.result = self
        f
    }

    /** The Kotlin function type a functional interface stands for. */
    fun samType(t: ClassType): ClassType? {
        if (t.symbol is FunctionClass || !t.symbol.functional) return null
        val method = single(t.symbol) ?: return null
        val f = method.symbol
        if (f.typeParams.isNotEmpty()) return null
        if (f.contexts > 0) decline("functional interface with context parameters")
        if (f.composition?.let { it.reads || it.explicit || !it.restarts || !it.skips || !it.remembers } == true) decline("annotated method of a composable functional interface")
        val subst = (substOf(method.owner)).then(parameterOf(t))
        val inputs = listOfNotNull(f.receiver).plus(f.params.map { it.type }).map { Arg(Variance.INV, subst(it)) }
        if (inputs.size > (if (f.isSuspend) 21 else 22)) decline("large function type")
        val function = (if (f.composable) library.composableFunction(inputs.size) else library.classOrNull((if (f.isSuspend) "kotlin/coroutines/SuspendFunction" else "kotlin/Function") + inputs.size)) ?: decline("large function type")
        return ClassType(function, inputs + Arg(Variance.INV, subst(f.result)), false, f.receiver != null)
    }

    /** The type a lambda for `Consumer<in T>` implements uses T itself. */
    private fun parameterOf(t: ClassType): Subst = Subst.of(t.symbol.params, t.args.map { if (it.variance == Variance.STAR) Builtins.anyOrNull else it.type })

    // ---- applicability ----

    protected fun apply(c: Candidate, args: List<CallArg>, types: List<Type>?): Applied? {
        val fn = c.fn
        if (types != null && types.size != (if (c.alias != null) c.alias.params.size else fn.typeParams.size + (if (fn.isConstructor) constructorParams(c).size else 0))) return null
        val params = fn.params
        val extra = if (c.invoke && c.receiver != null && fn.receiver == null) 1 else 0
        val contexts = implicit(c, extra, args.size) ?: return null
        val slots = IntArray(args.size)
        val used = BooleanArray(params.size)
        for (i in 0 until contexts + extra) { if (i >= params.size) return null; used[i] = true }
        var at = contexts + extra
        // Whether each argument so far is where its parameter stands. One in front of a name can be the last of several for a vararg parameter.
        var ordered = true
        for ((i, a) in args.withIndex()) {
            val slot = when {
                a.trailing -> params.lastIndex.also { if (it < 0 || used[it] || params[it].vararg != null) return null }
                a.name != null -> {
                    if (!fn.stableNames) return null
                    params.indexOfFirst { it.name == a.name }.also { if (it < 0 || used[it]) return null; if (it != at) ordered = false }
                }
                else -> {
                    if (!ordered || at >= params.size) return null
                    if (params[at].vararg != null) at else at++
                }
            }
            if (a.spread && params[slot].vararg == null) return null
            if (params[slot].vararg == null || a.name != null) { if (used[slot]) return null }
            if (a.name != null && slot == at) at++
            used[slot] = true
            slots[i] = slot
        }
        var defaults = false
        for (i in params.indices) if (!used[i]) {
            if (fn.hasDefault(i)) defaults = true else if (params[i].vararg == null) return null
        }

        val generic = if (c.alias != null) c.alias.params else if (fn.isConstructor && fn.owner != null) constructorParams(c) else fn.typeParams
        val vars: ArrayList<InferVar> = if (generic.isEmpty()) NO_VARIABLES else ArrayList(generic.size)
        val typeArgs = if (generic.isEmpty()) emptyList() else generic.mapIndexed { i, p -> types?.get(i)?.takeIf { it !== INFERRED } ?: InferVar(p, fn).also { vars.add(it) }.type }
        val own = Subst.of(generic, typeArgs)
        val outer = c.owner?.let { if (fn.isConstructor) Subst.of(it.symbol.params, it.args.map { a -> a.type }) else substOf(it) } ?: Subst.NONE
        val subst = if (c.alias != null) aliased(c, own) else if (own === Subst.NONE) outer else if (outer === Subst.NONE) own else own.then(outer)
        for ((i, p) in generic.withIndex()) for (bound in p.bounds) if (bound != Builtins.anyOrNull) {
            val b = subst(bound)
            if (!infer.sub(typeArgs[i], b)) return null
        }
        if (c.alias != null) for (p in fn.owner?.params ?: fn.typeParams) for (bound in p.bounds) if (bound != Builtins.anyOrNull && !infer.sub(subst(ParamType(p, false)), subst(bound))) return null
        for (v in vars) v.bounds = v.uppers.size
        if (fn.receiver != null) {
            val actual = c.receiver ?: return null
            // The receiver of an extension is no integer literal of several types, but an Int or a Long.
            val type = actual.type.let { if (it is LitType) it.default() else it }
            if (!infer.takes(subst(fn.receiver!!), type)) {
                val p = (fn.receiver as? ParamType)?.param
                if (p != null && p.bounds.any { b -> b is ClassType && mentions(b, p) && memberTypes(infer.zonk(type)).any { it.symbol.ancestry.containsKey(b.symbol) } }) decline("receiver outside a recursive bound")
                return null
            }
        }
        // Behind the name of an alias and for a superclass, written type arguments are not types of Java that could be null.
        val firm = types != null && (c.alias != null || c.viaSuper && fn.isConstructor) && fn.origin == Origin.JAVA
        val paramTypes = params.map { p -> subst(p.type).let { if (firm && c.alias != null && it is FlexType && p.type.let { t -> t is FlexType && t.lower is ParamType }) it.lower else if (firm) firm(it) else it } }
        if (extra == 1 && !infer.sub(c.receiver!!.type, paramTypes[contexts])) return null
        for ((i, a) in args.withIndex()) {
            val p = params[slots[i]]
            val wanted = if (p.vararg != null && !a.spreads(p)) subst(p.vararg) else paramTypes[slots[i]]
            if (!accepts(a.expr, wanted, fn, if (p.vararg != null && !a.spreads(p)) p.vararg else p.type)) return null
        }
        if (fn.origin == Origin.JAVA && fn.name == "getOrDefault" && !ofMap(c, args, slots)) return null
        // Some Java collections have the parameter of the interface, which takes no list of `String?` for one of `String`.
        if (fn.origin == Origin.JAVA && fn.name == "addAll" && c.owner?.args?.singleOrNull()?.type.let { it != null && !(if (it is FlexType) it.lower else it).nullable } &&
            args.any { a -> infer.zonk(a.expr.type).classType?.args?.singleOrNull()?.type?.nullable == true }) decline("collection of values that can be null")
        val values = if (contexts == 0) emptyList() else (0 until contexts).map { contextValue(paramTypes[it]) ?: return null }
        return Applied(c, slots, vars, subst, paramTypes, defaults, typeArgs, values, file)
    }

    /** The class file of `Map` in Java takes any key and null, where Kotlin wants a key and a value of the map. */
    private fun ofMap(c: Candidate, args: List<CallArg>, slots: IntArray): Boolean {
        val map = library.classOrNull("kotlin/collections/Map")
        val on = c.dispatch ?: return true
        if (map == null || c.fn.params.size != 2 || args.size != 2) return true
        return memberTypes(infer.zonk(on.type)).mapNotNull { infer.view(it, map) }.all { m ->
            args.indices.all { i -> val e = args[i].expr; e is Deferred || m.args[slots[i]].let { it.variance == Variance.INV && infer.check { infer.takes(it.type, infer.zonk(e.type)) } } }
        }
    }

    /**
     * How many of the first parameters the call takes from the implicit values
     * around it. A value of a function type can get them as normal arguments
     * too, but not beside a receiver before the dot.
     */
    private fun implicit(c: Candidate, extra: Int, given: Int): Int? {
        if (c.fn.contexts > 0) return c.fn.contexts
        if (!c.invoke || c.fn.receiver != null) return 0
        val count = memberTypes(infer.zonk(c.dispatch!!.type)).maxOfOrNull { it.contexts } ?: 0
        return if (count + extra + given <= c.fn.params.size) count else if (extra > 0) null else 0
    }

    /** The value for a context parameter. The closest function, lambda or class with one that fits has to have a single one. */
    protected fun contextValue(wanted: Type): Expr? {
        for (group in contextValues()) {
            val fitting = group.filter { e -> infer.check { infer.sub(e.type, wanted) } }
            if (fitting.isEmpty()) continue
            if (fitting.any { it is ObjectRef && it.symbol.companionObject }) decline("companion as a context argument")
            return fitting.singleOrNull()?.takeIf { infer.sub(it.type, wanted) }?.also { reached(it, null) }
        }
        return null
    }

    /** The implicit values around the call, innermost first. Those that one declaration brings stand together. */
    private fun contextValues(): Sequence<List<Expr>> = sequence {
        var s: Scope? = scope
        while (s != null) {
            val around = s.parent
            if (s is ContextScope) {
                val own = s.locals[0].owner
                val receiver = (around as? ReceiverScope)?.takeIf { r -> r.local.owner === own }
                yield(s.locals.map { readLocal(it) } + listOfNotNull(receiver?.let { implicitThis(it) }))
                s = if (receiver != null) receiver.parent else around
                continue
            }
            if (s is ReceiverScope) yield(listOf(implicitThis(s)!!))
            if (s is ClassScope) {
                if (!s.static || s.symbol.isObject) yield(listOf(implicitThis(s) ?: decline("instance as a context argument")))
                for (c in generateSequence(s.symbol) { it.superclass }) c.companion?.let { if (it !== s.symbol) yield(listOf(objectRef(it))) }
            }
            s = around
        }
    }

    private fun firm(t: Type): Type = when (t) {
        is FlexType -> FlexType(firm(t.lower), firm(t.upper))
        is ClassType -> if (t.args.none { it.type is FlexType }) t else ClassType(t.symbol, t.args.map { a -> (a.type as? FlexType)?.let { Arg(a.variance, it.lower) } ?: a }, t.nullable, t.ext, t.written, t.contexts)
        else -> t
    }

    /** What the parameters of the class stand for when an alias names it, with [own] for those of the alias. */
    private fun aliased(c: Candidate, own: Subst): Subst = Subst.of(c.fn.owner?.params ?: c.fn.typeParams, (c.alias!!.target as ClassType).args.map { own(it.type) })

    protected fun constructorParams(c: Candidate): List<TypeParam> = c.fn.owner!!.let { o -> if (o.inner) o.params.dropLast(o.outer!!.params.size) else o.params }

    private fun accepts(e: Expr, wanted: Type, fn: FunctionSymbol, declared: Type): Boolean {
        val t = infer.zonk(wanted)
        if (e !is Deferred) return infer.takes(wanted, e.captured?.takeIf { wanted.nullable && infer.zonk(wanted) is VarType } ?: e.type) || samArgument(e, wanted, fn) || suspended(e, wanted, declared) != null
        if (isBranched(e)) return t is VarType || t.classType?.symbol.let { it is FunctionClass && !it.isSuspendFunction && !it.reflective } || decline("lambda in a branch")
        if (ast.kind(e.node) != CALLABLE_REFERENCE_EXPRESSION && (t.classType?.symbol as? FunctionClass)?.reflective == true) return false
        if (t.classType?.symbol?.isSuspendFunction == true && ast.kind(e.node) == FUNCTION) decline("anonymous function as a suspend function")
        // What a type argument of the call says about the parameter is no functional interface that a lambda could become.
        if (t !is VarType && ((declared as? FlexType)?.lower ?: declared).let { it is ParamType && it.param in fn.typeParams } && t.classType?.symbol.let { it != null && it !is FunctionClass && it.functional }) return false
        if (t is VarType) return ast.kind(e.node) != FUNCTION || t.v.uppers.none { it is ClassType && it.symbol is FunctionClass } || decline("anonymous function for a bounded parameter")
        if (ast.kind(e.node) == CALLABLE_REFERENCE_EXPRESSION || ast.kind(e.node) == FUNCTION) {
            val target = functionType(t, fn) ?: return ((t as? FlexType)?.lower ?: t).isClass("kotlin/Any") || t.symbol?.id?.startsWith("kotlin/reflect/K") == true
            return target.args.isNotEmpty()
        }
        val target = functionType(t, fn) ?: return t is ClassType && (t.symbol === Builtins.any.symbol || t.symbol.id == "kotlin/Function")
        // The shape of a lambda decides applicability. Its body does not.
        val list = ast.child(ast.child(e.node, FUNCTION_LITERAL), VALUE_PARAMETER_LIST)
        val arity = target.args.size - 1 - target.contexts - if (target.ext) 1 else 0
        val explicit = ast.children(list, VALUE_PARAMETER)
        if (list >= 0) {
            if (explicit.size != arity) return false
            val inputs = target.args.dropLast(1).takeLast(explicit.size)
            for ((i, p) in explicit.withIndex()) {
                val declared = ast.child(p, TYPE_REFERENCE)
                if (declared >= 0 && !infer.sub(inputs[i].type, module.typeOf(file, declared, scope))) return false
            }
            return true
        }
        return arity <= 1
    }

    /**
     * The type of a normal function after the conversion to a suspend function,
     * or null if the call does not allow it. The parameter itself has to be
     * [declared] with a suspend function type. An argument that takes its type
     * from the parameter, such as an `if`, has to be a suspend function already.
     * For a functional interface it is the function that this stands for.
     */
    protected fun suspended(e: Expr, wanted: Type, declared: Type): ClassType? {
        fun called(t: Type): ClassType? = t.classType?.let { if (it.symbol is FunctionClass) it else samType(it) }
        val t = called(infer.zonk(wanted))?.takeIf { it.symbol.isSuspendFunction && !(it.symbol as FunctionClass).reflective } ?: return null
        val own = infer.zonk(e.type).let { if (it is VarType) return null else it }
        if (admitsNull(own) && !t.nullable) return null
        val function = library.classOrNull("kotlin/Function${(t.symbol as FunctionClass).arity}")!!
        val view = memberTypes(own.with(false)).firstNotNullOfOrNull { infer.view(it, function) } ?: return null
        if (called(declared)?.symbol?.isSuspendFunction != true) decline("suspend conversion for a type argument")
        val simple = when (val x = e.real) { is GetLocal, is GetProp, is GetField, is ThisRef, is Cast, is NotNull, is New -> true; is Call -> !own.mentionsVar(); else -> false }
        if (!simple) decline("suspend conversion of an expression")
        val result = ClassType(t.symbol, view.args.map { Arg(Variance.INV, if (it.variance == Variance.STAR) Builtins.anyOrNull else it.type) }, admitsNull(own))
        return if (infer.sub(result, t)) result else null
    }

    /** A Java parameter accepts a value of a Kotlin function type where it wants a functional interface. */
    private fun samArgument(e: Expr, wanted: Type, fn: FunctionSymbol): Boolean {
        val t = infer.zonk(wanted).classType ?: return false
        if (memberTypes(infer.zonk(e.type).let { if (it is VarType || it is FlexType && it.lower is VarType) return false else it }).none { it.symbol is FunctionClass || it.symbol.ancestry.keys.any { a -> a is FunctionClass } }) return false
        if (t.symbol is FunctionClass) return false
        val target = functionType(t, fn) ?: return false
        if (target.symbol.isSuspendFunction && memberTypes(infer.zonk(e.type)).none { it.symbol.isSuspendFunction }) return false
        return infer.sub(e.type, target)
    }

    protected fun functionType(t: Type, fn: FunctionSymbol?): ClassType? {
        val c = t.classType ?: return null
        if (c.symbol is FunctionClass) return c
        return samType(c)
    }

    /** Tries each level in turn and commits the constraints of the chosen candidate. */
    protected fun choose(levels: Levels, args: List<CallArg>, types: List<Type>?, expected: Type?): Applied? {
        val refers = args.any(::isReference)
        var chosen: Applied? = null
        levels.each { level -> pick(level, refers, args, types).also { chosen = it } != null }
        return chosen
    }

    private fun pick(level: List<Candidate>, refers: Boolean, args: List<CallArg>, types: List<Type>?): Applied? {
        run {
            if (level.size == 1 && !refers) {
                val m = infer.mark()
                apply(level[0], args, types)?.let { return it }
                infer.rollback(m)
                return null
            }
            val fitting = ArrayList<Applied>()
            // The last one that fits without leaving anything behind.
            var plain: Applied? = null
            for (c in level) {
                val m = infer.mark()
                apply(c, args, types)?.let { fitting.add(it); if (it.vars.isEmpty() && infer.mark() == m) plain = it }
                infer.rollback(m)
            }
            // A reference that no candidate can take sends the call to the next level.
            if (fitting.isEmpty() || refers && fitting.none { takesReferences(it, args, types) }) return null
            if (fitting.size > 1 && builders.isNotEmpty() && args.indices.any { i -> builders.any { mentions(infer.zonk(args[i].expr.type), it) } && !fitting.all { takesAll(it, it.slots[i]) } }) decline("overload in builder inference")
            if (fitting.size > 1 && fitting.any { f -> args.indices.any { i -> args[i].expr !is Deferred && f.candidate.fn.params[f.slots[i]].let { it.vararg ?: it.type }.let { functionType(it, null) }?.symbol?.isSuspendFunction == true && !isSuspend(args[i].expr.type) } }) decline("overload on a suspend conversion")
            val normal = fitting.filter { !it.candidate.fn.lowPriority }
            val best = specific(normal.ifEmpty { fitting }, args, types)
            return if (best === plain) best else apply(best.candidate, args, types)!!
        }
    }

    private fun takesReferences(a: Applied, args: List<CallArg>, types: List<Type>?): Boolean {
        val m = infer.mark()
        val fresh = apply(a.candidate, args, types)!!
        return args.indices.all { i -> !isReference(args[i]) || fits((args[i].expr as Deferred).node, given(fresh, i, args[i])) }.also { infer.rollback(m) }
    }

    /** Whether the parameter takes values of every type, so that the call applies whatever the argument turns out to be. */
    private fun takesAll(a: Applied, slot: Int): Boolean = a.candidate.fn.params[slot].let { p -> (a.subst(p.vararg ?: p.type) as? VarType)?.v }.let { v -> v != null && v in a.vars && v.bounds == 0 }

    /** The candidates that take the references, without those that K2 turns into something else for it when another takes them as they are. */
    private fun byReference(all: List<Applied>, args: List<CallArg>, types: List<Type>?): List<Applied> {
        val at = args.indices.filter { isReference(args[it]) }
        val fits = HashMap<Applied, Fit>()
        for (a in all) {
            val m = infer.mark()
            val fresh = apply(a.candidate, args, types)!!
            val found = at.map { i -> fit((args[i].expr as Deferred).node, given(fresh, i, args[i])) }
            fits[a] = if (Fit.NOT in found) Fit.NOT else found.max()
            infer.rollback(m)
        }
        val fitting = behindInterfaces(all.filter { fits[it] != Fit.NOT }, args)
        return fitting.filter { fits[it] == Fit.AS_IS }.ifEmpty { fitting }
    }

    /** A Kotlin function that turns an argument into a functional interface of Java gives way to any other. */
    private fun behindInterfaces(all: List<Applied>, args: List<CallArg>): List<Applied> {
        if (all.size < 2) return all
        fun late(a: Applied): Boolean {
            val fn = a.candidate.fn
            if (fn.origin == Origin.JAVA || args.indices.none { converted(a, it, args[it]) != null }) return false
            // K2 asks the parameter itself, so that one for any number of interfaces does not count.
            if (args.indices.none { i -> fn.params[a.slots[i]].type.classType?.let { it.symbol.origin == Origin.JAVA && samType(it) != null } == true }) return false
            if (fn.owner?.ancestry?.keys.orEmpty().any { it.origin == Origin.JAVA }) decline("overload on a functional interface")
            return true
        }
        return all.filterNot(::late).ifEmpty { all }
    }

    /** The type that the function declares for the argument [i]. */
    private fun declared(a: Applied, i: Int, arg: CallArg): Type = a.candidate.fn.params[a.slots[i]].let { if (it.vararg != null && !arg.spreads(it)) it.vararg else it.type }

    /** The function type that stands for the functional interface which the argument [i] becomes, or null if it stays what it is. */
    private fun converted(a: Applied, i: Int, arg: CallArg): Type? {
        val p = declared(a, i, arg)
        val sam = p.classType?.let { samType(it) } ?: return null
        if (arg.expr !is Deferred) {
            val own = infer.zonk(arg.expr.type)
            if (infer.check { infer.takes(given(a, i, arg), own) }) return null
            if (own.mentionsVar()) decline("overload on a functional interface")
        }
        return if (p is FlexType) FlexType(sam, sam.with(true)) else sam.with(admitsNull(p))
    }

    private fun converts(a: Applied, args: List<CallArg>) = a.candidate.fn.intrinsic == "sam" || args.indices.any { converted(a, it, args[it]) != null }

    private fun isBranched(e: Deferred): Boolean = ast.kind(e.node).let { it != LAMBDA_EXPRESSION && it != FUNCTION && it != CALLABLE_REFERENCE_EXPRESSION }

    /** An argument such as `if (b) { { 1 } } else { { 2 } }`. */
    protected abstract fun branched(n: Int, wanted: Type): Expr

    private fun isReference(a: CallArg): Boolean = a.expr.let { it is Deferred && ast.kind(it.node) == CALLABLE_REFERENCE_EXPRESSION }

    /** The type that the argument [i] has to have. */
    private fun given(a: Applied, i: Int, arg: CallArg): Type = a.candidate.fn.params[a.slots[i]].let { p -> p.vararg?.takeIf { !arg.spreads(p) } }?.let { a.subst(it) } ?: a.paramTypes[a.slots[i]]

    /** A function at the top level hides one of a library that has the same name in the same package and takes the same. */
    private fun withoutRepeated(all: List<Applied>): List<Applied> {
        val own = all.filter { it.candidate.fn.let { f -> f.owner == null && f.origin == Origin.SOURCE && f.visibility != Visibility.LOCAL } }
        if (own.isEmpty()) return all
        return all.filterNot { a ->
            val f = a.candidate.fn
            f.owner == null && f.origin == Origin.KOTLIN && own.any { b -> val g = b.candidate.fn; g.pack == f.pack && g.name == f.name && alike(g, f) && a.slots.contentEquals(b.slots) }
        }
    }

    /** Whether two functions take the same, whatever the names of their type parameters are. */
    private fun alike(f: FunctionSymbol, g: FunctionSymbol): Boolean {
        if (f.typeParams.size != g.typeParams.size) return false
        val renamed = Subst.of(g.typeParams, f.typeParams.map { it.type })
        return f.typeParams.indices.all { i -> f.typeParams[i].bounds == g.typeParams[i].bounds.map(renamed::invoke) } && matches(f, Subst.NONE, g, renamed)
    }

    private fun specific(all: List<Applied>, args: List<CallArg>, types: List<Type>?): Applied {
        if (all.size == 1) return all[0]
        val distinct = withoutRepeated(all.distinctBy { it.candidate.fn })
        if (distinct.size == 1) return distinct[0]
        if (args.any { a -> a.expr.let { it is Deferred && isBranched(it) } }) decline("overload by a lambda in a branch")
        var left = if (args.any(::isReference)) byReference(distinct, args, types) else behindInterfaces(distinct, args)
        left.singleOrNull()?.let { return it }
        (mostSpecific(left, args, false) ?: mostSpecific(left, args, true))?.let { return it }
        val plain = left.filterNot { converts(it, args) }
        if (plain.isNotEmpty() && plain.size < left.size) {
            left = plain
            (left.singleOrNull() ?: mostSpecific(left, args, false) ?: mostSpecific(left, args, true))?.let { return it }
        }
        if (plain.isEmpty()) mostSpecific(left, args, false, true)?.let { return it }
        if (args.any(::isReference)) decline("overload by reference")
        if (left.none { it.candidate.fn.lambdaOverload }) decline("ambiguous call: ${left[0].candidate.fn.name}")
        val fitting = byLambdaResult(left, args, types)
        if (fitting.size == 1) return fitting[0]
        (mostSpecific(fitting, args, false) ?: mostSpecific(fitting, args, true))?.let { return it }
        return fitting.singleOrNull { !it.candidate.fn.lambdaOverload } ?: decline("overload by lambda result")
    }

    /** The value of a lambda that chooses a function. What it leaves open is up to that function. */
    protected var yielding = -1

    /** The flow after the arguments of the call at hand, where its lambdas start. */
    protected var afterArguments: Flow? = null

    /**
     * The candidates that take what the only lambda returns, for functions such
     * as `sumOf`. The lambda has the same parameters in all of them, so it is
     * resolved once, and the chosen call gets it as it is.
     */
    private fun byLambdaResult(all: List<Applied>, args: List<CallArg>, types: List<Type>?): List<Applied> {
        val at = args.indices.singleOrNull { args[it].expr is Deferred } ?: decline("overload by lambda result")
        val e = args[at].expr as Deferred
        if (ast.kind(e.node) != LAMBDA_EXPRESSION) decline("overload by lambda result")
        // K2 mixes up what the lambda gives with what a builder around it has found out.
        if (builders.isNotEmpty() && (args.map { it.expr } + all.flatMap { listOf(it.candidate.dispatch, it.candidate.receiver) }).any { it != null && it !is Deferred && infer.zonk(it.type).mentionsVar() }) decline("overload by lambda result")
        class Shape(val inputs: List<Type>, val ext: Boolean, val kind: LambdaKind, val inlined: Boolean, val once: Int) {
            fun same(o: Shape) = inputs == o.inputs && ext == o.ext && kind == o.kind && inlined == o.inlined && once == o.once
        }
        fun <T> tried(a: Applied, use: (Applied, ClassType) -> T): T {
            val m = infer.mark()
            val fresh = apply(a.candidate, args, types)!!
            val target = infer.zonk(fresh.paramTypes[fresh.slots[at]]).classType?.takeIf { it.symbol is FunctionClass } ?: decline("overload by lambda result")
            for (v in target.args.dropLast(1).flatMapTo(LinkedHashSet()) { variables(it.type) }) if (!infer.fix(v, infer.solve(v) ?: decline("overload by lambda result"))) decline("overload by lambda result")
            return use(fresh, infer.zonk(target) as ClassType).also { infer.rollback(m) }
        }
        val shapes = all.map { a ->
            tried(a) { fresh, target ->
                val slot = fresh.slots[at]
                val inputs = target.args.dropLast(1).map { input(it) }
                if (inputs.any { it.mentionsVar() }) decline("overload by lambda result")
                if (target.contexts > 0) decline("overload by the result of a lambda with context parameters")
                Shape(inputs, target.ext, target.symbol.lambdaKind, expands(a.candidate.fn, slot), inPlace(a.candidate.fn, slot))
            }
        }
        if (shapes.any { !it.same(shapes[0]) }) decline("overload by lambda result")
        val shape = shapes[0]
        val before = flow
        afterArguments?.let { flow = it }
        val start = flow
        if (shape.once == 2) runsOnce(e.node)
        val literally = infer.literally
        val outer = open.size
        yielding = ast.child(ast.child(e.node, FUNCTION_LITERAL), BLOCK).let { if (it < 0) -1 else ast.last(it) }
        val lambda = lambda(e.node, shape.inputs, shape.ext, 0, null, shape.inlined && !all[0].candidate.fn.params[all[0].slots[at]].crossinline, shape.once > 0, shape.kind)
        e.early = Deferred.Early(lambda, start, flow, infer.literally != literally, open.subList(outer, open.size).toList())
        while (open.size > outer) open.removeLast()
        flow = before
        val result = lambda.frame.result!!
        if (builders.isNotEmpty() && infer.zonk(result).mentionsVar()) decline("overload by lambda result")
        val literal = lambda.frame.returned.any { infer.zonk(it) is LitType }
        var other = false
        var int = false
        val fitting = all.filter { a ->
            tried(a) { _, target ->
                val to = output(target.args.last())
                if (to == Builtins.unit) decline("overload by lambda result")
                infer.sub(result, to).also { fits ->
                    val id = to.classType?.symbol?.id
                    if (fits && id == "kotlin/Int") int = true
                    if (!fits && (id in integers || id in unsignedIntegers)) other = true
                }
            }
        }
        // A literal also fits the other integer types, but Int comes before them.
        if (literal && result == Builtins.int && other && !int) decline("overload by the type of a literal")
        return fitting.ifEmpty { decline("overload by lambda result") }
    }

    protected fun variables(t: Type): Set<InferVar> = LinkedHashSet<InferVar>().also { collect(infer.zonk(t), it) }

    /** Whether the call puts the code of a lambda in the place of the parameter. */
    protected fun expands(fn: FunctionSymbol, slot: Int): Boolean = fn.params[slot].let { p -> (fn.isInline || fn.isConstructor && isArray(fn.owner!!)) && !p.noinline && infer.zonk(p.type).classType?.symbol is FunctionClass && !p.type.nullable }
    protected abstract fun inPlace(fn: FunctionSymbol, slot: Int): Int
    protected abstract fun runsOnce(node: Int)

    /** The candidate at least as specific as every other. Among equals the one without varargs and with fewer defaults wins. */
    private fun mostSpecific(all: List<Applied>, args: List<CallArg>, preferPlain: Boolean, interfaces: Boolean = false): Applied? {
        fun generic(a: Applied) = a.candidate.fn.let { f -> if (a.candidate.alias != null) a.candidate.alias.params.isNotEmpty() else if (f.isConstructor) f.owner!!.params.isNotEmpty() else f.typeParams.isNotEmpty() }
        val best = all.filter { a ->
            all.all { b -> a === b || if (preferPlain && (generic(a) || generic(b))) !generic(a) else noLessSpecific(a, b, args, false) && (!interfaces || noLessSpecific(a, b, args, true)) }
        }
        fun beats(a: Applied, b: Applied): Boolean {
            val x = a.candidate.fn.params.any { it.vararg != null }
            val y = b.candidate.fn.params.any { it.vararg != null }
            if (x != y) return y
            return unfilled(a) <= unfilled(b)
        }
        return best.singleOrNull { a -> best.none { b -> a !== b && beats(b, a) } }
    }

    private fun unfilled(a: Applied): Int = (a.candidate.fn.contexts until a.candidate.fn.params.size).count { it !in a.slots && a.candidate.fn.params[it].vararg == null }

    /** With [interfaces] it compares the functional interfaces that arguments become, and otherwise the function types they stand for. */
    private fun noLessSpecific(a: Applied, b: Applied, args: List<CallArg>, interfaces: Boolean): Boolean {
        val f = a.candidate.fn
        val g = b.candidate.fn
        val alias = b.candidate.alias
        val own = if (alias != null) alias.params else if (g.isConstructor) constructorParams(b.candidate) else g.typeParams
        val vars = own.map { InferVar(it) }
        val gs = Subst.of(own, vars.map { it.type }).let { s -> if (alias != null) aliased(b.candidate, s) else s.then(b.candidate.owner?.let { substOf(it) } ?: Subst.NONE) }
        val fs = if (a.candidate.alias != null) aliased(a.candidate, Subst.NONE) else a.candidate.owner?.let { substOf(it) } ?: Subst.NONE
        return infer.check {
            own.indices.all { i -> own[i].bounds.all { it == Builtins.anyOrNull || infer.sub(vars[i].type, gs(it)) } } &&
                (f.receiver == null || g.receiver == null || infer.sub(fs(f.receiver!!), gs(g.receiver!!))) && args.indices.all { i ->
                val x = converted(a, i, args[i])
                val y = converted(b, i, args[i])
                if (interfaces && (x == null || y == null)) return@all true
                val p = if (interfaces || x == null) declared(a, i, args[i]) else x
                val q = if (interfaces || y == null) declared(b, i, args[i]) else y
                moreSpecific(fs(p), gs(q), args[i].expr)
            }
        }
    }

    protected fun moreSpecific(p: Type, q: Type, arg: Expr): Boolean {
        // `foo(int)` comes before `foo(Integer)`.
        if (p is FlexType && q is ClassType && !q.nullable && q.symbol.id in primitives && p.classType?.symbol === q.symbol) return false
        if (infer.check { infer.sub(p, q) }) return infer.sub(p, q)
        val specific = (if (p is FlexType) p.lower else p).classType?.symbol?.id
        val general = (if (q is FlexType) q.upper else q).classType?.symbol?.id
        when (specific) {
            "kotlin/Int" -> if (p is FlexType && admitsNull(p)) return false else if (general == "kotlin/Long" || general == "kotlin/Short" || general == "kotlin/Byte") return true
            "kotlin/Short" -> if (general == "kotlin/Byte") return true
            "kotlin/Double" -> if (general == "kotlin/Float") return true
            "kotlin/UInt" -> if (general in unsignedIntegers) return true
            "kotlin/UShort" -> if (general == "kotlin/UByte") return true
        }
        if (arg is Deferred || memberTypesOrEmpty(arg.type).any { it.symbol is FunctionClass }) {
            val a = p.classType ?: return false
            val b = q.classType ?: return false
            if (a.symbol.isSuspendFunction != b.symbol.isSuspendFunction) decline("overload on a suspend function")
        }
        return false
    }

    private fun isSuspend(t: Type): Boolean = memberTypesOrEmpty(t).any { m -> m.symbol.isSuspendFunction || m.symbol.ancestry.keys.any { it.isSuspendFunction } }

    private fun memberTypesOrEmpty(t: Type) = infer.zonk(t).let { if (it is VarType) emptyList() else memberTypes(it) }

    // ---- completion ----

    /**
     * Fixes every variable created since [firstVar] and resolves every lambda
     * postponed since [firstLambda]. A lambda is resolved as soon as its
     * inputs are known, because its result can determine other variables.
     */
    protected fun complete(firstVar: Int, firstLambda: Int, loose: Boolean = false) {
        if (open.size > firstVar || postponed.size > firstLambda) settle(firstVar, firstLambda, loose)
        if (open.isEmpty() && afterwards.isNotEmpty()) { val checks = ArrayList(afterwards); afterwards.clear(); for (check in checks) check() }
    }

    /** With [loose], what nothing determines stays open. */
    private fun settle(firstVar: Int, firstLambda: Int, loose: Boolean) {
        while (true) {
            val ready = (firstLambda until postponed.size).firstOrNull { i -> inputsKnown(postponed[i]) }
            if (ready != null) {
                val p = postponed[ready]
                for (i in firstLambda until postponed.size) postponed[i].let { q ->
                    if (q.call !== p.call && q.expr.node < p.expr.node && !inputsKnown(q) && inputVars(q).any { v -> infer.solve(v) == null }) decline("order of lambdas")
                }
                analyze(postponed.removeAt(ready))
                continue
            }
            val vars = (firstVar until open.size).map { open[it] }.filter { it.fixed == null && it !in kept }
            if (vars.isEmpty()) {
                if (postponed.size > firstLambda) decline("lambda without a type")
                break
            }
            val waiting = (firstLambda until postponed.size).flatMap { inputVars(postponed[it]) }.toSet()
            // What only the bound of a parameter says comes after what a value says, but before what has open types in it.
            val sure = if (vars.none(infer::bounded)) vars else vars.filterNot { infer.bounded(it) || tangled(it) }.let { all ->
                if (all.any(infer::valued)) all
                else if (all.any { infer.solve(it) != null } && vars.any { v -> infer.bounded(v) && v.derived.any { it != Builtins.anyOrNull } }) decline("type of a bound beside that of a use")
                else vars
            }
            val pool = if (waiting.isEmpty()) sure else sure.filter { it in waiting || dependsOn(it, waiting) }.ifEmpty { sure }
            fun known(v: InferVar) = infer.solve(v) != null
            val next = pool.firstOrNull { proper(it) && known(it) } ?: pool.firstOrNull { !tangled(it) && known(it) } ?: pool.firstOrNull { known(it) } ?: vars.firstOrNull { proper(it) && known(it) } ?: vars.firstOrNull { postponed.size == firstLambda && related(it, vars) != null }
            if (next == null) {
                // A reference says what its inputs are, if nothing else does.
                val reference = (firstLambda until postponed.size).firstOrNull { ast.kind(postponed[it].expr.node) == CALLABLE_REFERENCE_EXPRESSION }
                if (reference != null) {
                    analyze(postponed.removeAt(reference))
                    continue
                }
                // The body around the call has said what this is but for an argument of the type, as in `run { }` within `buildList { }`.
                val shown = if (postponed.size > firstLambda) pool.firstOrNull { shown(it) != null } else null
                if (shown != null) {
                    if (!infer.fix(shown, shown(shown)!!)) decline("type mismatch")
                    continue
                }
                if (postponed.size > firstLambda) {
                    // K2 settles this one first, without what the lambda will tell.
                    val first = vars.filter { infer.solve(it) != null }
                    if (first.size > 1) decline("builder inference")
                    if (first.isEmpty()) build(firstLambda)
                    else if (!infer.fix(first[0], infer.solve(first[0])!!)) decline("type mismatch")
                    continue
                }
                if (loose) { open.removeAll { it.fixed != null }; return }
                // The lambda around the call can still determine these.
                fun touches(v: InferVar) = (v.lowers + v.equals + v.uppers.drop(v.bounds)).any { building(it) } || builders.any { b -> b.fixed == null && (b.lowers + b.equals + b.uppers).any { mentions(infer.zonk(it), v) } }
                if (!vars.all { touches(it) }) decline("not enough information to infer a type")
                keep(vars)
                break
            }
            infer.beforeLiterals(next, vars)?.let { first ->
                if (!infer.fix(first, infer.solve(first) ?: decline("not enough information to infer a type"))) decline("type mismatch")
                continue
            }
            if (vague && next in waiting && next.lowers.isEmpty() && next.equals.isEmpty()) decline("builder in a branch without a type")
            val outer = related(next, vars)?.takeIf { postponed.size == firstLambda || infer.solve(next) != null }
            // The open type has to be weighed against the others when it is known.
            if (outer == null && next.lowers.any { building(it) } && next.lowers.any { !infer.zonk(it).mentionsVar() }) {
                if (postponed.size > firstLambda || vars.size > 1) decline("builder inference")
                keep(vars)
                break
            }
            val type = outer ?: infer.solve(next)!!
            if (!infer.fix(next, type)) decline("type mismatch")
        }
        if (kept.isEmpty()) while (open.size > firstVar) open.removeLast()
        else for (i in open.size - 1 downTo firstVar) if (open[i] !in kept) open.removeAt(i)
    }

    /** Variables of calls around the current one that only the body of a lambda can determine. */
    private val builders get() = infer.builders

    /** How many lambdas went through [build]. */
    protected var builds = 0

    protected fun unsolved(): Set<InferVar> = if (builders.isEmpty()) emptySet() else builders.filterTo(HashSet()) { it.fixed == null && infer.solve(it) == null }

    /** Whether the type is one that the body of a lambda still has to determine. */
    protected fun building(t: Type): Boolean = infer.zonk(t).let { it is VarType && it.v in builders }

    /** Whether the type has a part that the body of a lambda still has to determine. */
    protected fun partOpen(t: Type): Boolean = builders.isNotEmpty() && variables(infer.zonk(t)).any { it in builders }

    /** The variables of the builders around the innermost one. */
    private var outside: Set<InferVar> = emptySet()

    protected val nesting: Boolean get() = outside.isNotEmpty()

    /** Whether values of an inner and an outer builder meet in one call. K2 settles the two in an order of its own. */
    protected fun mixed(types: List<Type>): Boolean = nesting && types.map { variables(infer.zonk(it)) }.let { all -> all.any { t -> t.any { it in outside } } && all.any { t -> t.any { it in builders && it !in outside } } }

    /** The variables of finished calls that wait for the end of the lambda around them. */
    private val kept = HashSet<InferVar>()

    private fun keep(vars: List<InferVar>) {
        kept.addAll(vars)
        builders.addAll(vars)
    }

    /** Whether the variable is one that the body of a lambda determines, or below such a one. */
    private fun built(v: InferVar, seen: MutableSet<InferVar>): Boolean = v in builders || seen.add(v) && (v.uppers + v.equals).any { u -> infer.zonk(u).let { it is VarType && built(it.v, seen) } }

    /** The type a variable gets from one that belongs to a call further out. */
    private fun related(v: InferVar, own: List<InferVar>): Type? {
        if (builders.isEmpty()) return null
        // What is known of the open type is also known of a type above it.
        v.lowers.map { infer.zonk(it) }.filter { building(it) }.distinct().singleOrNull()?.let { t ->
            val known = (t as VarType).v.lowers
            if (v.equals.isEmpty() && v.lowers.all { l -> infer.zonk(l) == t || known.any { it == l || infer.zonk(it) == infer.zonk(l) } }) return t
        }
        if (infer.solve(v) != null) return if (infer.fromLiterals(v)) v.asked.map { infer.zonk(it) }.filter { it != Builtins.anyOrNull }.takeIf { all -> all.all { it is VarType && !it.nullable && !it.definite && built(it.v, hashSetOf(v)) } }?.firstOrNull().also { t -> if (t == null && (v.wanted.any { u -> infer.zonk(u).let { it is VarType && built(it.v, hashSetOf(v)) } } || builders.any { b -> b !== v && b.lowers.any { l -> infer.zonk(l).let { it is VarType && it.v === v } } })) decline("literal beside other numbers in a builder") } else null
        fun outer(t: Type) = own.none { mentions(t, it) } && builders.any { mentions(t, it) }
        v.equals.map { infer.zonk(it) }.firstOrNull { outer(it) }?.let { return it }
        return (v.lowers + v.uppers.drop(v.bounds)).map { infer.zonk(it) }.filter { it != Builtins.anyOrNull }.distinct().singleOrNull()?.takeIf { outer(it) }
    }

    /** Whether the call at hand is the value of a branch that can be anything. K2 does not carry what a builder finds out through such a branch. */
    protected var vague = false

    /** Resolves lambdas such as that of `buildList` while the types of their inputs are open. Their bodies then say what they are. */
    private fun build(firstLambda: Int) {
        if (vague) decline("builder in a branch without a type")
        if ((firstLambda until postponed.size).any { ast.kind(postponed[it].expr.node) != LAMBDA_EXPRESSION || functionType(infer.zonk(postponed[it].wanted), null) == null }) decline("not enough information to infer a type")
        // An input that is nothing but an open type has no members to learn from. Such a lambda waits for what the others say.
        val ready = (firstLambda until postponed.size).filter { i -> functionType(infer.zonk(postponed[i].wanted), null)!!.args.dropLast(1).any { a -> infer.zonk(a.type).let { it !is VarType && variables(it).isNotEmpty() } } }
        if (ready.isEmpty()) decline("not enough information to infer a type")
        if (ready.any { i -> functionType(infer.zonk(postponed[i].wanted), null)!!.args.dropLast(1).any { p -> infer.zonk(p.type).classType?.args.orEmpty().any { it.variance != Variance.INV && it.variance != Variance.STAR && infer.zonk(it.type) is VarType } } }) decline("projected type in builder inference")
        val lambdas = ready.map { postponed[it] }
        for (i in ready.asReversed()) postponed.removeAt(i)
        val before = HashSet(builders)
        val around = outside
        outside = before
        for (p in lambdas) {
            val inputs = functionType(infer.zonk(p.wanted), null)!!.args.dropLast(1)
            if (inputs.any { it.variance != Variance.INV }) decline("not enough information to infer a type")
            val built = inputVars(p)
            // K2 settles `if (b) buildSet { … } else null` without the call, which it cannot.
            if (open.any { v -> v !in built && v.fixed == null && v.lowers.size > 1 && v.lowers.any { l -> infer.zonk(l).let { it is ClassType && built.any { b -> mentions(it, b) } } } }) decline("builder in a branch")
            builders.addAll(built)
            builds++
            analyze(p)
        }
        outside = around
        // The variables that calls in the body left open now belong to this call.
        if (before.isEmpty()) kept.clear()
        builders.clear()
        builders.addAll(before)
        if (before.isNotEmpty()) builders.addAll(kept)
    }

    /** A receiver whose type is open gets the type that the body has shown so far. */
    protected fun receiver(e: Expr): Expr {
        val t = infer.zonk(e.type)
        if (t is VarType && t.v in builders) {
            if (!infer.fix(t.v, infer.solve(t.v) ?: shown(t.v) ?: decline("receiver type is not inferred"))) decline("type mismatch")
            e.type = infer.zonk(e.type)
        }
        return e
    }

    /** What the body has said of a variable, where only the arguments of the type are still open. */
    private fun shown(v: InferVar): Type? = (v.lowers + v.equals).map { infer.zonk(it) }.filter { it is ClassType }.distinct().singleOrNull()?.takeIf { t -> variables(t).let { all -> all.isNotEmpty() && all.all { it in builders } } }

    private fun dependsOn(v: InferVar, targets: Set<InferVar>): Boolean = targets.any { t -> (t.lowers + t.equals + t.uppers).any { mentions(infer.zonk(it), v) } }
    private fun proper(v: InferVar): Boolean = v.equals.any { !infer.zonk(it).mentionsVar() } || (v.lowers + v.equals).none { infer.zonk(it).mentionsVar() }

    /** Whether a type around the variable has an open type as an argument, as in `List<T>`. K2 settles such a variable last, unless a lambda around the call determines the open type. */
    private fun tangled(v: InferVar): Boolean = (v.lowers + v.equals + v.uppers).any { u -> infer.zonk(u).let { it !is VarType && it.mentionsVar() && variables(it).any { o -> o !in builders } } }

    protected fun mentions(t: Type, v: InferVar): Boolean = when (t) {
        is ClassType -> t.args.any { it.variance != Variance.STAR && mentions(it.type, v) }
        is VarType -> t.v === v
        is FlexType -> mentions(t.lower, v)
        else -> false
    }

    private fun collect(t: Type, into: MutableSet<InferVar>) {
        when (t) {
            is ClassType -> t.args.forEach { if (it.variance != Variance.STAR) collect(it.type, into) }
            is VarType -> into.add(t.v)
            is FlexType -> collect(t.lower, into)
            else -> Unit
        }
    }

    private fun inputVars(p: Postponed): Set<InferVar> {
        val result = LinkedHashSet<InferVar>()
        val t = infer.zonk(p.wanted)
        if (t is VarType) { result.add(t.v); return result }
        val inputs = functionType(t, null)?.args?.dropLast(1) ?: return result
        val literal = if (ast.kind(p.expr.node) == LAMBDA_EXPRESSION) ast.child(p.expr.node, FUNCTION_LITERAL) else -1
        val named = if (literal < 0) emptyList() else ast.children(ast.child(literal, VALUE_PARAMETER_LIST), VALUE_PARAMETER)
        for ((i, a) in inputs.withIndex()) {
            // The lambda gives this one a type of its own.
            if (named.getOrNull(i - inputs.size + named.size)?.let { ast.has(it, TYPE_REFERENCE) } == true) continue
            if (a.variance != Variance.STAR) collect(infer.zonk(a.type), result)
        }
        return result
    }

    private fun inputsKnown(p: Postponed): Boolean {
        val t = infer.zonk(p.wanted)
        // A reference says what it is on its own, so that it does not wait for the other arguments.
        if (t is VarType && ast.kind(p.expr.node) == CALLABLE_REFERENCE_EXPRESSION) return t.v.uppers.all { u -> infer.zonk(u).let { it is VarType || functionType(it, null) == null } }
        if (t is VarType && ast.kind(p.expr.node) == LAMBDA_EXPRESSION && asked(t.v) != null) return true
        if (t is VarType) return t.v.lowers.isEmpty() && t.v.equals.isEmpty() && t.v.uppers.all { u -> infer.zonk(u).let { it is VarType || functionType(it, null) == null } }
        return inputVars(p).all { it in builders } || ast.kind(p.expr.node) == CALLABLE_REFERENCE_EXPRESSION && only(p)
    }

    /** Whether a reference can only mean one function here, which then says what the open types of the call are. */
    private fun only(p: Postponed): Boolean {
        val saved = scope
        scope = p.scope
        return single(p.expr.node, p.wanted).also { scope = saved }
    }

    /**
     * Resolves the lambdas of a nested call whose inputs are known, so that
     * their results take part in the outer call. An input is also known when
     * the [result] of the call has nothing to do with it, because then the
     * outer call cannot say more about it.
     */
    protected fun advance(firstLambda: Int, result: Type) {
        while (true) {
            val ready = (firstLambda until postponed.size).firstOrNull { i -> ast.kind(postponed[i].expr.node).let { it == LAMBDA_EXPRESSION && !yieldsLambda(postponed[i].expr.node) || it == CALLABLE_REFERENCE_EXPRESSION } && infer.zonk(postponed[i].wanted) !is VarType && inputsKnown(postponed[i]) }
            if (ready != null) {
                analyze(postponed.removeAt(ready))
                continue
            }
            val outside = variables(result)
            fun apart(v: InferVar) = v !in outside && v !in builders && outside.none { o -> (o.lowers + o.equals + o.uppers).any { mentions(infer.zonk(it), v) } || (v.lowers + v.equals + v.uppers).any { mentions(infer.zonk(it), o) } }
            /** The variables that [vars] depend on, which come first. */
            fun needed(vars: Set<InferVar>): Set<InferVar> {
                val all = LinkedHashSet(vars)
                val todo = ArrayDeque(vars)
                while (todo.isNotEmpty()) { val v = todo.removeLast(); for (t in v.lowers + v.equals + v.uppers) for (o in variables(t)) if (all.add(o)) todo.add(o) }
                return all
            }
            val next = (firstLambda until postponed.size).firstOrNull { i ->
                ast.kind(postponed[i].expr.node).let { it == LAMBDA_EXPRESSION && !yieldsLambda(postponed[i].expr.node) || it == CALLABLE_REFERENCE_EXPRESSION } && infer.zonk(postponed[i].wanted) !is VarType && needed(inputVars(postponed[i])).all { apart(it) && (!proper(it) || infer.solve(it) != null) }
            } ?: return
            val rest = needed(inputVars(postponed[next])).toMutableList()
            while (rest.isNotEmpty()) {
                val v = rest.firstOrNull(::proper)?.let { infer.beforeLiterals(it, rest) ?: it } ?: return
                if (!infer.fix(v, infer.solve(v) ?: return)) decline("type mismatch")
                rest.remove(v)
            }
        }
    }

    /** Whether the result is another lambda, which has to know what the outer call wants of it. */
    protected fun yieldsLambda(n: Int): Boolean = givesLambda(ast.child(ast.child(n, FUNCTION_LITERAL), BLOCK))

    /** Whether a branch of the expression is a lambda, whose inputs the parameter for the whole expression tells. */
    protected abstract fun givesLambda(n: Int): Boolean

    /** The lambda that does what the reference [e] does, for an inline function that puts the call in its own code. */
    private fun opened(e: Expr, wanted: Type): Expr {
        val kind = wanted.classType?.symbol as? FunctionClass ?: return e
        if (!kind.id.startsWith("kotlin/Function") && !kind.isComposableFunction) return e
        val f = Frame(frame, frame.owner, frame.name)
        val inputs: List<Local>
        val body: Expr
        // Other values have to be computed before the call, even if nothing uses the reference.
        fun fixed(x: Expr?) = x == null || x.real is ThisRef || x.real.let { it is GetLocal && !it.local.isVar && !it.local.inlineable && it.local.delegate == null && !it.local.shared }
        when {
            e is FunctionRef && fixed(e.bound) && !e.suspends && e.sam == null -> { inputs = e.inputs; body = e.call }
            // The class of a value is asked of the object that a reference gets, even for a primitive.
            e is PropertyRef && !kind.isComposableFunction && e.bound == null && e.prop.name != "javaClass" -> {
                val types = infer.zonk(e.type).classType!!.args.map { it.type }
                inputs = types.dropLast(1).map { Local("p0", it, false) }
                val self = inputs.firstOrNull()?.let { GetLocal(it, it.type) }
                body = GetProp(e.prop, self.takeIf { e.prop.owner != null }, self.takeIf { e.prop.receiver != null }, types.last()).also { it.declared = types.last(); it.owner = e.owner }
            }
            else -> return e
        }
        for (l in inputs) l.owner = f
        f.isLambda = true
        f.inlined = true
        f.composable = kind.isComposableFunction
        f.beforeSuper = frame.beforeSuper
        f.params = inputs
        f.result = body.type
        val self = (e as? FunctionRef)?.receiver?.let { l -> l.owner = f; SetLocal(l, e.bound!!, declares = true) }
        val value = if (infer.zonk(body.type) == Builtins.unit) body else Return(f, body)
        f.body = if (self == null) value else Block(listOf(self, value), value.type)
        val type = ClassType(if (f.composable) library.composableFunction(inputs.size) else library.classOrNull("kotlin/Function${inputs.size}")!!, (inputs.map { it.type } + body.type).map { Arg(Variance.INV, it) }, false)
        return LambdaExpr(f, type).also { it.line = e.line; it.name = if (e is FunctionRef) e.name else (e as PropertyRef).name }
    }

    private fun followsFunction(n: Int): Boolean {
        val list = ast.parent(ast.parent(n))
        return ast.kind(list) == VALUE_ARGUMENT_LIST && ast.children(list, VALUE_ARGUMENT).any { it < n && ast.kind(ast.last(it)) == FUNCTION }
    }

    private fun analyze(p: Postponed) {
        val savedScope = scope
        val savedFlow = flow
        val savedFrame = frame
        val savedPromise = promised
        promised = p.promises
        scope = p.scope
        flow = p.flow
        frame = p.frame
        val wanted = infer.zonk(p.wanted)
        val n = p.expr.node
        // Only what the function declares makes a functional interface of a lambda, not what a type argument turns out to be.
        if (p.wanted is VarType && wanted.classType?.let { it.symbol !is FunctionClass && samType(it) != null } == true) decline("type mismatch")
        if (ast.kind(n) == CALLABLE_REFERENCE_EXPRESSION) {
            // Neither a type variable nor `Any` says anything about the function.
            val open = wanted is VarType || wanted.isClass("kotlin/Any")
            val e = reference(n, if (open) null else wanted) ?: decline("callable reference")
            if (p.wanted is VarType && (e as? FunctionRef)?.adapted == true) decline("adapted reference for a type parameter")
            if (open) { if (!infer.sub(e.type, wanted)) decline("type mismatch") }
            p.expr.actual = if (p.inlined) opened(e, wanted) else e
        } else if (isBranched(p.expr)) {
            val e = branched(n, wanted)
            if (!infer.sub(e.type, wanted)) decline("type mismatch")
            p.expr.actual = e
        } else {
            val shape = if (p.expr.early == null) shape(wanted) else null
            val target = shape ?: functionType(wanted, null)
            // K2 does not take the shape of a lambda from one anonymous function before it.
            if (target?.ext == true && p.wanted.let { it is VarType && it.v.lowers.size <= 1 } && ast.has(ast.child(n, FUNCTION_LITERAL), VALUE_PARAMETER_LIST) && followsFunction(n)) decline("lambda with the type of another value")
            // As an argument, a lambda does not name the receiver of its type.
            if (target?.ext == true && p.wanted !is VarType && ast.child(ast.child(n, FUNCTION_LITERAL), VALUE_PARAMETER_LIST).let { it >= 0 && ast.children(it, VALUE_PARAMETER).size == target.args.size - 1 }) decline("lambda that names its receiver")
            val early = p.expr.early
            val definite = p.expr.definite
            if (definite && (early != null || target == null || shape != null)) decline("lambda for an interface of Java with explicit type arguments")
            val lambda = if (early != null) resolved(early, target!!) else if (target == null) lambda(n, null, false, 0, null, p.inlined, p.inPlace, null)
            else lambda(n, target.args.dropLast(1).map { input(it) }, target.ext, target.contexts, output(target.args.last()).let { if (definite && it is FlexType) it.lower else it }, p.inlined, p.inPlace, target.symbol.lambdaKind)
            if (definite) lambda.frame.result = output(target!!.args.last())
            if (target == null || shape != null) {
                if (!infer.sub(lambda.type, wanted)) decline("type mismatch")
            } else {
                val c = wanted.classType!!
                if (c.symbol !is FunctionClass) {
                    lambda.sam = plainArgs(c)
                    lambda.type = lambda.sam!!
                }
            }
            p.expr.actual = lambda
        }
        p.expr.type = p.expr.actual!!.type
        promised = savedPromise
        scope = savedScope
        frame = savedFrame
        flow = if (p.inPlace) savedFlow.withAssignments(flow) else savedFlow
        if (p.inPlace || p.inlined) flow = flow.forgetNames(assignedNames(ast, n))
    }

    private fun asked(v: InferVar): ClassType? {
        if (v.equals.isNotEmpty()) return null
        val asked = v.uppers.map { infer.zonk(it) }.filter { it is ClassType && it.symbol is FunctionClass && !it.mentionsVar() }.distinct().singleOrNull() as ClassType?
        return asked?.takeIf { it.args.all { a -> a.variance == Variance.INV } }
    }

    /**
     * The function type of a lambda that stands for a type variable, if a use
     * of the variable asks for a function. The lambda then has the inputs of
     * that function and a result of its own.
     */
    protected fun shape(wanted: Type): ClassType? {
        val v = (infer.zonk(wanted) as? VarType)?.v ?: return null
        val asked = asked(v) ?: return null
        val result = asked.args.last().type
        if (result == Builtins.unit) return asked.with(false) as ClassType
        val own = InferVar(TypeParam("R", Variance.INV).also { it.bounds = listOf(Builtins.anyOrNull) })
        open.add(own)
        if (!infer.sub(own.type, result)) decline("type mismatch")
        return ClassType(asked.symbol, asked.args.dropLast(1) + Arg(Variance.INV, own.type), false, asked.ext, contexts = asked.contexts)
    }

    /** Gives a lambda that was resolved to choose the function the type it has there. */
    private fun resolved(early: Deferred.Early, target: ClassType): LambdaExpr {
        val lambda = early.lambda
        val result = output(target.args.last())
        open.addAll(early.open)
        // What only literals say can still become a number of another type.
        val given = lambda.frame.returned.map { infer.zonk(it) }.let { all -> if (infer.onlyLiterals(all)) infer.joinValues(all) else lambda.frame.result!! }
        if (!infer.sub(given, result)) decline("type mismatch")
        // K2 leaves such a number in a call within the lambda open as well.
        if (early.decided && given == Builtins.int && result is VarType) later {
            for (u in result.v.uppers.drop(result.v.bounds)) if (u is VarType && infer.zonk(u).with(false) != given) decline("literal in a lambda that chooses the function")
        }
        lambda.frame.result = result
        val t = lambda.type as ClassType
        lambda.type = ClassType(t.symbol, t.args.dropLast(1) + Arg(Variance.INV, result), false, t.ext, contexts = t.contexts)
        // What the lambda has assigned, seen from where the call goes on.
        flow = if (flow === early.before) early.after else decline("overload by lambda result after other lambdas")
        return lambda
    }

    private fun input(a: Arg): Type = when (a.variance) { Variance.STAR -> Builtins.nothing; else -> infer.zonk(a.type) }
    private fun output(a: Arg): Type = if (a.variance == Variance.STAR) Builtins.anyOrNull else infer.zonk(a.type)
    private fun plainArgs(c: ClassType): ClassType = ClassType(c.symbol, c.args.map { Arg(Variance.INV, if (it.variance == Variance.STAR) Builtins.anyOrNull else it.type) }, false)
}

/** The class of the package with the [name] of an imported interface, which was [found] at the [level] of imports. Nobody can create the interface, so a call means the class. */
internal fun FileScope.behind(name: String, found: Any?, level: Int): ClassSymbol? =
    if (level == 0 && found is ClassSymbol && found.isInterface && found.kind != ClassKind.ANNOTATION && !found.functional) (file.module.classifier(file.pack, name) as? ClassSymbol)?.takeIf { it !== found } else null

internal fun FileScope.classifierLevel(name: String): Int {
    if (named(name).any { file.module.classifierByPath(it.path) != null }) return 0
    if (file.module.classifier(file.pack, name) != null) return 1
    if (stars.any { (file.module.classifier(it.path, name) ?: (file.module.classifierByPath(it.path) as? ClassSymbol)?.nested(name)) != null }) return 2
    return 3
}
