package org.jetbrains.kotlin.direct

import org.jetbrains.kotlin.load.java.FORCE_FLEXIBILITY_ANNOTATIONS
import org.jetbrains.kotlin.load.java.JAVAX_NONNULL_ANNOTATION_FQ_NAME
import org.jetbrains.kotlin.load.java.MUTABLE_ANNOTATIONS
import org.jetbrains.kotlin.load.java.NOT_NULL_ANNOTATIONS
import org.jetbrains.kotlin.load.java.NULLABLE_ANNOTATIONS
import org.jetbrains.kotlin.load.java.NullabilityAnnotationStates
import org.jetbrains.kotlin.load.java.READ_ONLY_ANNOTATIONS
import org.jetbrains.kotlin.load.java.ReportLevel
import org.jetbrains.kotlin.load.java.getPropertyNamesCandidatesByAccessorName
import org.jetbrains.kotlin.load.java.getReportLevelForAnnotation
import org.jetbrains.kotlin.load.java.typeEnhancement.JavaTypeQualifiers
import org.jetbrains.kotlin.load.java.typeEnhancement.MutabilityQualifier
import org.jetbrains.kotlin.load.java.typeEnhancement.NullabilityQualifier
import org.jetbrains.kotlin.load.java.typeEnhancement.PREDEFINED_FUNCTION_ENHANCEMENT_INFO_BY_SIGNATURE
import org.jetbrains.kotlin.builtins.jvm.JvmBuiltInsSignatures
import org.jetbrains.kotlin.load.java.SpecialGenericSignatures
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.Name
import org.jetbrains.org.objectweb.asm.Opcodes

private val javaPrimitives = mapOf(
    'I' to "kotlin/Int", 'J' to "kotlin/Long", 'S' to "kotlin/Short", 'B' to "kotlin/Byte", 'C' to "kotlin/Char",
    'Z' to "kotlin/Boolean", 'F' to "kotlin/Float", 'D' to "kotlin/Double", 'V' to "kotlin/Unit",
)
private val readOnly = listOf("Iterable", "Collection", "List", "Set", "Map", "Iterator", "ListIterator", "Map.Entry")
    .associate { "kotlin/collections/$it" to if (it == "Map.Entry") "kotlin/collections/MutableMap.MutableEntry" else "kotlin/collections/Mutable$it" }
private val builtinOwners = setOf("kotlin/CharSequence", "kotlin/collections/Collection", "kotlin/collections/Map", "kotlin/collections/MutableList")
private val erasedNames = SpecialGenericSignatures.ERASED_VALUE_PARAMETERS_SHORT_NAMES.mapTo(HashSet()) { it.asString() }

/** Accessors Kotlin exposes as properties, or under another name, on the builtin a Java class implements. */
private val renamed = mapOf(
    "size()I" to "kotlin/collections/Collection", "length()I" to "kotlin/CharSequence", "charAt(I)C" to "kotlin/CharSequence",
    "keySet()Ljava/util/Set;" to "kotlin/collections/Map", "values()Ljava/util/Collection;" to "kotlin/collections/Map",
    "entrySet()Ljava/util/Set;" to "kotlin/collections/Map", "getKey()Ljava/lang/Object;" to "kotlin/collections/Map.Entry",
    "getValue()Ljava/lang/Object;" to "kotlin/collections/Map.Entry", "remove(I)Ljava/lang/Object;" to "kotlin/collections/MutableList",
    "intValue()I" to "kotlin/Number", "longValue()J" to "kotlin/Number", "shortValue()S" to "kotlin/Number", "byteValue()B" to "kotlin/Number",
    "floatValue()F" to "kotlin/Number", "doubleValue()D" to "kotlin/Number", "getMessage()Ljava/lang/String;" to "kotlin/Throwable",
    "getCause()Ljava/lang/Throwable;" to "kotlin/Throwable", "name()Ljava/lang/String;" to "kotlin/Enum", "ordinal()I" to "kotlin/Enum",
)

/** Whether a class has the body for a member of a Kotlin collection from a Java class above it. */
internal fun hasJavaBody(c: ClassSymbol?, s: CallableSymbol): Boolean = javaMethod(c, s).let { it != null && it and Opcodes.ACC_ABSTRACT == 0 }

/** The access flags of the Java method that stands for a member of a builtin class in [c] or above it. */
internal fun javaMethod(c: ClassSymbol?, s: CallableSymbol): Int? = javaMethodFor(c, s)?.access

internal fun javaMethodFor(c: ClassSymbol?, s: CallableSymbol): ClassFileMethod? =
    if (s.origin != Origin.BUILTIN) null else generateSequence(c) { it.superclass }.firstNotNullOfOrNull { (it as? JavaClass)?.stands(s) }

/** Whether a Java method has the name that Kotlin gives to a member of the builtin class [owner]. */
private fun renames(m: ClassFileMethod, owner: String): Boolean = when (owner) {
    "kotlin/CharSequence" -> m.name == "get" && m.desc.startsWith("(I)")
    "kotlin/collections/MutableList" -> m.name == "removeAt" && m.desc.startsWith("(I)")
    "kotlin/Number" -> m.desc.startsWith("()") && m.name in numbers
    "kotlin/collections/Collection", "kotlin/collections/Map" -> m.name in erasedNames && m.desc.substringBefore(')').let { d -> d.startsWith("(L") && d.indexOf(';') == d.length - 1 && d != "(Ljava/lang/Object;" && d != "(Ljava/util/Collection;" }
    else -> false
}
private val numbers = setOf("toByte", "toShort", "toInt", "toLong", "toFloat", "toDouble")
private val renamers = listOf("kotlin/CharSequence", "kotlin/collections/MutableList", "kotlin/Number", "kotlin/collections/Collection", "kotlin/collections/Map")

class JavaClass(id: String, private val file: ClassInfo, private val library: Library) : ClassSymbol(id, Origin.JAVA) {
    override val jvmName: String = file.name
    override val outer: ClassSymbol? by lazy(LazyThreadSafetyMode.PUBLICATION) { file.outerName?.let { library.classByJavaName(it) } }
    override val kind: ClassKind = when {
        file.access and Opcodes.ACC_ANNOTATION != 0 -> ClassKind.ANNOTATION
        file.access and Opcodes.ACC_INTERFACE != 0 -> ClassKind.INTERFACE
        file.access and Opcodes.ACC_ENUM != 0 -> ClassKind.ENUM
        else -> ClassKind.CLASS
    }
    override val modality: Modality = when {
        file.permitted != null -> Modality.SEALED
        file.access and Opcodes.ACC_ABSTRACT != 0 -> Modality.ABSTRACT
        file.access and Opcodes.ACC_FINAL != 0 -> Modality.FINAL
        else -> Modality.OPEN
    }
    override val visibility: Visibility = visibility(file.access)
    override val ownScopeMarkers: List<String> by lazy(LazyThreadSafetyMode.PUBLICATION) { file.annotations.filter { library.isScopeMarker(it.desc) }.map { it.name } }
    override val inner: Boolean = file.outerName != null && file.access and Opcodes.ACC_STATIC == 0 && !isInterface && kind != ClassKind.ENUM

    override val sealedInheritors: List<ClassSymbol>? by lazy(LazyThreadSafetyMode.PUBLICATION) {
        file.permitted?.map { library.classByJavaName(it) ?: decline("missing class $it") }
    }

    /** The components of a record, which Kotlin reads as properties. */
    val components: List<String> get() = file.components.orEmpty()

