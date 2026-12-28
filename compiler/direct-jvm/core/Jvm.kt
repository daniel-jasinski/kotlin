package org.jetbrains.kotlin.direct

import java.util.concurrent.ConcurrentHashMap

internal const val OBJECT = "Ljava/lang/Object;"
internal const val UNIT = "Lkotlin/Unit;"

/** The JVM type of `Nothing?` in a signature. Code holds such a value as a plain object. */
internal const val VOID = "Ljava/lang/Void;"

/** Descriptor of a value that is not there: Unit left on no stack. */
internal const val NONE = "V"

private val boxes = mapOf(
    "I" to "java/lang/Integer", "J" to "java/lang/Long", "S" to "java/lang/Short", "B" to "java/lang/Byte",
    "C" to "java/lang/Character", "Z" to "java/lang/Boolean", "F" to "java/lang/Float", "D" to "java/lang/Double",
)
private val unboxed = boxes.entries.associate { (k, v) -> "L$v;" to k }

internal fun isPrimitive(desc: String) = desc.length == 1 && desc != NONE
internal fun boxOf(desc: String): String = boxes.getValue(desc)
internal fun unboxedOf(desc: String): String? = unboxed[desc]
internal fun sizeOf(desc: String) = if (desc == "J" || desc == "D") 2 else if (desc == NONE) 0 else 1

/** The name a type instruction takes: arrays keep their descriptor. */
internal fun internalName(desc: String): String = if (desc[0] == 'L') desc.substring(1, desc.length - 1) else desc

/** Follows the variables that inference has fixed. */
internal fun settled(t: Type): Type = if (!t.mentionsVar()) t else zonker.zonk(t)
private val zonker = Infer()

/** The JVM type of a value. [reified] supplies the arguments of an inline function being expanded. */
internal fun descOf(type: Type, reified: Subst = Subst.NONE): String {
    val t = if (reified === Subst.NONE) settled(type) else reified(settled(type))
    return when (t) {
        is ClassType -> classDesc(t, reified)
        is ParamType -> {
            val bound = t.param.bounds.firstOrNull { it.let { b -> b is ClassType && !b.symbol.isInterface || b is ParamType } } ?: t.param.bounds.firstOrNull() ?: Builtins.anyOrNull
            val desc = descOf(bound, reified)
            if (isPrimitive(desc) && t.nullable) "L${boxOf(desc)};" else desc
        }
        is FlexType -> descOf(t.lower, reified).let { if (isPrimitive(it)) "L${boxOf(it)};" else it }
        is LitType -> descOf(t.default(), reified)
        is CapturedType -> descOf(if (t.nullable) t.upper.with(true) else t.upper, reified)
        is InterType -> descOf(t.parts.firstOrNull { p -> p.classType?.symbol?.isInterface == false } ?: t.parts[0], reified).let { if (isPrimitive(it) && t.nullable) "L${boxOf(it)};" else it }
        is VarType -> decline("type is not inferred")
    }
}

private fun classDesc(t: ClassType, reified: Subst): String {
    val id = t.symbol.id
    val primitive = primitives[id]
    if (primitive != null) return if (t.nullable) "L${boxOf(primitive)};" else primitive
    primitiveArrays[id]?.let { return it }
    if (id == "kotlin/Array") {
        val a = t.args[0]
        if (a.variance == Variance.STAR || a.variance == Variance.IN) return "[$OBJECT"
        return "[" + referenceDesc(a.type, reified)
    }
    if (id == "kotlin/Nothing") return VOID
    if (t.symbol.value) decline("value class")
    return "L${t.symbol.jvmName};"
}

/** The type as a reference, boxed when it is a primitive. */
internal fun referenceDesc(type: Type, reified: Subst = Subst.NONE): String = descOf(type, reified).let { if (isPrimitive(it)) "L${boxOf(it)};" else it }

