package org.jetbrains.kotlin.direct

/**
 * The resolved body tree. Every call is bound, every smart cast and implicit
 * receiver is explicit, and the emitter needs no other source of meaning.
 * [type] is the static type; the emitter converts from the JVM type an
 * operation leaves to the one its context needs.
 */
sealed class Expr {
    abstract var type: Type
    var line = 0

    /** For a condition, what is known when it holds and when it does not. */
    var yes: Flow? = null
    var no: Flow? = null

    /** For a value that can be null, what is known when it is not. */
    var present: Facts = emptyList()

    /** What [type] was before a captured type in its place became one that can be written, if null is a value of it. */
    var captured: CapturedType? = null
}

class Const(val value: Any?, override var type: Type) : Expr()
class GetLocal(val local: Local, override var type: Type) : Expr()
class SetLocal(val local: Local, val value: Expr, val declares: Boolean = false) : Expr() { override var type: Type = Builtins.unit }

/** `this` of [owner], reached through as many outer instances as the class at hand is away from it. */
class ThisRef(val owner: ClassSymbol, override var type: Type) : Expr()
class GetProp(val prop: PropertySymbol, val dispatch: Expr?, val receiver: Expr?, override var type: Type, val viaSuper: Boolean = false) : Expr() {
    /** The type before smart casts, and the supertype the property was found in. */
    var declared: Type? = null
    var owner: ClassType? = null
    var contexts: List<Expr> = emptyList()

    /** Whether the constructor has not given the property a value here. */
    var unset = false
}
class SetProp(val prop: PropertySymbol, val dispatch: Expr?, val receiver: Expr?, val value: Expr, val viaSuper: Boolean = false) : Expr() {
    override var type: Type = Builtins.unit
    var contexts: List<Expr> = emptyList()
}

/** Direct access to a backing field, from an accessor or an initializer. */
class GetField(val prop: PropertySymbol, val dispatch: Expr?, override var type: Type) : Expr()
class SetField(val prop: PropertySymbol, val dispatch: Expr?, val value: Expr) : Expr() { override var type: Type = Builtins.unit }

/** [args] holds one entry per parameter, null where the default applies. */
class Call(
    val fn: FunctionSymbol, val dispatch: Expr?, val receiver: Expr?, val args: Array<Expr?>, override var type: Type,
    val typeArgs: List<Type>, val viaSuper: Boolean = false,
) : Expr() {
    /** The arguments by parameter index in the order they are written, when that differs from the parameter order. */
    var order: IntArray? = null
    var paramTypes: List<Type> = emptyList()
    var receiverType: Type? = null
    var owner: ClassType? = null

    /** Whether the call of `contains` is written as `in`. */
    var written = false

    /** The function that this call starts again instead of calling it. See [TailCalls]. */
    var tail: Frame? = null
}

class New(val ctor: FunctionSymbol, val outer: Expr?, val args: Array<Expr?>, override var type: Type) : Expr() {
    var order: IntArray? = null
    var paramTypes: List<Type> = emptyList()
}
class ArrayOf(val element: Type, val items: List<Expr>, val spread: BooleanArray, override var type: Type) : Expr() {
    /** For arguments, the element type as the parameter declares it. */
    var taken = element
}
class Block(val body: List<Expr>, override var type: Type) : Expr() {
    /** For a safe call, the test of its receiver, which the block ends with. */
    var safeCall: If? = null

    /** Whether this is `a ?: b` where `b` gives a value. */
    var elvis = false
}
class If(val condition: Expr, val then: Expr, val otherwise: Expr?, override var type: Type) : Expr() {
    /** The place around the expression says what its branches have to be. Otherwise only the value of the whole does. */
    var asked = false
}
class Loop(condition: Expr?, val label: String?, val postTest: Boolean) : Expr() {
    /** Tested before each turn, or after it when [postTest]. Null for an endless loop. */
    var test: Expr? = condition
    var condition0: Expr? by ::test
    var broken: Flow? = null
    var continued: Flow? = null

