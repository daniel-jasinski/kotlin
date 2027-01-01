package org.jetbrains.kotlin.direct

import org.jetbrains.kotlin.load.java.typeEnhancement.NullabilityQualifier

enum class Variance { INV, IN, OUT, STAR }

/** [name] is the name of a parameter in a written function type. It takes no part in equality. */
class Arg(val variance: Variance, val type: Type, val name: String? = null) {
    override fun equals(other: Any?) = other is Arg && other.variance == variance && (variance == Variance.STAR || other.type == type)
    override fun hashCode() = variance.hashCode() * 31 + if (variance == Variance.STAR) 0 else type.hashCode()
    override fun toString() = when (variance) {
        Variance.INV -> type.toString()
        Variance.IN -> "in $type"
        Variance.OUT -> "out $type"
        Variance.STAR -> "*"
    }
}

sealed class Type {
    /** The type is written with `?`. A type parameter can still hold null without it. */
    abstract val nullable: Boolean
    abstract fun with(nullable: Boolean): Type

    /** Which of [VARIABLES], [PARAMETERS] and [CAPTURED] types occur in it. */
    @JvmField internal var holds = 0

    /** The JVM type of a value, once something has asked for it. */
    @JvmField internal var desc: String? = null
}

internal const val VARIABLES = 1
internal const val PARAMETERS = 2
internal const val CAPTURED = 4
internal const val INTERSECTIONS = 8

private fun held(args: List<Arg>): Int {
    var all = 0
    for (i in args.indices) args[i].let { if (it.variance != Variance.STAR) all = all or it.type.holds }
    return all
}

/** The annotation that keeps the number of context parameters of a function type. */
internal const val CONTEXTUAL = "kotlin/ContextFunctionTypeParams"

/**
 * [ext] marks a function type with a receiver, and [contexts] counts its arguments
 * that are context parameters. These come first and the receiver follows them.
 * Neither takes part in equality, as in K2.
 */
class ClassType(val symbol: ClassSymbol, val args: List<Arg>, override val nullable: Boolean, val ext: Boolean = false, val written: Written? = null, val contexts: Int = 0) : Type() {
    /** Whether the type is Int or UInt only because nothing but literals told it. K2 can still choose another number type for it. */
    var guess = false
        private set

    /** The same type as a [guess]. */
    fun guessed(): ClassType = if (guess) this else ClassType(symbol, args, nullable).also { it.guess = true }

    override fun with(nullable: Boolean): Type = when {
        nullable == this.nullable -> this
        guess -> ClassType(symbol, args, nullable).guessed()
        args.isEmpty() && written == null -> symbol.plain(nullable)
        else -> ClassType(symbol, args, nullable, ext, written?.let { Written(it.alias, it.args, nullable, it.notes) }, contexts)
    }

    fun with(args: List<Arg>, change: (Type) -> Type): ClassType =
        ClassType(symbol, args, nullable, ext, written?.let { w -> if (w.args.isEmpty()) w else Written(w.alias, w.args.map { Arg(it.variance, change(it.type), it.name) }, w.nullable, w.notes) }, contexts)

    override fun equals(other: Any?): Boolean =
        this === other || other is ClassType && other.symbol === symbol && other.nullable == nullable && other.args == args

    init {
        if (args.isNotEmpty()) holds = held(args)
    }

    private var hash = 0
    override fun hashCode(): Int {
        if (hash == 0) hash = (symbol.id.hashCode() * 31 + args.hashCode()) * 2 + if (nullable) 1 else 0
        return hash
    }

    override fun toString() = symbol.id + (if (args.isEmpty()) "" else args.joinToString(", ", "<", ">")) + if (nullable) "?" else ""
}

/** The alias a type was written as, and the annotations in front of it. The metadata keeps both for tools. They take no part in equality. */
class Written(val alias: AliasSymbol?, val args: List<Arg>, val nullable: Boolean, val notes: List<TypeAnnotation> = emptyList())