    private val own: List<TypeParam> by lazy(LazyThreadSafetyMode.PUBLICATION) { check(file.typeNotes); file.signature?.let { Reader(it, enclosing).params(file.typeNotes) }.orEmpty() }
    private val enclosing: List<TypeParam> get() = if (inner) outer!!.params else emptyList()
    override val params: List<TypeParam> by lazy(LazyThreadSafetyMode.PUBLICATION) { own + enclosing }
    private val rawParents: MutableSet<ClassSymbol> = java.util.concurrent.ConcurrentHashMap.newKeySet()

    /** Whether the class has the members of [c] as a raw type has them, because it extends one. */
    fun hasRaw(c: ClassSymbol): Boolean = supertypes.isNotEmpty() && rawParents.any { c in it.ancestry }

    override val supertypes: List<ClassType> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val signature = file.signature
        val parents = if (signature == null) (listOfNotNull(file.superName) + file.interfaces).map { Reader("L$it;", emptyList()).supertype(0) } else {
            val reader = Reader(signature, params)
            reader.skipParams()
            ArrayList<ClassType>().also { while (!reader.done) it.add(reader.supertype(it.size)) }
        }
        // K2 refuses some uses of a class that inherits from a private one of Kotlin.
        if (parents.any { it.symbol is SourceClass && it.symbol.visibility == Visibility.PRIVATE }) decline("Java class with a private Kotlin supertype")
        val marked = file.annotations.find { it.name == "kotlin/jvm/PurelyImplements" }
        if (marked != null && id !in pure) {
            val collection = library.classOrNull((marked.values["value"] as String).replace('.', '/'))
            if (collection == null || collection.params.size != params.size) decline("purely implemented collection")
            listOf(ClassTypeOf(collection, params.map { Arg(Variance.INV, it.type) })) + parents.filter { it.symbol !== collection }
        } else if (signature == null || id !in pure) parents else {
            fun plain(p: ClassType) = ClassTypeOf(p.symbol, p.args.map { Arg(it.variance, if (it.type is FlexType) it.type.lower else it.type) })
            // The language sees these as direct implementations of a Kotlin collection or function, with the arguments of the class as they are.
            val direct = parents.firstNotNullOfOrNull { p -> p.symbol.ancestry.entries.firstOrNull { it.key.id in purely }?.let { substOf(p)(it.value) as ClassType } } ?: decline("purely implemented collection")
            val concurrent = if (library.progressive) parents.filter { it.symbol.id == "java/util/concurrent/ConcurrentMap" }.map(::plain) else emptyList()
            (listOf(plain(direct)) + concurrent + parents.map { if (it.symbol.id in pure) plain(it) else it }).distinctBy { it.symbol }
        }
    }

    private fun visibility(access: Int): Visibility = when {
        access and Opcodes.ACC_PUBLIC != 0 -> Visibility.PUBLIC
        access and Opcodes.ACC_PROTECTED != 0 -> Visibility.PROTECTED
        access and Opcodes.ACC_PRIVATE != 0 -> Visibility.PRIVATE
        else -> Visibility.PACKAGE
    }

    /** Reads one generic signature or descriptor. Every type in it is flexible, except in [supertype]. */
    private inner class Reader(private val text: String, private val scope: List<TypeParam>, private var at: Int = 0, private val marking: Marking = marking()) {
        private val strict get() = marking == Marking.STRICT

        /** Annotations inside the type that is read next, and the way from it to the current place. */
        private var notes: List<TypeNote> = emptyList()
        private var path = ""
        private var local: List<TypeParam> = emptyList()

        /** Whether the text is a bound, which cannot ask for the bounds of others, and whether it is read for the use in others. */
        private var inBound = false
        private var isRough = false
        val done: Boolean get() = at >= text.length

        /** Reads the declared type parameters. Their bounds can mention any of them, and the class itself. */
        fun params(all: List<TypeNote> = emptyList()): List<TypeParam> {
            // What stands on a type parameter is about each of its bounds.
            val notes = if (all.none { it.index < 0 && it.index - Int.MIN_VALUE < 256 }) all else all.flatMap { n -> (n.index - Int.MIN_VALUE).let { i -> if (n.index < 0 && i < 256) listOf(0, 1).map { TypeNote(boundIndex(i, it), "", n.note) } else listOf(n) } }
            if (text[at] != '<') return emptyList()
            at++
            val result = ArrayList<TypeParam>()
            local = result
            while (text[at] != '>') {
                val colon = text.indexOf(':', at)
                val p = TypeParam(text.substring(at, colon), Variance.INV)
                val index = result.size
                result.add(p)
                // What an annotation of the method alone says leaves the bounds out.
                p.boundsBy { Reader(text, scope, colon).also { it.local = result; it.inBound = true }.bounds(notes, index) }
                p.rough = { Reader(text, scope, colon).also { it.local = result; it.inBound = true; it.isRough = true }.bounds(notes, index) }
                p.nullnessBy { Reader(text, scope, colon).also { it.local = result }.nullness(notes, index) }
                at = colon
                while (text[at] == ':') {
                    at++
                    if (text[at] != ':') skip()
                }
            }
            at++
            return result
        }

        private fun bounds(notes: List<TypeNote>, param: Int): List<Type> {
            val result = ArrayList<Type>()
            var number = 0
            while (text[at] == ':') {
                at++
                if (text[at] != ':') result.add(boundIndex(param, number).let { i -> declared(type(notes, i), null, notes, i, strict) })
                number++
            }
            return result.ifEmpty { listOf(flexible(Builtins.any, Builtins.anyOrNull)) }
        }

        /** What the bounds of a type parameter say about null in the types that stand for it. */
        private fun nullness(notes: List<TypeNote>, param: Int): BoundNullness? {
            val known = ArrayList<Pair<NullabilityQualifier?, Boolean>>()
            var proper = false
            var number = 0
            while (text[at] == ':') {
                at++
                if (text[at] != ':') {
                    val own = boundIndex(param, number).let { i -> notes.filter { it.index == i && it.path.isEmpty() }.map { it.note } }
                    val name = if (text[at] == 'T') text.substring(at + 1, text.indexOf(';', at)) else null
                    val says = nullnessOf(own) ?: NullabilityQualifier.NOT_NULL.takeIf { strict || name != null && variable(name).nullness == it }
                    if (says == NullabilityQualifier.NOT_NULL && (name == null || variable(name).nullness == says)) proper = true
                    known.add(says.takeIf { it != NullabilityQualifier.FORCE_FLEXIBILITY } to own.none { it.name in placed })
                    skip()
                }
                number++
            }
            val said = known.filter { it.first != null }
            return when {
                said.isEmpty() -> null
                said.none { it.second } -> BoundNullness(NullabilityQualifier.FORCE_FLEXIBILITY, false)
                said.any { it.first == NullabilityQualifier.NOT_NULL } -> BoundNullness(NullabilityQualifier.NOT_NULL, proper)
                said.size < known.size -> decline("bounds that differ in what they say about null")
                else -> BoundNullness(NullabilityQualifier.NULLABLE, false)
            }
        }

        fun skipParams() {
            if (text[at] != '<') return
            at++
            while (text[at] != '>') {
                at = text.indexOf(':', at)
                while (text[at] == ':') {
                    at++
                    if (text[at] != ':') skip()
                }
            }
            at++
        }

        private fun skip() {
            while (text[at] == '[') at++
            when (text[at]) {
                'L' -> {
                    var depth = 0
                    while (true) {
                        when (text[at++]) {
                            '<' -> depth++
                            '>' -> depth--
                            ';' -> if (depth == 0) return
                        }
                    }
                }
                'T' -> at = text.indexOf(';', at) + 1
                else -> at++
            }
        }

        fun methodParams(all: List<TypeNote> = emptyList()): List<Type> {
            check(text[at++] == '(')
            val result = ArrayList<Type>()
            while (text[at] != ')') result.add(type(all, result.size))
            at++
            return result
        }

        private fun variable(name: String): TypeParam =
            local.find { it.name == name } ?: scope.find { it.name == name } ?: decline("unknown Java type variable")

        /** Reads a type with those of the annotations [all] that are inside of it. */
        fun type(all: List<TypeNote>, index: Int): Type {
            notes = if (all.isEmpty()) all else all.filter { it.index == index && it.path.isNotEmpty() }
            return plain().also { notes = emptyList() }
        }

        private inline fun <T> step(name: String, read: () -> T): T {
            if (notes.isEmpty()) return read()
            val before = path
            path += name
            return read().also { path = before }
        }

        /** Reads a type inside another one, where it stands for the parameter [of] of a class. */
        private fun type(of: TypeParam?): Type {
            val t = plain()
            return known(t, if (notes.isEmpty()) emptyList() else notes.filter { it.path == path }.map { it.note }, strict, of)
        }

        private fun plain(): Type {
            when (val c = text[at]) {
                '[' -> {
                    at++
                    javaPrimitives[text[at]]?.let {
                        at++
                        val array = library.classOrNull(it + "Array")!!
                        return FlexType(array.plain(false), array.plain(true))
                    }
                    val element = step("[") { type(null) }
                    return FlexType(Builtins.array(element), Builtins.array(element, Variance.OUT).with(true))
                }
                'T' -> {
                    val end = text.indexOf(';', at)
                    val param = variable(text.substring(at + 1, end))
                    at = end + 1
                    return FlexType(param.type, ParamType(param, true))
                }
                'L' -> {
                    val (symbol, args) = classRef()
                    val mutable = readOnly[symbol.id]?.let { library.classOrNull(it) } ?: symbol
                    // `List<? super String>` only makes sense for a list that takes values.
                    val writes = args.isNotEmpty() && args.last().variance == Variance.IN && mutable.params.last().variance != Variance.OUT
                    val upper = (if (writes) mutable else symbol).let { ClassTypeOf(it, if (args.isEmpty()) it.params.map { Arg(Variance.STAR, Builtins.anyOrNull) } else fitting(it, args)) }
                    val lower = ClassTypeOf(mutable, if (args.isEmpty()) raw(mutable) else fitting(mutable, args))
                    return FlexType(lower, upper.with(true))
                }
                else -> {
                    at++
                    return library.classOrNull(javaPrimitives[c] ?: decline("Java signature"))!!.plain(false)
                }
            }
        }

        /** The [args] without what contradicts the variance that [c] declares. */
        private fun fitting(c: ClassSymbol, args: List<Arg>): List<Arg> = args.mapIndexed { i, a ->
            val declared = c.params[i].variance
            if (a.variance == Variance.IN && declared == Variance.OUT || a.variance == Variance.OUT && declared == Variance.IN) Arg(Variance.STAR, Builtins.anyOrNull) else a
        }

        /** The type arguments that a raw type of [c] stands for. */
        private fun raw(c: ClassSymbol): List<Arg> {
            if (isRough) return c.params.map { Arg(Variance.STAR, Builtins.anyOrNull) }
            val erasure = Erasure(inBound)
            return c.params.map { Arg(Variance.INV, known(erasure(it), emptyList(), strict, it)) }
        }

        private fun classRef(): Pair<ClassSymbol, List<Arg>> {
            at++
            val start = at
            var name = ""
            val args = ArrayList<Arg>()
            while (true) {
                when (text[at]) {
                    '<' -> {
                        name += text.substring(if (name.isEmpty()) start else lastPart, at)
                        at++
                        val level = ArrayList<Arg>()
                        val params = library.classByJavaName(name)?.params.orEmpty()
                        while (text[at] != '>') level.add(step("${level.size};") { arg(params.getOrNull(level.size)) })
                        at++
                        args.addAll(0, level)
                        lastPart = at
                    }
                    '.' -> {
                        if (name.isEmpty()) name = text.substring(start, at) else if (lastPart != at) name += text.substring(lastPart, at)
                        name += "$"
                        at++
                        lastPart = at
                    }
                    ';' -> {
                        if (name.isEmpty()) name = text.substring(start, at) else if (lastPart != at) name += text.substring(lastPart, at)
                        at++
                        break
                    }
                    else -> at++
                }
            }
            val symbol = library.classByJavaName(name) ?: decline("missing Java class $name")
            if (args.size == symbol.params.size) return symbol to args
            return symbol to emptyList()
        }

        private var lastPart = 0

        private fun arg(of: TypeParam?): Arg = when (text[at]) {
            '*' -> { at++; of?.let(::wildcard) ?: Arg(Variance.STAR, Builtins.anyOrNull) }
            '+' -> { at++; Arg(Variance.OUT, step("*") { type(of) }) }
            '-' -> { at++; Arg(Variance.IN, step("*") { type(of) }) }
            else -> Arg(Variance.INV, type(of))
        }

        /** What a wildcard for the parameter [of] stands for if a value behind it can be null or not. */
        private fun wildcard(of: TypeParam): Arg? {
            if (strict || of.variance == Variance.IN || of.nullness == NullabilityQualifier.NOT_NULL || marking != Marking.LIFTED && of.nullness != NullabilityQualifier.FORCE_FLEXIBILITY) return null
            if (inBound) decline("wildcard for a type parameter that can be null")
            val bound = of.bounds.first().let { if (it is FlexType) it.lower else it.with(false) }
            if (bound != Builtins.any) decline("wildcard for a type parameter that can be null")
            return Arg(Variance.OUT, FlexType(Builtins.any, Builtins.anyOrNull))
        }

        /** Reads the supertype [number], counted from the superclass on. */
        fun supertype(number: Int): ClassType {
            notes = file.typeNotes.filter { it.index == superIndex(number) && it.path.isNotEmpty() }
            val (symbol, args) = classRef()
            if (symbol.id == "kotlin/Any" && isInterface) return Builtins.any
            val mutable = readOnly[symbol.id]?.let { library.classOrNull(it) } ?: symbol
            if (args.isEmpty() && mutable.params.isNotEmpty()) rawParents.add(mutable)
            return ClassTypeOf(mutable, args.ifEmpty { raw(mutable) })
        }
    }

    private fun ClassTypeOf(symbol: ClassSymbol, args: List<Arg>): ClassType =
        if (args.isEmpty()) symbol.plain(false) else ClassType(symbol, args, false)

    /** The type of a declaration with these annotations. Those of the [inside] of its type at the [index] can stand in front of it too. */
    private fun declared(type: Type, annotations: List<AnnotationData>?, inside: List<TypeNote>, index: Int, strict: Boolean): Type {
        if (type !is FlexType) return type
        annotations?.let(library::checkQualifiers)
        // In front of an array, an annotation of types is about the elements.
        val isArray = type.classType?.symbol?.id.let { it == "kotlin/Array" || it in primitiveArrays }
        val outside = annotations.orEmpty().filter { !isArray || !library.marksTypes(it.name) }
        return known(type, outside + inside.filter { it.index == index && it.path.isEmpty() }.map { it.note }, strict, null)
    }

    /**
     * A type with what its [annotations] say. Without any it is not null in
     * code that says so for all types, for a type parameter whose bounds are
     * not null, or for an argument that such a parameter [of] a class takes.
     */
    private fun known(type: Type, annotations: List<AnnotationData>, strict: Boolean, of: TypeParam?): Type {
        val said = enhanced(type, annotations)
        if (type !is FlexType || nullnessOf(annotations) != null) return said
        val param = (type.lower as? ParamType)?.param
        val firm = param?.nullness == NullabilityQualifier.NOT_NULL
        if (!strict && !firm && of?.nullness != NullabilityQualifier.NOT_NULL) return said
        val low = (said as FlexType).lower
        return promised(if (low !is ParamType) within(said, low) else if (firm && !param.proper) definite(low) else low)
    }

    /** What annotations at one place of a Java type say about null, and about writing to a collection. */
    private fun enhanced(type: Type, annotations: List<AnnotationData>): Type {
        if (type !is FlexType || annotations.isEmpty()) return type
        val known = when (nullnessOf(annotations)) {
            NullabilityQualifier.NOT_NULL -> promised(if (type.lower is ParamType) definite(type.lower) else within(type, type.lower))
            NullabilityQualifier.NULLABLE -> flexible(type.lower.with(true), type.upper)
            else -> type
        }
        val writes = mutabilityOf(annotations) ?: return known
        val lower = (if (known is FlexType) known.lower else known) as? ClassType ?: return known
        val upper = (if (known is FlexType) known.upper else known) as ClassType
        if (type.upper.classType!!.symbol.id !in readOnly) return known
        return if (writes) flexible(lower, ClassType(lower.symbol, upper.args, upper.nullable)) else flexible(ClassType((type.upper as ClassType).symbol, lower.args, lower.nullable), upper)
    }

    /** Refuses what annotations say at places that this compiler does not look at. */
    private fun check(inside: List<TypeNote>) {
        if (library.strictJsr305) library.checkQualifiers(inside.map { it.note })
        for (n in inside) if (('.' in n.path || n.index < 0 && n.index - Int.MIN_VALUE < 256 && n.note.name in placed) && (nullnessOf(n.note) != null || nullness[n.note.name] is MutabilityQualifier)) decline("annotation inside a Java type")
    }

    private val ownMarking: Marking by lazy(LazyThreadSafetyMode.PUBLICATION) {
        marking(file.annotations) { (outer as? JavaClass)?.ownMarking ?: marking(library.packageAnnotations(this.pack)) { Marking.NONE } }
    }

    private fun marking() = ownMarking

    /** What the [annotations] of a declaration say about its types, or what is said [around] it. */
    private inline fun marking(annotations: List<AnnotationData>, around: () -> Marking): Marking {
        library.checkQualifiers(annotations)
        val says = annotations.mapNotNullTo(HashSet()) { library.marksDefaults(it.name) }
        // What is around an annotation can still say something of its own in the terms of JSR 305, and is refused.
        val outside = if (library.strictJsr305 || says.size != 1) around() else Marking.NONE
        // Two annotations that contradict each other count for nothing.
        return if (says.size != 1) outside else if (true in says) Marking.STRICT else Marking.LIFTED
    }

    /** The type that is known to be [inner] at least, but can still be what the read-only type of [outer] allows. */
    private fun within(outer: Type, inner: Type): Type {
        val upper = (outer as? FlexType)?.upper as? ClassType
        if (upper == null || inner !is ClassType || upper.args.size != inner.args.size) return inner
        val args = inner.args.mapIndexed { i, a -> if (upper.args[i].variance == a.variance) a else Arg(upper.args[i].variance, a.type) }
        return flexible(inner, ClassType(upper.symbol, args, inner.nullable))
    }

    /** What annotations of Kotlin at a Java declaration ask of its uses. */
    private fun markers(annotations: List<AnnotationData>): List<String> {
        if (annotations.isEmpty()) return emptyList()
        return annotations.mapNotNull { a ->
            if (a.name != "kotlin/Deprecated") a.name.takeIf { library.isOptInMarker(a.desc) }
            else if (a.values["level"] == "HIDDEN") decline("hidden Java declaration") else FORBIDDEN.takeIf { a.values["level"] == "ERROR" }
        }
    }

    override val optIn: List<String> by lazy(LazyThreadSafetyMode.PUBLICATION) { markers(file.annotations) + outer?.optIn.orEmpty() }

    private fun method(m: ClassFileMethod): FunctionSymbol {
        val symbol = FunctionSymbol(m.name)
        val inside = m.typeNotes
        check(inside)
        val marking = marking(m.annotations) { marking() }
        val strict = marking == Marking.STRICT
        val reader = Reader(m.signature ?: m.desc, this.params, marking = marking)
        val params = reader.params(inside)
        // Without a generic signature, the constructor of an inner class shows the instance around it.
        val types = reader.methodParams(inside).drop(if (inner && m.signature == null && m.name == "<init>") 1 else 0)
        symbol.owner = this
        symbol.origin = Origin.JAVA
        symbol.typeParams = params
        // A generic signature of an enum or inner class constructor leaves out the synthetic parameters.
        val varargs = m.access and Opcodes.ACC_VARARGS != 0
        symbol.params = types.mapIndexed { i, t ->
            val type = declared(t, m.paramAnnotations[i], inside, i, strict)
            val vararg = if (varargs && i == types.lastIndex) elementOf(type) else null
            Param(m.names?.getOrNull(i) ?: "p$i", type, vararg = vararg)
        }
        symbol.stableNames = false
        symbol.visibility = visibility(m.access)
        symbol.modality = when {
            m.access and Opcodes.ACC_ABSTRACT != 0 -> Modality.ABSTRACT
            m.access and (Opcodes.ACC_FINAL or Opcodes.ACC_STATIC) != 0 -> Modality.FINAL
            else -> Modality.OPEN
        }
        symbol.optIn = markers(m.annotations)
        symbol.isStatic = m.access and Opcodes.ACC_STATIC != 0
        symbol.isPolymorphic = m.access and Opcodes.ACC_NATIVE != 0 && (jvmName == "java/lang/invoke/MethodHandle" || jvmName == "java/lang/invoke/VarHandle") && varargs && types.size == 1
        symbol.jvmOwner = jvmName
        symbol.jvmName = m.name
        symbol.jvmDesc = m.desc
        if (m.name == "<init>") {
            symbol.isConstructor = true
            symbol.result = self
        } else symbol.result = declared(reader.type(inside, -1), m.annotations, inside, -1, strict)
        PREDEFINED_FUNCTION_ENHANCEMENT_INFO_BY_SIGNATURE["$jvmName.${m.name}${m.desc}"]?.let { known ->
            symbol.params = symbol.params.mapIndexed { i, p -> known.parametersInfo.getOrNull(i)?.let { Param(p.name, qualified(p.type, it.map), vararg = p.vararg) } ?: p }
            known.returnTypeInfo?.let { symbol.result = qualified(symbol.result, it.map) }
        }
        // Java methods with an operator's name and shape are operators.
        symbol.isOperator = !symbol.isStatic && operatorShape(symbol)
        return symbol
    }

    /** Applies what the language knows about a Java type. The qualifiers number the type and its arguments in preorder. */
    private fun qualified(type: Type, known: Map<Int, JavaTypeQualifiers>): Type {
        var next = 0
        fun visit(t: Type): Type {
            val q = known[next++]
            val plain = (t as? FlexType)?.lower ?: t
            val inner = if (plain is ClassType && plain.args.isNotEmpty()) ClassType(plain.symbol, plain.args.map { if (it.variance == Variance.STAR) { next++; it } else Arg(it.variance, visit(it.type)) }, false) else plain
            return when (q?.nullability) {
                NullabilityQualifier.NOT_NULL -> if (q.definitelyNotNull) definite(inner) else within(t, inner)
                NullabilityQualifier.NULLABLE -> within(t, inner.with(true))
                else -> if (t is FlexType && inner !== plain) flexible(inner, within(t, inner).let { if (it is FlexType) it.upper else it }.with(true)) else t
            }
        }
        return visit(type)
    }

    /** A Java override does not say again what the declarations that it overrides say about null and about writing to collections. */
    private fun inherit(f: FunctionSymbol, marking: Marking): FunctionSymbol {
        if (f.params.all { isPrimitive(it.type) } && isPrimitive(f.result)) return f
        val above = ArrayList<Pair<FunctionSymbol, Subst>>()
        for (parent in supertypes) {
            val view = substOf(parent)
            for (m in parent.symbol.allFunctions(f.name)) {
                val g = m.symbol
                val subst = substOf(view(m.owner) as ClassType)
                // K2 reads the atomic classes of Java as those of Kotlin here.
                if (g.params.size == f.params.size && g.origin != Origin.JAVA && (g.params.map { it.type } + g.result).any { it.classType?.symbol?.id?.startsWith("kotlin/concurrent/atomics/") == true }) decline("Java override with an atomic class")
                if (overrides(f, Subst.NONE, g, subst)) above.add(g to if (g.typeParams.isEmpty()) subst else Subst.of(g.typeParams, f.typeParams.map { it.type }).then(subst))
            }
        }
        if (above.isEmpty()) return f
        f.params = f.params.mapIndexed { i, p ->
            val type = inherit(p.type, above.map { (g, s) -> s(g.params[i].type) }, covariant = false, marking)
            Param(p.name, type, vararg = if (p.vararg == null) null else elementOf(type))
        }
        f.result = inherit(f.result, above.map { (g, s) -> s(g.result) }, covariant = true, marking)
        return f
    }

    /**
     * The type of a Java declaration after those [above] it have had their say.
     * They have to agree with each other and with the type itself, but a result
     * can be more precise than theirs.
     */
    private fun inherit(own: Type, above: List<Type>, covariant: Boolean, marking: Marking): Type {
        if (isPrimitive(own)) return own
        val lower = if (own is FlexType) own.lower else own
        val upper = if (own is FlexType) own.upper else own
        val says = nullnessOf(own)
        val nullness = if (says == null && marking == Marking.LIFTED) null else select(above.mapNotNullTo(HashSet()) { nullnessOf(it) }, NullabilityQualifier.NOT_NULL, NullabilityQualifier.NULLABLE, says, covariant)
        if (lower is ParamType) {
            val plain = lower.param.type
            return when (nullness) {
                NullabilityQualifier.NOT_NULL -> if (above.any { it is ParamType && it.definite || it is FlexType && it.lower is ParamType && it.lower.definite }) promised(definite(plain)) else if (says == nullness) own else plain
                NullabilityQualifier.NULLABLE -> plain.with(true)
                else -> flexible(plain, plain.with(true))
            }
        }
        if (lower !is ClassType || upper !is ClassType) return own
        // What a more precise result has for arguments need not be the arguments of the result above it.
        val same = !covariant || opened(own).let { mine -> above.all { alike(mine, it.with(false)) || alike(mine, it.with(true)) } }
        val args = lower.args.mapIndexed { i, a ->
            if (a.variance == Variance.STAR || !same && marking == Marking.STRICT) a
            else if (!same) Arg(a.variance, opened(a.type), a.name)
            else Arg(a.variance, inherit(a.type, above.mapNotNull { t -> t.classType?.args?.getOrNull(i)?.takeIf { it.variance != Variance.STAR }?.type }, covariant = false, marking), a.name)
        }
        val writes = writesOf(own)
        val writable = select(above.mapNotNullTo(HashSet()) { writesOf(it) }, true, false, writes, covariant)
        if (writes != null && writable != writes) decline("Java override that contradicts what it overrides")
        val low = ClassTypeOf(if (writable == false) upper.symbol else lower.symbol, args)
        val high = ClassType(if (writable == true) lower.symbol else upper.symbol, args.mapIndexed { i, a -> if (upper.args[i].variance == a.variance) a else Arg(upper.args[i].variance, a.type, a.name) }, true)
        return when (nullness) {
            NullabilityQualifier.NOT_NULL -> promised(flexible(low, high.with(false)))
            NullabilityQualifier.NULLABLE -> flexible(low.with(true), high)
            else -> flexible(low, high)
        }
    }

    private fun isPrimitive(t: Type) = t !is FlexType && !t.nullable

    /** The qualifier on which a declaration agrees with those [above] it. */
    private fun <T : Any> select(above: Set<T>, low: T, high: T, own: T?, covariant: Boolean): T? = when {
        !covariant -> (if (own == null) above else above + own).singleOrNull()
        low in above -> if (own == high) null else own ?: low
        else -> own ?: high.takeIf { it in above }
    }

    private fun nullnessOf(t: Type): NullabilityQualifier? = when {
        (if (t is FlexType) t.lower else t).nullable -> NullabilityQualifier.NULLABLE
        !(if (t is FlexType) t.upper else t).nullable -> NullabilityQualifier.NOT_NULL
        else -> null
    }

    /** Whether the type is a collection for writing or one for reading. Null if that is open, or for another type. */
    private fun writesOf(t: Type): Boolean? {
        if ((if (t is FlexType) t.lower else t).let { it is ClassType && it.symbol.id in readOnly }) return false
        return if ((if (t is FlexType) t.upper else t).let { it is ClassType && it.symbol.id in readOnly.values }) true else null
    }

    /** The type without what annotations say about null. */
    private fun opened(t: Type): Type {
        fun args(c: ClassType) = c.args.map { if (it.variance == Variance.STAR) it else Arg(it.variance, opened(it.type), it.name) }
        val lower = if (t is FlexType) t.lower else t
        val upper = if (t is FlexType) t.upper else t
        return when {
            lower is ParamType -> flexible(lower.param.type, lower.param.type.with(true))
            lower is ClassType && upper is ClassType -> flexible(ClassTypeOf(lower.symbol, args(lower)), ClassType(upper.symbol, args(upper), true))
            else -> t
        }
    }

    private fun elementOf(array: Type): Type {
        val type = array.classType!!
        if (type.args.isNotEmpty()) return type.args.single().type
        return library.classOrNull(type.symbol.id.removeSuffix("Array"))!!.plain(false)
    }

    private val methodsByName: Map<String, List<ClassFileMethod>> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        // Methods that nobody else can use can mention classes that the JDK does not show. An interface that declares a method of Object again adds nothing to it.
        file.methods.filter { it.access and (Opcodes.ACC_SYNTHETIC or Opcodes.ACC_BRIDGE or Opcodes.ACC_PRIVATE) == 0 && it.name != "<clinit>" && !(isInterface && ofObject(it)) &&
            !(file.name.startsWith("java/") && it.access and (Opcodes.ACC_PUBLIC or Opcodes.ACC_PROTECTED or Opcodes.ACC_ABSTRACT) == 0) }.groupBy { it.name }
    }
    private fun ofObject(m: ClassFileMethod): Boolean = when (m.name) {
        "toString", "hashCode" -> m.desc.startsWith("()")
        "equals" -> m.desc.startsWith("(Ljava/lang/Object;)")
        else -> false
    }

    private val loaded = java.util.concurrent.ConcurrentHashMap<String, List<FunctionSymbol>>()

    private fun load(name: String): List<FunctionSymbol> = loaded.getOrPut(name) {
        methodsByName[name].orEmpty().filter { m ->
            // Hidden in favour of the function of the standard library.
            if (name == "sort" && m.desc == "(Ljava/util/Comparator;)V" && hasAncestor("kotlin/collections/MutableList")) return@filter false
            val builtin = renamed[m.name + m.desc]
            if (builtin != null && hasAncestor(builtin)) return@filter false
            if (name in erasedNames && ("(Ljava/lang/Object;" in m.desc || "(Ljava/util/Collection;" in m.desc) &&
                (hasAncestor("kotlin/collections/Collection") || hasAncestor("kotlin/collections/Map"))
            ) return@filter false
            true
        }.onEach { m -> if (!file.name.startsWith("java/") && m.access and Opcodes.ACC_STATIC == 0 && renamers.any { renames(m, it) && hasAncestor(it) }) decline("Java method with the name of a builtin member") }
            .map { method(it).let { f -> if (f.isStatic) f else inherit(f, marking(it.annotations) { marking() }) } }
    }

    /**
     * Whether a class around this one brings a method for a builtin member
     * without knowing it: the class that has the method does not implement the
     * builtin type, and none that does declares the method.
     */
    private val chance: Boolean by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val builtin = ancestry.keys.filter { it.origin == Origin.BUILTIN }.mapTo(HashSet()) { it.id }
        if (builtin.none { it in builtinOwners }) return@lazy false
        val classes = ancestry.keys.filterIsInstance<JavaClass>()
        classes.any { k ->
            k.file.methods.any { m ->
                m.access and (Opcodes.ACC_STATIC or Opcodes.ACC_PRIVATE) == 0 && builtinOwners.any { b ->
                    b in builtin && !k.hasAncestor(b) && (renames(m, b) || renamed[m.name + m.desc] == b || m.name in erasedNames && (b == "kotlin/collections/Collection" || b == "kotlin/collections/Map") && ("(Ljava/lang/Object;)" in m.desc || "(Ljava/util/Collection;)" in m.desc)) &&
                        classes.none { it.hasAncestor(b) && it.file.methods.any { o -> o.name == m.name && paramDescs(o.desc) == paramDescs(m.desc) } }
                }
            }
        }
    }

    /** The Java method, hidden here, that stands for a member of a Kotlin collection. Null if the class does not declare one. */
    fun stands(s: CallableSymbol): ClassFileMethod? {
        val name = if (s is FunctionSymbol) builtinName(s) ?: s.name else when (s.name) { "keys" -> "keySet"; "entries" -> "entrySet"; "message" -> "getMessage"; "cause" -> "getCause"; else -> s.name }
        val params = (s as? FunctionSymbol)?.params.orEmpty().map { it.type.isClass("kotlin/Int") }
        return methodsByName[name].orEmpty().find { m -> m.access and Opcodes.ACC_STATIC == 0 && paramDescs(m.desc).map { it == "I" } == params }
    }

    private val purely = setOf("kotlin/collections/MutableList", "kotlin/collections/MutableSet", "kotlin/collections/MutableMap", "java/util/function/Function", "java/util/function/BiFunction")
    private val pure = setOf(
        "java/util/ArrayList", "java/util/LinkedList", "java/util/HashSet", "java/util/TreeSet", "java/util/LinkedHashSet", "java/util/HashMap", "java/util/TreeMap",
        "java/util/LinkedHashMap", "java/util/concurrent/ConcurrentHashMap", "java/util/concurrent/ConcurrentSkipListMap", "java/util/function/UnaryOperator", "java/util/function/BinaryOperator",
    )

    private fun hasAncestor(id: String): Boolean = ancestry.keys.any { it.id == id }

    override val constructors: List<FunctionSymbol> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        if (kind == ClassKind.ANNOTATION) listOf(annotation()) else if (isInterface || kind == ClassKind.ENUM) emptyList() else methodsByName["<init>"].orEmpty().map { method(it) }
    }

    /** What a use of the annotation class gives values for: `value` first and by position, the others by name. */
    private fun annotation(): FunctionSymbol {
        fun plain(t: Type): Type {
            val c = (if (t is FlexType) t.lower else t) as ClassType
            return when (c.symbol.id) {
                "kotlin/Array" -> Builtins.array(plain(c.args[0].type))
                "java/lang/Class" -> ClassType(library.classOrNull("kotlin/reflect/KClass")!!, c.args, false)
                else -> c.with(false)
            }
        }
        val f = FunctionSymbol("<init>")
        f.owner = this
        f.origin = Origin.JAVA
        f.isConstructor = true
        f.result = self
        f.params = file.methods.filter { it.access and Opcodes.ACC_ABSTRACT != 0 }.sortedBy { it.name != "value" }.map { m ->
            val type = plain(Reader(m.signature ?: m.desc, params, marking = Marking.NONE).let { it.params(); it.methodParams(); it.type(emptyList(), -1) })
            Param(m.name, type, m.hasDefault, vararg = if (m.name == "value" && m.desc.startsWith("()[")) elementOf(type) else null)
        }
        return f
    }

    /** What an annotation holds. Kotlin has properties for its methods and nothing else. */
    private val annotationMembers: List<PropertySymbol> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        if (kind != ClassKind.ANNOTATION) return@lazy emptyList()
        val params = constructors.single().params
        file.methods.filter { it.access and Opcodes.ACC_ABSTRACT != 0 }.map { m ->
            PropertySymbol(m.name).also {
                it.owner = this
                it.origin = Origin.JAVA
                it.type = params.first { p -> p.name == m.name }.type
                it.getter = Accessor(m.name, m.desc)
                it.jvmOwner = jvmName
                it.optIn = markers(m.annotations)
            }
        }
    }

    override fun functions(name: String): List<FunctionSymbol> {
        if (chance) decline("Java method for a builtin member by chance")
        if (kind == ClassKind.ANNOTATION) return emptyList()
        if (!mixed) return load(name).filter { !it.isStatic }
        if (load(name).isEmpty()) hiddenAbove(name)
        return load(name).filter { !it.isStatic && !implements(it) }
    }

    /** Refuses a method of a superclass that is by chance the accessor of a property from an interface. */
    private fun hiddenAbove(name: String) {
        val names = propertyNames(name)
        if (names.isEmpty() || names.all { n -> supertypes.none { it.symbol.allProperties(n).any { p -> accessible(p.symbol) } } }) return
        for (parent in supertypes) if (parent.symbol.allFunctions(name).any { it.symbol.params.isEmpty() && it.symbol.origin == Origin.JAVA && !it.symbol.isStatic }) decline("Java method that implements a property by chance")
    }

    /** Whether a class of Java can override the accessors of the property. */
    private fun accessible(p: PropertySymbol): Boolean = p.origin != Origin.BUILTIN && p.visibility != Visibility.PRIVATE && !p.jvmField && (p.origin != Origin.JAVA || p.javaGetter != null)

    /** The properties that an accessor with this name could belong to. */
    private fun propertyNames(name: String): List<String> =
        if (!name.startsWith("get") && !name.startsWith("set") && !name.startsWith("is")) emptyList()
        else getPropertyNamesCandidatesByAccessorName(Name.identifier(name)).map { it.identifier }

    /** Whether a class of Kotlin is above this one. Its properties are methods to Java, which this class can override. */
    private val mixed: Boolean by lazy(LazyThreadSafetyMode.PUBLICATION) { ancestry.keys.any { it.origin == Origin.KOTLIN || it.origin == Origin.SOURCE } }

    /** Whether the method is an accessor of a property from Kotlin, which code sees as that property alone. */
    private fun implements(f: FunctionSymbol): Boolean {
        val names = propertyNames(f.name)
        if (f.params.isNotEmpty() && names.any { n -> supertypes.any { it.symbol.allProperties(n).any { p -> p.symbol.receiver != null && accessible(p.symbol) } } }) decline("Java override of an extension property")
        return f.params.size <= 1 && names.any { name -> implementing(name).any { it.javaGetter === f || it.javaSetter === f } }
    }

    private val implemented = java.util.concurrent.ConcurrentHashMap<String, List<PropertySymbol>>()

    /** The property from Kotlin that methods of this class implement, if there is one with the name. */
    private fun implementing(name: String): List<PropertySymbol> = implemented.getOrPut(name) {
        val above = ArrayList<Pair<PropertySymbol, Subst>>()
        for (parent in supertypes) {
            val view = substOf(parent)
            for (m in parent.symbol.allProperties(name)) if (accessible(m.symbol)) above.add(m.symbol to substOf(view(m.owner) as ClassType))
        }
        if (above.isEmpty()) return@getOrPut emptyList()
        val getterName = org.jetbrains.kotlin.load.java.JvmAbi.getterName(name)
        val setterName = org.jetbrains.kotlin.load.java.JvmAbi.setterName(name)
        val getter = load(getterName).firstOrNull { !it.isStatic && it.params.isEmpty() && it.typeParams.isEmpty() }
        val setter = load(setterName).firstOrNull { !it.isStatic && it.params.size == 1 && it.typeParams.isEmpty() }
        if (above.any { (p) -> p.receiver != null || p.contexts > 0 }) return@getOrPut emptyList()
        val isVar = above.any { (p) -> p.isVar }
        if (getter == null) {
            if (isVar && setter != null) decline("Java override of a setter alone")
            return@getOrPut emptyList()
        }
        if (isVar && (setter == null || setter.modality != getter.modality)) decline("Java override of a getter alone")
        val p = PropertySymbol(name)
        p.owner = this
        p.origin = Origin.JAVA
        p.isOverride = true
        p.visibility = getter.visibility
        p.modality = getter.modality
        p.type = inherit(getter.result, above.map { (q, s) -> s(q.type) }, covariant = !isVar, marking())
        p.isVar = isVar
        p.javaGetter = getter
        p.getter = Accessor(getterName, getter.jvmDesc)
        if (isVar) {
            p.setterVisibility = setter!!.visibility
            p.javaSetter = setter
            p.setter = Accessor(setterName, setter.jvmDesc)
        }
        p.jvmOwner = jvmName
        p.optIn = getter.optIn
        listOf(p)
    }

    private val staticScopes = java.util.concurrent.ConcurrentHashMap<String, List<FunctionSymbol>>()

    /** Static methods with those of the superclasses, which a call reaches through this class. */
    override fun staticFunctions(name: String): List<FunctionSymbol> = staticScopes.getOrPut(name) {
        val own = load(name).filter { it.isStatic }
        val above = generateSequence(superclass) { it.superclass }.firstNotNullOfOrNull { it as? JavaClass }?.staticFunctions(name).orEmpty()
        own + above.filter { inherited -> own.none { it.jvmDesc!!.substringBefore(')') == inherited.jvmDesc!!.substringBefore(')') } }
            .map { f -> (f.owner as JavaClass).let { k -> k.method(k.methodsByName.getValue(name).first { it.desc == f.jvmDesc }) }.also { it.jvmOwner = jvmName } }
    }

    private val fields = java.util.concurrent.ConcurrentHashMap<String, List<PropertySymbol>>()

    /** The fields of a name. Others can have types that no code outside of the library knows. */
    private fun fields(name: String): List<PropertySymbol> = fields.getOrPut(name) {
        file.fields.filter { it.name == name && it.access and (Opcodes.ACC_SYNTHETIC or Opcodes.ACC_PRIVATE) == 0 }.map { field(it, jvmName) }
    }

    /** The property for a field that code reaches through the class [holder]. */
    private fun field(f: ClassFileField, holder: String): PropertySymbol {
        check(f.typeNotes)
        val marking = marking(f.annotations) { marking() }
        return PropertySymbol(f.name).also {
            it.optIn = markers(f.annotations)
            it.owner = this
            it.origin = Origin.JAVA
            it.visibility = visibility(f.access)
            it.setterVisibility = it.visibility
            it.isVar = f.access and Opcodes.ACC_FINAL == 0
            it.isStatic = f.access and Opcodes.ACC_STATIC != 0
            it.type = declared(Reader(f.signature ?: f.desc, params, marking = marking).type(f.typeNotes, -1), f.annotations, f.typeNotes, -1, marking == Marking.STRICT)
                .let { t -> if (t is FlexType && (f.access and Opcodes.ACC_ENUM != 0 || f.value is String && it.isStatic)) t.lower.with(false) else t }
            it.hasField = true
            it.fieldStatic = it.isStatic
            it.fieldName = f.name
            it.fieldDesc = f.desc
            it.fieldOwner = holder
            it.jvmOwner = holder
            it.enumEntry = if (f.access and Opcodes.ACC_ENUM != 0) this else null
            it.constant = if (!it.isStatic || it.isVar) null else when (val v = f.value) {
                is Int -> when (f.desc) { "Z" -> v != 0; "C" -> v.toChar(); "B" -> v.toByte(); "S" -> v.toShort(); else -> v }
                else -> v
            }
        }
    }

    override fun properties(name: String): List<PropertySymbol> = fields(name).filter { !it.isStatic } + annotationMembers.filter { it.name == name } + if (mixed) implementing(name) else emptyList()
    override fun staticProperties(name: String): List<PropertySymbol> =
        fields(name).filter { it.isStatic }.onEach { if (it.constant === Unsure) decline("Java constant") }.ifEmpty { staticFields.getOrPut(name) {
            if (name == "entries" && kind == ClassKind.ENUM) listOf(entryList(this, library)) else
            above(this, name).map { p -> (p.owner as JavaClass).let { k -> k.field(k.file.fields.first { it.name == name }, jvmName) } }
        } }
    private val staticFields = java.util.concurrent.ConcurrentHashMap<String, List<PropertySymbol>>()

    /** The static fields of the supertypes, also of those that a Kotlin class in between inherits. */
    private fun above(c: ClassSymbol, name: String): List<PropertySymbol> =
        c.supertypes.flatMap { if (it.symbol.origin == Origin.JAVA) it.symbol.staticProperties(name) else above(it.symbol, name) }
    override val entries: List<PropertySymbol> by lazy(LazyThreadSafetyMode.PUBLICATION) { file.fields.filter { it.access and Opcodes.ACC_ENUM != 0 }.flatMap { fields(it.name) } }
    override fun nested(name: String): ClassSymbol? = if (name in file.nested) library.classOrNull("$id.$name") else null
    override val companion: ClassSymbol? get() = null
    override val memberNames: Set<String> get() = methodsByName.keys

    /** An interface with one abstract method accepts a lambda. */
    override val functional: Boolean by lazy(LazyThreadSafetyMode.PUBLICATION) { kind == ClassKind.INTERFACE && modality != Modality.SEALED && single(this) != null }

    override val subclassOptIn: List<String> get() = library.subclassMarkers(file.annotations)

    /** Whether the class comes with the sources of the module. */
    val fromSource: Boolean get() = file is JavaShape

    /** With [all], also the ones that Kotlin hides behind its own extensions. */
    internal fun mappedFunctions(name: String, owner: KotlinClass, all: Boolean = false): List<FunctionSymbol> {
        val signatures = methodsByName[name] ?: return emptyList()
        val mutable = owner.id in readOnly.values
        return signatures.filter {
            val key = "$jvmName.${it.name}${it.desc}"
            (all || it.name != "sort") && (key in JvmBuiltInsSignatures.VISIBLE_METHOD_SIGNATURES || mutable && key in JvmBuiltInsSignatures.MUTABLE_METHOD_SIGNATURES)
        }.map { m ->
            val f = method(m)
            val subst = Subst.of(params, owner.params.map { it.type })
            f.params = f.params.map { Param(it.name, subst(it.type), vararg = it.vararg?.let(subst::invoke)) }
            f.result = subst(f.result)
            f.owner = owner
            f
        }
    }
}

