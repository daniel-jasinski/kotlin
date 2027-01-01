package org.jetbrains.kotlin.direct

import org.jetbrains.org.objectweb.asm.Opcodes

internal const val NOT_NULL = "Lorg/jetbrains/annotations/NotNull;"
internal const val NULLABLE = "Lorg/jetbrains/annotations/Nullable;"

/**
 * How a type argument shows the variance its class declares. Java has only
 * wildcards, so `(List<Animal>)` becomes `(List<? extends Animal>)`. A return
 * type has none, and neither has an argument that no subtype could fill.
 */
private class Mode(val skip: Boolean = false, val skipIfPossible: Boolean = false, argument: Mode? = null, contravariant: Mode? = argument, invariant: Mode? = argument) {
    private val argument = argument ?: this
    private val contravariant = contravariant ?: this
    private val invariant = invariant ?: this

    fun inside(v: Variance): Mode = when (v) {
        Variance.IN -> contravariant
        Variance.INV -> invariant
        else -> argument
    }

    /** The mode for a type with [notes], which can ask for wildcards or against them. */
    fun noted(notes: List<TypeAnnotation>): Mode {
        if (notes.isEmpty()) return this
        notes.firstNotNullOfOrNull { n -> n.note?.takeIf { it.id == SUPPRESS_WILDCARDS } }?.let { return if (suppresses(it)) SUPPRESSED else ARGUMENT }
        return if (notes.any { it.note?.id == JVM_WILDCARD }) Mode(argument = this) else this
    }

    companion object {
        val ARGUMENT = Mode()
        val SUPPRESSED = Mode(skip = true)
        val SUPERTYPE = Mode(skip = true, argument = ARGUMENT)
        val RETURN = Mode(skip = true, skipIfPossible = true, contravariant = Mode(skipIfPossible = true))
        val PARAMETER = Mode(skipIfPossible = true, invariant = RETURN)
    }
}

private fun effective(declared: Variance, used: Variance): Variance = when {
    declared == Variance.INV -> used
    used == Variance.INV || used == declared -> declared
    else -> Variance.OUT
}

private fun suppresses(n: Note): Boolean = n.args.isEmpty() || n.args[0].second == true

/** What the annotations of a declaration or the nearest one around it say about wildcards. */
internal fun suppresses(notes: List<Note>, owner: ClassSymbol?): Boolean? {
    notes.find { it.id == SUPPRESS_WILDCARDS }?.let { return suppresses(it) }
    return (owner as? SourceClass)?.let { suppresses(it.notes, it.outer) }
}

/** Writes the signatures of Java generics. Null means that the descriptor says it all. A declaration can suppress the wildcards of its types or ask for all of them. */
internal class SignatureWriter(private val suppress: Boolean? = null) {
    /** The mode for the type of a parameter or result. */
    private fun outer(t: Type, usual: Mode): Mode = (when (suppress) { null -> usual; true -> Mode.SUPPRESSED; false -> Mode.ARGUMENT }).noted(settled(t).notes)

    private val out = StringBuilder()
    private var generic = false

    /** The object around an inner class makes the signature of a constructor generic without being part of it. */
    fun around(outer: ClassSymbol) { generic = generic || outer.params.isNotEmpty() }

    private fun result(): String? = if (generic) out.toString() else null

    /** The bounds that are type parameters or interfaces come after the one that is a class. */
    private fun formal(params: List<TypeParam>) {
        if (params.isEmpty()) return
        generic = true
        out.append('<')
        for (p in params) {
            out.append(p.name).append(':')
            fun later(t: Type) = t is ParamType || t.symbol?.isInterface == true
            p.bounds.firstOrNull { !later(it) }?.let { type(it, Mode.ARGUMENT, boxed = true) }
            for (b in p.bounds) if (later(b)) { out.append(':'); type(b, Mode.ARGUMENT, boxed = true) }
        }
        out.append('>')
    }

    private fun type(type: Type, mode: Mode, boxed: Boolean = false) {
        when (val t = settled(type)) {
            is ParamType -> { generic = true; out.append('T').append(t.param.name).append(';') }
            is ClassType -> classType(t, mode, boxed)
            // A mutable collection keeps the wildcards that the declaration of a read-only one makes needless.
            is FlexType -> if (isRaw(t)) out.append(referenceDesc(t)) else type(if (t.lower is ClassType && t.lower.symbol !== t.upper.symbol) t.lower.with(t.upper.nullable) else t.upper, mode, boxed)
            is CapturedType -> type(if (t.nullable) t.upper.with(true) else t.upper, mode, boxed)
            else -> out.append(if (boxed) referenceDesc(t) else raw(descOf(t)))
        }
    }

