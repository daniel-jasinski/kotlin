package org.jetbrains.kotlin.direct

import org.jetbrains.org.objectweb.asm.Opcodes

private const val RUNTIME = "androidx/compose/runtime/"
internal const val COMPOSABLE = RUNTIME + "Composable"
internal const val COMPOSER_CLASS = RUNTIME + "Composer"

/** Stands on the type of a parameter whose lambda must not compose anything. */
internal const val SILENT = RUNTIME + "DisallowComposableCalls"
private const val STABILITY = RUNTIME + "internal/StabilityInferred"
private const val STABLE_MARKER = RUNTIME + "StableMarker"
private const val IMMUTABLE = "com/google/errorprone/annotations/Immutable"

/** The field that tells the Compose runtime whether the instances of a class are stable. */
internal const val STABLE_FIELD = "\$stable"

/** The bits of a value that is not stable. No bits mean that it is. */
internal const val UNSTABLE = 8

/** The first version of the Compose runtime that the plugin works with. */
private const val OLDEST_RUNTIME = 3300

/** Classes that are stable for the plugin though nothing in them says so, with a bit for each type argument that has to be stable too. */
private val stableClasses: Map<String, Int> = HashMap<String, Int>().apply {
    for (name in listOf("java/util/Comparator", "kotlin/Result", "kotlin/ranges/ClosedRange", "kotlin/ranges/ClosedFloatingPointRange", "dagger/Lazy")) put(name, 1)
    for (name in listOf("List", "EnumSet", "Set")) put("com/google/common/collect/Immutable$name", 1)
    for (name in listOf("Collection", "List", "Set")) for (kind in listOf("Immutable", "Persistent")) put("kotlinx/collections/immutable/$kind$name", 1)
    for (name in listOf("kotlin/Pair", "com/google/common/collect/ImmutableEnumMap", "com/google/common/collect/ImmutableMap", "kotlinx/collections/immutable/ImmutableMap", "kotlinx/collections/immutable/PersistentMap")) put(name, 3)
    put("kotlin/Triple", 7)
    for (name in listOf("kotlin/coroutines/EmptyCoroutineContext", "java/math/BigInteger", "java/math/BigDecimal", "java/util/Locale")) put(name, 0)
}

/** What decides whether a value is stable. */
internal sealed class Stability {
    class Known(val stable: Boolean) : Stability()

    /** The mark of the class says it when the program runs. */
    class Marked(val of: ClassSymbol) : Stability()

    /** A subclass can be anything. */
    object Open : Stability()
    class Argument(val of: TypeParam) : Stability()
    class All(val parts: List<Stability>) : Stability()

    operator fun plus(other: Stability): Stability = when {
        other is Known -> if (other.stable) this else other
        this is Known -> if (stable) other else this
        else -> All(listOf(this, other))
    }

    val isStable: Boolean get() = this is Known && stable || this is All && parts.all { it.isStable }
    val isUnstable: Boolean get() = this is Known && !stable || this is All && parts.any { it.isUnstable }

    /** One list of what matters. This is where several open classes are less of a doubt than one. */
    fun flat(): Stability {
        if (this !is All) return this
        val params = HashSet<TypeParam>()
        val result = ArrayList<Stability>()
        val stack = arrayListOf<Stability>(this)
        while (stack.isNotEmpty()) when (val s = stack.removeLast()) {
            is All -> stack.addAll(s.parts)
            is Known -> if (!s.stable) return s
            is Argument -> if (params.add(s.of)) result.add(s)
            is Marked -> result.add(s)
            Open -> Unit
        }
        return All(result)
    }

    companion object {
        val STABLE = Known(true)
        val UNSTABLE = Known(false)
    }
}

/**
 * The mark of a class: that it is [unstable], or the classes whose marks it has
 * [from] the running program. An annotation has the [mask] of the type
 * parameters that count, unless one in the source says it all.
 */
internal class StableMark(val unstable: Boolean, val from: List<String>, mask: Int?) {
    val note: Note? = mask?.let { Note(STABILITY, false, listOf("parameters" to it)) }

    /** Whether the field needs code to get its value. */
    val isWritten: Boolean get() = unstable || from.isNotEmpty()

    /** Gives the field of the class [owner] its value, which comes last. */
    fun write(owner: String, g: MethodGen) {
        if (unstable) g.int(UNSTABLE)
        else for ((i, name) in from.withIndex()) {
            g.mv.visitFieldInsn(Opcodes.GETSTATIC, name, STABLE_FIELD, "I")
            if (i > 0) g.op(Opcodes.IOR)
        }
        g.mv.visitFieldInsn(Opcodes.PUTSTATIC, owner, STABLE_FIELD, "I")
    }