private val nullness = java.util.concurrent.ConcurrentHashMap<String, Any>()

/** What K2 takes for certain from an annotation of a Java declaration. The rest is only a reason for warnings. */
private fun nullnessOf(a: AnnotationData): NullabilityQualifier? {
    val known = nullness.getOrPut(a.name) {
        val name = FqName(a.name.replace('/', '.').replace('$', '.'))
        when {
            getReportLevelForAnnotation(name, NullabilityAnnotationStates.EMPTY, KotlinVersion(2, 5)) != ReportLevel.STRICT -> Unit
            name in NOT_NULL_ANNOTATIONS || name == JAVAX_NONNULL_ANNOTATION_FQ_NAME -> NullabilityQualifier.NOT_NULL
            name in NULLABLE_ANNOTATIONS -> NullabilityQualifier.NULLABLE
            name in FORCE_FLEXIBILITY_ANNOTATIONS -> NullabilityQualifier.FORCE_FLEXIBILITY
            name in READ_ONLY_ANNOTATIONS -> MutabilityQualifier.READ_ONLY
            name in MUTABLE_ANNOTATIONS -> MutabilityQualifier.MUTABLE
            else -> Unit
        }
    } as? NullabilityQualifier
    if (known == null || a.name != "javax/annotation/Nonnull") return known
    return when (a.values["when"]) {
        null, "ALWAYS" -> known
        "MAYBE", "NEVER" -> NullabilityQualifier.NULLABLE
        else -> NullabilityQualifier.FORCE_FLEXIBILITY
    }
}