    /** A value class shows the bound of a type parameter where it holds a value of that type or an array of them. */
    private fun bound(t: Type): Type = when {
        t is ParamType -> bound(t.param.bounds.let { b -> b.firstOrNull { it is ParamType || it.symbol?.isInterface == false } ?: b.firstOrNull() } ?: Builtins.anyOrNull)
        t is ClassType && t.symbol.id == "kotlin/Array" && t.args[0].type is ParamType -> ClassType(t.symbol, listOf(Arg(t.args[0].variance, bound(t.args[0].type))), t.nullable)
        else -> t
    }

    private fun classType(t: ClassType, mode: Mode, boxed: Boolean) {
        val c = t.symbol
        if (c is FunctionClass && (c.suspends || c.composable) && !c.reflective) return classType(c.plain(t), mode, boxed)
        if (c.value && !boxed && isMarked(descOf(t))) {
            val u = c.underlying!!
            val held = bound(u)
            type(if (held === u) substOf(t)(u) else held, if (t.args.isEmpty()) Mode.ARGUMENT else mode, held !== u && !isPrimitive(heldDesc(c)))
            return
        }
        if (c.id == "kotlin/Array") {
            val a = t.args[0]
            out.append('[')
            when (a.variance) {
                Variance.IN -> out.append(OBJECT)
                Variance.STAR -> type(Builtins.anyOrNull, mode.inside(Variance.OUT), boxed = true)
                else -> type(a.type, mode.inside(a.variance), boxed = true)
            }
            return
        }
        val raw = t.args.indices.any { i -> val a = t.args[i]; a.variance != Variance.STAR && settled(a.type).isNothing().let { it != null && (it || c.params[i].variance != Variance.IN) } }
        if (t.args.isEmpty() || raw) { out.append(if (boxed) referenceDesc(t) else raw(descOf(t))); return }
        val chain = ArrayList<Pair<ClassSymbol, List<Arg>>>()
        var k: ClassSymbol? = c
        var rest = t.args
        while (k != null) {
            val outer = if (k.inner) k.outer else null
            val own = if (outer == null) rest.size else rest.size - outer.params.size
            chain.add(0, k to rest.take(own))
            rest = rest.drop(own)
            k = outer
        }
        val first = chain.indexOfFirst { it.second.isNotEmpty() }
        if (first == chain.lastIndex && chain.size == 1) {
            out.append('L').append(c.jvmName)
            arguments(c, t.args, mode)
        } else {
            out.append('L').append(chain[first].first.jvmName)
            arguments(chain[first].first, chain[first].second, mode)
            for ((inner, args) in chain.drop(first + 1)) { out.append('.').append(inner.name); arguments(inner, args, mode) }
        }
        out.append(';')
    }

    private fun arguments(c: ClassSymbol, args: List<Arg>, mode: Mode) {
        if (args.isEmpty()) return
        generic = true
        out.append('<')
        // A type with a class for each arity has all arguments in its JVM form. The others keep the result.
        val from = if (c is FunctionClass && !c.jvmName.startsWith("kotlin/jvm/functions/Function") || args.size > 23) args.lastIndex else 0
        for (i in from until args.size) {
            val a = args[i]
            val declared = c.params[i].variance
            if (a.variance == Variance.STAR || declared == Variance.IN && settled(a.type).isNothing() == false) { out.append('*'); continue }
            val inner = mode.noted(settled(a.type).notes)
            when (wildcard(declared, a, inner)) { Variance.IN -> out.append('-'); Variance.OUT -> out.append('+'); else -> Unit }
            type(a.type, inner.inside(effective(declared, a.variance)), boxed = true)
        }
        out.append('>')
    }

    private fun wildcard(declared: Variance, a: Arg, mode: Mode): Variance {
        if (declared == Variance.INV) return a.variance
        if (mode.skip) return Variance.INV
        if (a.variance != Variance.INV && a.variance != declared) return Variance.OUT
        if (mode.skipIfPossible && (if (declared == Variance.OUT) mostPrecise(a.type) else isAny(a.type))) return Variance.INV
        return declared
    }

    private fun isAny(t: Type) = settled(t).classType?.symbol === Builtins.any.symbol

