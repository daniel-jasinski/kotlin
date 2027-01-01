package org.jetbrains.kotlin.direct

import java.util.concurrent.ConcurrentHashMap

internal const val OBJECT = "Ljava/lang/Object;"
internal const val COMPARABLE = "Ljava/lang/Comparable;"
const val STRING = "Ljava/lang/String;"
internal const val UNIT = "Lkotlin/Unit;"

/** The JVM type of `Nothing?` in a signature. Code holds such a value as a plain object. */
internal const val VOID = "Ljava/lang/Void;"

/** Descriptor of a value that is not there: Unit left on no stack. */
internal const val NONE = "V"

/** The descriptor of the method that starts a program. */
internal const val PROGRAM = "([Ljava/lang/String;)V"

private val boxes = mapOf(
    "I" to "java/lang/Integer", "J" to "java/lang/Long", "S" to "java/lang/Short", "B" to "java/lang/Byte",
    "C" to "java/lang/Character", "Z" to "java/lang/Boolean", "F" to "java/lang/Float", "D" to "java/lang/Double",
)
private val unboxed = boxes.entries.associate { (k, v) -> "L$v;" to k }

internal fun isPrimitive(desc: String) = desc.length == 1 && desc != NONE
internal fun boxOf(desc: String): String = boxes.getValue(desc)
internal fun unboxedOf(desc: String): String? = unboxed[desc]
internal fun sizeOf(desc: String): Int = if (isMarked(desc)) sizeOf(raw(desc)) else if (desc == "J" || desc == "D") 2 else if (desc == NONE) 0 else 1

/** The name a type instruction takes: arrays keep their descriptor. */
internal fun internalName(desc: String): String = if (desc[0] == 'L') desc.substring(1, desc.length - 1) else raw(desc).let { if (it === desc) it else internalName(it) }

/*
 * Where its static type is known, a value of a value class is only what its one
 * field holds. The descriptors here say so with a mark in front: `:A;I` is an
 * `A` that is held as an int, `>S;Ljava/lang/String;` an `S?` whose null is the
 * null of the string. A conversion between a marked descriptor and any other
 * boxes or takes out of the box. No name from Kotlin contains a mark. The marks
 * are gone from everything that reaches a class file.
 */
private const val MARK = ':'
private const val NULLABLE_MARK = '>'

/** Whether the JVM holds a value of a value class without its box. */
internal fun isMarked(desc: String): Boolean = desc[0].let { it == MARK || it == NULLABLE_MARK }
internal fun marksNull(desc: String): Boolean = desc[0] == NULLABLE_MARK

/** Whether the value has to be put into an object where a reference is wanted. */
internal fun isBare(desc: String): Boolean = isPrimitive(desc) || isMarked(desc)

/** The value class of a marked descriptor. */
internal fun markOf(desc: String): String = desc.substring(1, desc.indexOf(';'))

/** The type of the box. Every other type stays. */
internal fun boxed(desc: String): String = if (isPrimitive(desc)) "L${boxOf(desc)};" else if (isMarked(desc)) "L${markOf(desc)};" else desc

/** The unboxed form of the unsigned numbers by their boxes. */
internal val unsigned: Map<String, String> = mapOf("UInt" to "I", "ULong" to "J", "UShort" to "S", "UByte" to "B").entries.associate { (n, d) -> "Lkotlin/$n;" to ":kotlin/$n;$d" }

/** What the JVM knows of a descriptor of a value or a method. */
internal fun raw(desc: String): String {
    // Only a method has marks further in.
    if (desc[0] == '(') { if (!hasMarks(desc)) return desc } else if (!isMarked(desc)) return desc
    val out = StringBuilder(desc.length)
    var i = 0
    while (i < desc.length) {
        val c = desc[i]
        if (c == MARK || c == NULLABLE_MARK) i = desc.indexOf(';', i) + 1 else { out.append(c); i++ }
    }
    return out.toString()
}