/** Whether the language gives a meaning for the types of Java to an annotation of this name. */
internal fun saysNullness(name: String): Boolean = AnnotationData("L$name;").let { nullnessOf(it); nullness[name] != Unit }

/** What the annotations say together, which is nothing when they contradict each other. */
/** Annotations that say nothing about the types that stand for a type parameter with such a bound. */
private val placed = setOf("org/jspecify/annotations/NonNull", "org/jspecify/annotations/Nullable", "org/chromium/build/annotations/NonNull", "org/chromium/build/annotations/Nullable")

private fun nullnessOf(all: List<AnnotationData>): NullabilityQualifier? = all.mapNotNullTo(HashSet()) { nullnessOf(it) }.singleOrNull()

/** Whether the annotations let a collection be written, null if they do not say. */
private fun mutabilityOf(all: List<AnnotationData>): Boolean? =
    all.mapNotNullTo(HashSet()) { nullnessOf(it); nullness[it.name] as? MutabilityQualifier }.singleOrNull()?.let { it == MutabilityQualifier.MUTABLE }

/** Whether the name and the parameters are those of an operator. */
private fun operatorShape(f: FunctionSymbol): Boolean {
    val count = f.params.size
    fun gives(t: Type) = (f.result as? FlexType)?.lower?.let { it == t } ?: (f.result == t)
    return when (f.name) {
        "get", "invoke" -> f.name == "invoke" || count >= 1
        "set" -> count >= 2
        "getValue" -> count == 2
        "setValue" -> count == 3
        "provideDelegate" -> count == 2
        "contains" -> count == 1 && gives(Builtins.boolean)
        "compareTo" -> count == 1 && gives(Builtins.int)
        "equals" -> count == 1
        "iterator", "next", "unaryPlus", "unaryMinus", "not", "inc", "dec" -> count == 0
        "hasNext" -> count == 0 && gives(Builtins.boolean)
        "plus", "minus", "times", "div", "rem", "rangeTo", "rangeUntil" -> count == 1
        "plusAssign", "minusAssign", "timesAssign", "divAssign", "remAssign" -> count == 1 && gives(Builtins.unit)
        else -> f.name.startsWith("component") && count == 0 && f.name.length > 9 && f.name.drop(9).all { it.isDigit() }
    }
}