/** An annotation of a type in the source. Its arguments resolve when something asks for them. */
class TypeAnnotation(read: () -> Note?) {
    /** Null for one that the output does not keep. */
    val note: Note? by lazy(LazyThreadSafetyMode.PUBLICATION, read)
}

/** The same type with projections of its own. */
internal fun apart(t: Type): Type = when (t) {
    is ClassType -> if (t.args.all { it.variance == Variance.INV }) t else t.with(t.args.map { if (it.variance == Variance.INV) it else Arg(it.variance, it.type, it.name) }) { it }
    is FlexType -> apart(t.lower).let { if (it === t.lower) t else FlexType(it, t.upper) }
    else -> t
}

/** The type with more annotations in front of it. */
internal fun annotated(t: Type, notes: List<TypeAnnotation>): Type = if (t.notes.isNotEmpty()) (if (t.notes == notes) t else decline("annotation of an annotated type")) else when (t) {
    is ClassType -> t.written.let { w -> ClassType(t.symbol, t.args, t.nullable, t.ext, Written(w?.alias, w?.args.orEmpty(), t.nullable, notes), t.contexts) }
    is ParamType -> ParamType(t.param, t.nullable, t.definite, notes)
    is FlexType -> t.map { annotated(it, notes) }
    is InterType, is CapturedType, is VarType, is LitType -> t
}

internal val Type.notes: List<TypeAnnotation>
    get() = when (this) {
        is ClassType -> written?.notes.orEmpty()
        is ParamType -> notes
        is FlexType -> lower.notes
        else -> emptyList()
    }

/** [definite] is `T & Any`. */
class ParamType(val param: TypeParam, override val nullable: Boolean, val definite: Boolean = false, val notes: List<TypeAnnotation> = emptyList()) : Type() {
    init {
        holds = PARAMETERS
    }

    override fun with(nullable: Boolean): Type = when {
        nullable -> if (this.nullable) this else ParamType(param, true, false, notes)
        this.nullable -> if (notes.isEmpty()) param.type else ParamType(param, false, false, notes)
        else -> this
    }

    override fun equals(other: Any?) = other is ParamType && other.param === param && other.nullable == nullable && other.definite == definite
    override fun hashCode() = System.identityHashCode(param) * 4 + (if (nullable) 1 else 0) + if (definite) 2 else 0
    override fun toString() = param.name + (if (definite) " & Any" else "") + if (nullable) "?" else ""
}

/** A Java type of unknown nullability or mutability. Both bounds are ordinary types. */
class FlexType(val lower: Type, val upper: Type) : Type() {
    init {
        holds = lower.holds or upper.holds
    }

    override val nullable get() = lower.nullable
    override fun with(nullable: Boolean): Type =
        if (nullable) flexible(lower.with(true), upper.with(true)) else map { it.with(false) }

    override fun equals(other: Any?) = other is FlexType && other.lower == lower && other.upper == upper
    override fun hashCode() = lower.hashCode() * 31 + upper.hashCode()
    override fun toString() = "$lower!"
}

class VarType(val v: InferVar, override val nullable: Boolean, val definite: Boolean = false) : Type() {
    init {
        holds = VARIABLES
    }

    override fun with(nullable: Boolean): Type = if (nullable == this.nullable) this else VarType(v, nullable)
    override fun equals(other: Any?) = other is VarType && other.v === v && other.nullable == nullable && other.definite == definite
    override fun hashCode() = System.identityHashCode(v)
    override fun toString() = "$v" + if (nullable) "?" else ""
}

/**
 * The type of an integer literal before its context fixes it.
 *
 * One [computed] from other literals leaves only Int and Long to choose from.
 * An [unsigned] one keeps its value as the bits of a Long.
 */