    /** Whether code that nothing reaches leaves the loop. */
    var left = false
    override var type: Type = Builtins.unit
    lateinit var body: Expr

    /** Runs after the body and on `continue`. */
    var step: Expr? = null
    var frame: Frame? = null
}
class Jump(val loop: Loop, val next: Boolean) : Expr() { override var type: Type = Builtins.nothing }
class Return(val target: Frame, val value: Expr?) : Expr() { override var type: Type = Builtins.nothing }
class Throw(val value: Expr) : Expr() { override var type: Type = Builtins.nothing }
class Catch(val local: Local, val body: Expr)
class Try(val body: Expr, val catches: List<Catch>, val finally: Expr?, override var type: Type) : Expr() {
    /** See [If.asked]. */
    var asked = false
}
class Is(val value: Expr, val target: Type, val negated: Boolean) : Expr() { override var type: Type = Builtins.boolean }
class Cast(val value: Expr, val target: Type, val safe: Boolean, override var type: Type) : Expr()
class NotNull(val value: Expr, override var type: Type) : Expr()
class Concat(val parts: List<Expr>) : Expr() { override var type: Type = Builtins.string }
class Not(val value: Expr) : Expr() { override var type: Type = Builtins.boolean }
class Logic(val and: Boolean, val left: Expr, val right: Expr) : Expr() { override var type: Type = Builtins.boolean }
class Equals(val left: Expr, val right: Expr, val identity: Boolean, val negated: Boolean) : Expr() { override var type: Type = Builtins.boolean }

/** Compares two primitives of one type or, when [byCall], the result of the compareTo behind an operator with zero. */
class Compare(val op: Int, val left: Expr, val right: Expr, val byCall: Boolean = false) : Expr() { override var type: Type = Builtins.boolean }
class LambdaExpr(val frame: Frame, override var type: Type) : Expr() {
    /** The functional interface the lambda implements, when it is not a Kotlin function type. */
    var sam: ClassType? = null

    /** The name its class has in K2, for one from the source. */
    var name: String? = null

    /** Whether an inline function takes it. K2 copies its code then, and nothing checks what the lambda is given, even where it is an object here. */
    var copied = false
}

/**
 * A reference to [fn] is an object whose method takes [inputs] and evaluates
 * [call]. The call reads the value of [bound] from [receiver]. An [adapted]
 * reference leaves out defaults, collects a vararg, ignores the result or
 * stands for a suspend function that [fn] is not.
 */
class FunctionRef(
    val fn: FunctionSymbol, val bound: Expr?, override var type: Type,
    val inputs: List<Local>, val receiver: Local?, val call: Expr, val flags: Int, val adapted: Boolean,
) : Expr() {
    var sam: ClassType? = null

    /** The class through which the code names the member, which can inherit it. */
    var holder: ClassSymbol? = null

    /** It does more than to ignore the result. K2 then prefers a function that fits as it is. */
    var reshaped = false

    /** The declared types of the parameters that the inputs go to. */
    var taken: List<Type> = emptyList()

    /** The binary name of the class behind it. */
    var name = ""

    val suspends get() = type.classType!!.symbol.isSuspendFunction
}
class PropertyRef(val prop: PropertySymbol, val bound: Expr?, override var type: Type) : Expr() {
    var owner: ClassType? = null
    var holder: ClassSymbol? = null
    var name = ""

    /** The type that the [bound] value has to have. */
    var taken: Type? = null
}
class SamWrap(val value: Expr, override var type: Type) : Expr()

/** A normal function where the callee wants a suspend function: conversion [number] of the code around it. */
class SuspendWrap(val value: Expr, override var type: Type, val number: Int) : Expr()

