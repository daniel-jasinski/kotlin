package org.jetbrains.kotlin.direct

import java.nio.file.Path

enum class ClassKind { CLASS, INTERFACE, ENUM, ENUM_ENTRY, ANNOTATION, OBJECT }
enum class Modality { FINAL, OPEN, ABSTRACT, SEALED }
enum class Visibility { PRIVATE, PROTECTED, INTERNAL, PUBLIC, PACKAGE, LOCAL }
enum class Origin { SOURCE, KOTLIN, JAVA, BUILTIN }

/** The superclass of every record. */
internal const val RECORD = "java/lang/Record"

/** A class id is `package/path/Outer.Nested`. Members are those the class itself declares. */
abstract class ClassSymbol(val id: String, val origin: Origin) {
    abstract val kind: ClassKind
    abstract val modality: Modality
    abstract val visibility: Visibility
    abstract val outer: ClassSymbol?
    open val inner: Boolean get() = false
    open val published: Boolean get() = false

    /** Where an annotation that no JVM code has can stand in common code, null for any other class. */
    open val optionalTargets: Set<String>? get() = null
    open val data: Boolean get() = false
    open val value: Boolean get() = false

    /** The type and the name of the one property of a value class that has a field. */
    open val underlying: Type? get() = null
    open val underlyingName: String? get() = null
    open val functional: Boolean get() = false
    open val companionObject: Boolean get() = false

    /** Own parameters, then those of the outer classes an inner class can see. */
    abstract val params: List<TypeParam>

    /** How many parameters there are, which can be known before what bounds them. */
    open val parameterCount: Int get() = params.size
    abstract val supertypes: List<ClassType>
    abstract val constructors: List<FunctionSymbol>
    abstract fun functions(name: String): List<FunctionSymbol>
    abstract fun properties(name: String): List<PropertySymbol>
    abstract fun nested(name: String): ClassSymbol?
    open fun alias(name: String): AliasSymbol? = null

    /** The class or alias of a name that the class declares. */
    fun classifier(name: String): Any? = nested(name) ?: alias(name)
    abstract val companion: ClassSymbol?
    abstract val memberNames: Set<String>
    open val sealedInheritors: List<ClassSymbol>? get() = null
    open val entries: List<PropertySymbol> get() = emptyList()

    /** The opt-in markers of the class and of those around it. */
    open val optIn: List<String> get() = emptyList()

    /** The opt-in markers a direct subclass needs. */
    open val subclassOptIn: List<String> get() = emptyList()

    /** The annotations of this very class that keep the receivers of nested scopes apart. */
    protected open val ownScopeMarkers: List<String> get() = emptyList()