private fun hasMarks(desc: String): Boolean {
    if (desc.indexOf(MARK) < 0 && desc.indexOf(NULLABLE_MARK) < 0) return false
    var i = 0
    while (i < desc.length) when (desc[i]) {
        MARK, NULLABLE_MARK -> return true
        'L' -> i = desc.indexOf(';', i) + 1
        else -> i++
    }
    return false
}

/** Follows the variables that inference has fixed. */
internal fun settled(t: Type): Type = if (!t.mentionsVar()) t else zonker.zonk(t)
private val zonker = Infer()

/** The classes of which every value of the type is an instance. */
internal fun classesOf(t: Type): List<ClassSymbol> = when (t) {
    is ClassType -> listOf(t.symbol)
    is ParamType -> t.param.bounds.flatMap(::classesOf)
    is FlexType -> classesOf(t.lower)
    is CapturedType -> classesOf(t.upper)
    is InterType -> t.parts.flatMap(::classesOf)
    is LitType, is VarType -> emptyList()
}

/** The bound that says what the JVM knows of a type parameter. */
private fun erasure(p: TypeParam): Type = p.bounds.firstOrNull { it is ClassType && !it.symbol.isInterface || it is ParamType } ?: p.bounds.firstOrNull() ?: Builtins.anyOrNull

/** The value class that a value of the type is of, also if the type is a parameter that has one as its bound. */
internal fun valueType(type: Type): ClassType? = when (val t = settled(type)) {
    is ClassType -> t.takeIf { it.symbol.value }
    is FlexType -> valueType(t.lower)
    is ParamType -> valueType(erasure(t.param))?.let { if (t.nullable) it.with(true) as ClassType else it }
    else -> null
}

/** Whether only the bound of a type parameter says that a value of the type is of a value class and has no box. */
internal fun isGenericValue(type: Type): Boolean = settled(type).classType == null && isMarked(descOf(type))

/** The JVM type of a value. */
internal fun descOf(type: Type): String = type.desc ?: jvmDesc(settled(type)).also { if (!type.mentionsVar()) type.desc = it }

private fun jvmDesc(t: Type): String {
    return when (t) {
        is ClassType -> classDesc(t)
        is ParamType -> {
            // One that can only be of a value class is held as that.
            val value = if (t.nullable) valueType(t) else null
            if (value != null) descOf(value) else descOf(erasure(t.param)).let { if (t.nullable) boxed(it) else it }
        }
        is FlexType -> boxed(descOf(t.lower))
        is LitType -> descOf(t.default())
        is CapturedType -> descOf(if (t.nullable) t.upper.with(true) else t.upper)
        is InterType -> descOf(t.parts.firstOrNull { p -> p.classType?.symbol?.isInterface == false } ?: t.parts[0]).let { if (t.nullable) boxed(it) else it }
        is VarType -> decline("type is not inferred")
    }
}

private fun classDesc(t: ClassType): String {
    val id = t.symbol.id
    val primitive = primitives[id]
    if (primitive != null) return if (t.nullable) "L${boxOf(primitive)};" else primitive
    primitiveArrays[id]?.let { return it }
    if (id == "kotlin/Array") {
        val a = t.args[0]
        if (a.variance == Variance.STAR || a.variance == Variance.IN) return "[$OBJECT"
        return "[" + referenceDesc(a.type)
    }
    if (id == "kotlin/Nothing") return VOID
    if (t.symbol.value) {
        val held = heldDesc(t.symbol)
        if (!t.nullable) return "$MARK${t.symbol.jvmName};$held"
        return if (isPrimitive(held) || holdsNull(t.symbol)) t.symbol.reference else "$NULLABLE_MARK${t.symbol.jvmName};$held"
    }
    return t.symbol.reference
}

/** What the field of a value class holds, without marks. Type arguments do not matter. */
internal fun heldDesc(c: ClassSymbol): String = raw(descOf(c.underlying ?: decline("value class without a field")))