/** The same object each time: the class holds the [value] from its start. That uses nothing of the code around it. */
class HeldOnce(val value: Expr, override var type: Type) : Expr()
class ClassLit(val of: Type?, val value: Expr?, override var type: Type) : Expr()
class DeclareClass(val symbol: SourceClass) : Expr() { override var type: Type = Builtins.unit }
class DeclareFunction(val fn: FunctionSymbol) : Expr() { override var type: Type = Builtins.unit }

/** Evaluates [value] and leaves nothing. */
class Discard(val value: Expr) : Expr() { override var type: Type = Builtins.unit }

/** One JVM method body: a function, an accessor, an initializer or a lambda. */
class Frame(val parent: Frame?, val owner: ClassSymbol?, val name: String) {
    var params: List<Local> = emptyList()
    var body: Expr? = null
    var result: Type? = null
    var symbol: FunctionSymbol? = null

    /** The property whose inline accessor this is. */
    var accessor: PropertySymbol? = null
    var isLambda = false
    var label: String? = null
    var isStatic = false
    var isLocalFunction = false
    var isAnonymousFunction = false

    /** The code runs in a coroutine: it is that of a suspend function or lambda. */
    var suspends = false

    /** The code is that of a composable function or lambda. */
    var composable = false

    /** Whether the code calls a suspend function. */
    var awaits = false
    val boundary: Boolean get() = !isLambda && !isLocalFunction

    /** The lambda is an argument of an inline function, so it can return from the functions around it. */
    var inlined = false
    var returnsOut = false

    /** The function or lambda whose code runs at some other time than the code around it, or -1. */
    var closure = -1
    var exactlyOnce = false
    var noReturn = false
    var receiver: Local? = null

    /** The number of leading [params] that are implicit values of the body. */
    var contexts = 0

    /** What the frame starts with, in JVM order. */
    val inputs: List<Local> get() = placed(contexts, receiver, params)
    val defaults = LinkedHashMap<Local, Expr>()
    val returned = ArrayList<Type>()

    /** The types of the values in `return@label value`, and whether some `return@label` has none. */
    val explicit = ArrayList<Type>()
    var bare = false

    /** What the code of a lambda gives. The place of the lambda can ask for less than the `Unit` of the code. */
    val given: Type get() = if ((returned + explicit).map(::settled).filter { !it.isClass("kotlin/Nothing") || it.nullable }.let { all -> all.isNotEmpty() && all.all { it == Builtins.unit } }) Builtins.unit else settled(result!!)

    /** The type variables that an early result leaves open. */
    val held = ArrayList<InferVar>()

    /** The line of the closing brace of a block body. */
    var end = 0

    /** What is known where a `return` leaves the frame. */
    var exit: Flow? = null

    /** How many functions it has converted to suspend functions. */
    var conversions = 0

    /** Set while resolving the arguments of the super constructor of this class. */
    var beforeSuper: ClassSymbol? = null
}

/** `super` seen as an instance of [parent]. */
class SuperRef(val owner: ClassSymbol, val parent: ClassType) : Expr() { override var type: Type = parent }

/** Adds a constant to a counter. */
class Step(val value: Expr, val by: Int) : Expr() { override var type: Type = value.type }

/** The end of an exhaustive `when` that no value reaches. */
/** What a `when` does if a class or entry that is newer than the code matches none of its branches. */
class NoMatch(val subject: Expr?) : Expr() { override var type: Type = Builtins.nothing }

/** A constructor call of a functional interface. */
class SamOrLambda(val value: Expr, override var type: Type) : Expr()
object Undefined

/** The accessor scope in which `field` names the backing field. */
class FieldScope(val prop: PropertySymbol, parent: Scope) : Scope(parent) {
    fun dispatch(r: BodyResolver): Expr? = generateSequence(parent) { it.parent }.filterIsInstance<ClassScope>().firstOrNull()?.takeIf { prop.owner != null }?.let { r.implicitThisOf(it) }
}