class LitType(val value: Long, override val nullable: Boolean = false, val computed: Boolean = false, val unsigned: Boolean = false) : Type() {
    override fun with(nullable: Boolean): Type = if (nullable == this.nullable) this else LitType(value, nullable, computed, unsigned)
    override fun equals(other: Any?) = other is LitType && other.value == value && other.nullable == nullable && other.computed == computed && other.unsigned == unsigned
    override fun hashCode() = value.hashCode()
    override fun toString() = "literal"
}

/**
 * One projected argument of a receiver, captured for the duration of one call.
 * It is [real] when the parameter it stands for cannot be null, whatever the
 * argument says.
 */
class CapturedType(val arg: Arg, val upper: Type, override val nullable: Boolean = false, private val bound: ((Type) -> Type)? = null, val real: Boolean = false) : Type() {
    init {
        holds = PARAMETERS or CAPTURED or if (arg.variance != Variance.STAR) arg.type.holds else 0
    }

    /** The declared bound in terms of the captured type itself, if it mentions the parameter. */
    val exact: Type? get() = bound?.invoke(CapturedType(arg, upper, false, bound, real))

    val lower: Type? get() = if (arg.variance == Variance.IN) arg.type else null
    override fun with(nullable: Boolean): Type = if (nullable == this.nullable) this else CapturedType(arg, upper, nullable, bound, real)
    override fun equals(other: Any?) = this === other || other is CapturedType && other.arg === arg && other.nullable == nullable
    override fun hashCode() = System.identityHashCode(arg)
    override fun toString() = "captured $arg"
}

class InterType(val parts: List<Type>) : Type() {
    init {
        holds = INTERSECTIONS
        for (p in parts) holds = holds or p.holds
    }

    override val nullable get() = parts.all { it.nullable }
    override fun with(nullable: Boolean): Type = InterType(parts.map { it.with(nullable) })
    override fun equals(other: Any?) = other is InterType && other.parts.toSet() == parts.toSet()
    override fun hashCode() = parts.sumOf { it.hashCode() }
    override fun toString() = parts.joinToString(" & ")
}

internal fun flexible(lower: Type, upper: Type): Type = if (lower == upper) lower else FlexType(lower, upper)

/**
 * A type that is not null according to a Java annotation, which nothing has
 * checked yet. It has the same type as both bounds, unless a collection of
 * unknown mutability already keeps them apart.
 */
internal fun promised(t: Type): Type = if (t is FlexType) (if (admitsNull(t.upper)) FlexType(t.lower, t.lower) else t) else FlexType(t, t)

/** Whether Java code uses a generic class without arguments. */
internal fun isRaw(t: Type): Boolean {
    val lower = (t as? FlexType)?.lower as? ClassType ?: return false
    val upper = t.upper as? ClassType ?: return false
    return upper.args.isNotEmpty() && upper.args.all { it.variance == Variance.STAR } && lower.args.none { it.variance == Variance.STAR }
}

/** Whether Java says that a value of the type is not null, which nothing has checked. */
internal fun isPromised(t: Type): Boolean = t is FlexType && !admitsNull(t)

/** Whether two types are equal where a Java type can be any that it stands for. */
internal fun alike(a: Type, b: Type): Boolean = a == b ||
    a is FlexType && (alike(a.lower, b) || alike(a.upper, b)) ||
    b is FlexType && (alike(a, b.lower) || alike(a, b.upper)) ||
    a is ClassType && b is ClassType && a.symbol === b.symbol && a.nullable == b.nullable && a.args.size == b.args.size && a.args.indices.all { a.args[it].variance == b.args[it].variance && alike(a.args[it].type, b.args[it].type) }

/** The same type of Java for bounds that [change] turned into others. */
internal inline fun FlexType.map(change: (Type) -> Type): Type {
    val low = change(lower)
    if (lower === upper) return when {
        low === lower -> this
        // Java promises for the value only what the argument for a type parameter does.
        lower is ParamType && !lower.definite || lower is VarType && !lower.definite -> if (admitsNull(low)) low else promised(low)
        else -> promised(definite(low))
    }
    val up = change(upper)
    return if (low === lower && up === upper) this else flexible(if (low is FlexType) low.lower else low, if (up is FlexType) up.upper else up)
}