/** Whether null can be a value of the field of a value class. */
internal fun holdsNull(c: ClassSymbol): Boolean = c.underlying!!.let { t -> admitsNull(t) || valueType(t)?.let { holdsNull(it.symbol) } == true }

/** `this` in the members of a value class. */
internal fun selfDesc(c: ClassSymbol): String = "$MARK${c.jvmName};${heldDesc(c)}"

/** Whether the JVM has the member as a static method that takes the unboxed value first. */
internal val CallableSymbol.onValue: Boolean get() = owner?.value == true && !isStatic && !(this is FunctionSymbol && (isConstructor || onlyOnBox))

/** The one property of a value class that has a field. */
internal fun PropertySymbol.isUnderlying(): Boolean = owner?.value == true && receiver == null && contexts == 0 && name == owner!!.underlyingName

/** The type as a reference, boxed when it is a primitive. */
internal fun referenceDesc(type: Type): String = boxed(descOf(type))

internal fun slotDesc(type: Type): String = descOf(type).let { if (it == VOID) OBJECT else it }

internal fun returnDesc(type: Type): String = if (isUnit(settled(type))) NONE else descOf(type)
internal fun isUnit(t: Type) = t is ClassType && !t.nullable && t.symbol === Builtins.unit.symbol

/** Whether a member of [f]'s supertypes returns a reference where [f] returns a primitive. */
private fun boxedResult(f: CallableSymbol): Boolean {
    val c = f.owner as? SourceClass ?: return false
    if (!f.isOverride || settled(if (f is FunctionSymbol) f.result else (f as PropertySymbol).type) !is ClassType) return false
    for (t in c.supertypes) {
        if (f is FunctionSymbol) {
            for (m in t.symbol.allFunctions(f.name)) {
                if (overrides(f, Subst.NONE, m.symbol, substOf(substOf(t)(m.owner) as ClassType)) && !isPrimitive(m.symbol.resultDesc())) return true
            }
        } else for (m in t.symbol.allProperties(f.name)) if (!isPrimitive(resultOf(getterDesc(m.symbol)))) return true
    }
    return false
}

private val memberNames = SpecialNames

/** JVM names and descriptors of builtin members that Java declares differently. */
internal object SpecialNames {
    fun nameOf(f: FunctionSymbol): String = if (f.origin == Origin.BUILTIN) builtinName(f) ?: f.jvmName else f.jvmName
}

/** Where the declared parameters start among the [count] that a descriptor has. The continuation is behind them. */
internal fun FunctionSymbol.firstParam(count: Int): Int = count - params.size - if (isSuspend) 1 else 0

internal fun CallableSymbol.traits(setter: Boolean): Traits? = when (this) {
    is FunctionSymbol -> traits
    is PropertySymbol -> (if (setter) this.setter else getter)?.traits
}

/** Whether the method of a member of an object takes no instance. */
internal fun CallableSymbol.isFree(setter: Boolean = false): Boolean = traits(setter)?.static == true && !owner!!.companionObject

/** The functions with fewer parameters that stand for one with defaults, from the longest on. */
internal fun shorter(f: FunctionSymbol): List<FunctionSymbol> {
    val optional = f.params.filter { it.default }
    return optional.indices.reversed().map { n ->
        FunctionSymbol(f.name).also {
            it.owner = f.owner
            it.file = f.file
            it.node = f.node
            it.isConstructor = f.isConstructor
            it.isInline = f.isInline
            it.isSuspend = f.isSuspend
            it.typeParams = f.typeParams
            it.receiver = f.receiver
            it.contexts = f.contexts
            it.params = f.params.filter { p -> !p.default || optional.indexOf(p) < n }
            it.result = f.result
            it.visibility = f.visibility
            it.jvmName = f.jvmName
            it.jvmOwner = f.jvmOwner
            it.explicitName = f.explicitName
            it.notes = f.notes
            it.traits = f.traits
        }
    }
}