    /** Those of the class and all its supertypes. */
    val scopeMarkers: Set<String> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        ancestry.keys.flatMapTo(LinkedHashSet()) { it.ownScopeMarkers }.ifEmpty { emptySet() }
    }

    /** Whether the class has `@RestrictsSuspension`. */
    open val restrictsSuspension: Boolean get() = false

    /** Static Java members, in a separate scope because a subclass sees them without an instance. */
    open fun staticFunctions(name: String): List<FunctionSymbol> = emptyList()
    open fun staticProperties(name: String): List<PropertySymbol> = emptyList()

    val name: String = id.substringAfterLast('/').substringAfterLast('.')
    val pack: String = id.substringBeforeLast('/', "")
    abstract val jvmName: String

    /** The descriptor of an instance. It is one string, so that equal ones are mostly the same. */
    internal val reference: String get() = written ?: "L$jvmName;".also { written = it }
    private var written: String? = null
    val superclass: ClassSymbol? get() = supertypes.firstOrNull { !it.symbol.isInterface }?.symbol
    val isInterface: Boolean get() = kind == ClassKind.INTERFACE || kind == ClassKind.ANNOTATION
    val isObject: Boolean get() = kind == ClassKind.OBJECT

    private var notNull: ClassType? = null
    private var orNull: ClassType? = null
    fun plain(nullable: Boolean): ClassType =
        if (nullable) orNull ?: ClassType(this, emptyList(), true).also { orNull = it }
        else notNull ?: ClassType(this, emptyList(), false).also { notNull = it }

    /** The type of `this` inside the class. */
    val self: ClassType by lazy(LazyThreadSafetyMode.PUBLICATION) {
        if (params.isEmpty()) plain(false) else ClassType(this, params.map { Arg(Variance.INV, it.type) }, false)
    }

    /** Every supertype by symbol, in terms of this class's own parameters. */
    val ancestry: Map<ClassSymbol, ClassType> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val result = LinkedHashMap<ClassSymbol, ClassType>()
        result[this] = self
        for (parent in supertypes) {
            if (parent.symbol === this) decline("cyclic hierarchy")
            val subst = substOf(parent)
            for ((symbol, view) in parent.symbol.ancestry) {
                val known = result[symbol]
                if (known == null) result[symbol] = subst(view) as ClassType
                // What Kotlin declares is more precise than what it has from Java.
                else if (known.args.any { it.type is FlexType }) (subst(view) as ClassType).let { if (it.args.none { a -> a.type is FlexType }) result[symbol] = it }
            }
        }
        result
    }

    private val scopes = java.util.concurrent.ConcurrentHashMap<String, List<Member<FunctionSymbol>>>()
    private val propertyScopes = java.util.concurrent.ConcurrentHashMap<String, List<Member<PropertySymbol>>>()

    /** Whether a function of Java can be among those of the class. The library has some that stand for a class of Java. */
    val reachesJava: Boolean by lazy(LazyThreadSafetyMode.PUBLICATION) { ancestry.keys.any { it.origin == Origin.JAVA || it.id.startsWith("kotlin/") && it.id != "kotlin/Any" } }

    /** Declared and inherited functions, without those another one in the list overrides. */
    fun allFunctions(name: String): List<Member<FunctionSymbol>> {
        scopes[name]?.let { return it }
        return inherit(functions(name), { it.allFunctions(name) }, ::overrides).also { scopes[name] = it }
    }

    fun allProperties(name: String): List<Member<PropertySymbol>> {
        propertyScopes[name]?.let { return it }
        return inherit(properties(name), { it.allProperties(name) }, ::overridesProperty).also { propertyScopes[name] = it }
    }

    private val lacking = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

    /** Whether an instance has nothing of this name, no getter that Java would have for it and no class either. Most questions have this answer. */
    fun lacks(name: String, module: Module): Boolean = lacking[name] ?: (allFunctions(name).isEmpty() && allProperties(name).isEmpty() && module.readers(name).all { allFunctions(it).isEmpty() } &&
        ancestry.keys.all { it.nested(name) == null && it.alias(name) == null }).also { lacking[name] = it }

    private inline fun <S : CallableSymbol> inherit(
        own: List<S>, inherited: (ClassSymbol) -> List<Member<S>>, overrides: (S, Subst, S, Subst) -> Boolean,
    ): List<Member<S>> {
        val result = ArrayList<Member<S>>(own.size)
        for (f in own) result.add(Member(f, self))
        for (parent in supertypes) {
            val subst = substOf(parent)
            for (m in inherited(parent.symbol)) {
                // Nobody sees a field such as `values` in the maps of Java.
                if (m.symbol.visibility == Visibility.PRIVATE || m.symbol.visibility == Visibility.PACKAGE && m.symbol is PropertySymbol && m.symbol.owner!!.id.startsWith("java/")) continue
                val view = subst(m.owner) as ClassType
                val at = result.indexOfFirst { overrides(it.symbol, substOf(it.owner), m.symbol, substOf(view)) }
                if (at < 0) result.add(Member(m.symbol, view))
                else {
                    // Neither overrides the other when both are inherited. The one from the subtype wins, then an implementation, then the narrower result.
                    val known = result[at]
                    if (known.symbol !== m.symbol && known.symbol.owner !== this && !(known.symbol.owner !== m.symbol.owner && known.symbol.owner!!.ancestry.containsKey(m.symbol.owner!!)) && (m.symbol.owner !== known.symbol.owner && m.symbol.owner!!.ancestry.containsKey(known.symbol.owner!!) ||
                        (known.symbol.modality == Modality.ABSTRACT || origin == Origin.JAVA) && (m.symbol.modality != Modality.ABSTRACT && known.symbol.modality == Modality.ABSTRACT || narrower(Member(m.symbol, view), known) < 0))
                    ) result[at] = Member(m.symbol, view)
                }
            }
        }
        return result
    }

    override fun toString() = id
}

