package org.jetbrains.kotlin.direct

/** A class of the module. Its header resolves on first use, its bodies only when the module is compiled. */
class SourceClass(
    id: String, val file: SourceFile, val node: Int, override val outer: ClassSymbol?, val outside: Scope, override val jvmName: String,
    /** The body a local class or an anonymous object is declared in. */
    val home: Frame? = null,
) : ClassSymbol(id, Origin.SOURCE) {
    private val ast = file.ast
    private val module = file.module
    private val modifiers = ast.child(node, MODIFIER_LIST)
    private fun has(keyword: Int) = ast.has(modifiers, keyword)
    val anonymous = ast.parent(node).let { it >= 0 && ast.kind(it) == OBJECT_LITERAL }

    override val kind: ClassKind = when {
        ast.kind(node) == ENUM_ENTRY -> ClassKind.ENUM_ENTRY
        ast.kind(node) == OBJECT_DECLARATION -> if (anonymous) ClassKind.CLASS else ClassKind.OBJECT
        ast.has(node, KW_INTERFACE) -> ClassKind.INTERFACE
        has(KW_ENUM) -> ClassKind.ENUM
        has(KW_ANNOTATION) -> ClassKind.ANNOTATION
        else -> ClassKind.CLASS
    }
    override val modality: Modality = when {
        kind == ClassKind.INTERFACE -> if (has(KW_SEALED)) Modality.SEALED else Modality.ABSTRACT
        has(KW_SEALED) -> Modality.SEALED
        has(KW_ABSTRACT) -> Modality.ABSTRACT
        has(KW_OPEN) -> Modality.OPEN
        kind == ClassKind.ENUM && ast.children(ast.child(node, CLASS_BODY), ENUM_ENTRY).any { ast.has(it, CLASS_BODY) } -> Modality.OPEN
        else -> Modality.FINAL
    }
    override val visibility: Visibility = if (home != null) Visibility.LOCAL else module.visibility(ast, node)
    override val inner: Boolean = has(KW_INNER)
    override val data: Boolean = has(KW_DATA)

    /** Whether `expect` declares the class or one around it, so that another class stands behind it. */
    val isExpect: Boolean = has(KW_EXPECT) || (outer as? SourceClass)?.isExpect == true
    val isActual: Boolean = has(KW_ACTUAL)

    /** The class behind an `expect` class, for one of a source set that sees both. The names of the first mean the second. */
    val stand: ClassSymbol? by lazy(LazyThreadSafetyMode.NONE) {
        if (!isExpect) null
        else if (outer != null) (outer as SourceClass).stand?.let { it.nested(name) ?: decline("expect member without actual") }
        else module.standing(id)
    }

    /** The JVM knows the class as a record. */
    val record: Boolean by lazy(LazyThreadSafetyMode.NONE) { data && ast.children(ast.child(node, MODIFIER_LIST), ANNOTATION_ENTRY).any { annotationName(ast, it) == "JvmRecord" } }
    override val value: Boolean = has(KW_VALUE) || has(KW_INLINE)
    val isInlineClass: Boolean = has(KW_INLINE)
    override val companionObject: Boolean = has(KW_COMPANION)
    val isLocal: Boolean get() = home != null || kind == ClassKind.ENUM_ENTRY || (outer as SourceClass?)?.isLocal == true
    /** No other code can name the class. An enum entry shows only through its enum. */
    val nameless: Boolean get() = home != null || (outer as SourceClass?)?.let { it.nameless || it.kind == ClassKind.ENUM_ENTRY } == true
    val declaredFun: Boolean = has(KW_FUN)
    override val functional: Boolean get() = declaredFun

    /** Whether the source annotates the class for the serialization plugin, and whether it names a serializer. */
    val serializable: Boolean
    val offersSerializer: Boolean

    init {
        val note = if (!module.options.serialization) null else ast.children(modifiers, ANNOTATION_ENTRY).find { file.serialName(it) == "Serializable" }
        serializable = note != null
        offersSerializer = note != null && (kind == ClassKind.CLASS || kind == ClassKind.OBJECT || kind == ClassKind.ENUM ||
            kind == ClassKind.INTERFACE && (modality == Modality.SEALED || ast.has(ast.child(note, VALUE_ARGUMENT_LIST), VALUE_ARGUMENT)))
        if (serializable && (home != null || companionObject || outer != null && inner)) decline("serializable class that is local or inner")
        ast.each(modifiers) {
            when (ast.kind(it)) {
                KW_INLINE -> if (has(KW_VALUE)) decline("inline value class")
                KW_EXPECT, KW_ACTUAL -> if (module.fragment == null || home != null || has(KW_EXPECT) && has(KW_ACTUAL)) decline("expect or actual")
                KW_EXTERNAL -> decline("external")
                ANNOTATION_ENTRY -> Unit
                CONTEXT_PARAMETER_LIST, CONTEXT_RECEIVER_LIST -> decline("context parameters")
            }
        }
    }

    override val published: Boolean by lazy(LazyThreadSafetyMode.NONE) { module.published(file, node, outside) }
    val otherDefaults: Boolean by lazy(LazyThreadSafetyMode.PUBLICATION) { node >= 0 && module.otherDefaults(file, node, outside) }
    override val optIn: List<String> by lazy(LazyThreadSafetyMode.NONE) { module.markers(file, node, outside) + outer?.optIn.orEmpty() }
    override val subclassOptIn: List<String> by lazy(LazyThreadSafetyMode.NONE) { module.subclassMarkers(file, node, outside) }

    /** Whether the node [n] of the file is in the class. */
    fun isAround(n: Int): Boolean { var at = n; while (at > node) at = ast.parent(at); return at == node }
    override val ownScopeMarkers: List<String> by lazy(LazyThreadSafetyMode.NONE) { module.scopeMarkers(file, node, outside) }

    private var holding = false
    override val underlying: Type? by lazy(LazyThreadSafetyMode.NONE) {
        if (!value) return@lazy null
        if (holding) decline("value class that holds itself")
        holding = true
        val t = primary?.params?.singleOrNull()?.type ?: decline("value class with several fields")
        valueType(t)?.symbol?.underlying
        holding = false
        t
    }
    override val underlyingName: String? get() = if (value) ast.name(primaryParams.singleOrNull() ?: decline("value class with several fields")) else null

    // ---- resolved bodies ----

    /** Field initializers and init blocks in source order, over the parameters of the primary constructor. */
    var initFrame: Frame? = null
    var superCall: New? = null
    var staticFrame: Frame? = null
    var localName: String? = null

    var notes: List<Note> = emptyList()
        get() {
            reader?.let { reader = null; it() }
            return field
        }

    /** Finds the [notes] when something asks for them, where not every class has them from the start. */
    internal var reader: (() -> Unit)? = null
    override val restrictsSuspension: Boolean get() = notes.any { it.id == "kotlin/coroutines/RestrictsSuspension" }

    /** What an annotation class tells Java about itself. */
    var javaNotes: List<Note> = emptyList()

    /** Whether a companion keeps its state in fields of the class around it. An interface only has room for the ones that all can see. */
    val movesFields: Boolean by lazy(LazyThreadSafetyMode.PUBLICATION) {
        companionObject && (!outer!!.isInterface || delegates.isEmpty() && allDeclaredProperties.isNotEmpty() && allDeclaredProperties.all { it.jvmField && !it.isVar && it.visibility == Visibility.PUBLIC && it.modality == Modality.FINAL })
    }

    /** What the class says that holds the repetitions of an annotation, if the compiler has to add it. */
    var container: List<Note>? = null

    /** The fields behind `by` supertypes. */
    val delegates = ArrayList<Pair<ClassType, PropertySymbol>>()

    /** A local class that uses the instance its declaration runs in. */
    var needsThis = false

    /** The type parameters without those of the outer classes. */
    val declaredParams: List<TypeParam> get() = own
    private val own: List<TypeParam> by lazy(LazyThreadSafetyMode.NONE) { module.typeParams(file, node, outside).onEach { it.owner = this } }

    /** An inner class sees its outer parameters. So does a local class, but through its scope and without arguments. */
    override val params: List<TypeParam> by lazy(LazyThreadSafetyMode.NONE) { if (inner) own + (outer ?: decline("inner class of a function")).params else own }

    /** Where supertypes and constructor headers resolve: inside the outer class, without this class's members. */
    val header: Scope by lazy(LazyThreadSafetyMode.NONE) { if (own.isEmpty()) outside else ParamScope(own, outside) }
    val inside: ClassScope by lazy(LazyThreadSafetyMode.NONE) { ClassScope(this, header) }
    var resolving = false
        private set

    val superEntries: List<Int> = ArrayList<Int>().also { list ->
        ast.each(ast.child(node, SUPER_TYPE_LIST)) { list.add(it) }
    }

    override val supertypes: List<ClassType> by lazy(LazyThreadSafetyMode.NONE) {
        if (resolving) decline("cyclic hierarchy")
        resolving = true
        val list = ArrayList<ClassType>()
        when (kind) {
            ClassKind.ENUM_ENTRY -> list.add(outer!!.self)
            ClassKind.ENUM -> list.add(ClassType(module.library.classOrNull("kotlin/Enum")!!, listOf(Arg(Variance.INV, self)), false))
            ClassKind.ANNOTATION -> list.add(module.library.classOrNull("kotlin/Annotation")!!.plain(false))
            else -> Unit
        }
        for (entry in superEntries) {
            val n = if (ast.kind(entry) == SUPER_TYPE_CALL_ENTRY) ast.child(ast.child(entry, CONSTRUCTOR_CALLEE), TYPE_REFERENCE) else ast.child(entry, TYPE_REFERENCE)
            val type = module.typeOf(file, n, header)
            if (type !is ClassType || type.nullable || type.args.any { it.variance != Variance.INV }) decline("supertype")
            if (type.symbol.isInterface && ast.kind(entry) == SUPER_TYPE_CALL_ENTRY) decline("constructor call of an interface")
            if (type.symbol is FunctionClass && (type.ext || type.contexts > 0)) decline("extension function supertype")
            if (type.symbol.id == RECORD) decline("record as a supertype")
            list.add(type)
        }
        if (record) list.add(0, (module.library.classOrNull(RECORD) ?: decline("record without its superclass")).plain(false))
        resolving = false
        checkSupertypes(list)
        if (list.none { !it.symbol.isInterface }) { implicitAny = true; list.add(0, Builtins.any) }
        list
    }

    /** The supertypes behind `by`. */
    val delegated: List<ClassType> by lazy(LazyThreadSafetyMode.NONE) {
        superEntries.filter { ast.kind(it) == DELEGATED_SUPER_TYPE_ENTRY }.map { module.typeOf(file, ast.child(it, TYPE_REFERENCE), header) as ClassType }
    }

    /** The first supertype is `Any`, which the source does not say. */
    var implicitAny = false
        private set

    private fun checkSupertypes(list: List<ClassType>) {
        if (list.mapTo(HashSet()) { it.symbol }.size != list.size) decline("supertype appears twice")
        val classes = list.filter { !it.symbol.isInterface }
        if (classes.size > 1) decline("several superclasses")
        for (t in list) {
            val s = t.symbol
            if (kind == ClassKind.ENUM_ENTRY || s.id == "kotlin/Enum" && kind == ClassKind.ENUM && t.args[0].type == self) continue
            if (s.id == "kotlin/Enum") decline("supertype kind")
            if (s.isObject || s.kind == ClassKind.ENUM || s.kind == ClassKind.ANNOTATION) decline("supertype kind")
            if (!s.isInterface && s.modality == Modality.FINAL) decline("final supertype")
            if (kind == ClassKind.INTERFACE && !s.isInterface) decline("interface with a superclass")
            if (kind == ClassKind.OBJECT && s.inner) decline("supertype kind")
            // An `expect` class extends the `expect` one, which the view of its own source set checks.
            if (s.modality == Modality.SEALED && !(isExpect && s is SourceClass && s.isActual) && (s !is SourceClass || s.file.fragment !== file.fragment || s.pack != pack || home != null || generateSequence(outer) { it.outer }.any { it.kind == ClassKind.ENUM_ENTRY })) decline("sealed supertype")
            if (s is SourceClass && s.isInterface == isInterface && s.home == null && visibility != Visibility.LOCAL && !seen(s.visibility, s.outer).covers(seen(visibility, outer))) decline("exposed supertype")
        }
    }

    /** Computes what the header and the members tell on demand. */
    fun settle() {
        for (p in params) p.bounds
        header; inside; staticInside; companion; published; optIn; subclassOptIn; ownScopeMarkers; underlying; sealedInheritors; self; ancestry; delegated
        for (a in aliases.values) a.target
        for (s in allDeclaredFunctions + allDeclaredProperties + constructors) s.typeParams.forEach { it.bounds }
        for (e in entries) entryClasses[e.name]?.settle()
    }

    private val body = ast.child(node, CLASS_BODY)
    val primaryNode = ast.child(node, PRIMARY_CONSTRUCTOR)
    private val nestedClasses = LinkedHashMap<String, SourceClass>()
    val initializers = ArrayList<Int>()

    init {
        ast.each(body) { n ->
            val kind = ast.kind(n)
            if (kind == CLASS || kind == OBJECT_DECLARATION || kind == ENUM_ENTRY && ast.has(n, CLASS_BODY)) {
                val name = ast.name(n).ifEmpty { if (ast.modifier(n, KW_COMPANION)) "Companion" else decline("nameless class") }
                if (kind == ENUM_ENTRY) return@each
                if (home != null && !ast.modifier(n, KW_INNER)) decline("nested class in a local class")
                val c = SourceClass("$id.$name", file, n, this, LazyClassScope(this, ast.modifier(n, KW_INNER)), "$jvmName\$${Parentheses.hide(name)}", home)
                if (nestedClasses.put(name, c) != null) decline("redeclaration")
            }
        }
        if (offersSerializer && !isObject && nestedClasses.values.none { it.companionObject }) {
            val c = SourceClass("$id.Companion", file, ast.companion(node), this, LazyClassScope(this, false), "$jvmName\$Companion")
            if (nestedClasses.put("Companion", c) != null) decline("redeclaration")
        }
    }

    /** Delays the class scope, because the scope of a nested class exists before the outer header resolves. */
    private class LazyClassScope(private val c: SourceClass, private val inner: Boolean) : Scope(null) {
        override val parent: Scope get() = if (inner) c.inside else c.staticInside
    }

    /** The class without an instance: its type parameters are out of reach. */
    val staticInside: ClassScope by lazy(LazyThreadSafetyMode.NONE) { ClassScope(this, outside, static = true) }

    override fun nested(name: String): ClassSymbol? = nestedClasses[name]
    val nestedList: Collection<SourceClass> get() = nestedClasses.values
    override fun alias(name: String): AliasSymbol? = aliases[name]

    /** The aliases that the class declares, by name. They cannot use the type parameters of the class. */
    val aliases: Map<String, AliasSymbol> by lazy(LazyThreadSafetyMode.NONE) {
        val nodes = ast.children(body, TYPEALIAS)
        if (nodes.isNotEmpty() && (anonymous || kind == ClassKind.ENUM_ENTRY)) decline("alias in a local class")
        if (isInterface && nodes.any { ast.modifier(it, KW_INTERNAL) || ast.modifier(it, KW_PROTECTED) }) decline("interface member modifier")
        if (nodes.isEmpty()) return@lazy emptyMap()
        val result = LinkedHashMap<String, AliasSymbol>()
        for (n in nodes) {
            val alias = module.alias(file, n, id + ".", staticInside).also { it.owner = this }
            if (ast.name(n) in nestedClasses || result.put(ast.name(n), alias) != null) decline("redeclaration")
        }
        result
    }

    /** The class and all that are nested in it. */
    val within: List<SourceClass> get() = listOf(this) + nestedList.flatMap { it.within }
    override val companion: ClassSymbol? by lazy(LazyThreadSafetyMode.NONE) { nestedClasses.values.find { it.companionObject } }

    val primaryParams: List<Int> = ast.children(ast.child(primaryNode, VALUE_PARAMETER_LIST), VALUE_PARAMETER)

    override val constructors: List<FunctionSymbol> by lazy(LazyThreadSafetyMode.NONE) {
        if (kind == ClassKind.INTERFACE) return@lazy emptyList()
        val result = ArrayList<FunctionSymbol>()
        val secondary = ast.children(body, SECONDARY_CONSTRUCTOR)
        if (primaryNode >= 0 || secondary.isEmpty() && !(isExpect && kind == ClassKind.CLASS)) result.add(constructor(primaryNode, primaryParams, true))
        for (n in secondary) result.add(constructor(n, ast.children(ast.child(n, VALUE_PARAMETER_LIST), VALUE_PARAMETER), false))
        result
    }

    val primary: FunctionSymbol? get() = constructors.firstOrNull { it.primary }

    private fun constructor(n: Int, nodes: List<Int>, primary: Boolean): FunctionSymbol {
        val f = FunctionSymbol("<init>")
        f.owner = this
        f.file = file
        f.node = n
        f.isConstructor = true
        f.primary = primary
        f.isExpect = isExpect
        f.isActual = n >= 0 && ast.modifier(n, KW_ACTUAL)
        if (f.isActual && module.fragment == null) decline("expect or actual")
        f.jvmOwner = jvmName
        f.result = self
        f.scope = header
        if (n >= 0 && (kind == ClassKind.ENUM && (ast.modifier(n, KW_PUBLIC) || ast.modifier(n, KW_INTERNAL) || ast.modifier(n, KW_PROTECTED)) ||
                modality == Modality.SEALED && (ast.modifier(n, KW_PUBLIC) || ast.modifier(n, KW_INTERNAL)))) decline("constructor visibility")
        f.params = module.constructorParams(file, nodes, if (kind == ClassKind.ENUM) header else ClassScope(this, header, static = true))
        f.visibility = when {
            kind == ClassKind.ENUM || kind == ClassKind.OBJECT -> Visibility.PRIVATE
            n >= 0 && (ast.modifier(n, KW_PRIVATE) || ast.modifier(n, KW_PROTECTED) || ast.modifier(n, KW_INTERNAL) || ast.modifier(n, KW_PUBLIC)) -> module.visibility(ast, n)
            modality == Modality.SEALED -> Visibility.PROTECTED
            else -> Visibility.PUBLIC
        }
        f.published = n >= 0 && module.published(file, n, outside)
        f.hidden = n >= 0 && module.hidden(ast, n)
        return f
    }

    private val propertyList = ArrayList<PropertySymbol>()
    private val functionList = ArrayList<FunctionSymbol>()
    val allDeclaredProperties: List<PropertySymbol> get() { members(); return propertyList }
    val allDeclaredFunctions: List<FunctionSymbol> get() { members(); return functionList }

    /** The functions of the source, and those that give composable ones their defaults. */
    val writtenFunctions: List<FunctionSymbol> get() = allDeclaredFunctions.let { all -> if (all.none { it.defaultsApart }) all else all + all.filter { it.defaultsApart }.map(::defaultsOf) }
    private var membersBuilt = false
    private val functionTable = HashMap<String, ArrayList<FunctionSymbol>>()
    private val propertyTable = HashMap<String, ArrayList<PropertySymbol>>()

    private fun members() {
        if (membersBuilt) return
        membersBuilt = true
        if (primaryParams.isNotEmpty()) for ((i, n) in primaryParams.withIndex()) {
            if (!ast.has(n, KW_VAL) && !ast.has(n, KW_VAR)) continue
            val param = (primary ?: decline("constructor of an interface")).params[i]
            val p = PropertySymbol(param.name)
            p.owner = this
            p.file = file
            p.node = n
            p.pack = pack
            p.param = param
            p.type = module.declaredType(file, ast.child(n, TYPE_REFERENCE), if (kind == ClassKind.ENUM) header else ClassScope(this, header, static = true)).let { if (param.vararg == null) it else param.type }
            p.isVar = ast.has(n, KW_VAR)
            p.isOverride = ast.modifier(n, KW_OVERRIDE)
            p.isExpect = isExpect
            p.isActual = ast.modifier(n, KW_ACTUAL)
            if (p.isActual && module.fragment == null) decline("expect or actual")
            p.visibility = module.visibility(ast, n)
            p.hidden = module.hidden(ast, n)
            p.modality = module.modality(ast, n, this, true)
            if (p.isOverride && !ast.modifier(n, KW_PUBLIC) && p.visibility == Visibility.PUBLIC)
                supertypes.firstNotNullOfOrNull { it.symbol.allProperties(p.name).firstOrNull() }?.let { p.visibility = it.symbol.visibility }
            p.setterVisibility = p.visibility
            p.hasField = kind != ClassKind.ANNOTATION
            p.scope = inside
            val notes = module.annotations(ast, n)
            module.annotate(p, ast, n)
            if ("JvmName" in notes) decline("JVM annotation")
            if (kind == ClassKind.ANNOTATION) { p.jvmOwner = jvmName; p.getter = Accessor(module.givenName(p, setter = false) ?: p.name, annotationDesc(p.type)) } else module.names(p, jvmName)
            add(p)
        }
        val entries = ast.children(body, ENUM_ENTRY)
        if (entries.isNotEmpty() && kind != ClassKind.ENUM) decline("enum entry outside an enum")
        ast.each(body) { n ->
            when (ast.kind(n)) {
                FUNCTION -> add(module.function(file, n, this, inside))
                PROPERTY -> {
                    val p = module.property(file, n, this, inside)
                    add(p)
                    if (p.hasField || p.delegated || p.explicitField) initializers.add(n)
                }
                CLASS_INITIALIZER -> { if (ast.has(n, MODIFIER_LIST)) decline("modifier of an initializer"); initializers.add(n) }
                CLASS, OBJECT_DECLARATION, ENUM_ENTRY, SECONDARY_CONSTRUCTOR, MODIFIER_LIST, TYPEALIAS -> Unit
                else -> decline("member ${kindNames[ast.kind(n)]}")
            }
        }
        if (data) dataMembers()
        poko = Poko.of(this, outside)?.also(::pokoMembers)
        if (value) valueMembers()
        if (kind == ClassKind.ENUM) enumMembers()
        if (offersSerializer && isObject) serializer(this)
        else if (companionObject) (outer as SourceClass).let { if (it.offersSerializer) serializer(it) }
    }

    /** The function that hands out the serializer of [c], given those for its type parameters. */
    private fun serializer(c: SourceClass) {
        val of = module.library.classOrNull(KSERIALIZER) ?: decline("no serialization library")
        fun serializer(t: Type) = ClassType(of, listOf(Arg(Variance.INV, t)), false)
        val own = c.params.map { p -> TypeParam(p.name, Variance.INV).also { it.bounds = listOf(Builtins.anyOrNull) } }
        val self = if (own.isEmpty()) c.self else ClassType(c, own.map { Arg(Variance.INV, it.type) }, false)
        val f = synthetic("serializer", serializer(self), own.mapIndexed { i, p -> Param("typeSerial$i", serializer(p.type)) }, SERIALIZER)
        f.typeParams = own.onEach { it.owner = f }
        add(f)
    }

    private fun add(p: PropertySymbol) {
        val list = propertyTable.getOrPut(p.name) { ArrayList(1) }
        if (list.any { overridesProperty(it, Subst.NONE, p, Subst.NONE) }) decline("redeclaration")
        list.add(p)
        propertyList.add(p)
    }

    private fun add(f: FunctionSymbol) {
        val list = functionTable.getOrPut(f.name) { ArrayList(1) }
        if (list.any { overrides(it, Subst.NONE, f, Subst.NONE) }) decline("conflicting overloads")
        list.add(f)
        functionList.add(f)
    }

    private fun synthetic(name: String, result: Type, params: List<Param>, intrinsic: String, static: Boolean = false): FunctionSymbol {
        val f = FunctionSymbol(name)
        f.owner = this
        f.file = file
        f.jvmOwner = jvmName
        f.params = params
        f.result = result
        f.intrinsic = intrinsic
        f.isStatic = static
        return f
    }

    val statics = ArrayList<FunctionSymbol>()

    /** What the plugin for Poko does for the class. */
    internal var poko: Poko? = null
        private set

    private fun pokoMembers(poko: Poko) {
        for (name in poko.missing { functionTable[it].orEmpty() }) add(when (name) {
            "equals" -> synthetic(name, Builtins.boolean, listOf(Param("other", Builtins.anyOrNull)), "poko:equals").also { it.isOperator = true }
            "hashCode" -> synthetic(name, Builtins.int, emptyList(), "poko:hashCode")
            else -> synthetic(name, Builtins.string, emptyList(), "poko:toString")
        }.also { it.isOverride = true; it.modality = Modality.OPEN; it.returnStatus = org.jetbrains.kotlin.metadata.ProtoBuf.ReturnValueStatus.UNSPECIFIED })
    }

    private fun dataMembers() {
        if (!isObject) dataFields()
        fun explicit(name: String, count: Int): Boolean {
            val own = functionTable[name].orEmpty().any { it.params.size == count && it.receiver == null }
            val above = !own && supertypes.any { t -> t.symbol.allFunctions(name).any { it.symbol.modality == Modality.FINAL && it.symbol.params.size == count } }
            if (isObject && name != "toString" && (own || above)) decline("equality of a data object")
            return own || above
        }
        if (!explicit("toString", 0)) add(synthetic("toString", Builtins.string, emptyList(), "data:toString").also { it.isOverride = true; it.modality = Modality.OPEN })
        if (!explicit("hashCode", 0)) add(synthetic("hashCode", Builtins.int, emptyList(), "data:hashCode").also { it.isOverride = true; it.modality = Modality.OPEN })
        if (isObject) explicit("equals", 1)
        if (functionTable["equals"].orEmpty().none { it.params.size == 1 && it.params[0].type == Builtins.anyOrNull } && !explicitFinal("equals"))
            add(synthetic("equals", Builtins.boolean, listOf(Param("other", Builtins.anyOrNull)), "data:equals").also { it.isOverride = true; it.modality = Modality.OPEN; it.isOperator = true })
    }

    private fun dataFields() {
        if (primaryParams.isEmpty() || primaryParams.any { !ast.has(it, KW_VAL) && !ast.has(it, KW_VAR) }) decline("data class parameters")
        val fields = primary!!.params
        fields.forEachIndexed { i, p ->
            val f = synthetic("component${i + 1}", p.type, emptyList(), "data:component$i")
            f.isOperator = true
            f.visibility = propertyList[i].visibility
            if (f.visibility == Visibility.INTERNAL) f.jvmName = f.name + "\$" + sanitize(module.name)
            f.isOverride = supertypes.any { t -> t.symbol.allFunctions(f.name).any { it.symbol.params.isEmpty() && it.symbol.receiver == null && it.symbol.visibility != Visibility.PRIVATE } }
            if (functionTable["component${i + 1}"]?.any { it.params.isEmpty() } == true) decline("conflicting overloads")
            add(f)
        }
        val copy = synthetic("copy", self, fields.map { Param(it.name, it.type, default = true, vararg = null) }, "data:copy")
        // Everyone sees the copy of a hidden constructor, unless the class asks for the rule of later versions.
        val asks = ast.children(ast.child(node, MODIFIER_LIST), ANNOTATION_ENTRY).mapNotNull { module.annotationClass(file, it, outside)?.id }
        if ("kotlin/ConsistentCopyVisibility" in asks || module.options.hidesCopies && "kotlin/ExposedCopyVisibility" !in asks) copy.visibility = primary!!.visibility
        if (copy.visibility == Visibility.INTERNAL) copy.jvmName = "copy\$" + sanitize(module.name)
        add(copy)
    }

    private fun valueMembers() {
        fun own(name: String, count: Int) = functionTable[name].orEmpty().any { it.params.size == count && it.receiver == null }
        if (!own("toString", 0)) add(synthetic("toString", Builtins.string, emptyList(), "value:toString").also { it.isOverride = true; it.modality = Modality.OPEN })
        if (!own("hashCode", 0)) add(synthetic("hashCode", Builtins.int, emptyList(), "value:hashCode").also { it.isOverride = true; it.modality = Modality.OPEN })
        if (own("equals", 1)) decline("equality of a value class")
        add(synthetic("equals", Builtins.boolean, listOf(Param("other", Builtins.anyOrNull)), "value:equals").also { it.isOverride = true; it.modality = Modality.OPEN; it.isOperator = true })
    }

    private fun explicitFinal(name: String) = supertypes.any { t -> t.symbol.allFunctions(name).any { it.symbol.modality == Modality.FINAL } }

    private fun enumMembers() {
        statics.add(synthetic("values", Builtins.array(self), emptyList(), "enum:values", static = true))
        statics.add(synthetic("valueOf", self, listOf(Param("value", Builtins.string)), "enum:valueOf", static = true))
        val list = PropertySymbol("entries")
        list.owner = this
        list.file = file
        list.type = ClassType(module.library.classOrNull("kotlin/enums/EnumEntries")!!, listOf(Arg(Variance.INV, self)), false)
        list.isStatic = true
        list.jvmOwner = jvmName
        list.getter = Accessor("getEntries", null)
        staticEntries = list
    }

    private var staticEntries: PropertySymbol? = null

    override fun functions(name: String): List<FunctionSymbol> { members(); return functionTable[name].orEmpty() }
    override fun properties(name: String): List<PropertySymbol> { members(); return propertyTable[name].orEmpty() }
    override fun staticFunctions(name: String): List<FunctionSymbol> { members(); return statics.filter { it.name == name } }
    override fun staticProperties(name: String): List<PropertySymbol> {
        members()
        entries.find { it.name == name }?.let { return listOf(it) }
        return listOfNotNull(staticEntries).filter { it.name == name }
    }
    override val memberNames: Set<String> get() { members(); return functionTable.keys + propertyTable.keys }

    /** The classes of the entries that have a body, by entry name. */
    val entryClasses = HashMap<String, SourceClass>()
    override val entries: List<PropertySymbol> by lazy(LazyThreadSafetyMode.NONE) {
        if (kind != ClassKind.ENUM) return@lazy emptyList()
        ast.children(body, ENUM_ENTRY).map { n ->
            val entry = ast.name(n)
            if (ast.has(n, CLASS_BODY)) entryClasses[entry] = SourceClass("$id.$entry", file, n, this, staticInside, "$jvmName\$${Parentheses.hide(entry)}")
            PropertySymbol(entry).also {
                it.owner = this
                it.file = file
                it.node = n
                it.type = self
                it.isStatic = true
                it.hasField = true
                it.fieldStatic = true
                it.fieldName = entry
                it.fieldOwner = jvmName
                it.jvmOwner = jvmName
                it.enumEntry = this
            }
        }.also { list -> if (list.mapTo(HashSet()) { it.name }.size != list.size) decline("redeclaration") }
    }

    override val sealedInheritors: List<ClassSymbol>? by lazy(LazyThreadSafetyMode.NONE) {
        if (modality != Modality.SEALED) null else module.inheritors[this].orEmpty()
    }
}

