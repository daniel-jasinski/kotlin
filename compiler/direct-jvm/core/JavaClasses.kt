package org.jetbrains.kotlin.direct

import org.jetbrains.kotlin.load.java.typeEnhancement.JavaTypeQualifiers
import org.jetbrains.kotlin.load.java.typeEnhancement.NullabilityQualifier
import org.jetbrains.kotlin.load.java.typeEnhancement.PREDEFINED_FUNCTION_ENHANCEMENT_INFO_BY_SIGNATURE
import org.jetbrains.kotlin.builtins.jvm.JvmBuiltInsSignatures
import org.jetbrains.kotlin.load.java.SpecialGenericSignatures
import org.jetbrains.org.objectweb.asm.Opcodes

private val javaPrimitives = mapOf(
    'I' to "kotlin/Int", 'J' to "kotlin/Long", 'S' to "kotlin/Short", 'B' to "kotlin/Byte", 'C' to "kotlin/Char",
    'Z' to "kotlin/Boolean", 'F' to "kotlin/Float", 'D' to "kotlin/Double", 'V' to "kotlin/Unit",
)
private val readOnly = listOf("Iterable", "Collection", "List", "Set", "Map", "Iterator", "ListIterator", "Map.Entry")
    .associate { "kotlin/collections/$it" to if (it == "Map.Entry") "kotlin/collections/MutableMap.MutableEntry" else "kotlin/collections/Mutable$it" }
private val notNullNames = setOf("NotNull", "NonNull", "Nonnull")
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
internal fun hasJavaBody(c: ClassSymbol?, s: CallableSymbol): Boolean =
    s.origin == Origin.BUILTIN && generateSequence(c) { it.superclass }.firstNotNullOfOrNull { (it as? JavaClass)?.stands(s) } == true

class JavaClass(id: String, private val file: ClassFile, private val library: Library) : ClassSymbol(id, Origin.JAVA) {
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