    /** Whether no other type is a subtype, but for null. */
    private fun mostPrecise(type: Type): Boolean {
        val t = settled(type).classType ?: return false
        if (t.symbol.modality != Modality.FINAL || t.symbol.kind == ClassKind.ENUM) return false
        for ((i, a) in t.args.withIndex()) {
            if (a.variance == Variance.STAR) return false
            when (effective(t.symbol.params[i].variance, a.variance)) {
                Variance.OUT -> if (!mostPrecise(a.type)) return false
                Variance.IN -> if (!isAny(a.type)) return false
                else -> Unit
            }
        }
        return true
    }

    /** Null for a type other than Nothing, else whether it admits null. */
    private fun Type.isNothing(): Boolean? = classType?.takeIf { it.symbol === Builtins.nothing.symbol }?.let { admitsNull(this) }

    fun classSignature(c: SourceClass, superclass: ClassType?, interfaces: List<ClassType>, markers: List<String>): String? {
        formal(c.declaredParams)
        type(superclass ?: Builtins.any, Mode.SUPERTYPE, boxed = true)
        for (t in interfaces) type(t, Mode.SUPERTYPE, boxed = true)
        for (m in markers) out.append('L').append(m).append(';')
        return result()
    }

    /** The signature of a class for a lambda or a reference of the type [t]. */
    fun functionClass(parent: String, t: ClassType): String {
        val c = t.symbol as FunctionClass
        out.append('L').append(parent).append(';')
        type(c.simple(t), Mode.SUPERTYPE, boxed = true)
        if (c.suspends && parent != "kotlin/coroutines/jvm/internal/SuspendLambda" && parent != "kotlin/coroutines/jvm/internal/RestrictedSuspendLambda") out.append('L').append(SUSPEND_FUNCTION).append(';')
        return out.toString()
    }

    fun argument(t: Type): String {
        type(t, Mode.ARGUMENT, boxed = true)
        return out.toString()
    }

    fun method(typeParams: List<TypeParam>, params: List<Type>, back: Type?, boxed: Boolean = false, wildcards: Boolean = false, hidden: Boolean = false): String? {
        formal(typeParams)
        out.append('(')
        for (p in params) type(p, outer(p, if (wildcards && p.classType?.args?.isNotEmpty() == true) Mode.ARGUMENT else Mode.PARAMETER))
        out.append(')')
        if (back == null) out.append(NONE) else type(back, outer(back, Mode.RETURN), boxed)
        if (hidden) generic = true
        return result()
    }

    fun field(t: Type, isVar: Boolean): String? {
        type(t, outer(t, if (isVar) Mode.PARAMETER else Mode.RETURN))
        return result()
    }
}

/** The annotation that tells Java whether a value can be null. Null where Kotlin itself cannot tell. */
internal fun nullability(type: Type): String? {
    val t = settled(type)
    return when {
        t is ParamType -> if (t.nullable) NULLABLE else if (admitsNull(t)) null else NOT_NULL
        t is FlexType -> if (t.lower is ParamType) nullability(t.lower).takeIf { it == NULLABLE || !admitsNull(t.upper) } else if (admitsNull(t.lower)) NULLABLE else if (admitsNull(t.upper)) null else NOT_NULL
        else -> if (admitsNull(t)) NULLABLE else NOT_NULL
    }
}

/**
 * Some members of Kotlin collections take `Object` in Java. A signature with
 * the Kotlin type would not override the Java method for a Java compiler.
 */
internal fun collectionSignature(f: FunctionSymbol, name: String, desc: String, signature: String?): String? {
    if (signature == null || !f.isOverride) return signature
    fun over(id: String) = f.owner!!.ancestry.keys.any { it.id == "kotlin/collections/$id" }
    val erased = desc.startsWith("($OBJECT)")
    return when (name) {
        "contains" -> if (erased && desc.endsWith(")Z") && over("Collection")) null else signature
        "containsAll" -> if (desc == "(Ljava/util/Collection;)Z" && over("Collection")) "(Ljava/util/Collection<*>;)Z" else signature
        "removeAll", "retainAll" -> if (desc == "(Ljava/util/Collection;)Z" && over("MutableCollection")) "(Ljava/util/Collection<*>;)Z" else signature
        "containsKey", "containsValue" -> if (erased && desc.endsWith(")Z") && over("Map")) null else signature
        "indexOf", "lastIndexOf" -> if (erased && desc.endsWith(")I") && over("List")) null else signature
        "get" -> if (erased && over("Map")) "($OBJECT" + afterFirst(signature) else signature
        "getOrDefault" -> if (desc.startsWith("($OBJECT") && f.params.size == 2 && over("Map")) "($OBJECT" + afterFirst(signature) else signature
        "remove" -> when {
            erased && desc.endsWith(")Z") && over("MutableCollection") -> null
            erased && over("MutableMap") -> "($OBJECT" + afterFirst(signature)
            desc == "($OBJECT$OBJECT)Z" && over("MutableMap") -> null
            else -> signature
        }
        else -> signature
    }
}

