package org.jetbrains.kotlin.direct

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
}

/** The annotation that keeps the number of context parameters of a function type. */
internal const val CONTEXTUAL = "kotlin/ContextFunctionTypeParams"

/**
 * [ext] marks a function type with a receiver, and [contexts] counts its arguments
 * that are context parameters. These come first and the receiver follows them.
 * Neither takes part in equality, as in K2.
 */
class ClassType(val symbol: ClassSymbol, val args: List<Arg>, override val nullable: Boolean, val ext: Boolean = false, val written: Written? = null, val contexts: Int = 0) : Type() {
    override fun with(nullable: Boolean): Type = when {
        nullable == this.nullable -> this
        args.isEmpty() && written == null -> symbol.plain(nullable)
        else -> ClassType(symbol, args, nullable, ext, written?.let { Written(it.alias, it.args, nullable) }, contexts)
    }

    fun with(args: List<Arg>, change: (Type) -> Type): ClassType =
        ClassType(symbol, args, nullable, ext, written?.let { w -> if (w.args.isEmpty()) w else Written(w.alias, w.args.map { Arg(it.variance, change(it.type), it.name) }, w.nullable) }, contexts)

    override fun equals(other: Any?): Boolean =
        this === other || other is ClassType && other.symbol === symbol && other.nullable == nullable && other.args == args

    private var hash = 0
    override fun hashCode(): Int {
        if (hash == 0) hash = (symbol.id.hashCode() * 31 + args.hashCode()) * 2 + if (nullable) 1 else 0
        return hash
    }

    override fun toString() = symbol.id + (if (args.isEmpty()) "" else args.joinToString(", ", "<", ">")) + if (nullable) "?" else ""
}

/** The alias a type was written as. The metadata keeps it for tools. It takes no part in equality. */
class Written(val alias: AliasSymbol, val args: List<Arg>, val nullable: Boolean)

/** [definite] is `T & Any`. */
class ParamType(val param: TypeParam, override val nullable: Boolean, val definite: Boolean = false) : Type() {
    override fun with(nullable: Boolean): Type = when {
        nullable -> if (this.nullable) this else ParamType(param, true)
        this.nullable -> param.type
        else -> this
    }

    override fun equals(other: Any?) = other is ParamType && other.param === param && other.nullable == nullable && other.definite == definite
    override fun hashCode() = System.identityHashCode(param) * 4 + (if (nullable) 1 else 0) + if (definite) 2 else 0
    override fun toString() = param.name + (if (definite) " & Any" else "") + if (nullable) "?" else ""
}

/** A Java type of unknown nullability or mutability. Both bounds are ordinary types. */
class FlexType(val lower: Type, val upper: Type) : Type() {
    override val nullable get() = lower.nullable
    override fun with(nullable: Boolean): Type =
        if (nullable) flexible(lower.with(true), upper.with(true)) else map { it.with(false) }

    override fun equals(other: Any?) = other is FlexType && other.lower == lower && other.upper == upper
    override fun hashCode() = lower.hashCode() * 31 + upper.hashCode()
    override fun toString() = "$lower!"
}

class VarType(val v: InferVar, override val nullable: Boolean, val definite: Boolean = false) : Type() {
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

/** One projected argument of a receiver, captured for the duration of one call. */
class CapturedType(val arg: Arg, val upper: Type, override val nullable: Boolean = false) : Type() {
    val lower: Type? get() = if (arg.variance == Variance.IN) arg.type else null
    override fun with(nullable: Boolean): Type = if (nullable == this.nullable) this else CapturedType(arg, upper, nullable)
    override fun equals(other: Any?) = this === other || other is CapturedType && other.arg === arg && other.nullable == nullable
    override fun hashCode() = System.identityHashCode(arg)
    override fun toString() = "captured $arg"
}

class InterType(val parts: List<Type>) : Type() {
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

/** The same type of Java for bounds that [change] turned into others. */
internal inline fun FlexType.map(change: (Type) -> Type): Type {
    val low = change(lower)
    if (lower === upper) return if (low === lower) this else promised(definite(low))
    val up = change(upper)
    return if (low === lower && up === upper) this else flexible(if (low is FlexType) low.lower else low, if (up is FlexType) up.upper else up)
}

class TypeParam(val name: String, val variance: Variance, val reified: Boolean = false) {
    private var known: List<Type>? = null
    private var pending: (() -> List<Type>)? = null
    var bounds: List<Type>
        get() = known ?: pending?.invoke()?.also { known = it } ?: emptyList()
        set(value) { known = value }

    /** Nothing but a written type argument can determine it. */
    var named = false

    /** Defers bounds that can mention the class or the parameter itself. */
    fun boundsBy(compute: () -> List<Type>) { pending = compute }
    val type = ParamType(this, false)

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

    operator fun invoke(t: Type): Type = if (this === NONE) t else when (t) {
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
            if (found == null) t else if (t.nullable) found.with(true) else if (t.definite) definite(found) else found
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
    is ParamType -> if (t.definite) t else if (t.param.bounds.any { !admitsNull(it) }) t.with(false) else ParamType(t.param, false, true)
    is FlexType -> definite(t.lower)
    is VarType -> VarType(t.v, false, true)
    is CapturedType -> CapturedType(t.arg, definite(t.upper))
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
internal fun Type.mentionsVar(): Boolean = when (this) {
    is ClassType -> args.any { it.variance != Variance.STAR && it.type.mentionsVar() }
    is VarType -> true
    is FlexType -> lower.mentionsVar() || upper.mentionsVar()
    is InterType -> parts.any { it.mentionsVar() }
    is CapturedType -> arg.variance != Variance.STAR && arg.type.mentionsVar()
    is ParamType, is LitType -> false
}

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

internal fun Type.mentionsCaptured(): Boolean = when (this) {
    is ClassType -> args.any { it.variance != Variance.STAR && it.type.mentionsCaptured() }
    is CapturedType -> true
    is FlexType -> lower.mentionsCaptured() || upper.mentionsCaptured()
    is InterType -> parts.any { it.mentionsCaptured() }
    is VarType, is ParamType, is LitType -> false
}