/** Whether a call can leave the parameter out. An override takes its defaults from what it overrides. */
internal fun FunctionSymbol.hasDefault(i: Int): Boolean = params[i].default || defaultSource(i) != null

/** The overridden function that declares the default of a parameter. */
internal fun FunctionSymbol.defaultSource(i: Int): Member<FunctionSymbol>? {
    val c = owner ?: return null
    if (!isOverride && origin == Origin.SOURCE || params[i].default) return null
    for (parent in c.supertypes) {
        val view = substOf(parent)
        for (m in parent.symbol.allFunctions(name)) {
            if (m.symbol.params.size != params.size) continue
            val owner = view(m.owner) as ClassType
            if (!overrides(this, Subst.NONE, m.symbol, substOf(owner))) continue
            if (m.symbol.params[i].default) return Member(m.symbol, owner)
            m.symbol.defaultSource(i)?.let { return Member(it.symbol, substOf(owner)(it.owner) as ClassType) }
        }
    }
    return null
}

/** A callable and the supertype it was found in, in terms of the class that was searched. */
class Member<S : CallableSymbol>(val symbol: S, val owner: ClassType)

internal fun substOf(t: ClassType): Subst =
    if (t.args.isEmpty()) Subst.NONE else ArrayList<Type>(t.args.size).let { before ->
        t.args.forEachIndexed { i, a ->
            val p = t.symbol.params[i]
            // `Out<out T>` is `Out<T>`, and `Out<*>` is `Out` of the bound.
            before.add(if (a.variance == Variance.INV || a.variance == Variance.OUT && p.variance == Variance.OUT) a.type
            else capture(a, p, t, before).let { if (a.variance == Variance.STAR && p.variance == Variance.OUT && p.bounds.size < 2) it.upper else it })
        }
        Subst(t.symbol.params, before)
    }

/** The unknown [arg] for [param] of [t], where the parameters [before] it stand for known or captured types. */
private fun capture(arg: Arg, param: TypeParam, t: ClassType, before: List<Type>): CapturedType {
    val earlier = t.symbol.params.subList(0, before.size)
    fun within(b: Type) = !mentionsParam(b) { it !== param && it !in earlier }
    val known = Subst.of(earlier, before.toList())
    // A raw type is one of unknown arguments where it bounds a parameter.
    fun unknown(b: Type) = if (isRaw(b)) (b as FlexType).upper.let { FlexType(it.with(false), it) } else b
    val declared = param.bounds.map(::unknown).mapNotNull { b -> if (b is ClassType && within(b) && !mentionsParam(b) { it === param }) known(b) else bound(b, t) }.let { if (it.size > 1 && it.all { b -> b is ClassType }) InterType(it) else it.firstOrNull() }
    val upper = when (arg.variance) {
        Variance.OUT -> arg.type
        else -> declared ?: Builtins.anyOrNull
    }
    // The bound `Enum<E>` of `E` says more about the captured type than `Enum<*>` does.
    val exact = param.bounds.singleOrNull()?.takeIf { b -> within(b) && (mentionsParam(b) { it === param } || arg.variance == Variance.OUT && mentionsParam(b) { true }) }
    return CapturedType(arg, upper, bound = if (exact == null) null else ({ c -> Subst.of(earlier + param, before.take(earlier.size) + c)(exact) }), real = declared != null && !admitsNull(declared))
}

/** An argument that only needs other parameters of [t] whose arguments are known exactly. */
private fun known(a: Arg, t: ClassType): Arg? {
    val exact = t.symbol.params.indices.filter { t.args[it].variance == Variance.INV }
    val params = exact.map { t.symbol.params[it] }
    return if (mentionsParam(a.type) { it !in params }) null else Arg(a.variance, Subst.of(params, exact.map { t.args[it].type })(a.type))
}