/** What follows the first parameter of a generic signature. */
private fun afterFirst(signature: String): String {
    var at = signature.indexOf('(') + 1
    while (signature[at] == '[') at++
    if (signature[at] != 'L' && signature[at] != 'T') return signature.substring(at + 1)
    var depth = 0
    while (signature[at] != ';' || depth > 0) { if (signature[at] == '<') depth++ else if (signature[at] == '>') depth--; at++ }
    return signature.substring(at + 1)
}

/** Whether the annotations hide a member from all but compiled code. */
internal fun hides(notes: List<Note>): Boolean = notes.any { n -> n.id == "kotlin/Deprecated" && n.args.any { (it.second as? EntryValue)?.name == "HIDDEN" } }

/** What a method tells other code beside its descriptor. */
internal class Header(
    val signature: String?, val result: String?, val params: List<String?>, val notes: List<Note> = emptyList(), deprecated: Boolean = false, val hidden: Boolean = false,
    /** The annotations of each parameter, or nothing if there are none. */
    val paramNotes: List<List<Note>> = emptyList(), private val default: Any? = null, val traits: Traits? = null,
    throws: List<String> = traits?.throws.orEmpty(),
) {
    val throws: Array<String>? = throws.takeIf { it.isNotEmpty() }?.toTypedArray()
    val access = (if (traits?.synchronized == true) Opcodes.ACC_SYNCHRONIZED else 0) or (if (deprecated || notes.any { it.id == "kotlin/Deprecated" }) Opcodes.ACC_DEPRECATED else 0) or if (hidden || hides(notes)) Opcodes.ACC_SYNTHETIC else 0

    fun write(mv: org.jetbrains.org.objectweb.asm.MethodVisitor) {
        for (n in packed(notes)) write(n) { desc, visible -> mv.visitAnnotation(desc, visible) }
        result?.let { mv.visitAnnotation(it, false).visitEnd() }
        default?.let { v -> mv.visitAnnotationDefault().let { value(it, null, v); it.visitEnd() } }
        if (params.any { it != null } || paramNotes.any { it.isNotEmpty() }) {
            mv.visitAnnotableParameterCount(params.size, false)
            if (paramNotes.any { it.isNotEmpty() }) mv.visitAnnotableParameterCount(params.size, true)
            paramNotes.forEachIndexed { i, list -> for (n in packed(list)) write(n) { desc, visible -> mv.visitParameterAnnotation(i, desc, visible) } }
            params.forEachIndexed { i, a -> a?.let { mv.visitParameterAnnotation(i, it, false).visitEnd() } }
        }
    }
}

internal inline fun write(n: Note, visit: (String, Boolean) -> org.jetbrains.org.objectweb.asm.AnnotationVisitor?) {
    if (n.absent) return
    val out = visit(descOf(n), n.visible) ?: return
    fill(out, n)
}

internal fun descOf(n: Note) = "L" + (n.symbol?.jvmName ?: n.id.replace('.', '$')) + ";"

private fun value(to: org.jetbrains.org.objectweb.asm.AnnotationVisitor, name: String?, v: Any) {
    when (v) {
        is Note -> fill(to.visitAnnotation(name, descOf(v)), v)
        is List<*> -> to.visitArray(name).let { list -> for (e in v) value(list, null, e!!); list.visitEnd() }
        is EntryValue -> to.visitEnum(name, "L${v.enum.jvmName};", v.name)
        is ClassName -> to.visit(name, org.jetbrains.org.objectweb.asm.Type.getObjectType(v.name))
        is ClassValue -> to.visit(name, org.jetbrains.org.objectweb.asm.Type.getType(if (v.type.symbol.value) "L${v.type.symbol.jvmName};" else raw(descOf(v.type))))
        is UnsignedValue -> to.visit(name, v.number)
        else -> to.visit(name, v)
    }
}

internal fun fill(out: org.jetbrains.org.objectweb.asm.AnnotationVisitor, n: Note) {
    // Class files have the arguments in the order of the parameters, the metadata has them as written.
    val order = if (n.args.size < 2) null else n.symbol?.constructors?.singleOrNull()?.params?.map { it.name }
    for ((name, v) in if (order == null) n.args else n.args.sortedBy { (name) -> order.indexOf(name) }) value(out, n.symbol?.let { memberOf(it, name) } ?: name, v)
    out.visitEnd()
}