internal fun Module.constructorParams(file: SourceFile, nodes: List<Int>, scope: Scope): List<Param> {
    val ast = file.ast
    val params = nodes.map { n ->
        val type = typeOf(file, ast.child(n, TYPE_REFERENCE), scope)
        val vararg = ast.modifier(n, KW_VARARG)
        Param(ast.name(n), if (vararg) arrayOf(type) else type, ast.has(n, EQ), if (vararg) type else null).also { it.node = n }
    }
    if (params.mapTo(HashSet()) { it.name }.size != params.size) decline("redeclaration")
    if (params.count { it.vararg != null } > 1) decline("several varargs")
    if (params.any { p -> p.vararg?.classType?.symbol.let { it != null && it.value && it.id !in unsignedIntegers } }) decline("vararg of a value class")
    return params
}

internal fun Module.allClasses(): List<SourceClass> = files.flatMap { it.allClasses() }

internal fun SourceFile.allClasses(): List<SourceClass> {
    val result = ArrayList<SourceClass>()
    fun visit(c: SourceClass) {
        result.add(c)
        c.nestedList.forEach(::visit)
        if (c.entries.isNotEmpty()) for (k in c.entryClasses.values) k.nestedList.forEach(::visit)
    }
    classes.forEach(::visit)
    return result
}