internal class BoundNullness(val nullness: NullabilityQualifier, val proper: Boolean)

class TypeParam(val name: String, val variance: Variance, val reified: Boolean = false) {
    @Volatile
    private var known: List<Type>? = null
    private var pending: (() -> List<Type>)? = null
    var bounds: List<Type>
        get() = known ?: pending?.invoke()?.also { known = it } ?: emptyList()
        set(value) { known = value }

    /** Nothing but a written type argument can determine it. */
    var named = false

    /** Defers bounds that can mention the class or the parameter itself. */
    fun boundsBy(compute: () -> List<Type>) { pending = compute }

    /** The bounds in Java as other bounds see them, where a raw type says nothing about its arguments. */
    var rough: (() -> List<Type>)? = null
    val type = ParamType(this, false)

    private var says: (() -> BoundNullness?)? = null
    private val said: BoundNullness? by lazy(LazyThreadSafetyMode.PUBLICATION) { says?.invoke() }

    /** What the bounds of a parameter from Java say about null in the types that stand for it. Only bounds that say it for all of them count as not null. */
    val nullness: NullabilityQualifier? get() = said?.nullness

    /** Whether the bounds are not null as types too, so that the parameter needs no other mark. Tells it without the bounds, which can mention the parameter. */
    val proper: Boolean get() = said?.proper == true
    internal fun nullnessBy(compute: () -> BoundNullness?) { says = compute }

    /** The source gives a bound, even if it is `Any?`. */
    var bounded = false

    /** The class, function or property of the source that declares it. */
    var owner: Any? = null
    override fun toString() = name
}

/** Replaces type parameters. Types that mention none come back unchanged and unallocated. */
class Subst(private val params: List<TypeParam>, private val types: List<Type>, private val next: Subst? = null) {
    private fun find(p: TypeParam): Type? {
        for (i in params.indices) if (params[i] === p) return types[i]
        return next?.find(p)
    }

    /** What each parameter stands for, by its name. */
    fun byName(): Map<String, Type> = next?.byName().orEmpty() + params.indices.associate { params[it].name to types[it] }

    operator fun invoke(t: Type): Type = if (this === NONE || t.holds and (PARAMETERS or CAPTURED) == 0) t else when (t) {
        is ClassType -> if (t.args.isEmpty()) t else {
            var changed: ArrayList<Arg>? = null
            for (i in t.args.indices) {
                val a = t.args[i]
                if (a.variance == Variance.STAR) continue
                val s = invoke(a.type)
                if (s !== a.type) (changed ?: ArrayList(t.args).also { changed = it })[i] = Arg(a.variance, s, a.name)
            }
            changed?.let { t.with(it, ::invoke) } ?: t
        }
        is ParamType -> {
            val found = find(t.param)
            if (found == null) t else (if (t.nullable) found.with(true) else if (t.definite) definite(found) else found).let { if (t.notes.isEmpty()) it else annotated(it, t.notes) }
        }
        is FlexType -> t.map { invoke(it) }
        is InterType -> InterType(t.parts.map { invoke(it) })
        is CapturedType, is VarType, is LitType -> t
    }

    fun then(outer: Subst): Subst = if (this === NONE) outer else if (outer === NONE) this else Subst(params, types.map { outer(it) }, outer)

    companion object {
        val NONE = Subst(emptyList(), emptyList())
        fun of(params: List<TypeParam>, types: List<Type>): Subst = if (params.isEmpty()) NONE else Subst(params, types)
    }
}