/** The instance of an object or companion. */
class ObjectRef(val symbol: ClassSymbol) : Expr() {
    override var type: Type = symbol.plain(false)
    /** Whether a class of its name is nearer. */
    var behind = false
}

/** A class or package name before a dot, maybe by an [alias]. It never reaches the emitter. */
class Qualifier(val symbol: ClassSymbol?, val pack: String?, val alias: AliasSymbol? = null) : Expr() {
    override var type: Type = Builtins.unit
    val aliased get() = alias != null
    /** The class or alias from further out that is a value under this name, where [symbol] is none. */
    var behind: Any? = null
    /** The class before the dot, whose companion can have a property of the same name as [symbol]. */
    var within: ClassSymbol? = null
}

/** An argument whose meaning depends on its parameter: a lambda or an overloaded reference. */
class Deferred(val node: Int, override var type: Type) : Expr() {
    var actual: Expr? = null

    /** The code named the result of the Java interface, which cannot be null then. */
    var definite = false

    /** A lambda whose result chose the function, with the flow [before] and [after] it, and what that function decides about the result. */
    class Early(val lambda: LambdaExpr, val before: Flow, val after: Flow, val decided: Boolean, val open: List<InferVar>)
    var early: Early? = null
}

/** Visits the expressions directly under this one. Bodies of local functions and classes are not part of it. */
internal inline fun Expr.children(visit: (Expr) -> Unit) {
    when (this) {
        is SetLocal -> visit(value)
        is GetProp -> { dispatch?.let(visit); contexts.forEach(visit); receiver?.let(visit) }
        is SetProp -> { dispatch?.let(visit); contexts.forEach(visit); receiver?.let(visit); visit(value) }
        is GetField -> dispatch?.let(visit)
        is SetField -> { dispatch?.let(visit); visit(value) }
        is Call -> { dispatch?.let(visit); receiver?.let(visit); for (a in args) if (a != null) visit(a) }
        is New -> { outer?.let(visit); for (a in args) if (a != null) visit(a) }
        is ArrayOf -> items.forEach(visit)
        is Block -> body.forEach(visit)
        is If -> { visit(condition); visit(then); otherwise?.let(visit) }
        is Loop -> { test?.let(visit); visit(body); step?.let(visit) }
        is Return -> value?.let(visit)
        is NoMatch -> subject?.let(visit)
        is Throw -> visit(value)
        is Try -> { visit(body); for (c in catches) visit(c.body); finally?.let(visit) }
        is Is -> visit(value)
        is Cast -> visit(value)
        is NotNull -> visit(value)
        is Concat -> parts.forEach(visit)
        is Not -> visit(value)
        is Logic -> { visit(left); visit(right) }
        is Equals -> { visit(left); visit(right) }
        is Compare -> { visit(left); visit(right) }
        is Step -> visit(value)
        is Discard -> visit(value)
        is FunctionRef -> bound?.let(visit)
        is PropertyRef -> bound?.let(visit)
        is SamWrap -> visit(value)
        is SuspendWrap -> visit(value)
        is HeldOnce -> visit(value)
        is SamOrLambda -> visit(value)
        is ClassLit -> value?.let(visit)
        is Const, is GetLocal, is ThisRef, is SuperRef, is ObjectRef, is Jump, is LambdaExpr, is DeclareClass, is DeclareFunction, is Qualifier, is Deferred -> Unit
    }
}

/**
 * The expression with what [visit] makes of the expressions directly under it.
 * It is another object if one of them is. A loop stays the same, since jumps
 * point to it. Bodies of lambdas, local functions and classes are not part of it.
 */