/** Whether a function, or a member of an object, has a method without an instance. */
internal val FunctionSymbol.standsAlone: Boolean get() = owner == null || isFree()

/** The class with the static method to call in place of an instance method. K2 has it called for a companion only where Java needs that to see the member. */
internal fun CallableSymbol.staticHolder(setter: Boolean): ClassSymbol? {
    if (traits(setter)?.static != true) return null
    val c = owner!!
    if (!c.companionObject) return c
    val seen = if (this is PropertySymbol && setter) setterVisibility else visibility
    return c.outer.takeIf { seen == Visibility.PROTECTED }
}

internal fun FunctionSymbol.resultDesc(): String = resultOf(desc())

/** The JVM name, which an override takes from what it overrides. */
internal fun FunctionSymbol.binaryName(): String {
    if (origin != Origin.SOURCE) return memberNames.nameOf(this)
    mangled?.let { return it }
    val c = owner
    if (isConstructor) return if (c!!.value) "constructor-impl" else jvmName
    val hash = hash(inputs + composed(params), result.takeIf { c != null }, isSuspend)
    val name = if (hash == null && !onValue || explicitName) jvmName else mangle(jvmName, name, hash)
    return (if (visibility == Visibility.PRIVATE && !explicitName) name + partSuffix else name).also { mangled = it }
}

/** The types of what the JVM passes to a composable function besides the source [given] has. */
private fun CallableSymbol.composed(given: List<Param>): List<Type> = when {
    composition.let { it == null || it.full === this } -> emptyList()
    else -> List(paramDescs("(" + composedDesc(this, given) + ")").size) { Builtins.int }
}

/** What ends the parameters of a synthetic constructor. */
/** The superclass of the classes of lambdas that reflection can look at. */
internal const val LAMBDA = "kotlin/jvm/internal/Lambda"
internal const val ENTRY_LIST = "Lkotlin/enums/EnumEntries;"
internal const val ASSERTIONS_DISABLED = "${'$'}assertionsDisabled"
internal const val BUILDER = "java/lang/StringBuilder"
internal const val MARKER = "Lkotlin/jvm/internal/DefaultConstructorMarker;"

/** The name of the instance method of a value class that stands for the static one, for what sees only the box. */
internal fun boxName(f: FunctionSymbol): String = f.binaryName().let { n -> if (!f.onValue || "-impl" !in n) n else f.jvmName }
internal fun boxName(a: Accessor): String = if ("-impl" in a.name) a.base else a.name

/** The descriptor of a member of a value class without the value. */
internal fun boxDesc(s: CallableSymbol, desc: String): String = if (s.onValue && desc.startsWith("($MARK${s.owner!!.jvmName};")) "(" + desc.substring(1 + selfDesc(s.owner!!).length) else desc

/** Puts the hash behind the declared name. The mark of an internal member stays last. */
internal fun mangle(jvmName: String, name: String, hash: String?): String {
    if ('-' in jvmName) return if (jvmName.endsWith("-" + (hash ?: "impl"))) jvmName else decline("override of a mangled member")
    val end = if (jvmName.startsWith("$name$")) name.length else jvmName.length
    return jvmName.substring(0, end) + "-" + (hash ?: "impl") + jvmName.substring(end)
}

/** The accessor of a source property, whose name takes the hash once the types are known. */
internal fun accessor(p: PropertySymbol, base: String, setter: Boolean): Accessor = Accessor(base, null) {
    // The Compose plugin gives the getter its plain name.
    if (p.composable && !setter && !p.onValue) return@Accessor org.jetbrains.kotlin.load.java.JvmAbi.getterName(p.name)
    val hash = hash(p.inputs + listOfNotNull(if (setter) p.type else null), p.type.takeIf { !setter && p.owner != null })
    if (hash == null && (!p.onValue || p.isUnderlying())) base
    else mangle(base, if (setter) org.jetbrains.kotlin.load.java.JvmAbi.setterName(p.name) else org.jetbrains.kotlin.load.java.JvmAbi.getterName(p.name), hash)
}