/** The one abstract method of a functional interface, or null. */
internal fun single(symbol: ClassSymbol): Member<FunctionSymbol>? {
    val names = HashSet<String>()
    for (ancestor in symbol.ancestry.keys) if (ancestor.id != "kotlin/Any") names.addAll(ancestor.memberNames)
    var found: Member<FunctionSymbol>? = null
    for (name in names) {
        for (m in symbol.allFunctions(name)) {
            if (m.symbol.modality != Modality.ABSTRACT) continue
            if (name == "equals" && m.symbol.params.size == 1 || (name == "hashCode" || name == "toString") && m.symbol.params.isEmpty()) continue
            if (found != null) return null
            found = m
        }
        if (symbol.allProperties(name).any { it.symbol.modality == Modality.ABSTRACT }) return null
    }
    return found
}

/** What stands for the type parameters in a raw type. With [rough] the bounds are those that other bounds see. */
internal class Erasure(private val rough: Boolean = false) {
    private val found = HashMap<TypeParam, Type?>()

    operator fun invoke(p: TypeParam): Type = of(p) ?: decline("recursive bound")

    /** The first bound of a type parameter, with the parameters in it replaced as well. Null inside that bound. */
    private fun of(p: TypeParam): Type? {
        if (p in found) return found[p]
        found[p] = null
        val bounds = (if (rough) p.rough?.invoke() else null) ?: p.bounds
        return erased(bounds.firstOrNull() ?: Builtins.anyOrNull).also { found[p] = it }
    }