internal fun Expr.mapped(visit: (Expr) -> Expr): Expr {
    fun all(list: List<Expr>): List<Expr> {
        var result: ArrayList<Expr>? = null
        for ((i, e) in list.withIndex()) {
            val n = visit(e)
            if (n !== e && result == null) result = ArrayList(list)
            result?.set(i, n)
        }
        return result ?: list
    }
    fun all(args: Array<Expr?>): Array<Expr?> {
        var result: Array<Expr?>? = null
        for ((i, e) in args.withIndex()) {
            val n = visit(e ?: continue)
            if (n !== e && result == null) result = args.copyOf()
            result?.set(i, n)
        }
        return result ?: args
    }
    return when (this) {
        is SetLocal -> visit(value).let { if (it === value) this else SetLocal(local, it, declares) }
        is GetProp -> {
            val on = dispatch?.let(visit)
            val before = all(contexts)
            val to = receiver?.let(visit)
            if (on === dispatch && before === contexts && to === receiver) this
            else GetProp(prop, on, to, type, viaSuper).also { it.declared = declared; it.owner = owner; it.contexts = before; it.unset = unset }
        }
        is SetProp -> {
            val on = dispatch?.let(visit)
            val before = all(contexts)
            val to = receiver?.let(visit)
            val v = visit(value)
            if (on === dispatch && before === contexts && to === receiver && v === value) this else SetProp(prop, on, to, v, viaSuper).also { it.contexts = before }
        }
        is GetField -> dispatch?.let(visit).let { if (it === dispatch) this else GetField(prop, it, type) }
        is SetField -> {
            val on = dispatch?.let(visit)
            val v = visit(value)
            if (on === dispatch && v === value) this else SetField(prop, on, v)
        }
        is Call -> {
            val on = dispatch?.let(visit)
            val to = receiver?.let(visit)
            val given = all(args)
            if (on === dispatch && to === receiver && given === args) this else with(fn, on, to, given)
        }
        is New -> {
            val on = outer?.let(visit)
            val given = all(args)
            if (on === outer && given === args) this else New(ctor, on, given, type).also { it.order = order; it.paramTypes = paramTypes }
        }
        is ArrayOf -> all(items).let { if (it === items) this else ArrayOf(element, it, spread, type).also { a -> a.taken = taken } }
        is Block -> all(body).let { if (it === body) this else Block(it, type) }
        is If -> {
            val c = visit(condition)
            val a = visit(then)
            val b = otherwise?.let(visit)
            if (c === condition && a === then && b === otherwise) this else with(c, a, b)
        }
        is Loop -> also { test = test?.let(visit); body = visit(body); step = step?.let(visit) }
        is Return -> value?.let(visit).let { if (it === value) this else Return(target, it) }
        is NoMatch -> subject?.let(visit).let { if (it === subject) this else NoMatch(it) }
        is Throw -> visit(value).let { if (it === value) this else Throw(it) }
        is Try -> {
            val b = visit(body)
            val c = catches.map { c -> visit(c.body).let { if (it === c.body) c else Catch(c.local, it) } }
            val f = finally?.let(visit)
            Try(b, c, f, type).also { it.asked = asked }
        }
        is Is -> visit(value).let { if (it === value) this else Is(it, target, negated) }
        is Cast -> visit(value).let { if (it === value) this else Cast(it, target, safe, type) }
        is NotNull -> visit(value).let { if (it === value) this else NotNull(it, type) }
        is Concat -> all(parts).let { if (it === parts) this else Concat(it) }
        is Not -> visit(value).let { if (it === value) this else Not(it) }
        is Logic -> {
            val a = visit(left)
            val b = visit(right)
            if (a === left && b === right) this else Logic(and, a, b)
        }
        is Equals -> {
            val a = visit(left)
            val b = visit(right)
            if (a === left && b === right) this else Equals(a, b, identity, negated)
        }
        is Compare -> {
            val a = visit(left)
            val b = visit(right)
            if (a === left && b === right) this else Compare(op, a, b, byCall)
        }
        is Step -> visit(value).let { if (it === value) this else Step(it, by) }
        is Discard -> visit(value).let { if (it === value) this else Discard(it) }
        is FunctionRef -> bound?.let(visit).let { if (it === bound) this else with(it) }
        is PropertyRef -> bound?.let(visit).let { if (it === bound) this else PropertyRef(prop, it, type).also { r -> r.owner = owner; r.holder = holder; r.name = name; r.taken = taken } }
        is SamWrap -> visit(value).let { if (it === value) this else SamWrap(it, type) }
        is HeldOnce -> visit(value).let { if (it === value) this else HeldOnce(it, type) }
        is SuspendWrap -> visit(value).let { if (it === value) this else SuspendWrap(it, type, number) }
        is SamOrLambda -> visit(value).let { if (it === value) this else SamOrLambda(it, type) }
        is ClassLit -> value?.let(visit).let { if (it === value) this else ClassLit(of, it, type) }
        is Const, is GetLocal, is ThisRef, is SuperRef, is ObjectRef, is Jump, is LambdaExpr, is DeclareClass, is DeclareFunction, is Qualifier, is Deferred -> this
    }.also {
        if (it === this) return@also
        it.type = type
        it.line = line
        it.yes = yes
        it.no = no
        it.present = present
        it.captured = captured
    }
}