/** What the [bound] of a parameter says about an argument of [t] that is not known. */
private fun bound(bound: Type, t: ClassType): Type? = when (bound) {
    is ParamType -> t.symbol.params.indexOf(bound.param).takeIf { it >= 0 }?.let { i ->
        val known = t.args[i]
        if (known.variance == Variance.INV || known.variance == Variance.OUT) known.type.let { if (bound.nullable) it.with(true) else it } else bound.param.bounds.firstNotNullOfOrNull { bound(it, t) }
    }
    is ClassType -> if (bound.args.none { recursive(it) }) bound else ClassType(bound.symbol, bound.args.map { if (recursive(it)) known(it, t) ?: Arg(Variance.STAR, Builtins.anyOrNull) else it }, bound.nullable)
    is FlexType -> bound(bound.lower, t)?.let { lower -> bound(bound.upper, t)?.let { flexible(lower, it) } }
    else -> null
}

private fun recursive(a: Arg): Boolean = a.variance != Variance.STAR && recursive(a.type)
private fun recursive(t: Type): Boolean = mentionsParam(t) { true }

/** Whether the type is written with a type parameter for which [wanted] holds. */
internal fun mentionsParam(t: Type, wanted: (TypeParam) -> Boolean): Boolean = when (t) {
    is ClassType -> t.args.any { it.variance != Variance.STAR && mentionsParam(it.type, wanted) }
    is FlexType -> mentionsParam(t.lower, wanted)
    is ParamType -> wanted(t.param)
    is InterType -> t.parts.any { mentionsParam(it, wanted) }
    is CapturedType -> mentionsParam(t.upper, wanted)
    else -> false
}

/** Whether the type is written with a projection that has a type parameter in it. */
internal fun projects(t: Type): Boolean = t.classType?.args.orEmpty().any { it.variance != Variance.STAR && (it.variance != Variance.INV && recursive(it.type) || projects(it.type)) }

/** What is internal to another module is not there for the members of this one. */
private fun isOutOfReach(f: CallableSymbol, g: CallableSymbol) = g.visibility == Visibility.INTERNAL && g.origin == Origin.KOTLIN && f.origin == Origin.SOURCE

internal fun overrides(f: FunctionSymbol, fs: Subst, g: FunctionSymbol, gs: Subst): Boolean = !isOutOfReach(f, g) && matches(f, fs, g, gs)

internal fun overridesProperty(f: PropertySymbol, fs: Subst, g: PropertySymbol, gs: Subst): Boolean = !isOutOfReach(f, g) && matchesProperty(f, fs, g, gs)

/** Whether [f] would override [g] if it could see it. */
internal fun matches(f: FunctionSymbol, fs: Subst, g: FunctionSymbol, gs: Subst): Boolean {
    if (f.params.size != g.params.size || f.typeParams.size != g.typeParams.size || (f.receiver == null) != (g.receiver == null)) return false
    if (f.contexts != g.contexts) return false
    if (f.origin == Origin.JAVA && g.origin == Origin.JAVA && f.jvmDesc != null && f.jvmDesc == g.jvmDesc && f.isStatic == g.isStatic && f.owner !== g.owner) return true
    return sameParams(f, fs, g, gs) && (f.typeParams.isEmpty() || if (f.origin == Origin.JAVA) sameErasure(f, g) else sameBounds(f, fs, g, Subst.of(g.typeParams, f.typeParams.map { it.type }).then(gs)))
}

/** Java overrides by erasure, where a parameter of the type of a type parameter is one of its first bound. */
private fun sameErasure(f: FunctionSymbol, g: FunctionSymbol): Boolean = f.params.indices.all { i ->
    val a = bareParam(f.params[i].type)
    val b = bareParam(g.params[i].type)
    a == null || b == null || a !in f.typeParams || b !in g.typeParams || firstBound(a) === firstBound(b)
}

private fun bareParam(t: Type): TypeParam? = when (t) {
    is FlexType -> bareParam(t.lower)
    is ParamType -> t.param
    is InterType -> t.parts.firstNotNullOfOrNull { bareParam(it) }
    is ClassType -> if (t.symbol.id == "kotlin/Array") t.args.singleOrNull()?.takeIf { it.variance != Variance.STAR }?.let { bareParam(it.type) } else null
    else -> null
}