    private val own: List<TypeParam> by lazy(LazyThreadSafetyMode.PUBLICATION) { file.signature?.let { Reader(it, enclosing).params() }.orEmpty() }
    private val enclosing: List<TypeParam> get() = if (inner) outer!!.params else emptyList()
    override val params: List<TypeParam> by lazy(LazyThreadSafetyMode.PUBLICATION) { own + enclosing }
    override val supertypes: List<ClassType> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val signature = file.signature
        if (signature == null) (listOfNotNull(file.superName) + file.interfaces).map { Reader("L$it;", emptyList()).supertype() }
        else {
            val reader = Reader(signature, params)
            reader.skipParams()
            val parents = ArrayList<ClassType>()
            while (!reader.done) parents.add(reader.supertype())
            if (id !in pure) parents else {
                fun plain(p: ClassType) = ClassTypeOf(p.symbol, p.args.map { Arg(it.variance, if (it.type is FlexType) it.type.lower else it.type) })
                // The language sees these as direct implementations of a Kotlin collection.
                val collection = parents.firstNotNullOfOrNull { p -> p.symbol.ancestry.entries.firstOrNull { it.key.id in collections }?.let { substOf(p)(it.value) as ClassType } }
                (listOfNotNull(collection) + parents).map { plain(it) }.distinctBy { it.symbol }.sortedBy { it.symbol.id !in collections }
            }
        }
    }

    private fun visibility(access: Int): Visibility = when {
        access and Opcodes.ACC_PUBLIC != 0 -> Visibility.PUBLIC
        access and Opcodes.ACC_PROTECTED != 0 -> Visibility.PROTECTED
        access and Opcodes.ACC_PRIVATE != 0 -> Visibility.PRIVATE
        else -> Visibility.PACKAGE
    }

    /** Reads one generic signature or descriptor. Every type in it is flexible, except in [supertype]. */
    private inner class Reader(private val text: String, private val scope: List<TypeParam>, private var at: Int = 0) {
        private var local: List<TypeParam> = emptyList()
        val done: Boolean get() = at >= text.length

        /** Reads the declared type parameters. Their bounds can mention any of them, and the class itself. */
        fun params(): List<TypeParam> {
            if (text[at] != '<') return emptyList()
            at++
            val result = ArrayList<TypeParam>()
            local = result
            while (text[at] != '>') {
                val colon = text.indexOf(':', at)
                val p = TypeParam(text.substring(at, colon), Variance.INV)
                result.add(p)
                p.boundsBy { Reader(text, scope, colon).also { it.local = result }.bounds() }
                at = colon
                while (text[at] == ':') {
                    at++
                    if (text[at] != ':') skip()
                }
            }
            at++
            return result
        }

        private fun bounds(): List<Type> {
            val result = ArrayList<Type>()
            while (text[at] == ':') {
                at++
                if (text[at] != ':') result.add(type())
            }
            return result.ifEmpty { listOf(flexible(Builtins.any, Builtins.anyOrNull)) }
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

        fun methodParams(): List<Type> {
            check(text[at++] == '(')
            val result = ArrayList<Type>()
            while (text[at] != ')') result.add(type())
            at++
            return result
        }

        private fun variable(name: String): TypeParam =
            local.find { it.name == name } ?: scope.find { it.name == name } ?: decline("unknown Java type variable")

        fun type(): Type {
            when (val c = text[at]) {
                '[' -> {
                    at++
                    javaPrimitives[text[at]]?.let {
                        at++
                        val array = library.classOrNull(it + "Array")!!
                        return FlexType(array.plain(false), array.plain(true))
                    }
                    val element = type()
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
                    val upper = ClassTypeOf(symbol, args.ifEmpty { symbol.params.map { Arg(Variance.STAR, Builtins.anyOrNull) } })
                    val mutable = readOnly[symbol.id]?.let { library.classOrNull(it) } ?: symbol
                    val lower = ClassTypeOf(mutable, args.ifEmpty { mutable.params.map { Arg(Variance.INV, erased(it)) } })
                    return FlexType(lower, upper.with(true))
                }
                else -> {
                    at++
                    return library.classOrNull(javaPrimitives[c] ?: decline("Java signature"))!!.plain(false)
                }
            }
        }

        private fun erased(p: TypeParam): Type = when (val bound = p.bounds.firstOrNull()) {
            is ClassType -> if (bound.args.isEmpty()) bound else ClassTypeOf(bound.symbol, bound.args.map { Arg(Variance.STAR, Builtins.anyOrNull) })
            is FlexType -> (bound.lower as? ClassType)?.let { if (it.args.isEmpty()) bound else ClassTypeOf(it.symbol, it.args.map { Arg(Variance.STAR, Builtins.anyOrNull) }) }
                ?: Builtins.anyOrNull
            else -> flexible(Builtins.any, Builtins.anyOrNull)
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
                        while (text[at] != '>') level.add(arg())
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
            return symbol to if (args.size == symbol.params.size) args else emptyList()
        }

        private var lastPart = 0

        private fun arg(): Arg = when (text[at]) {
            '*' -> { at++; Arg(Variance.STAR, Builtins.anyOrNull) }
            '+' -> { at++; Arg(Variance.OUT, type()) }
            '-' -> { at++; Arg(Variance.IN, type()) }
            else -> Arg(Variance.INV, type())
        }

        fun supertype(): ClassType {
            val (symbol, args) = classRef()
            if (symbol.id == "kotlin/Any" && isInterface) return Builtins.any
            val mutable = readOnly[symbol.id]?.let { library.classOrNull(it) } ?: symbol
            return ClassTypeOf(mutable, args.ifEmpty { mutable.params.map { Arg(Variance.INV, erased(it)) } })
        }
    }

    private fun ClassTypeOf(symbol: ClassSymbol, args: List<Arg>): ClassType =
        if (args.isEmpty()) symbol.plain(false) else ClassType(symbol, args, false)

    private fun nullness(type: Type, annotations: List<AnnotationData>?): Type {
        if (annotations == null || type !is FlexType) return type
        for (a in annotations) {
            val name = a.desc.substringAfterLast('/').removeSuffix(";")
            if (name in notNullNames) return within(type, type.lower)
            if (name == "Nullable" || name == "CheckForNull") return flexible(type.lower.with(true), type.upper)
        }
        return type
    }

    /** The type that is known to be [inner] at least, but can still be what the read-only type of [outer] allows. */
    private fun within(outer: Type, inner: Type): Type {
        val upper = (outer as? FlexType)?.upper as? ClassType
        if (upper == null || inner !is ClassType || upper.args.size != inner.args.size) return inner
        val args = inner.args.mapIndexed { i, a -> if (upper.args[i].variance == a.variance) a else Arg(upper.args[i].variance, a.type) }
        return flexible(inner, ClassType(upper.symbol, args, inner.nullable))
    }

    private fun method(m: ClassFileMethod): FunctionSymbol {
        val symbol = FunctionSymbol(m.name)
        val reader = Reader(m.signature ?: m.desc, this.params)
        val params = reader.params()
        val types = reader.methodParams()
        symbol.owner = this
        symbol.origin = Origin.JAVA
        symbol.typeParams = params
        // A generic signature of an enum or inner class constructor leaves out the synthetic parameters.
        val varargs = m.access and Opcodes.ACC_VARARGS != 0
        symbol.params = types.mapIndexed { i, t ->
            val type = nullness(t, m.paramAnnotations[i])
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
        for (a in m.annotations) if (library.isOptInMarker(a.desc)) symbol.optIn = symbol.optIn + a.name
        symbol.isStatic = m.access and Opcodes.ACC_STATIC != 0
        symbol.isPolymorphic = m.access and Opcodes.ACC_NATIVE != 0 && (jvmName == "java/lang/invoke/MethodHandle" || jvmName == "java/lang/invoke/VarHandle") && varargs && types.size == 1
        symbol.jvmOwner = jvmName
        symbol.jvmName = m.name
        symbol.jvmDesc = m.desc
        if (m.name == "<init>") {
            symbol.isConstructor = true
            symbol.result = self
        } else symbol.result = nullness(reader.type(), m.annotations)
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

    /** A Java override does not say what the overridden declaration already does about null. */
    private fun inherit(f: FunctionSymbol): FunctionSymbol {
        if (f.typeParams.isNotEmpty() || (f.params.none { it.type is FlexType } && f.result !is FlexType)) return f
        for (parent in supertypes) {
            val view = substOf(parent)
            for (m in parent.symbol.allFunctions(f.name)) {
                val g = m.symbol
                val subst = substOf(view(m.owner) as ClassType)
                if (!overrides(f, Subst.NONE, g, subst)) continue
                f.params = f.params.mapIndexed { i, p -> Param(p.name, inherit(p.type, g.params[i].type, subst), vararg = p.vararg) }
                f.result = inherit(f.result, g.result, subst)
            }
        }
        return f
    }

    private fun inherit(own: Type, declared: Type, subst: Subst): Type {
        val plain = if (own is FlexType) own.lower else own
        val above = if (declared is FlexType) declared.lower else declared
        val inner = if (plain is ClassType && above is ClassType && plain.args.isNotEmpty() && plain.args.size == above.args.size)
            ClassType(plain.symbol, plain.args.mapIndexed { i, a -> if (a.variance == Variance.STAR || above.args[i].variance == Variance.STAR) a else Arg(a.variance, inherit(a.type, above.args[i].type, subst)) }, plain.nullable)
        else plain
        if (own !is FlexType) return inner
        val seen = subst(declared)
        return when {
            declared is FlexType && !strict(declared) || seen is FlexType && !strict(seen) -> if (inner == plain) own else flexible(inner, within(own, inner).let { if (it is FlexType) it.upper else it }.with(true))
            declared is ParamType && declared.definite -> definite(inner)
            else -> {
                val open = within(own, inner.with(seen.nullable))
                // A Kotlin declaration also says whether the collection is read-only.
                if (open !is FlexType || declared !is ClassType) open else if ((open.upper as ClassType).symbol === declared.symbol) open.upper else open.lower
            }
        }
    }

    /** Whether only the mutability of the type is open. */
    private fun strict(t: FlexType) = !t.upper.nullable || t.lower.nullable

    private fun elementOf(array: Type): Type {
        val type = array.classType!!
        if (type.args.isNotEmpty()) return type.args.single().type
        return library.classOrNull(type.symbol.id.removeSuffix("Array"))!!.plain(false)
    }

    private val methodsByName: Map<String, List<ClassFileMethod>> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        // Private methods can mention classes that the JDK does not show.
        file.methods.filter { it.access and (Opcodes.ACC_SYNTHETIC or Opcodes.ACC_BRIDGE or Opcodes.ACC_PRIVATE) == 0 && it.name != "<clinit>" }.groupBy { it.name }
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
        }.map { method(it).let { f -> if (f.isStatic) f else inherit(f) } }
    }

    /** Whether the class has a body for a member of a Kotlin collection that its Java method, hidden here, stands for. Null if it does not declare one. */
    fun stands(s: CallableSymbol): Boolean? {
        val name = if (s is FunctionSymbol) builtinName(s) ?: s.name else when (s.name) { "keys" -> "keySet"; "entries" -> "entrySet"; else -> s.name }
        val params = (s as? FunctionSymbol)?.params.orEmpty().map { it.type.isClass("kotlin/Int") }
        val m = methodsByName[name].orEmpty().find { m -> m.access and Opcodes.ACC_STATIC == 0 && paramDescs(m.desc).map { it == "I" } == params } ?: return null
        return m.access and Opcodes.ACC_ABSTRACT == 0
    }

    private val collections = setOf("kotlin/collections/MutableList", "kotlin/collections/MutableSet", "kotlin/collections/MutableMap")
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
            val type = plain(Reader(m.signature ?: m.desc, params).let { it.params(); it.methodParams(); it.type() })
            Param(m.name, type, m.hasDefault, vararg = if (m.name == "value" && m.desc.startsWith("()[")) elementOf(type) else null)
        }
        return f
    }

    override fun functions(name: String): List<FunctionSymbol> = load(name).filter { !it.isStatic }
    override fun staticFunctions(name: String): List<FunctionSymbol> {
        val own = load(name).filter { it.isStatic }
        val up = supertypes.filter { !it.symbol.isInterface && it.symbol.origin == Origin.JAVA }.flatMap { it.symbol.staticFunctions(name) }
        return own + up.filter { inherited -> own.none { it.jvmDesc!!.substringBefore(')') == inherited.jvmDesc!!.substringBefore(')') } }
    }

    private val fields: List<PropertySymbol> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        file.fields.filter { it.access and (Opcodes.ACC_SYNTHETIC or Opcodes.ACC_PRIVATE) == 0 }.map { f ->
            PropertySymbol(f.name).also {
                it.optIn = f.annotations.filter { a -> library.isOptInMarker(a.desc) }.map { a -> a.name }
                it.owner = this
                it.origin = Origin.JAVA
                it.visibility = visibility(f.access)
                it.setterVisibility = it.visibility
                it.isVar = f.access and Opcodes.ACC_FINAL == 0
                it.isStatic = f.access and Opcodes.ACC_STATIC != 0
                it.type = nullness(Reader(f.signature ?: f.desc, params).type(), f.annotations)
                    .let { t -> if (f.access and Opcodes.ACC_ENUM != 0) (t as FlexType).lower else t }
                it.hasField = true
                it.fieldStatic = it.isStatic
                it.fieldName = f.name
                it.fieldDesc = f.desc
                it.fieldOwner = jvmName
                it.jvmOwner = jvmName
                it.enumEntry = if (f.access and Opcodes.ACC_ENUM != 0) this else null
                it.constant = if (!it.isStatic || it.isVar) null else when {
                    f.value is Int && f.desc == "Z" -> f.value != 0
                    f.value is Int && f.desc == "C" -> f.value.toChar()
                    f.value is Int && f.desc == "B" -> f.value.toByte()
                    f.value is Int && f.desc == "S" -> f.value.toShort()
                    else -> f.value
                }
            }
        }
    }

    override fun properties(name: String): List<PropertySymbol> = fields.filter { it.name == name && !it.isStatic }
    override fun staticProperties(name: String): List<PropertySymbol> =
        fields.filter { it.name == name && it.isStatic }.ifEmpty { supertypes.filter { it.symbol.origin == Origin.JAVA }.flatMap { it.symbol.staticProperties(name) } }
    override val entries: List<PropertySymbol> get() = fields.filter { it.enumEntry != null }
    override fun nested(name: String): ClassSymbol? = if (name in file.nested) library.classOrNull("$id.$name") else null
    override val companion: ClassSymbol? get() = null
    override val memberNames: Set<String> get() = methodsByName.keys

    /** An interface with one abstract method accepts a lambda. */
    override val functional: Boolean by lazy(LazyThreadSafetyMode.PUBLICATION) { kind == ClassKind.INTERFACE && single(this) != null }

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