/** The call with other operands, and with [fn] that takes [more] than them. */
internal fun Call.with(fn: FunctionSymbol, dispatch: Expr?, receiver: Expr?, args: Array<Expr?>, more: List<Expr> = emptyList()): Call =
    Call(fn, dispatch, receiver, if (more.isEmpty()) args else arrayOf(*args, *more.toTypedArray()), type, typeArgs, viaSuper).also {
        it.line = line
        it.order = order?.takeIf { o -> o.isNotEmpty() || more.isEmpty() }?.let { o -> o + IntArray(more.size) { i -> args.size + i } }
        it.paramTypes = if (more.isEmpty()) paramTypes else args.indices.map { i -> paramTypes.getOrNull(i) ?: fn.params[i].type } + more.map { e -> e.type }
        it.receiverType = receiverType
        it.owner = owner
        it.written = written
        it.tail = tail
    }

internal fun If.with(condition: Expr, then: Expr, otherwise: Expr?): If = If(condition, then, otherwise, type).also { it.line = line; it.asked = asked }

internal fun FunctionRef.with(bound: Expr?): FunctionRef = FunctionRef(fn, bound, type, inputs, receiver, call, flags, adapted).also {
    it.line = line
    it.sam = sam
    it.holder = holder
    it.reshaped = reshaped
    it.taken = taken
    it.name = name
}

internal inline fun Frame.children(visit: (Expr) -> Unit) {
    for (d in defaults.values) visit(d)
    body?.let(visit)
}

/** How far the code of an inline function can be copied, as a [width] and as the declarations that limit it. */
class Reach(val width: Int, val effective: Effective) {
    /** Whether something can be less visible than the function. */
    val limited: Boolean get() = width > 0 || effective.level > 0

    companion object {
        /** Code that nothing copies. */
        val FREE = Reach(0, Effective.CLASS)
    }
}

/** What limits the use of a declaration, itself or through the classes around it: a class (0) or a file (1), else the module and the [holders] of protected ones. */
class Effective(val level: Int, private val internal: Boolean, private val holders: Set<ClassSymbol>) {
    fun within(o: Effective): Effective = if (level < 2 || o.level < 2) (if (level < o.level) this else o) else Effective(2, internal || o.internal, holders + o.holders)

    /** Whether it is for more than a file but not for all. */
    val partial: Boolean get() = internal || holders.isNotEmpty()

    /** Whether everything that can use [o] can use this. */
    fun covers(o: Effective): Boolean = o.level < level || o.level == level && (level < 2 || (!internal || o.internal) && holders.all { h -> o.holders.any { it === h || it.ancestry.containsKey(h) } })

    companion object {
        val PUBLIC = Effective(2, false, emptySet())
        val INTERNAL = Effective(2, true, emptySet())
        val FILE = Effective(1, false, emptySet())
        val CLASS = Effective(0, false, emptySet())
    }
}