internal fun definite(t: Type): Type = when (t) {
    is ClassType, is LitType -> t.with(false)
    is ParamType -> if (t.definite) t else if (t.param.bounds.any { !admitsNull(it) }) t.with(false) else ParamType(t.param, false, true, t.notes)
    // A collection of Java stays one that may or may not change.
    is FlexType -> if (t.lower.symbol === t.upper.symbol) definite(t.lower) else FlexType(definite(t.lower), definite(t.upper))
    is VarType -> VarType(t.v, false, true)
    is CapturedType -> CapturedType(t.lower?.takeIf { admitsNull(it) }?.let { Arg(Variance.IN, definite(it)) } ?: t.arg, definite(t.upper), real = true)
    is InterType -> InterType(t.parts.map { definite(it) })
}

/** Whether a value of the type can be null. */
internal fun admitsNull(t: Type): Boolean = when (t) {
    is ClassType, is LitType -> t.nullable
    is ParamType -> t.nullable || !t.definite && t.param.bounds.all { admitsNull(it) }
    is FlexType -> admitsNull(t.upper)
    is VarType -> !t.definite
    is CapturedType -> t.nullable || admitsNull(t.upper)
    is InterType -> t.parts.all { admitsNull(it) }
}

internal val Type.classType: ClassType? get() = when (this) {
    is ClassType -> this
    is FlexType -> lower.classType
    else -> null
}
internal val Type.symbol: ClassSymbol? get() = classType?.symbol
internal fun Type.isClass(id: String): Boolean = this is ClassType && symbol.id == id
internal fun Type.mentionsVar(): Boolean = holds and VARIABLES != 0

/** Whether an array of `Nothing` occurs in the type. K2 allows no declaration and no expression to have it. */
internal fun Type.hasEmptyArray(): Boolean = when (this) {
    is ClassType -> args.any { it.variance != Variance.STAR && (symbol.id == "kotlin/Array" && it.type.isClass("kotlin/Nothing") || it.type.hasEmptyArray()) }
    is FlexType -> lower.hasEmptyArray()
    is InterType -> parts.any { it.hasEmptyArray() }
    is CapturedType -> arg.variance != Variance.STAR && arg.type.hasEmptyArray()
    is ParamType, is LitType, is VarType -> false
}
internal fun Type.mentions(p: TypeParam): Boolean = when (this) {
    is ClassType -> args.any { it.variance != Variance.STAR && it.type.mentions(p) }
    is ParamType -> param === p
    is FlexType -> lower.mentions(p) || upper.mentions(p)
    is InterType -> parts.any { it.mentions(p) }
    is CapturedType -> arg.variance != Variance.STAR && arg.type.mentions(p)
    is VarType, is LitType -> false
}

/** Whether no value can have all of these types. K2 says so only if one is a number. */
internal val InterType.isImpossible: Boolean
    get() = parts.any { p -> !p.nullable && p.classType?.symbol?.id?.let { it in integers || it in unsignedIntegers || it == "kotlin/Float" || it == "kotlin/Double" } == true }

/** What something takes that has to take values of all types at once, in terms of a type that can be written. */
internal val InterType.taken: Type get() = if (parts.all { it.nullable }) Builtins.nothingOrNull else Builtins.nothing

/** Whether something in the type takes values that cannot exist. */
internal fun Type.takesImpossible(): Boolean = if (holds and INTERSECTIONS == 0) false else when (this) {
    is ClassType -> args.indices.any { i ->
        val a = args[i]
        a.variance != Variance.STAR && (a.type.takesImpossible() || a.type is InterType && a.type.isImpossible && (a.variance == Variance.IN || symbol.params[i].variance == Variance.IN))
    }
    is FlexType -> lower.takesImpossible() || upper.takesImpossible()
    is InterType -> parts.any { it.takesImpossible() }
    is CapturedType, is VarType, is ParamType, is LitType -> false
}

internal fun Type.mentionsCaptured(): Boolean = holds and CAPTURED != 0