/**
 * Tells apart the functions whose parameters differ only in value classes. Null
 * when the signature has none that count: a parameter of any value class but
 * `Result`, or the [result] of a member.
 */
internal fun hash(params: List<Type>, result: Type?, suspends: Boolean = false): String? {
    val back = result?.let(::valueType)
    if (back == null && params.none { p -> valueType(p)?.let { it.symbol.id != "kotlin/Result" } == true }) return null
    val text = StringBuilder()
    fun add(t: ClassType?) { if (t == null) text.append('_') else text.append('L').append(t.symbol.id.removePrefix("/").replace('/', '.')).append(if (t.nullable) "?" else "").append(';') }
    for (p in params) add(valueType(p))
    if (suspends) add(null)
    if (back != null) { text.append(':'); add(back) }
    val digest = java.security.MessageDigest.getInstance("MD5").digest(text.toString().toByteArray()).copyOfRange(0, 5)
    return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
}

/** Whether Java must not see the constructor, because a call could confuse the value classes of its parameters. */
internal val FunctionSymbol.isHiddenConstructor: Boolean get() =
    isConstructor && origin != Origin.JAVA && !owner!!.value && visibility != Visibility.PRIVATE && params.any { p -> valueType(p.type)?.let { it.symbol.id != "kotlin/Result" } == true }

/** Marks what a descriptor from a class file says about value classes only by its Kotlin types. */
private fun marked(desc: String, types: List<Type>, result: Type?): String {
    fun mark(d: String, t: Type): String {
        val c = valueType(t) ?: return d
        val m = descOf(c)
        return if (raw(m) == d && isMarked(m)) m else if (d == boxed(m)) d else decline("shape of a value class")
    }
    if (types.none { valueType(it) != null } && result?.let(::valueType) == null) return desc
    val back = resultOf(desc)
    return paramDescs(desc).withIndex().joinToString("", "(", ")") { (i, d) -> types.getOrNull(i)?.let { mark(d, it) } ?: d } + if (result == null) back else mark(back, result)
}

internal fun FunctionSymbol.desc(): String {
    typedDesc?.let { return it }
    jvmDesc?.let { d ->
        if (origin != Origin.KOTLIN) return d
        val self = if (onValue) listOf(owner!!.self) else emptyList()
        return marked(d, self + inputs, result.takeIf { (!isConstructor || owner!!.value) && !isSuspend }).also { typedDesc = it }
    }
    val text = StringBuilder("(")
    val o = owner
    if (onValue) text.append(selfDesc(o!!))
    if (isConstructor) {
        if (o!!.kind == ClassKind.ENUM && o is SourceClass) text.append("Ljava/lang/String;I")
        if (o.inner) text.append(o.outer!!.reference)
    }
    // Java would take `remove(int)` for the removal by index.
    if (isOverride && name == "remove" && inputs.size == 1 && raw(descOf(params[0].type)) == "I" && o!!.ancestry.keys.any { it.id == "kotlin/collections/MutableCollection" }) text.append(referenceDesc(params[0].type))
    else for (t in inputs) text.append(descOf(t))
    // A local function has the parameters itself.
    composition?.let { if (it.full !== this) text.append(composedDesc(this, params)) }
    if (isSuspend) text.append(if (origin == Origin.BUILTIN) OBJECT else CONTINUATION)
    text.append(')')
    if (isSuspend) text.append(OBJECT)
    else if (isConstructor) text.append(if (o!!.value) selfDesc(o) else NONE) else {
        val r = returnDesc(result)
        text.append(if (isPrimitive(r) && boxedResult(this)) "L${boxOf(r)};" else r)
    }
    return text.toString().also { typedDesc = it }
}