private fun firstBound(p: TypeParam): Any? = when (val b = p.bounds.firstOrNull()?.let { if (it is FlexType) it.lower else it }) {
    null -> Builtins.any.symbol
    is ClassType -> b.symbol
    is ParamType -> firstBound(b.param)
    else -> b
}

private fun sameBounds(f: CallableSymbol, fs: Subst, g: CallableSymbol, generic: Subst): Boolean = f.typeParams.indices.all { i ->
    val bounds = g.typeParams[i].bounds.map { generic(it) }
    f.typeParams[i].bounds.size == bounds.size && f.typeParams[i].bounds.all { b -> bounds.any { sameParam(fs(b), it) } }
}

internal fun sameParams(f: FunctionSymbol, fs: Subst, g: FunctionSymbol, gs: Subst): Boolean {
    val generic = if (g.typeParams.isEmpty()) gs else Subst.of(g.typeParams, f.typeParams.map { it.type }).then(gs)
    if (f.receiver != null && !sameParam(fs(f.receiver!!), generic(g.receiver!!))) return false
    return f.params.indices.all { sameParam(fs(f.params[it].type), generic(g.params[it].type)) }
}

internal fun matchesProperty(f: PropertySymbol, fs: Subst, g: PropertySymbol, gs: Subst): Boolean {
    if ((f.receiver == null) != (g.receiver == null) || f.contexts != g.contexts) return false
    // A Java field hides a field, but no property.
    if (f.origin == Origin.JAVA && f.getter == null && (g.origin != Origin.JAVA || g.getter != null)) return false
    val generic = if (g.typeParams.size != f.typeParams.size) return false else Subst.of(g.typeParams, f.typeParams.map { it.type }).then(gs)
    return f.inputs.indices.all { sameParam(fs(f.inputs[it]), generic(g.inputs[it])) } && sameBounds(f, fs, g, generic)
}

/** Parameter types agree for overriding when they are equal up to the uncertainty of a Java type. */
private fun sameParam(a: Type, b: Type): Boolean = a == b || when {
    a is FlexType && b is FlexType -> sameParam(a.lower, b.lower) || sameParam(a.upper, b.upper)
    a is FlexType -> sameParam(a.lower, b) || sameParam(a.upper, b) || admitsNull(b).let { (!it || admitsNull(a)) && (sameParam(a.lower.with(it), b) || sameParam(a.upper.with(it), b)) }
    b is FlexType -> sameParam(b, a)
    a is ClassType && b is ClassType -> a.symbol === b.symbol && a.nullable == b.nullable && a.args.size == b.args.size &&
        a.args.indices.all {
            // `Collection<out E>` is `Collection<E>`, since the class declares the parameter so.
            val declared = a.symbol.params[it].variance
            fun use(v: Variance) = if (v == declared) Variance.INV else v
            use(a.args[it].variance) == use(b.args[it].variance) && sameParam(a.args[it].type, b.args[it].type) ||
                anything(a.args[it], a.symbol.params[it]) && anything(b.args[it], b.symbol.params[it])
        }
    else -> false
}

/** Whether the argument lets the parameter be all that its bound allows, as `*` does. */
private fun anything(a: Arg, p: TypeParam): Boolean = a.variance == Variance.STAR || a.variance == Variance.OUT && p.bounds.singleOrNull().let { b -> b != null && !recursive(b) && sameParam(a.type, b) }

class Param(
    val name: String, var type: Type, var default: Boolean = false, val vararg: Type? = null,
    val crossinline: Boolean = false, val noinline: Boolean = false,
) {
    /** The syntax node, for a parameter of a source declaration. */
    var node = -1

    /** The `expect` function that gives the default, if the parameter is that of the function behind it. */
    var expected: FunctionSymbol? = null
    var local: Local? = null
    var notes: List<Note> = emptyList()

    /** Whether a lambda for it must not compose anything, which its type says. */
    var silent = false

    /** The default value, for a parameter of an annotation class. */
    var constant: Any? = null
}