    private fun erased(t: Type): Type = when (t) {
        is ClassType -> if (t.args.isEmpty()) t else ClassType(t.symbol, t.args.map { a ->
            val p = (if (a.type is FlexType) a.type.lower else a.type) as? ParamType
            when {
                a.variance == Variance.STAR -> a
                p == null -> Arg(a.variance, erased(a.type))
                else -> of(p.param)?.let { Arg(Variance.INV, it) } ?: Arg(Variance.STAR, Builtins.anyOrNull)
            }
        }, t.nullable)
        is FlexType -> FlexType(erased(t.lower), erased(t.upper))
        is ParamType -> (of(t.param) ?: decline("recursive bound")).let { if (t.nullable) it.with(true) else it }
        else -> t
    }
}

/** The type of a member as a raw type has it: raw as well, whatever the arguments of the class are. */
internal fun rawMember(t: Type): Type {
    fun low(t: Type) = if (t is FlexType) t.lower else t
    fun high(t: Type) = if (t is FlexType) t.upper else t
    return when {
        t is ParamType -> rawMember(Erasure()(t.param).let { if (t.nullable) it.with(true) else it })
        t is FlexType -> FlexType(low(rawMember(t.lower)), high(rawMember(t.upper)))
        t !is ClassType || t.args.isEmpty() -> t
        isArray(t.symbol) -> ClassType(t.symbol, t.args.map { if (it.variance == Variance.STAR) it else Arg(it.variance, rawMember(it.type)) }, t.nullable)
        else -> {
            val erasure = Erasure()
            val args = t.symbol.params.mapIndexed { i, p -> Arg(Variance.INV, erasure(p).let { if (t.args[i].type.let { a -> a is ParamType && a.nullable || a is ClassType && a.nullable }) it.with(true) else it }) }
            FlexType(ClassType(t.symbol, args, t.nullable), ClassType(t.symbol, t.args.map { Arg(Variance.STAR, Builtins.anyOrNull) }, t.nullable))
        }
    }
}

/** What code says about the types in it that say nothing about null: that they do not admit it, or that nobody knows after all. */
private enum class Marking { NONE, STRICT, LIFTED }