/**
 * How a suspend function hands over a value class without its box, or null if
 * it boxes it as other generic code. The box is needed around a primitive, and
 * when the function overrides one that knows nothing of the class.
 */
internal fun FunctionSymbol.unboxedResult(): String? {
    if (!isSuspend || owner is FunctionClass) return null
    val d = descOf(settled(result))
    return d.takeIf { isMarked(d) && !isPrimitive(raw(d)) && !overridesOther(this, markOf(d)) }
}

private fun overridesOther(f: FunctionSymbol, mark: String): Boolean = f.isOverride && f.owner!!.supertypes.any { t ->
    t.symbol.allFunctions(f.name).any { m ->
        val g = m.symbol
        overrides(f, Subst.NONE, g, substOf(substOf(t)(m.owner) as ClassType)) && (descOf(settled(g.result)).let { !isMarked(it) || markOf(it) != mark } || overridesOther(g, mark))
    }
}

internal fun getterDesc(p: PropertySymbol): String = p.typedGetter ?: typedGetter(p).also { if (!p.type.mentionsVar()) p.typedGetter = it }

private fun typedGetter(p: PropertySymbol): String {
    val self = p.onValue && !p.isUnderlying()
    p.getter?.desc?.let { d -> return if (p.origin == Origin.KOTLIN) marked(d, listOfNotNull(if (self) p.owner!!.self else null) + p.inputs, p.type) else d }
    val r = descOf(p.type)
    return "(" + (if (self) selfDesc(p.owner!!) else "") + p.inputs.joinToString("") { descOf(it) } + (if (p.composable) composedDesc(p, p.contextParams) else "") + ")" + if (isPrimitive(r) && boxedResult(p)) "L${boxOf(r)};" else r
}

/** An annotation class has members of the Java types that annotations hold. Null stands for the usual descriptor. */
internal fun annotationDesc(t: Type): String? {
    val c = (t as ClassType).symbol
    if (c.id == "kotlin/reflect/KClass") return "()Ljava/lang/Class;"
    return if (c.id == "kotlin/Array" && t.args[0].type.classType?.symbol?.id == "kotlin/reflect/KClass") "()[Ljava/lang/Class;" else null
}

/** The method that carries the annotations of a property. */
internal fun annotationsName(p: PropertySymbol): String {
    val part = if (p.visibility == Visibility.PRIVATE) p.partSuffix else ""
    // The end that a value class gives to the names of its members is not for this one.
    return (p.getter?.name?.removeSuffix(part)?.let { if (p.onValue) it.removeSuffix("-impl") else it } ?: org.jetbrains.kotlin.load.java.JvmAbi.getterName(p.name)) + "\$annotations" + part
}

/** What the name of a private member has at its end where several files share a class. */
internal val CallableSymbol.partSuffix: String get() = file?.takeIf { it.multifile != null && owner == null }?.let { "$" + it.facade.substringAfterLast('/') } ?: ""
internal fun annotationsDesc(p: PropertySymbol) = "(" + p.inputs.joinToString("") { descOf(it) } + ")V"
internal fun setterDesc(p: PropertySymbol): String = p.setter?.desc?.let { d -> if (p.origin == Origin.KOTLIN) marked(d, listOfNotNull(if (p.onValue) p.owner!!.self else null) + p.inputs + p.type, null) else d } ?: ("(" + (if (p.onValue) selfDesc(p.owner!!) else "") + p.inputs.joinToString("") { descOf(it) } + descOf(p.type) + ")V")
internal fun fieldDesc(p: PropertySymbol): String = p.fieldDesc?.let { d -> if (p.origin == Origin.KOTLIN && valueType(p.type) != null) marked("()$d", emptyList(), p.type).substring(2) else d } ?: descOf(p.type)

private const val DESCRIPTORS = 1 shl 16
private val split = java.util.concurrent.ConcurrentHashMap<String, List<String>>()