sealed class CallableSymbol(name: String) {
    val name: String = Names.of(name)
    var owner: ClassSymbol? = null
    var pack: String = ""
    var origin = Origin.SOURCE
    var visibility = Visibility.PUBLIC
    var modality = Modality.FINAL
    var typeParams: List<TypeParam> = emptyList()
    var receiver: Type? = null

    /** Names a class in the signature that the class path lacks, as far as the signature is known. */
    var lacking: (() -> String?)? = null

    /** Declines what needs the whole signature when the class path does not have all of it. */
    fun complete() {
        val lacking = lacking ?: return
        if (this is FunctionSymbol) result else (this as PropertySymbol).type
        typeParams.forEach { it.bounds }
        lacking()?.let { decline("missing class $it") }
    }

    /** The number of leading parameters that a call takes from the implicit values around it. */
    var contexts = 0
    var isStatic = false
    var isOverride = false
    var isExternal = false

    /** Whether the module only says that there is such a declaration, and whether another one says so of this one. */
    var isExpect = false
    var isActual = false
    var isInline = false

    /** An internal declaration that public inline functions can use. */
    var published = false
    var hidden = false
    var lowPriority = false

    /** Whether the function gives an instance of a local class, for which [result] stands in with its supertype. Known when the result is. */
    var localResult = false

    /** Set for an extension that wins over a member. */
    var hidesMembers = false
    /** The opt-in markers a library puts on the declaration, see [Module.needs]. */
    var optIn: List<String> = emptyList()
    internal var needs: Needs? = null

    /** What [Module.ownOnly] found out. */
    var ownOnly: Boolean? = null

    /** The class file with the bytecode of an inline member, when it is not [jvmOwner]. */
    var body: String? = null
    var inlineOnly = false
    internal var contracted: Lazy<Contract?>? = null

    /** The contract of a function or a getter. One in the source is resolved when the first caller asks. */
    val contract: Contract? get() = contracted?.value

    /** Whether a caller should use the result, or null when nobody asked yet. */
    var returnStatus: org.jetbrains.kotlin.metadata.ProtoBuf.ReturnValueStatus? = null

    /** What makes a function or the getter of a property composable, null for any other. */
    internal var composition: Composition? = null
    val composable: Boolean get() = composition != null
    var notes: List<Note> = emptyList()
    val deprecated: Boolean get() = notes.any { it.id == "kotlin/Deprecated" }

    /** Whether the member of a source is there only for code that is already compiled. */
    val isHidden: Boolean get() = hidden && origin == Origin.SOURCE

    /** Whether nothing can override the member, whatever its declaration says. */
    val closed: Boolean get() = modality == Modality.FINAL || (owner as? SourceClass)?.let { it.modality == Modality.FINAL && it.kind != ClassKind.ENUM || it.kind == ClassKind.OBJECT } == true

    /** The class file that holds the member. */
    var jvmOwner: String = ""
    var file: SourceFile? = null

    /** The class file with the code of a top-level declaration, also when another class shows it to the world. */
    val home: String get() = file?.facade ?: jvmOwner
    var node = -1
    var scope: Scope? = null
}

/** The class that shares its private members, which for a companion is the class around it. */
internal val ClassSymbol.sharer: ClassSymbol get() = if (companionObject) outer!!.sharer else this

/** What annotations ask of the JVM method itself. */
class Traits {
    /** The class of an object has the method without an instance, or the class around a companion has another one that is. */
    var static = false
    var synchronized = false

    /** Only compiled code sees the method. */
    var synthetic = false

    /** Java gets a method for each number of arguments that the defaults allow. */
    var overloads = false
    var throws: List<String> = emptyList()
}

/** Puts a receiver in its JVM place, which is behind the [contexts] first parameters. */
internal fun <T> placed(contexts: Int, receiver: T?, params: List<T>): List<T> = when {
    receiver == null -> params
    contexts == 0 -> listOf(receiver) + params
    else -> params.take(contexts) + receiver + params.drop(contexts)
}

class FunctionSymbol(name: String) : CallableSymbol(name) {
    /** The types of everything but the instance that a call passes, in JVM order. */
    val inputs: List<Type> get() = placed(contexts, receiver, params.map { it.type })