    companion object {
        /** The mark of a class that the serialization plugin makes, with a field for each of the [params] that the Compose plugin can come too early to see. */
        fun ofSerializer(params: Int, early: Boolean): StableMark = if (params == 0 || early) StableMark(false, emptyList(), stable(params)) else StableMark(true, emptyList(), 0)

        /** The bit after those for the [params]. */
        fun stable(params: Int): Int = if (params < Int.SIZE_BITS) 1 shl params else 0
    }
}

/**
 * Gives the classes of one file the marks that the Compose plugin of K2 gives
 * them. Like the plugin it remembers what it found out about a class, which
 * here and there decides what it finds out about the next. So the classes come
 * in the same order.
 */
internal class StabilityMarks(private val file: SourceFile) {
    private val library = file.module.library
    private val marks = HashMap<SourceClass, StableMark>()

    /** What a question is about: a class with its type arguments, or a type parameter. */
    private data class Key(val of: Any, val args: List<Arg?>)

    private val known = HashMap<Key, Stability>()

    fun find(): Map<SourceClass, StableMark> {
        file.classes.forEach(::visit)
        return marks
    }

    private fun visit(c: SourceClass) {
        c.nestedList.forEach(::visit)
        if (!hasMark(c)) return
        if (c.notes.any { it.id == STABILITY } || c.allDeclaredProperties.any { it.name == STABLE_FIELD }) decline("declaration that the compiler adds")
        if (isMarked(c)) { marks[c] = StableMark(false, emptyList(), null); return }
        val stability = of(c.self, emptyMap(), emptySet()).flat()
        val parts = if (stability is Stability.All) stability.parts else listOf(stability)
        var mask = 0
        var foreign = false
        for (p in parts) if (p is Stability.Argument) c.declaredParams.indexOf(p.of).let { if (it < 0) foreign = true else mask = mask or (1 shl it) }
        if (stability.isStable) mask = mask or StableMark.stable(c.declaredParams.size)
        val unstable = foreign || parts.any { it === Stability.Open || it is Stability.Known && !it.stable }
        marks[c] = StableMark(unstable, if (unstable) emptyList() else parts.filterIsInstance<Stability.Marked>().map { it.of.jvmName }, mask)
    }

    /** Whether the plugin marks the class, if it comes from a source. */
    private fun hasMark(c: ClassSymbol): Boolean =
        (c.visibility == Visibility.PUBLIC || c.visibility == Visibility.INTERNAL) && c.kind in kinds && !c.inner && !c.companionObject && !c.value && (c as? SourceClass)?.isExpect != true

    /** Whether the annotations of the class itself promise that it is stable. */
    private fun isMarked(c: ClassSymbol): Boolean =
        if (c is SourceClass) c.notes.any { n -> n.id == IMMUTABLE || n.symbol.let { it is SourceClass && it.notes.any { m -> m.id == STABLE_MARKER } } || isMarker(n.id.replace('.', '$')) }
        else annotations(c).any { isMarker(it.name) }

    private fun isMarker(annotation: String): Boolean {
        val marks = annotation == IMMUTABLE || library.classFile(annotation)?.annotations?.any { it.name == STABLE_MARKER } == true
        // K2 leaves out an annotation without its class.
        if (marks && !library.hasClass(annotation)) decline("missing class $annotation")
        return marks
    }

    private fun annotations(c: ClassSymbol): List<AnnotationData> = if (c.origin == Origin.BUILTIN) emptyList() else library.classFile(c.jvmName)?.annotations.orEmpty()

    /** What decides whether the values of a type are stable, which no class has as its mark. */
    fun of(type: Type): Stability = of(type, emptyMap(), emptySet())

    private fun own(c: ClassSymbol): List<TypeParam> = if (c.inner) c.params.dropLast(c.outer!!.params.size) else c.params

    private fun of(type: Type, arguments: Map<TypeParam, Arg>, open: Set<Key>): Stability = when (type) {
        is FlexType -> of(type.lower, arguments, open)
        is ParamType -> {
            val arg = arguments[type.param]
            val key = Key(type.param, emptyList())
            if (arg != null && key !in open) of(arg, arguments, open + key) else Stability.Argument(type.param)
        }
        is ClassType -> {
            val c = type.symbol
            val inside by lazy(LazyThreadSafetyMode.NONE) { arguments + own(c).zip(type.args).filter { (p, a) -> a.variance != Variance.INV || (a.type as? ParamType)?.param !== p } }
            when {
                c.id == "kotlin/Unit" || c.id == "kotlin/String" || c.id in primitives || c.id == "kotlin/Function" || c is FunctionClass && !c.suspends -> Stability.STABLE
                c.value -> if (descendsMarked(c)) Stability.STABLE else of(c.underlying!!, inside, open)
                else -> of(c, inside, open)
            }
        }
        else -> decline("type of a field of a class with a mark")
    }