internal fun slotDesc(type: Type, reified: Subst = Subst.NONE): String = descOf(type, reified).let { if (it == VOID) OBJECT else it }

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
        } else for (m in t.symbol.allProperties(f.name)) if (!isPrimitive(getterDesc(m.symbol).substringAfter(')'))) return true
    }
    return false
}

private val memberNames = SpecialNames

/** JVM names and descriptors of builtin members that Java declares differently. */
internal object SpecialNames {
    fun nameOf(f: FunctionSymbol): String = if (f.origin == Origin.BUILTIN) builtinName(f) ?: f.jvmName else f.jvmName
}

internal fun FunctionSymbol.resultDesc(): String = desc().substringAfter(')')

/** The JVM name, which an override takes from what it overrides. */
internal fun FunctionSymbol.binaryName(): String = memberNames.nameOf(this)

internal fun FunctionSymbol.desc(): String {
    jvmDesc?.let { return it }
    val text = StringBuilder("(")
    val o = owner
    if (isConstructor) {
        if (o!!.kind == ClassKind.ENUM && o is SourceClass) text.append("Ljava/lang/String;I")
        if (o.inner) text.append("L${o.outer!!.jvmName};")
    }
    receiver?.let { text.append(descOf(it)) }
    // Java would take `remove(int)` for the removal by index.
    if (isOverride && name == "remove" && params.size == 1 && descOf(params[0].type) == "I" && o!!.ancestry.keys.any { it.id == "kotlin/collections/MutableCollection" }) text.append("Ljava/lang/Integer;")
    else for (p in params) text.append(descOf(p.type))
    text.append(')')
    if (isConstructor) text.append(NONE) else {
        val r = returnDesc(result)
        text.append(if (isPrimitive(r) && boxedResult(this)) "L${boxOf(r)};" else r)
    }
    return text.toString().also { jvmDesc = it }
}

internal fun getterDesc(p: PropertySymbol): String {
    p.getter?.desc?.let { return it }
    val r = descOf(p.type)
    return "(" + (p.receiver?.let { descOf(it) } ?: "") + ")" + if (isPrimitive(r) && boxedResult(p)) "L${boxOf(r)};" else r
}

/** The method that carries the annotations of a property. */
internal fun annotationsName(p: PropertySymbol) = (p.getter?.name ?: org.jetbrains.kotlin.load.java.JvmAbi.getterName(p.name)) + "\$annotations"
internal fun annotationsDesc(p: PropertySymbol) = "(" + (p.receiver?.let { descOf(it) } ?: "") + ")V"
internal fun setterDesc(p: PropertySymbol): String = p.setter?.desc ?: ("(" + (p.receiver?.let { descOf(it) } ?: "") + descOf(p.type) + ")V")
internal fun fieldDesc(p: PropertySymbol): String = p.fieldDesc ?: descOf(p.type)

/** Splits a method descriptor into its parameter descriptors. */
internal fun paramDescs(desc: String): List<String> {
    val result = ArrayList<String>()
    var i = 1
    while (desc[i] != ')') {
        val start = i
        while (desc[i] == '[') i++
        i = if (desc[i] == 'L') desc.indexOf(';', i) + 1 else i + 1
        result.add(desc.substring(start, i))
    }
    return result
}

/** Superclasses by JVM name, for frames and for leaving out needless casts. */
internal class Hierarchy(private val module: Module) {
    private class Node(val superName: String?, val interfaces: List<String>, val isInterface: Boolean)
    private val own = HashMap<String, Node>()

    fun add(name: String, superName: String, interfaces: List<String>, isInterface: Boolean) { own[name] = Node(superName, interfaces, isInterface) }

    private fun node(name: String): Node? = own[name] ?: loaded(module.library, name)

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
        val known = ConcurrentHashMap<Library, ConcurrentHashMap<String, Any>>()
        fun loaded(library: Library, name: String): Node? = known.getOrPut(library) { ConcurrentHashMap() }.getOrPut(name) {
            library.path.read("$name.class")?.let { ClassFile(it) }?.let { Node(it.superName, it.interfaces, it.access and 0x200 != 0) } ?: Unit
        } as? Node
    }
}