    var traits: Traits? = null

    /** The last answer of [defaultDesc] and what it was for. */
    internal var defaults: Pair<String, String>? = null

    /** The exceptions that `@Throws` names. */
    val throws: List<String> get() = traits?.throws.orEmpty()
    var params: List<Param> = emptyList()
    @Volatile
    private var type: Type? = null
    private var pending: (() -> Type)? = null
    var result: Type
        get() = type ?: pending!!().also { type = it }
        set(value) { type = value }
    fun infer(compute: () -> Type) { pending = compute }
    val inferred: Boolean get() = type != null

    /** Whether the result comes from the body. */
    val implicit: Boolean get() = pending != null

    var isConstructor = false
    var isOperator = false
    var isInfix = false
    var isSuspend = false
    var isTailrec = false

    /** Whether each call has a descriptor of its own, made of the types at the call, as for `MethodHandle.invoke`. */
    var isPolymorphic = false
    var lambdaOverload = false
    var stableNames = true
    var jvmName: String = name

    /** Whether a value class has it only as a method of the box. */
    var onlyOnBox = false

    /** The name in `@JvmName`, which nothing changes. */
    var explicitName = false

    /** The descriptor in the class file of a compiled function. */
    var jvmDesc: String? = null

    /** The descriptor with the marks of value classes, null until the back end asks. */
    var typedDesc: String? = null

    /** The JVM name with the hash of its value classes, null until the back end asks. */
    var mangled: String? = null

    /** Marks a constructor or function that a SAM conversion or an intrinsic replaces. */
    var intrinsic: String? = null
    var primary = false

    /** The resolved body of a source function, null until something resolves it. */
    var frame: Frame? = null

    /** The constructor a secondary constructor starts with, null for an implicit call of the superclass. */
    var delegation: New? = null
    var delegatesToThis = false
    override fun toString() = (owner?.id ?: pack) + "." + name
}

class PropertySymbol(name: String) : CallableSymbol(name) {
    @Volatile
    private var known: Type? = null
    private var pending: (() -> Type)? = null
    var type: Type
        get() = known ?: pending!!().also { known = it }
        set(value) { known = value; typedGetter = null }
    fun infer(compute: () -> Type) { pending = compute }

    var contextParams: List<Param> = emptyList()
        set(value) { field = value; contexts = value.size }

    /** The types of everything but the instance that the getter takes. */
    val inputs: List<Type> get() = placed(contexts, receiver, contextParams.map { it.type })
    var isVar = false
    var setterInline = false

    /** The property declares the type of its field, which only the code that sees its private parts knows. */
    var explicitField = false
    var isConst = false
    var isLateinit = false
    var constant: Any? = null
    var setterVisibility = Visibility.PUBLIC

    /** Accessor methods, null when the property is read or written through its field. */
    var getter: Accessor? = null
        set(value) { field = value; typedGetter = null }

    /** The descriptor of the getter with marks, once it is known. */
    var typedGetter: String? = null
    var setter: Accessor? = null
    var fieldName: String? = null
    var fieldDesc: String? = null
    var fieldStatic = false
    var fieldOwner: String = ""
    var hasField = false
    var delegated = false
    var customGetter = false

    /** The name of the parameter of a setter with a body. */
    var customSetter: String? = null
    var enumEntry: ClassSymbol? = null

    /** Whether this is `entries` of an enum class without a method for it. The code that uses the list has to keep it. */
    var isEntryList = false

    /** The Java accessors behind a synthetic property. */
    var javaGetter: FunctionSymbol? = null
    var javaSetter: FunctionSymbol? = null
    var param: Param? = null
    var jvmField = false

    /** The source annotates the property itself, for which a method carries the annotations. */
    var annotated = false
    var fieldNotes: List<Note> = emptyList()
    var getterNotes: List<Note> = emptyList()
    var setterNotes: List<Note> = emptyList()
    var setterParamNotes: List<Note> = emptyList()
    var getterNode = -1
    var setterNode = -1
    var getterFrame: Frame? = null
    var setterFrame: Frame? = null
    var initial: Expr? = null