    private fun of(arg: Arg, arguments: Map<TypeParam, Arg>, open: Set<Key>): Stability = if (arg.variance == Variance.STAR) Stability.UNSTABLE else of(arg.type, arguments, open)

    private fun of(c: ClassSymbol, arguments: Map<TypeParam, Arg>, open: Set<Key>): Stability {
        val key = Key(c, own(c).map { arguments[it] })
        return known[key] ?: of(c, key, arguments, open).also { if ((c as? SourceClass)?.file === file) known[key] = it }
    }

    private fun of(c: ClassSymbol, key: Key, arguments: Map<TypeParam, Arg>, open: Set<Key>): Stability {
        if (key in open) return Stability.UNSTABLE
        if (descendsMarked(c) || c.kind == ClassKind.ENUM || c.kind == ClassKind.ENUM_ENTRY || c.isObject || isMessage(c)) return Stability.STABLE
        val around = open + key
        fun Stability.with(mask: Int): Stability {
            val params = own(c)
            if (mask == 0 || params.isEmpty()) return this
            return this + Stability.All(params.withIndex().filter { (i, _) -> i < Int.SIZE_BITS && mask and (1 shl i) != 0 }.map { (_, p) -> arguments[p]?.let { of(it, arguments, around) } ?: Stability.Argument(p) })
        }
        stableClasses[c.id]?.let { return Stability.STABLE.with(it) }
        if (c.origin == Origin.JAVA) return Stability.UNSTABLE
        if (c.isInterface) return Stability.Open
        if (c !is SourceClass) {
            if (annotations(c).none { it.name == STABILITY }) return Stability.UNSTABLE
            if (library.classFile(c.jvmName)!!.fields.none { it.name == STABLE_FIELD }) decline("class without the mark it needs")
            return Stability.Marked(c).with(-1)
        }
        if (c.isExpect) decline("expect class as the type of a field")
        if (c.file !== file && (c.visibility == Visibility.PUBLIC || c.visibility == Visibility.INTERNAL || c.visibility == Visibility.PROTECTED)) {
            // K2 would read a field that is not there.
            if (!hasMark(c)) decline("class without the mark it needs")
            return Stability.Marked(c).with(-1)
        }
        var result: Stability = if (c.modality == Modality.FINAL) Stability.STABLE else Stability.Open
        for (p in c.allDeclaredProperties) {
            val field = p.delegateField
            if (field == null && !p.hasField) continue
            if (p.isVar && !p.delegated) return Stability.UNSTABLE
            result += of(field?.type ?: p.type, arguments, around)
        }
        for ((_, field) in c.delegates) if (field.param == null) result += of(field.type, arguments, around)
        c.superclass?.takeIf { it.id != "kotlin/Any" }?.let { above -> of(above, arguments, around).let { if (it !== Stability.Open) result += it } }
        return result
    }

    /** Whether the class or anything above it has an annotation that promises stability. */
    private fun descendsMarked(c: ClassSymbol): Boolean = c.ancestry.keys.any { it.id != "kotlin/Any" && isMarked(it) }

    /** Whether the compiler for protocol buffers made the class. */
    private fun isMessage(c: ClassSymbol): Boolean =
        c.modality == Modality.FINAL && c.supertypes.lastOrNull { !it.symbol.isInterface }?.symbol?.id.let { it == "com/google/protobuf/GeneratedMessageLite" || it == "com/google/protobuf/GeneratedMessage" }

    companion object {
        private val kinds = setOf(ClassKind.CLASS, ClassKind.OBJECT)

        /** Refuses a class path that does not have what the plugin needs. */
        fun check(library: Library) {
            val version = library.classFile(RUNTIME + "ComposeVersion")?.fields?.find { it.name == "version" }?.value as? Int
            if (version == null || version < OLDEST_RUNTIME) decline("version of the Compose runtime")
            for (name in listOf(COMPOSABLE, COMPOSER_CLASS, STABILITY)) if (!library.hasClass(name)) decline("missing class $name")
        }
    }
}