/** The descriptor of the result in that of a method. */
internal fun resultOf(desc: String): String {
    val at = desc.indexOf(')') + 1
    return if (at == desc.length - 1) LETTERS[desc[at].code] else desc.substring(at)
}

private val LETTERS = Array(128) { it.toChar().toString() }

/** The descriptors of the parameters in that of a method. */
internal fun paramDescs(desc: String): List<String> {
    split[desc]?.let { return it }
    // A service that runs for long sees ever more of them.
    if (split.size > DESCRIPTORS) split.clear()
    return parameters(desc).also { split[desc] = it }
}

private fun parameters(desc: String): List<String> {
    val result = ArrayList<String>()
    var i = 1
    while (desc[i] != ')') {
        val start = i
        while (desc[i] == MARK || desc[i] == NULLABLE_MARK) i = desc.indexOf(';', i) + 1
        while (desc[i] == '[') i++
        i = if (desc[i] == 'L') desc.indexOf(';', i) + 1 else i + 1
        result.add(desc.substring(start, i))
    }
    return result
}

/** Superclasses by JVM name, for frames and for leaving out needless casts. */
internal class Hierarchy(private val module: Module) {
    private class Node(val superName: String?, val interfaces: List<String>, val isInterface: Boolean)
    private val own = ConcurrentHashMap<String, Node>()

    fun add(name: String, superName: String, interfaces: List<String>, isInterface: Boolean) { own[name] = Node(superName, interfaces, isInterface) }

    private fun node(name: String): Node? = own[name] ?: module.java?.shape(name)?.let { Node(it.superName, it.interfaces, it.access and 0x200 != 0) } ?: loaded(module.library.base, name)

    fun superName(name: String): String? = node(name)?.superName

    fun isInterface(name: String): Boolean = name[0] != '[' && node(name)?.isInterface ?: false

    /** Whether the verifier or a cast would accept [from] as [to]. Both are internal names. */
    fun isSubclass(from: String, to: String): Boolean {
        if (from == to || to == "java/lang/Object") return true
        if (from[0] == '[') {
            if (to[0] != '[') return to == "java/lang/Cloneable" || to == "java/io/Serializable"
            val a = from.substring(1)
            val b = to.substring(1)
            return a.length > 1 && b.length > 1 && isSubclass(internalName(a), internalName(b))
        }
        if (to[0] == '[') return false
        val n = node(from) ?: return false
        return n.superName != null && isSubclass(n.superName, to) || n.interfaces.any { isSubclass(it, to) }
    }

    fun common(a: String, b: String): String {
        if (a == b) return a
        if (a[0] == '[' || b[0] == '[' || isInterface(a) || isInterface(b)) return if (isSubclass(a, b)) b else if (isSubclass(b, a)) a else "java/lang/Object"
        var x: String? = a
        while (x != null) {
            if (isSubclass(b, x)) return x
            x = node(x)?.superName
        }
        return "java/lang/Object"
    }

    private companion object {
        // Library classes do not change while their library is loaded.
        fun loaded(library: Library, name: String): Node? = library.hierarchyNodes.getOrPut(name) {
            library.classFile(name)?.let { Node(it.superName, it.interfaces, it.access and 0x200 != 0) } ?: Unit
        } as? Node
    }
}

/** The type behind the [name] in the mark of a reified operation, where each `[` stands for an array and [types] has the arguments of the call. */
internal fun Library.marked(name: String, kind: Int, types: Map<String, Type>): Type? {
    val depth = name.indexOfFirst { it != '[' }
    // K2 marks arrays of a parameter where it makes an array of them, and hides their elements elsewhere.
    if (depth > 0 && kind != 0) decline("mark for an array of a type parameter")
    var t = types[name.substring(depth).removeSuffix("?")] ?: return null
    repeat(depth) { t = ClassType(classOrNull("kotlin/Array")!!, listOf(Arg(Variance.INV, t)), false) }
    return if (name.endsWith("?")) t.with(true) else t
}