    /** The type written in the source or known since, null while it still depends on a body. */
    val declaredType: Type? get() = known
    var delegateField: PropertySymbol? = null
    var delegateType: Type? = null
    override fun toString() = (owner?.id ?: pack) + "." + name
}

/** [base] is the name as far as it does not depend on the type of the property, which its body may have to tell. */
class Accessor(val base: String, val desc: String?, private val mangled: (() -> String)? = null) {
    var traits: Traits? = null

    /** The opt-in markers a library puts on the accessor alone. */
    var optIn: List<String> = emptyList()
    val name: String by lazy(LazyThreadSafetyMode.PUBLICATION) { mangled?.invoke() ?: base }
}

/** A local variable, parameter or temporary. */
class Local(val name: String, var type: Type, val isVar: Boolean) {
    /** Whether some code needs the value. */
    var used = false

    /** The variable whose delegate this is. */
    var delegates: PropertySymbol? = null

    /** What the compiler keeps in this variable of its own. */
    var kept: Expr? = null

    /** Used by a method other than the one that declares it. */
    var crossed = false

    /** The types of what closures assign to it, as far as the code is resolved. They can do so at any time. */
    var raced: List<Type> = emptyList()

    /** Whether the last assignment never came to an end, after which K2 takes the variable for Nothing. */
    var never = false

    /** Whether it stands for a parameter that comes after the default value at hand. */
    var ahead = false

    /** A function parameter of an inline function that the body uses as a value. */
    var escapes = false
    var lateinit = false
    var delegate: DelegateAccess? = null

    /** Declared without a value, so reads and writes depend on the flow. */
    var uninitialized = false

    /** A constructor parameter that is also a `var`, so its name means the property. */
    var shared = false

    /** The stable value this one is a copy of. */
    var alias: Any? = null
    var owner: Any? = null
    var inlineable = false
    var node = -1
    var param: Param? = null
    override fun toString() = name
}

class DelegateAccess(val holder: Local, val property: PropertySymbol)

/** The fundamental types. A process has one standard library, so they are the same objects for every compilation. */
object Builtins {
    lateinit var library: Library
        private set
    private var source: List<Path> = emptyList()
    private var jdk: Path? = null
    private var release: Int? = null

    /** The JDK and the standard library, which every other library builds on. */
    @Synchronized
    fun platform(standard: List<Path>, jdk: Path?, release: Int?): Library {
        if (source.isEmpty()) {
            library = Library(ClassPath(standard, jdk, release))
            source = standard
            this.jdk = jdk
            this.release = release
        }
        if (source != standard) decline("another standard library")
        if (this.jdk != jdk || this.release != release) decline("another JDK")
        return library
    }

    private fun type(id: String) = lazy { (library.classOrNull(id) ?: error("Missing $id")).plain(false) }
    val any by type("kotlin/Any")
    val anyOrNull by lazy { any.with(true) }
    val nothing by type("kotlin/Nothing")
    val nothingOrNull by lazy { nothing.with(true) }
    val unit by type("kotlin/Unit")
    val string by type("kotlin/String")
    val boolean by type("kotlin/Boolean")
    val int by type("kotlin/Int")
    val long by type("kotlin/Long")
    val uint by type("kotlin/UInt")
    val ulong by type("kotlin/ULong")
    val short by type("kotlin/Short")
    val byte by type("kotlin/Byte")
    val char by type("kotlin/Char")
    val float by type("kotlin/Float")
    val double by type("kotlin/Double")
    val throwable by type("kotlin/Throwable")
    fun array(element: Type, variance: Variance = Variance.INV) =
        ClassType(library.classOrNull("kotlin/Array")!!, listOf(Arg(variance, element)), false)
}

internal val primitives = mapOf(
    "kotlin/Int" to "I", "kotlin/Long" to "J", "kotlin/Short" to "S", "kotlin/Byte" to "B",
    "kotlin/Char" to "C", "kotlin/Boolean" to "Z", "kotlin/Float" to "F", "kotlin/Double" to "D",
)
internal val primitiveArrays = primitives.entries.associate { (k, v) -> k + "Array" to "[$v" }
