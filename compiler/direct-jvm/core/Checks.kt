package org.jetbrains.kotlin.direct

/** How many parameters the operators have that take a fixed number. */
internal val operators = mapOf(
    "unaryPlus" to 0, "unaryMinus" to 0, "not" to 0, "inc" to 0, "dec" to 0, "iterator" to 0, "hasNext" to 0, "next" to 0,
    "plus" to 1, "minus" to 1, "times" to 1, "div" to 1, "rem" to 1, "rangeTo" to 1, "rangeUntil" to 1, "contains" to 1, "compareTo" to 1, "equals" to 1,
    "plusAssign" to 1, "minusAssign" to 1, "timesAssign" to 1, "divAssign" to 1, "remAssign" to 1, "getValue" to 2, "setValue" to 3, "provideDelegate" to 2,
)

/**
 * Rules of the language that resolving a program does not run into. A program
 * that breaks one is declined, so that K2 can report it.
 */
class Checks(private val module: Module) {
    private val infer = Infer()

    // ---- modifiers ----

    private val functionModifiers = KindSet(KW_PRIVATE, KW_PROTECTED, KW_INTERNAL, KW_PUBLIC, KW_OPEN, KW_FINAL, KW_ABSTRACT, KW_OVERRIDE, KW_OPERATOR, KW_INFIX, KW_INLINE, KW_TAILREC, KW_EXTERNAL, KW_SUSPEND, KW_EXPECT, KW_ACTUAL)
    private val propertyModifiers = KindSet(KW_PRIVATE, KW_PROTECTED, KW_INTERNAL, KW_PUBLIC, KW_OPEN, KW_FINAL, KW_ABSTRACT, KW_OVERRIDE, KW_CONST, KW_LATEINIT, KW_INLINE, KW_EXPECT, KW_ACTUAL)
    private val classModifiers = KindSet(KW_PRIVATE, KW_PROTECTED, KW_INTERNAL, KW_PUBLIC, KW_OPEN, KW_FINAL, KW_ABSTRACT, KW_SEALED, KW_DATA, KW_INNER, KW_ENUM, KW_FUN, KW_COMPANION, KW_VALUE, KW_INLINE, KW_ANNOTATION, KW_EXPECT, KW_ACTUAL)
    private val visibilities = KindSet(KW_PRIVATE, KW_PROTECTED, KW_INTERNAL, KW_PUBLIC)
    private val classParameterModifiers = KindSet(KW_PRIVATE, KW_PROTECTED, KW_INTERNAL, KW_PUBLIC, KW_OVERRIDE, KW_OPEN, KW_FINAL, KW_VARARG, KW_ACTUAL)
    private val parameterModifiers = KindSet(KW_VARARG, KW_NOINLINE, KW_CROSSINLINE)
    private val localModifiers = KindSet(KW_OPERATOR, KW_INFIX, KW_TAILREC, KW_SUSPEND)
    private val setterParameterModifiers = KindSet(KW_VARARG)
    private val inheritance = KindSet(KW_FINAL, KW_OPEN, KW_ABSTRACT, KW_SEALED)

    private fun modifiers(ast: Ast, n: Int, allowed: KindSet): KindSet {
        val seen = KindSet()
        ast.each(ast.child(n, MODIFIER_LIST)) {
            val kind = ast.kind(it)
            if (kind == ANNOTATION_ENTRY || kind == CONTEXT_PARAMETER_LIST) return@each
            if (kind !in allowed || !seen.add(kind)) decline("modifier")
        }
        if (seen.common(visibilities) > 1 || seen.common(inheritance) > 1) decline("incompatible modifiers")
        if (KW_EXPECT in seen && KW_ACTUAL in seen) decline("expect and actual")
        return seen
    }

    // ---- explicit API ----

    /** Refuses a declaration that other modules see but that does not say who can see it, if the module has to. Returns whether they see it. */
    private fun explicit(ast: Ast, n: Int, visibility: Visibility, published: Boolean, c: SourceClass?, said: Boolean = false): Boolean {
        if (!module.options.explicitApi || c?.isLocal == true || c?.anonymous == true) return false
        val around = if (c == null) Seen.EVERYBODY else effective(c)
        if (!around.isApi || !around.of(if (published && visibility == Visibility.INTERNAL) Visibility.PUBLIC else visibility, c).isApi) return false
        val list = ast.child(n, MODIFIER_LIST)
        if (!said && visibilities.none { ast.has(list, it) }) decline("public declaration without a visibility")
        return true
    }

    /** Refuses a function or property for other modules that leaves its type to the compiler. */
    private fun explicitType(ast: Ast, n: Int) {
        val colon = ast.child(n, COLON)
        if (colon < 0) decline("public declaration without a type")
    }

    // ---- classes ----

    fun header(c: SourceClass) {
        val ast = c.file.ast
        val m = if (c.kind == ClassKind.ENUM_ENTRY) KindSet() else modifiers(ast, c.node, classModifiers)
        if (module.options.progressive && KW_INLINE in m) decline("inline class")
        if (!c.isLocal && !c.anonymous && c.kind != ClassKind.ENUM_ENTRY && !ast.isAdded(c.node)) explicit(ast, c.node, c.visibility, c.published, c.outer as SourceClass?)
        for (f in c.constructors) if (!f.primary && !c.isLocal) explicit(ast, f.node, f.visibility, f.published, c, c.modality == Modality.SEALED)
        if (c.isExpect) expected(c, m)
        cycle(c)
        expansive(c)
        finite(c)
        if (c.ancestry.keys.filterIsInstance<FunctionClass>().distinctBy { it.suspends }.size > 1) decline("suspend and other function supertypes")
        val outer = c.outer as SourceClass?
        if (c.home != null && (c.isInterface || c.kind == ClassKind.ENUM || KW_SEALED in m)) decline("local class kind")
        if (KW_PROTECTED in m && (outer == null || outer.isInterface)) decline("protected outside a class")
        if (KW_INNER in m && (outer == null && c.home == null || outer != null && (outer.isInterface || outer.isObject) || c.isInterface || c.isObject || c.kind == ClassKind.ENUM || c.data && false)) decline("inner modifier")
        if (outer?.isInterface == true && KW_INTERNAL in m) decline("interface member modifier")
        if (outer?.kind == ClassKind.ANNOTATION && (KW_INTERNAL in m || KW_PRIVATE in m)) decline("annotation member modifier")
        if (KW_COMPANION in m && (c.kind != ClassKind.OBJECT || outer == null || outer.isObject || outer.inner || outer.kind == ClassKind.ENUM_ENTRY || outer.home != null)) decline("companion object placement")
        if (outer != null && outer.nestedList.count { it.companionObject } > 1) decline("several companions")
        if (outer != null && (outer.inner || outer.kind == ClassKind.ENUM_ENTRY || outer.anonymous) && KW_INNER !in m && c.kind != ClassKind.ENUM_ENTRY) decline("nested class in an inner class")
        if (c.kind == ClassKind.ENUM && (KW_OPEN in m || KW_ABSTRACT in m || KW_SEALED in m || KW_DATA in m || KW_FINAL in m)) decline("enum modifiers")
        if (outer?.isInterface == true && KW_FINAL in m) decline("final class in an interface")
        if (KW_INNER in m && KW_SEALED in m) decline("sealed inner class")
        if (c.kind == ClassKind.OBJECT && (KW_OPEN in m || KW_ABSTRACT in m || KW_SEALED in m || KW_FINAL in m)) decline("object modifiers")
        if (KW_DATA in m && (c.kind != ClassKind.CLASS && (c.kind != ClassKind.OBJECT || c.companionObject || c.anonymous) || KW_INNER in m || KW_OPEN in m || KW_ABSTRACT in m || KW_SEALED in m)) decline("data modifiers")
        if (c.isInterface && (KW_FINAL in m || KW_OPEN in m || KW_ABSTRACT in m)) decline("interface modifiers")
        if (KW_FUN in m && (!c.isInterface || KW_SEALED in m)) decline("fun interface")
        if (c.home != null && !c.anonymous && m.any { it in visibilities || it == KW_FINAL }) decline("local class modifier")
        if (KW_ENUM in m && c.kind != ClassKind.ENUM) decline("enum modifier")
        if (c.isInterface && c.superEntries.any { ast.kind(it) == DELEGATED_SUPER_TYPE_ENTRY }) decline("delegation in an interface")
        if (KW_ANNOTATION in m && c.kind != ClassKind.ANNOTATION) decline("annotation modifier")
        if (c.kind == ClassKind.ANNOTATION) annotationClass(c, m)
        else if (c.isInterface && (c.primaryNode >= 0 || ast.has(ast.child(c.node, CLASS_BODY), SECONDARY_CONSTRUCTOR))) decline("interface constructor")
        if ((c.isObject || c.anonymous || c.kind == ClassKind.ENUM_ENTRY) && (c.primaryNode >= 0 || ast.has(ast.child(c.node, CLASS_BODY), SECONDARY_CONSTRUCTOR) || ast.has(c.node, TYPE_PARAMETER_LIST))) decline("object constructor")
        if (c.kind == ClassKind.ENUM && ast.has(c.node, TYPE_PARAMETER_LIST)) decline("generic enum")
        for (p in c.primaryParams) {
            val pm = modifiers(ast, p, classParameterModifiers)
            if (!ast.has(p, KW_VAL) && !ast.has(p, KW_VAR) && pm.any { it != KW_VARARG }) decline("parameter modifier")
            if (c.data && KW_VARARG in pm) decline("data class vararg")
            if (KW_PRIVATE in pm && (KW_OPEN in pm || KW_OVERRIDE in pm)) decline("incompatible modifiers")
        }
        for (a in c.aliases.values) alias(a)
        if (!c.nameless) for (f in c.constructors) { val level = effective(f); for (p in f.params) exposure(p.type, level, "parameter", c) }
        if (c.constructors.any { f -> f.params.any { it.vararg?.classType?.symbol === Builtins.nothing.symbol } }) decline("vararg of Nothing")
        for (t in c.supertypes) {
            if (t.symbol.ancestry.keys.any { it is FunctionClass && it.packs }) decline("class for a large function type")
            if (t.symbol.subclassOptIn.isNotEmpty()) {
                // A class can pass on to its own subclasses what it would have to opt in to.
                val passed = generateSequence(c) { it.outer as? SourceClass }.flatMap { it.subclassOptIn }.toSet()
                module.checkUse(c.file, c.node, Needs(emptyList(), t.symbol.subclassOptIn - passed))
            }
            bounds(t)
            if (c.kind == ClassKind.CLASS && t.symbol.ancestry.containsKey(Builtins.throwable.symbol) && generic(c)) decline("generic throwable")
            if (!c.nameless && t.symbol.isInterface == c.isInterface) exposure(t, effective(c), "supertype", c)
        }
        for (p in c.params) {
            for (b in p.bounds) { bounds(b); if (!c.nameless) exposure(b, effective(c), "bound", c) }
            checkBounds(p)
            if (p.reified) decline("reified class parameter")
        }
        for (f in c.constructors) for (p in f.params) bounds(p.type)
        if (c.ancestry.keys.any { it !== c && it.kind == ClassKind.ANNOTATION }) decline("annotation class as a supertype")
        inconsistentSupertypes(c)
        variance(c)
        valueClass(c, m)
        if (c.functional) {
            val method = (single(c) ?: decline("functional interface without one method")).symbol
            if (method.typeParams.isNotEmpty()) decline("generic method of a functional interface")
            if (method.params.indices.any { method.hasDefault(it) }) decline("default of a functional interface method")
        }
        if (c.functional && (c.allProperties("functionDelegate").isNotEmpty() || c.allFunctions("getFunctionDelegate").isNotEmpty())) decline("functional interface member name")
        val names = HashSet<String>()
        for (k in c.nestedList) if (!names.add(k.name)) decline("redeclaration")
        for (e in c.entries) if (!names.add(e.name)) decline("redeclaration")
    }

    /** The rules for a class that only says what there is. */
    private fun expected(c: SourceClass, m: KindSet) {
        val ast = c.file.ast
        val body = ast.child(c.node, CLASS_BODY)
        if (c.outer != null && KW_EXPECT in m || KW_PRIVATE in m) decline("modifier of an expect class")
        if (c.superEntries.any { ast.kind(it) != SUPER_TYPE_ENTRY }) decline("supertype of an expect class with a value")
        if (c.data || c.value && c.primaryNode < 0) decline("expect class of this kind")
        if (c.kind == ClassKind.ENUM && (c.primaryNode >= 0 || ast.has(body, SECONDARY_CONSTRUCTOR))) decline("constructor of an expect enum class")
        for (e in ast.children(body, ENUM_ENTRY)) if (ast.has(e, CLASS_BODY) || ast.has(e, INITIALIZER_LIST)) decline("entry of an expect enum class with a value")
        if (ast.has(body, CLASS_INITIALIZER)) decline("initializer of an expect class")
        if (c.kind != ClassKind.ANNOTATION && !c.value && c.primaryParams.any { ast.has(it, KW_VAL) || ast.has(it, KW_VAR) }) decline("property in the constructor of an expect class")
        for (n in ast.children(body, SECONDARY_CONSTRUCTOR)) {
            val target = ast.child(ast.child(n, CONSTRUCTOR_DELEGATION_CALL), CONSTRUCTOR_DELEGATION_REFERENCE)
            if (ast.has(n, BLOCK) || target >= 0 && ast.first(target) >= 0) decline("constructor of an expect class with a body")
        }
    }

    /** K2 allows little in a record. More than a property that everybody sees as it is would need other methods. */
    private fun record(c: SourceClass) {
        if (!c.record || c.isExpect || c.isLocal || c.inner || module.options.target < 16) decline("form of a record")
        if (c.primaryParams.isEmpty() || c.delegated.isNotEmpty()) decline("form of a record")
        // K2 gives the record two getters for a property of an interface.
        if (c.ancestry.keys.any { a -> a !== c && a.memberNames.any { a.properties(it).isNotEmpty() } }) decline("property of a record")
        for (p in c.allDeclaredProperties) {
            if (p.param == null && (p.hasField || p.delegated)) decline("field in a record")
            if (p.isVar || p.isOverride || p.visibility != Visibility.PUBLIC || p.jvmField || module.givenName(p, setter = false) != null || isMarked(fieldDesc(p))) decline("property of a record")
        }
    }

    private val annotationParameter = KindSet(KW_OVERRIDE, KW_OPEN, KW_PRIVATE, KW_PROTECTED, KW_INTERNAL)

    private fun annotationClass(c: SourceClass, m: KindSet) {
        val ast = c.file.ast
        if (m.any { it !in visibilities && it != KW_ANNOTATION && it != KW_EXPECT && it != KW_ACTUAL } || c.isLocal || c.superEntries.isNotEmpty()) decline("form of an annotation class")
        ast.each(ast.child(c.node, CLASS_BODY)) { if (ast.kind(it) != CLASS && ast.kind(it) != OBJECT_DECLARATION) decline("member of an annotation class") }
        if (c.primaryNode >= 0 && ast.has(c.primaryNode, MODIFIER_LIST) && ast.children(ast.child(c.primaryNode, MODIFIER_LIST), ANNOTATION_ENTRY).isEmpty()) decline("constructor visibility")
        // A parameter hides what else has its name, also in the values of other parameters.
        val names = c.primary!!.params.map { it.name }
        for (p in c.primaryParams) if (ast.has(p, EQ)) for (i in ast.last(p) until ast.next(p)) {
            val parent = ast.parent(i)
            // Nobody can call an annotation, so the name of a call means the class.
            fun isCalled() = ast.kind(parent) == CALL_EXPRESSION && ast.first(parent) == i && c.primary!!.params.first { it.name == ast.name(i) }.type.classType?.symbol?.kind == ClassKind.ANNOTATION
            if (ast.kind(i) == REFERENCE_EXPRESSION && ast.name(i) in names && !(ast.kind(parent) == DOT_QUALIFIED_EXPRESSION && ast.first(parent) != i) && !isCalled()) decline("value with the name of a parameter")
        }
        for ((i, p) in c.primary!!.params.withIndex()) {
            if (!ast.has(c.primaryParams[i], KW_VAL) || annotationParameter.any { ast.has(ast.child(c.primaryParams[i], MODIFIER_LIST), it) }) decline("parameter of an annotation class")
            if (ast.children(ast.child(c.primaryParams[i], MODIFIER_LIST), ANNOTATION_ENTRY).any { annotationName(ast, it) in setOf("Synchronized", "Throws") }) decline("JVM annotation in an annotation class")
            val t = p.type as? ClassType
            val s = t?.symbol
            fun kind(k: ClassSymbol?) = k != null && (k.id == "kotlin/String" || k.id == "kotlin/reflect/KClass" || k.kind == ClassKind.ENUM && k.id != "kotlin/Enum" || k.kind == ClassKind.ANNOTATION && k.id != "kotlin/Annotation")
            if (t == null || t.nullable) decline("parameter of an annotation class")
            val fine = if (s!!.id == "kotlin/Array") (p.vararg != null || t.args[0].variance == Variance.INV) && (t.args[0].type as? ClassType).let { it != null && !it.nullable && kind(it.symbol) }
            else kind(s) || s.id in primitives || s.id in primitiveArrays || s.id in unsignedIntegers || s.id.removeSuffix("Array") in unsignedIntegers
            if (!fine || nests(s, c, HashSet())) decline("parameter of an annotation class")
        }
    }

    /** Whether a value of the annotation class [s] holds one of [c]. */
    private fun nests(s: ClassSymbol, c: SourceClass, seen: HashSet<ClassSymbol>): Boolean =
        s === c || s is SourceClass && s.kind == ClassKind.ANNOTATION && seen.add(s) && s.primary!!.params.any { p -> p.type.classType?.symbol?.let { nests(it, c, seen) } == true }

    private fun valueClass(c: SourceClass, m: KindSet) {
        val ast = c.file.ast
        // `inline class` is the old way to write a value class. It has no annotation.
        if ("JvmRecord" in module.annotations(ast, c.node)) record(c)
        if (("JvmInline" in module.annotations(ast, c.node)) != (c.value && !c.isInlineClass) && !(c.isExpect && c.value)) decline("value class without JvmInline")
        if (!c.value) return
        if (c.kind != ClassKind.CLASS || c.inner || c.isLocal || c.modality != Modality.FINAL || KW_DATA in m) decline("value class modifiers")
        if (c.superEntries.any { ast.kind(it) == SUPER_TYPE_CALL_ENTRY }) decline("supertype of a value class")
        if (c.supertypes.any { !it.symbol.isInterface && it.symbol !== Builtins.any.symbol } || c.superEntries.any { ast.kind(it) == DELEGATED_SUPER_TYPE_ENTRY }) decline("supertype of a value class")
        if (c.ancestry.keys.any { it.id == "kotlin/Cloneable" || it.id == "java/lang/Cloneable" }) decline("value class that is Cloneable")
        val p = c.primaryParams.singleOrNull() ?: decline("value class with several fields")
        if (!ast.has(p, KW_VAL) || ast.modifier(p, KW_VARARG) || ast.modifier(p, KW_OPEN)) decline("field of a value class")
        val held = c.underlying!!
        if (held.classType?.symbol.let { it === Builtins.unit.symbol || it === Builtins.nothing.symbol }) decline("field of a value class")
        if (c.nestedList.any { it.inner }) decline("inner class of a value class")
    }

    private fun valueMembers(c: SourceClass) {
        for (q in c.allDeclaredProperties) if (q.param == null && (q.hasField || q.delegated || q.isLateinit)) decline("field of a value class")
        for (name in listOf("box", "unbox", "equals", "hashCode")) {
            if (c.allDeclaredFunctions.any { it.name == name && it.node >= 0 }) decline("reserved member of a value class")
            if (c.allFunctions(name).any { it.symbol.owner!!.isInterface && it.symbol.modality != Modality.ABSTRACT }) decline("reserved member of a value class")
        }
        for (s in c.allDeclaredFunctions + c.allDeclaredProperties) if (s.notes.any { it.id == "kotlin/jvm/JvmName" }) decline("JVM name in a value class")
    }

    /** A class cannot extend what is declared inside it, however long the way there is. */
    private fun cycle(c: SourceClass) {
        val seen = HashSet<ClassSymbol>()
        fun reaches(s: ClassSymbol): Boolean {
            if (s === c) return true
            if (s !is SourceClass || !seen.add(s)) return false
            return s.supertypes.any { reaches(it.symbol) } || s.outer?.let { reaches(it) } ?: false
        }
        if (c.kind != ClassKind.ENUM_ENTRY && c.supertypes.any { reaches(it.symbol) && !(it.symbol === c.outer) }) decline("cyclic hierarchy")
    }

    /**
     * Arguments of supertypes must not lead from a type parameter back to itself
     * with something around it each time, or a list of all supertypes would not end.
     */
    private fun expansive(c: SourceClass) {
        fun nested(t: Type): Boolean = plain(t).let { t -> t is ClassType && t.args.any { a -> plain(a.type).let { it is ClassType && it.args.isNotEmpty() } } }
        if (c.params.isEmpty() || c.supertypes.none(::nested)) return
        val edges = HashMap<TypeParam, ArrayList<Pair<TypeParam, Boolean>>>()
        val seen = HashSet<ClassSymbol>()
        fun visit(s: ClassSymbol) {
            // A class of a library cannot lead back here.
            if (s !is SourceClass && (s as? JavaClass)?.fromSource != true || !seen.add(s)) return
            fun type(given: Type) {
                val t = plain(given) as? ClassType ?: return
                // A star stands for the bound, which can hold the class again.
                if (t.symbol === s && t.args.indices.any { i -> t.args[i].variance == Variance.STAR && s.params[i].bounds.any { b -> (plain(b) as? ClassType)?.symbol === s } } &&
                    t.args.withIndex().any { (i, a) -> a.variance != Variance.STAR && (plain(a.type) as? ParamType)?.param !== s.params[i] }) decline("supertypes without an end")
                for ((i, a) in t.args.withIndex()) {
                    if (a.variance == Variance.STAR) continue
                    val inside = plain(a.type)
                    for (p in s.params) if (mentions(inside, p)) edges.getOrPut(p) { ArrayList() }.add(t.symbol.params[i] to !(inside is ParamType && a.variance == Variance.INV))
                    type(inside)
                }
                visit(t.symbol)
            }
            s.supertypes.forEach { type(it) }
        }
        visit(c)
        for (p in c.params) {
            val known = HashSet<Pair<TypeParam, Boolean>>()
            fun reaches(q: TypeParam, grown: Boolean): Boolean = edges[q].orEmpty().any { (to, grows) ->
                val state = to to (grown || grows)
                to === p && state.second || known.add(state) && reaches(to, state.second)
            }
            if (reaches(p, false)) decline("supertypes without an end")
        }
    }

    /** Projections in the bounds of type parameters must not lead back to where they started. */
    private fun finite(c: SourceClass) {
        if (c.params.none { p -> p.bounds.any { b -> (plain(b) as? ClassType)?.args?.isNotEmpty() == true } }) return
        val edges = HashMap<TypeParam, HashSet<TypeParam>>()
        val seen = HashSet<ClassSymbol>()
        fun visit(p: TypeParam) {
            val out = edges.getOrPut(p) { HashSet() }
            val bounds = HashSet<TypeParam>()
            fun type(given: Type) {
                val t = plain(given)
                if (t is ParamType) { if (bounds.add(t.param)) t.param.bounds.forEach { type(it) } }
                if (t !is ClassType) return
                for ((i, a) in t.args.withIndex()) {
                    if (a.variance != Variance.INV) t.symbol.params.getOrNull(i)?.let { out.add(it) }
                    if (a.variance != Variance.STAR) type(a.type)
                }
                if (seen.add(t.symbol)) t.symbol.params.forEach { visit(it) }
            }
            p.bounds.forEach { type(it) }
        }
        c.params.forEach { visit(it) }
        for (p in edges.keys) {
            val known = HashSet<TypeParam>()
            fun reaches(q: TypeParam): Boolean = edges[q].orEmpty().any { it === p || known.add(it) && reaches(it) }
            if (reaches(p)) decline("bounds without an end")
        }
    }

    private fun plain(t: Type): Type = if (t is FlexType) t.lower else t

    /** Whether the class sees a type parameter, its own or one of a declaration around it. */
    private fun generic(c: SourceClass): Boolean {
        if (c.params.isNotEmpty()) return true
        if (c.home == null) return false
        var s: Scope? = c.outside
        while (s != null) {
            if (s is ParamScope || s is ClassScope && !s.static && s.symbol.params.isNotEmpty()) return true
            s = s.parent
        }
        return false
    }

    private fun checkBounds(p: TypeParam) {
        if (p.bounds.any { it == Builtins.nothing }) decline("Nothing as a bound")
        if (p.bounds.any { b -> b is ClassType && (b.symbol.id == "kotlin/Array" || b.symbol.id in primitiveArrays) }) decline("array as a bound")
        if (p.bounds.count { it is ParamType } > 0 && p.bounds.size > 1) decline("bounds")
        val classes = p.bounds.filterIsInstance<ClassType>()
        if (classes.count { !it.symbol.isInterface } > 1) decline("several class bounds")
        if (classes.mapTo(HashSet()) { it.symbol }.size != classes.size) decline("repeated bounds")
        if (classes.any { a -> a.symbol.modality == Modality.FINAL && a.symbol.kind != ClassKind.ENUM && classes.any { !a.symbol.ancestry.containsKey(it.symbol) } }) decline("bounds without a common type")
        if (classes.any { it.symbol is FunctionClass && (it.ext || it.contexts > 0) }) decline("bound on an extension function type")
        consistent(classes)
        for (t in classes) for ((i, a) in t.args.withIndex()) if (a.variance != Variance.INV && a.variance != Variance.STAR && mentions(a.type, p) && t.symbol.params[i].bounds.any { it is ClassType && it.args.isNotEmpty() }) decline("infinite bound")
        var q = p.bounds.firstOrNull() as? ParamType
        var steps = 0
        while (q != null) { if (q.param === p || ++steps > 20) decline("cyclic bound"); q = q.param.bounds.firstOrNull() as? ParamType }
    }

    /** One interface through two paths must have the same arguments. */
    private fun inconsistentSupertypes(c: SourceClass) {
        consistent(c.supertypes)
    }

    private fun consistent(types: List<ClassType>) {
        if (types.size < 2) return
        val seen = HashMap<ClassSymbol, ClassType>()
        for (parent in types) {
            val s = substOf(parent)
            for ((symbol, view) in parent.symbol.ancestry) {
                val t = s(view) as ClassType
                val known = seen.put(symbol, t)
                if (known != null && !alike(known, t)) decline("inconsistent supertypes")
            }
        }
    }

    /** A declared `in` or `out` parameter stands only in positions that allow it. */
    private fun variance(c: SourceClass) {
        if (!variant(c)) return
        if (c.supertypes.any { !stands(it, Variance.OUT) } || c.params.any { p -> p.bounds.any { !stands(it, Variance.OUT) } }) decline("variance conflict")
        for (s in c.allDeclaredFunctions + c.allDeclaredProperties) {
            if (s.visibility != Visibility.PRIVATE && !(s is FunctionSymbol && s.intrinsic != null) && !module.stands(s)) decline("variance conflict")
        }
    }

    // ---- overriding ----

    fun members(c: SourceClass) {
        val ast = c.file.ast
        if (c.value) valueMembers(c)
        val inherited = LinkedHashSet<String>()
        for (t in c.supertypes) names(t.symbol, inherited)
        for (f in c.allDeclaredFunctions) functionOverrides(c, f)
        for (p in c.allDeclaredProperties) propertyOverrides(c, p)
        val concrete = c.modality != Modality.ABSTRACT && c.modality != Modality.SEALED && !c.isExpect && !(c.kind == ClassKind.ENUM && c.entries.isNotEmpty() && c.entries.all { it.name in c.entryClasses })
        for (name in inherited) {
            val functions = c.allFunctions(name)
            for (m in functions) inheritedMember(c, m, functions, concrete)
            val properties = c.allProperties(name)
            for (m in properties) inheritedMember(c, m, properties, concrete)
            if (functions.size > 1) clashes(functions)
        }
        fields(c)
        delegated(c, inherited)
        for (f in c.allDeclaredFunctions) if (f.modality == Modality.ABSTRACT && c.modality == Modality.FINAL && !c.isInterface) decline("abstract member of a final class")
        if (c.kind == ClassKind.ENUM && c.allDeclaredProperties.any { it.modality == Modality.ABSTRACT } && (c.modality == Modality.FINAL || c.entries.isEmpty() || c.entries.any { !c.file.ast.has(it.node, CLASS_BODY) })) decline("abstract member of an enum")
        if (c.kind == ClassKind.ENUM) for (f in c.allDeclaredFunctions + emptyList()) {
            if (f.name in setOf("values", "valueOf") && f.params.size == (if (f.name == "values") 0 else 1)) decline("enum member name")
            if (f.modality == Modality.ABSTRACT && !concrete && c.entries.isEmpty()) decline("abstract member of an enum")
            if (f.modality == Modality.ABSTRACT && concrete) decline("abstract member of an enum")
        }
        if (c.isInterface) for (f in c.allDeclaredFunctions) {
            if (f.name == "equals" && f.params.size == 1 && f.params[0].type == Builtins.anyOrNull || (f.name == "hashCode" || f.name == "toString") && f.params.isEmpty()) if (f.modality != Modality.ABSTRACT) decline("interface implements a method of Any")
        }
        for (p in c.allDeclaredProperties) if (p.receiver == null && (c.nestedList.any { it.name == p.name } || c.entries.any { it.name == p.name })) decline("redeclaration")
        for (name in c.aliases.keys) if (c.allDeclaredProperties.any { it.name == name } || c.allDeclaredFunctions.any { it.name == name } || c.entries.any { it.name == name }) decline("redeclaration")
        for (k in c.nestedList) for (f in c.allDeclaredFunctions) if (f.name == k.name && f.receiver == null && sameAsConstructor(f, k)) decline("conflicting overloads")
        if (c.companion.let { k -> k is SourceClass && k.allDeclaredProperties.any { it.name == k.name && (it.isLateinit || it.jvmField) && it.type.classType?.symbol === k } }) decline("clash of JVM signatures")
        if (c.entries.any { it.name == "name" || it.name == "ordinal" }) decline("redeclaration")
        // Every map in Java has a `putAll`, which one with these types would override by chance.
        if (c.ancestry.keys.any { it.id == "kotlin/collections/Map" }) for (f in c.allDeclaredFunctions) if (f.name == "putAll" && !f.isOverride && f.params.singleOrNull()?.type?.classType?.args?.firstOrNull()?.variance == Variance.INV) decline("accidental override")
        if (c.kind == ClassKind.ENUM) for (f in c.allDeclaredFunctions) if (f.params.isEmpty() && (f.name == "getDeclaringClass" || f.name == "finalize")) decline("enum member name")
        for ((i, f) in c.allDeclaredFunctions.withIndex()) for (j in 0 until i) if (sameCalls(f, c.allDeclaredFunctions[j])) decline("conflicting overloads")
        for ((i, p) in c.allDeclaredProperties.withIndex()) for (j in 0 until i) if (sameValues(p, c.allDeclaredProperties[j])) decline("redeclaration")
    }

    private fun sameAsConstructor(f: FunctionSymbol, c: ClassSymbol): Boolean =
        c.kind != ClassKind.INTERFACE && c.constructors.any { k -> k.params.size == f.params.size && covers(f, k) && covers(k, f) }

    /** Two functions that take the same calls, so that none is ever more specific than the other. */
    private fun sameCalls(f: FunctionSymbol, g: FunctionSymbol): Boolean =
        f.name == g.name && (f.receiver == null) == (g.receiver == null) && if (reordered(f, g)) f.params.size - f.contexts == g.params.size - g.contexts && covers(f, g, contexts = false) && covers(g, f, contexts = false)
        else f.params.size == g.params.size && (f.typeParams.isNotEmpty() || g.typeParams.isNotEmpty()) && covers(f, g) && covers(g, f)

    /** Properties that nothing but the order of their context parameters keeps apart. */
    private fun sameValues(p: PropertySymbol, q: PropertySymbol) = p.name == q.name && (p.receiver == null) == (q.receiver == null) && reordered(p, q)

    /** The order of context parameters does not keep declarations apart, and one of them can stand for several. */
    private fun reordered(f: CallableSymbol, g: CallableSymbol) = f.contexts > 0 && g.contexts > 0 && f.contexts + g.contexts > 2

    /** Whether [g] accepts everything that [f] declares. */
    private fun covers(f: FunctionSymbol, g: FunctionSymbol, contexts: Boolean = true): Boolean {
        val generic = if (g.isConstructor) g.owner!!.params else g.typeParams
        val vars = generic.map { InferVar(it) }
        val s = Subst.of(generic, vars.map { it.type })
        return infer.check {
            generic.indices.all { i -> generic[i].bounds.all { it == Builtins.anyOrNull || infer.sub(vars[i].type, s(it)) } } &&
                (f.receiver == null || infer.sub(unprojected(f.receiver!!), s(g.receiver!!))) && f.params.drop(if (contexts) 0 else f.contexts).zip(g.params.drop(if (contexts) 0 else g.contexts)).all { (own, other) -> infer.sub(unprojected(own.type), s(other.type)) }
        }
    }

    /** A projected argument stands for some type, and that type is a plain argument. */
    private fun unprojected(t: Type): Type = if (t !is ClassType || t.args.none { it.variance == Variance.OUT || it.variance == Variance.IN }) t else ClassType(t.symbol, t.args.map { if (it.variance == Variance.STAR) it else Arg(Variance.INV, it.type) }, t.nullable, t.ext, contexts = t.contexts)

    // ---- JVM signatures ----

    /** A JVM method of a class and the member of the subclass it belongs to. */
    private class Method(val family: CallableSymbol, val source: Boolean)

    /** Members that do not override each other cannot share a JVM signature, not even through the bridges of one of them. */
    fun signatures(c: SourceClass) {
        val methods = HashMap<String, Method>()
        val sources = LinkedHashSet<String>()
        fun put(name: String, desc: String, family: CallableSymbol, source: Boolean) {
            val known = methods.put(name + desc, Method(family, source)) ?: return
            if (known.family !== family && (known.source || source)) decline("clash of JVM signatures")
        }
        fun visit(a: ClassSymbol, view: Subst, name: String) {
            val source = a.origin == Origin.SOURCE
            for (f in a.functions(name)) {
                if (f.isStatic || f.visibility == Visibility.PRIVATE && a !== c || f.origin == Origin.JAVA && !source && sources.isEmpty()) continue
                val family = c.allFunctions(name).firstOrNull { it.symbol === f || overrides(it.symbol, substOf(it.owner), f, view) } ?: continue
                put(f.binaryName(), raw(f.desc()), family.symbol, source)
                // K2 also counts the inherited function as it looks in this class.
                if (source && a.isInterface && !c.isInterface && f.modality != Modality.ABSTRACT && !f.isSuspend && f.typeParams.isEmpty() && f.inputs.any { it !is ClassType }) put(f.binaryName(), f.inputs.joinToString("", "(", ")") { raw(descOf(view(it))) } + resultOf(raw(f.desc())), family.symbol, true)
                if (f.traits?.overloads == true) for (w in shorter(f)) put(f.binaryName(), raw(w.desc()), f, source)
                if (source && name !in objectMethods) sources.add(f.binaryName())
            }
            for (p in a.properties(name)) {
                if (p.isStatic || p.visibility == Visibility.PRIVATE && a !== c || p.origin == Origin.JAVA) continue
                val family = c.allProperties(name).firstOrNull { it.symbol === p || overridesProperty(it.symbol, substOf(it.owner), p, view) } ?: continue
                p.getter?.let { put(it.name, raw(getterDesc(p)), family.symbol, source); if (source) sources.add(it.name) }
                p.setter?.let { put(it.name, raw(setterDesc(p)), family.symbol, source); if (source) sources.add(it.name) }
            }
        }
        // Fields that code outside can use keep their names, and those of a companion stand in the class.
        fun open(p: PropertySymbol) = p.isLateinit || p.isConst || p.jvmField
        for (p in (c.companion as? SourceClass)?.allDeclaredProperties.orEmpty()) if (open(p) && c.allDeclaredProperties.any { it.name == p.name && open(it) }) decline("name of a JVM field")
        if (c.allDeclaredProperties.any { it.name.startsWith("\$\$delegate") }) decline("name of a JVM field")
        for (p in c.allDeclaredProperties) if (p.hasField && (c.isObject && !c.companionObject && p.name == "INSTANCE" || p.name.substringAfterLast('$', "").toIntOrNull() != null)) decline("name of a JVM field")
        // `foo(t: T?)` of a generic parent has the signature of `foo(t: String)` here, but none overrides the other.
        for (f in c.allDeclaredFunctions) for (m in c.allFunctions(f.name)) {
            val g = m.symbol
            if (g === f || g.owner === c || g.origin != Origin.SOURCE || g.binaryName() != f.binaryName() || g.typeParams.size != f.typeParams.size || g.params.size != f.params.size || (g.receiver == null) != (f.receiver == null)) continue
            val view = substOf(m.owner)
            if (g.inputs.any { raw(descOf(it)) != raw(descOf(view(it))) } && g.inputs.indices.all { raw(descOf(f.inputs[it])) == raw(descOf(view(g.inputs[it]))) }) decline("clash of JVM signatures")
        }
        val own = c.ancestry.entries.filter { it.key.origin == Origin.SOURCE }
        if (own.size == 1 && c.allDeclaredFunctions.isEmpty() && c.allDeclaredProperties.isEmpty() && c.companion == null) return
        for ((a, t) in own) { val s = substOf(t); for (name in a.memberNames) visit(a, s, name) }
        for ((a) in own) (a.companion as SourceClass?)?.let { standIns(it) { name, desc, s -> sources.add(name); put(name, desc, s, true) } }
        if (own.size == c.ancestry.size || own.size + 1 == c.ancestry.size && c.ancestry.keys.any { it === Builtins.any.symbol }) return
        for ((a, t) in c.ancestry) {
            if (a.origin == Origin.SOURCE || a === Builtins.any.symbol) continue
            val s = substOf(t)
            for (name in ArrayList(sources)) for (n in property(name) + name) visit(a, s, n)
            // Static methods of Java cannot share a signature with what the class or its companion declares.
            if (a.origin == Origin.JAVA && !a.isInterface) for (name in sources) for (f in a.staticFunctions(name)) if (f.owner === a) put(name, raw(f.desc()), f, false)
        }
    }

    /** K2 gives a class the accessors of a field that it inherits when one of its interfaces has the property. */
    private fun fields(c: SourceClass) {
        // Both would be static fields of the enum.
        (c.companion as SourceClass?)?.let { k -> if (c.entries.any { e -> k.allDeclaredProperties.any { it.name == e.name && it.hasField && it.type == c.self } }) decline("companion field with the name of an entry") }
        val interfaces = c.supertypes.filter { it.symbol.isInterface }.ifEmpty { return }
        for (a in c.ancestry.keys) if (a !== c && !a.isInterface && a.origin != Origin.JAVA) for (name in a.memberNames) for (p in a.properties(name))
            if (p.hasField && p.getter == null && !p.isConst && p.visibility != Visibility.PRIVATE && interfaces.any { it.symbol.allProperties(name).isNotEmpty() }) decline("inherited field for a property of an interface")
    }

    /** The static methods that the class around a companion has for it. */
    private fun standIns(c: SourceClass, put: (String, String, CallableSymbol) -> Unit) {
        for (f in c.allDeclaredFunctions) if (f.traits?.static == true) for (w in listOf(f) + if (f.traits!!.overloads) shorter(f) else emptyList()) put(f.binaryName(), raw(w.desc()), f)
        for (p in c.allDeclaredProperties) {
            p.getter?.let { if (it.traits?.static == true) put(it.name, raw(getterDesc(p)), p) }
            p.setter?.let { if (it.traits?.static == true) put(it.name, raw(setterDesc(p)), p) }
        }
    }

    private val objectMethods = setOf("equals", "hashCode", "toString")

    /** Names a property can have when [accessor] is one of its methods. */
    private fun property(accessor: String): List<String> {
        val rest = if (accessor.startsWith("get") || accessor.startsWith("set")) accessor.drop(3) else return if (accessor.startsWith("is")) listOf(accessor) else emptyList()
        if (rest.isEmpty() || rest[0].isLowerCase()) return emptyList()
        return listOf(rest.replaceFirstChar { it.lowercaseChar() }, rest, "is$rest")
    }

    /** What a delegate implements must fit every other supertype that has the member. */
    private fun delegated(c: SourceClass, names: Set<String>) {
        if (c.delegated.isEmpty()) return
        for (t in c.delegated) {
            val s = substOf(t)
            for (other in c.supertypes) {
                if (other.symbol === t.symbol) continue
                fun fixed(m: CallableSymbol, k: CallableSymbol) { if (m.owner !== Builtins.any.symbol && k.modality == Modality.FINAL && !k.owner!!.isInterface) decline("final member and one of a delegate") }
                val o = substOf(other)
                for (name in names) {
                    for (m in t.symbol.allFunctions(name)) for (k in other.symbol.allFunctions(name)) {
                        val ms = substOf(s(m.owner) as ClassType)
                        val ks = substOf(o(k.owner) as ClassType)
                        if (k.symbol.visibility != Visibility.PRIVATE && overrides(m.symbol, ms, k.symbol, ks) && !c.declares(k.symbol)) {
                            fixed(m.symbol, k.symbol)
                            if (c.delegated.any { it.symbol === other.symbol } && m.symbol.owner !== Builtins.any.symbol && k.symbol.owner !== Builtins.any.symbol) decline("member from two delegates")
                            result(m.symbol, ms, k.symbol, ks)
                        }
                    }
                    for (m in t.symbol.allProperties(name)) for (k in other.symbol.allProperties(name)) {
                        val ms = substOf(s(m.owner) as ClassType)
                        val ks = substOf(o(k.owner) as ClassType)
                        if (k.symbol.visibility != Visibility.PRIVATE && overridesProperty(m.symbol, ms, k.symbol, ks) && !c.declares(k.symbol)) {
                            fixed(m.symbol, k.symbol)
                            if (c.delegated.any { it.symbol === other.symbol } && m.symbol.owner !== Builtins.any.symbol && k.symbol.owner !== Builtins.any.symbol) decline("member from two delegates")
                            result(m.symbol, ms, k.symbol, ks)
                        }
                    }
                }
            }
        }
    }

    private fun SourceClass.declares(s: CallableSymbol): Boolean = if (s is FunctionSymbol) functions(s.name).any { it.params.size == s.params.size } else properties(s.name).isNotEmpty()

    /** How many declarations a parameter of [f] could take its default from. */
    private fun defaults(c: SourceClass, f: FunctionSymbol, s: Subst) {
        for (i in f.params.indices) {
            val sources = HashSet<FunctionSymbol>()
            for (t in c.supertypes) for (m in t.symbol.allFunctions(f.name)) {
                val g = m.symbol
                if (!overrides(f, s, g, substOf(substOf(t)(m.owner) as ClassType))) continue
                if (g.params[i].default) sources.add(g) else collectDefaults(g, i, sources)
            }
            if (sources.size > 1) decline("several inherited defaults")
        }
    }

    private fun collectDefaults(f: FunctionSymbol, i: Int, into: MutableSet<FunctionSymbol>) {
        val c = f.owner as? SourceClass ?: run { f.defaultSource(i)?.let { into.add(it.symbol) }; return }
        for (t in c.supertypes) for (m in t.symbol.allFunctions(f.name)) {
            if (m.symbol === f || !overrides(f, Subst.NONE, m.symbol, substOf(substOf(t)(m.owner) as ClassType))) continue
            if (m.symbol.params[i].default) into.add(m.symbol) else collectDefaults(m.symbol, i, into)
        }
    }

    private fun names(c: ClassSymbol, into: MutableSet<String>) { for (a in c.ancestry.keys) into.addAll(a.memberNames) }

    private fun clashes(list: List<Member<FunctionSymbol>>) {
        for (i in list.indices) for (j in 0 until i) {
            val a = list[i]
            val b = list[j]
            if (a.symbol.origin != Origin.SOURCE && b.symbol.origin != Origin.SOURCE) continue
            if (overrides(a.symbol, substOf(a.owner), b.symbol, substOf(b.owner))) decline("conflicting inherited members")
            if (a.symbol.typeParams.size != b.symbol.typeParams.size && a.symbol.params.size == b.symbol.params.size && a.symbol.receiver?.let { substOf(a.owner)(it) } == b.symbol.receiver?.let { substOf(b.owner)(it) } &&
                a.symbol.params.indices.all { substOf(a.owner)(a.symbol.params[it].type) == substOf(b.owner)(b.symbol.params[it].type) }
            ) decline("conflicting inherited members")
        }
    }

    private fun <S : CallableSymbol> inheritedMember(c: SourceClass, m: Member<S>, all: List<Member<S>>, concrete: Boolean) {
        val s = m.symbol
        if (s.owner === c) return
        if (s is FunctionSymbol && s.params.isNotEmpty() && c.supertypes.size > 1) defaults(c, s, substOf(m.owner))
        // `remove(int)` of a Java list is `removeAt`, and `remove(Object)` does not stand in for it.
        if (concrete && s is FunctionSymbol && s.name == "remove" && s.origin != Origin.SOURCE && s.params.size == 1 && plain(substOf(m.owner)(s.params[0].type)) == Builtins.int &&
            c.ancestry.keys.any { a -> a.origin == Origin.SOURCE && a.functions("remove").any { it.modality == Modality.ABSTRACT && it.params.singleOrNull()?.type == Builtins.int } }) decline("abstract member is not implemented")
        if (s.modality == Modality.ABSTRACT) {
            if (concrete && !implemented(c, s.owner!!) && !delegatedTo(c, m) && !hasJavaBody(c.superclass, s) && !(s is FunctionSymbol && inheritsCode(c, s, substOf(m.owner)))) decline("abstract member is not implemented")
        }
        else if (concrete && s.origin == Origin.BUILTIN && javaMethod(c.superclass, s).let { it != null && it and org.jetbrains.org.objectweb.asm.Opcodes.ACC_ABSTRACT != 0 }) decline("abstract member is not implemented")
        // Two unrelated supertypes that both bring the member need an override that decides.
        val others = c.supertypes.flatMap { t ->
            val subst = substOf(t)
            val list = if (s is FunctionSymbol) t.symbol.allFunctions(s.name) else t.symbol.allProperties(s.name)
            list.map { Member<CallableSymbol>(it.symbol, subst(it.owner) as ClassType) }
        }.filter { o ->
            o.symbol !== s && o.symbol.visibility != Visibility.PRIVATE && listOf(s, o.symbol).none { it.visibility == Visibility.INTERNAL && it.origin == Origin.KOTLIN && !module.isOwn(it) } && (if (s is FunctionSymbol) overrides(s, substOf(m.owner), o.symbol as FunctionSymbol, substOf(o.owner)) else overridesProperty(s as PropertySymbol, substOf(m.owner), o.symbol as PropertySymbol, substOf(o.owner)))
        }
        for (o in others) {
            if (s.owner!!.ancestry.containsKey(o.symbol.owner!!)) continue
            if (o.symbol.owner!!.ancestry.containsKey(s.owner!!)) {
                // The type arguments of `HashMap<String, Int>` make its `merge` one with that of the interface.
                if (s.origin == Origin.BUILTIN && o.symbol.origin == Origin.JAVA) continue
                decline("inherited member hidden by another")
            }
            if (s is FunctionSymbol && !sameParams(s, substOf(m.owner), o.symbol as FunctionSymbol, substOf(o.owner))) decline("conflicting inherited members")
            if (s is FunctionSymbol && s.isSuspend != (o.symbol as FunctionSymbol).isSuspend) decline("conflicting inherited members")
            if (o.symbol.modality != Modality.ABSTRACT) decline("several inherited implementations")
            if (s.modality != Modality.ABSTRACT && s.owner!!.isInterface) decline("several inherited implementations")
            // The member of the interface is then the one that calls see.
            if (s.modality != Modality.ABSTRACT && narrower(o, m) < 0) decline("inherited implementation with a wider result")
            result(s, substOf(m.owner), o.symbol, substOf(o.owner))
            if (rank(s.visibility) < rank(o.symbol.visibility)) decline("weaker visibility")
        }
        if (all.isEmpty()) return
    }

    /** Whether a class above has code for the function, which the scope of a Java class can show as the method of an interface with a narrower result. */
    private fun inheritsCode(c: SourceClass, f: FunctionSymbol, view: Subst): Boolean = f.owner!!.isInterface && generateSequence(c.superclass) { it.superclass }.any { a ->
        val at = substOf(c.ancestry[a] ?: return@any false)
        a.origin == Origin.JAVA && a.functions(f.name).any { g -> g.modality != Modality.ABSTRACT && !g.isStatic && g.visibility == Visibility.PUBLIC && overrides(f, view, g, at) }
    }

    /** Whether a delegate brings the members of [owner], or a superclass that is not abstract must have them. */
    private fun implemented(c: SourceClass, owner: ClassSymbol): Boolean {
        if (c.delegated.any { it.symbol.ancestry.containsKey(owner) }) return true
        val parent = c.superclass ?: return false
        if (!parent.ancestry.containsKey(owner)) return false
        return parent.modality == Modality.OPEN && parent.kind != ClassKind.ENUM || parent is SourceClass && implemented(parent, owner)
    }

    /** Whether a delegate brings a member that overrides [m], an abstract one which another supertype declares again. */
    private fun delegatedTo(c: SourceClass, m: Member<*>): Boolean {
        val s = m.symbol
        val mine = substOf(m.owner)
        for (t in c.delegated) for (k in t.symbol.ancestry.keys) {
            if (!k.isInterface) continue
            val theirs = substOf(c.ancestry[k] ?: continue)
            if (s is FunctionSymbol) { if (k.functions(s.name).any { overrides(it, theirs, s, mine) && plain(theirs(it.result)) == plain(mine(s.result)) && it.isSuspend == s.isSuspend && it.typeParams.isEmpty() && s.typeParams.isEmpty() }) return true }
            else if (s is PropertySymbol && k.properties(s.name).any { overridesProperty(it, theirs, s, mine) && plain(theirs(it.type)) == plain(mine(s.type)) && it.isVar == s.isVar }) return true
        }
        return false
    }

    private val mapSearches = setOf("get", "getOrDefault", "containsKey", "containsValue", "remove")

    private fun definiteParts(t: Type): Type = when (t) {
        is FlexType -> definiteParts(t.lower)
        is ClassType -> if (t.args.isEmpty()) t else t.with(t.args.map { Arg(it.variance, definiteParts(it.type), it.name) }, ::definiteParts)
        else -> t
    }

    /** Whether [t] is one end of the Java type [java]. */
    private fun within(t: Type, java: Type): Boolean = java is FlexType && (java.lower == t || java.upper == t)

    private fun result(s: CallableSymbol, ss: Subst, o: CallableSymbol, os: Subst) {
        val generic = if (o.typeParams.isEmpty()) os else Subst.of(o.typeParams, s.typeParams.map { it.type }).then(os)
        val a = ss(if (s is FunctionSymbol) s.result else (s as PropertySymbol).type)
        // The properties of a builtin collection have the types of the interface, also below a class of Java.
        val b = generic(if (o is FunctionSymbol) o.result else (o as PropertySymbol).type).let { if (o is PropertySymbol && o.origin == Origin.BUILTIN) definiteParts(it) else it }
        if (o is PropertySymbol && o.isVar) { if (!(s as PropertySymbol).isVar) decline("val overrides var"); if (!infer.check { infer.equal(a, b) }) decline("override type") }
        if (!infer.check { infer.sub(a, b) }) decline("override type")
        for (i in s.typeParams.indices) {
            val x = s.typeParams[i].bounds.map { ss(it) }
            val y = o.typeParams[i].bounds.map { generic(it) }
            if (x.size != y.size || x.any { b -> y.none { it == b || within(b, it) || within(it, b) } }) decline("override type parameter bounds")
        }
    }

    private fun rank(v: Visibility) = when (v) { Visibility.PUBLIC -> 3; Visibility.PROTECTED -> 2; Visibility.INTERNAL -> 2; Visibility.PACKAGE -> 1; else -> 0 }

    /** What a member overrides. */
    private fun overridden(c: SourceClass, s: CallableSymbol): List<Member<out CallableSymbol>> = c.supertypes.flatMap { t ->
        val subst = substOf(t)
        if (s is FunctionSymbol) t.symbol.allFunctions(s.name).map { Member(it.symbol, subst(it.owner) as ClassType) }.filter { matches(s, Subst.NONE, it.symbol, substOf(it.owner)) }
        else t.symbol.allProperties(s.name).map { Member(it.symbol, subst(it.owner) as ClassType) }.filter { matchesProperty(s as PropertySymbol, Subst.NONE, it.symbol, substOf(it.owner)) }
    }.filter { m ->
        val o = m.symbol
        // What is internal to another module is not there for this one, and its JVM name has the name of the module.
        if (o.visibility != Visibility.INTERNAL || o.origin == Origin.SOURCE) return@filter true
        if (module.isOwn(o) || accessors(o).any { it in accessors(s) }) decline("override of an internal member of another module")
        false
    }

    private fun functionOverrides(c: SourceClass, f: FunctionSymbol) {
        val above = overridden(c, f)
        common(c, f, above)
        // `remove(Int?)` beside the `remove(Int)` of a list of `Int` is one method for the JVM.
        if (f.params.size == 1 && f.receiver == null) for (t in c.supertypes) for (m in t.symbol.allFunctions(f.name)) {
            if (m.symbol.origin != Origin.BUILTIN || m.symbol.params.size != 1) continue
            val view = substOf(substOf(t)(m.owner) as ClassType)
            if (view(m.symbol.params[0].type).with(true) == f.params[0].type.with(true) && !overrides(f, Subst.NONE, m.symbol, view)) decline("accidental override")
        }
        if (f.intrinsic != null) return
        if (above.size > 1 || above.isNotEmpty() && c.supertypes.size == 1) defaults(c, f, Subst.NONE)
        for (m in above) {
            val g = m.symbol as FunctionSymbol
            if (g.isSuspend != f.isSuspend) decline("override of a suspend function")
            if (g.composable != f.composable) decline("override of a composable function")
            if (g.hidden) decline("hidden member override")
        }
        if (f.isInline && f.isOverride) decline("inline override")
    }

    private fun propertyOverrides(c: SourceClass, p: PropertySymbol) {
        // A field of Java, such as `size` in `HashMap`, is not a property that one of Kotlin could override.
        val above = overridden(c, p).filter { it.symbol.origin != Origin.JAVA || (it.symbol as PropertySymbol).getter != null }
        common(c, p, above)
        if (above.any { it.symbol.composable != p.composable }) decline("override of a composable property")
        // A property and a function of a Java supertype can share an accessor.
        for (t in c.supertypes) for (accessor in listOfNotNull(p.getter?.name, p.setter?.name)) {
            if (t.symbol.allFunctions(accessor).any { it.symbol.origin == Origin.JAVA && it.symbol.params.size <= 1 }) decline("accidental override")
        }
    }

    /** The names of the JVM methods of a member. */
    private fun accessors(s: CallableSymbol): List<String> = if (s is FunctionSymbol) listOf(s.binaryName()) else listOfNotNull((s as PropertySymbol).getter?.name, s.setter?.name)

    private fun common(c: SourceClass, s: CallableSymbol, above: List<Member<out CallableSymbol>>) {
        val visible = above.filter { it.symbol.visibility != Visibility.PRIVATE }
        if (s.isOverride != visible.isNotEmpty()) decline(if (s.isOverride) "overrides nothing" else "missing override modifier")
        for (m in visible) {
            val o = m.symbol
            if (o.modality == Modality.FINAL || o.isStatic || o.origin == Origin.BUILTIN && javaMethod(c.superclass, o).let { it != null && it and org.jetbrains.org.objectweb.asm.Opcodes.ACC_FINAL != 0 }) decline("final member overridden")
            // An annotation of the primary constructor says nothing about its properties.
            module.checkUse(c.file, if (s is FunctionSymbol) s.node else if ((s as PropertySymbol).param != null) c.node else s.node, module.needs(o, inherited = true).overriding)
            if (rank(s.visibility) < rank(o.visibility) || o.visibility == Visibility.INTERNAL && s.visibility == Visibility.PROTECTED || o.visibility == Visibility.PROTECTED && s.visibility == Visibility.INTERNAL) decline("weaker visibility")
            // The override is package-private as well, which only Java can say.
            if (o.visibility == Visibility.PACKAGE) decline("package-private override")
            if (s is PropertySymbol && s.isVar && (o as PropertySymbol).isVar && rank(s.setterVisibility) < rank(o.setterVisibility)) decline("weaker setter visibility")
            result(s, Subst.NONE, o, substOf(m.owner))
            // Kotlin gives the searches of a map the types of its keys and values, whatever the class in Java says.
            if (s is FunctionSymbol && o.origin == Origin.JAVA && s.name in mapSearches) c.ancestry.entries.firstOrNull { it.key.id == "kotlin/collections/Map" }?.let { (_, t) ->
                if (s.params.isNotEmpty() && s.params[0].type != plain(t.args[if (s.name == "containsValue") 1 else 0].type)) decline("overrides nothing")
                if (s.name == "getOrDefault" && s.params.size == 2 && s.params[1].type != plain(t.args[1].type)) decline("overrides nothing")
            }
            // A method of Java leaves open whether its result holds null, where the interface that it implements can be clear.
            if (o.origin == Origin.JAVA) for ((a, t) in c.ancestry) if (a.origin == Origin.BUILTIN) {
                val view = substOf(t)
                if (s is FunctionSymbol) { for (g in a.functions(s.name)) if (overrides(s, Subst.NONE, g, view)) result(s, Subst.NONE, g, view) }
                else for (q in a.properties(s.name)) if (overridesProperty(s as PropertySymbol, Subst.NONE, q, view)) result(s, Subst.NONE, q, view)
            }
        }
        if (s.visibility == Visibility.PROTECTED && c.isInterface) decline("protected interface member")
    }

    // ---- callables ----

    private fun isProgram(f: FunctionSymbol): Boolean {
        if (f.name != "main" || f.visibility != Visibility.PUBLIC || f.receiver != null || f.typeParams.isNotEmpty() || f.result != Builtins.unit || listOf(KW_TAILREC, KW_INLINE, KW_EXTERNAL, KW_OPERATOR, KW_INFIX, KW_EXPECT, KW_ACTUAL).any { f.file!!.ast.modifier(f.node, it) }) return false
        val type = f.inputs.let { if (it.isEmpty()) return true else it.singleOrNull() } as? ClassType ?: return false
        return type.symbol.id == "kotlin/Array" && !type.nullable && type.args[0].let { it.variance != Variance.IN && it.variance != Variance.STAR && it.type == Builtins.string }
    }

    fun file(file: SourceFile) {
        for (f in file.functions) for (g in module.ownFunctions(file.pack, f.name)) {
            if (f === g || f.visibility == Visibility.PRIVATE && g.visibility == Visibility.PRIVATE && g.file !== file) continue
            // Each file can have a program of its own.
            if (f.file !== g.file && isProgram(f) && isProgram(g)) continue
            // What bounds the type parameters can keep functions with the same parameters apart.
            if (if (f.typeParams.isEmpty() && g.typeParams.isEmpty()) overrides(f, Subst.NONE, g, Subst.NONE) || reordered(f, g) && sameCalls(f, g) else sameCalls(f, g)) decline("conflicting overloads")
        }
        for (p in file.properties) for (q in module.ownProperties(file.pack, p.name)) {
            if (p === q || p.visibility == Visibility.PRIVATE && q.visibility == Visibility.PRIVATE && q.file !== file) continue
            if (overridesProperty(p, Subst.NONE, q, Subst.NONE) || sameValues(p, q)) decline("redeclaration")
        }
        for (p in file.properties) if (p.receiver == null && module.ownClass(file.pack, p.name) != null) decline("redeclaration")
        for (f in file.functions) if (f.receiver == null) {
            val c = module.classifier(file.pack, f.name) as? ClassSymbol ?: continue
            if (sameAsConstructor(f, c)) decline("conflicting overloads")
        }
        for (a in file.aliases) {
            val name = a.id.substringAfterLast('/')
            if (module.ownProperties(file.pack, name).any { it.receiver == null }) decline("redeclaration")
            val c = a.target.classType?.symbol?.takeIf { !it.isInterface } ?: continue
            if (module.ownFunctions(file.pack, name).any { f -> f.receiver == null && c.constructors.any { it.params.size == f.params.size } }) decline("conflicting overloads")
        }
        for (import in file.imports) import(file, import)
        var pack = file.pack
        while (pack.isNotEmpty()) {
            if (module.classifier(pack.substringBeforeLast('/', ""), pack.substringAfterLast('/')) is SourceClass) decline("package named like a class")
            pack = pack.substringBeforeLast('/', "")
        }
        for (alias in file.aliases) alias(alias)
    }

    private fun alias(a: AliasSymbol) {
        if (a.target is ParamType) decline("alias of a type parameter")
        bounds(a.target, alias = true)
        val owner = a.owner as SourceClass?
        a.file?.let { explicit(it.ast, a.node, a.visibility, false, owner) }
        if (owner?.nameless != true) exposure(a.target, seen(a.visibility, owner), "alias", owner)
        if (a.target.classType?.symbol?.kind == ClassKind.ANNOTATION) decline("alias of an annotation")
    }

    private fun hidden(c: ClassSymbol, file: SourceFile): Boolean = c.visibility == Visibility.PRIVATE && (c as? SourceClass)?.file !== file || c.visibility == Visibility.PROTECTED || c.visibility == Visibility.INTERNAL && !module.isOwn(c) || c.visibility == Visibility.PACKAGE && c.pack != file.pack

    private fun import(file: SourceFile, i: Import) {
        val around = module.classifierByPath(if (i.star) i.path else i.path.substringBeforeLast('/', "")) as? ClassSymbol
        if (around != null && FORBIDDEN in around.optIn && !module.suppressed(file, -1, "DEPRECATION_ERROR")) decline("deprecated declaration")
        val home = i.path.substringBeforeLast('/', "")
        val name = i.path.substringAfterLast('/')
        var hidden = generateSequence(around) { it.outer }.any { hidden(it, file) }
        if (hidden) decline("invisible import")
        if (i.star) {
            if (i.path.isEmpty() || !module.hasPackage(i.path) && module.classifierByPath(i.path) !is ClassSymbol) decline("unresolved import")
            if ((module.classifierByPath(i.path) as? ClassSymbol)?.isObject == true) decline("star import of an object")
            return
        }
        var known = false
        when (val c = module.classifierByPath(i.path)) {
            is ClassSymbol -> if (hidden(c, file)) hidden = true else known = true
            is AliasSymbol -> if (module.visible(c, file.scope, file)) known = true else hidden = true
        }
        // One name can stand for a class and for functions. One of them has to be visible.
        if (hidden && around != null) decline("invisible import")
        val callables = module.functions(home, name) + module.properties(home, name)
        if (i.alias != null && callables.any { it is FunctionSymbol && it.isOperator }) decline("operator imported under another name")
        if (callables.isNotEmpty()) { if (callables.any { file.reaches(it) }) known = true else hidden = true }
        if (hidden && !known) decline("invisible import")
        (module.classifierByPath(home) as? ClassSymbol)?.let { c ->
            val members = if (c.isObject) c.allFunctions(name).map { it.symbol } + c.allProperties(name).map { it.symbol } else c.staticFunctions(name) + c.staticProperties(name)
            if (members.isNotEmpty()) { if (members.any { file.offered(it) || it.visibility == Visibility.PRIVATE && it.file === file }) known = true else decline("invisible import") }
        }
        if (!known) decline("unresolved import")
        val alias = i.alias ?: name
        if (file.imports.any { it !== i && !it.star && it.path == i.path && it.alias == i.alias }) decline("repeated import")
        if (file.imports.any { it !== i && !it.star && (it.alias ?: it.path.substringAfterLast('/')) == alias && it.path != i.path && module.classifierByPath(it.path) != null && module.classifierByPath(i.path) != null }) decline("conflicting imports")
    }

    /** What the Compose plugin of K2 reports at the head of a composable function. */
    private fun composable(f: FunctionSymbol) {
        if (f.isSuspend) decline("composable suspend function")
        if (f.jvmName == "main" && f.inputs.size < 2 && isUnit(f.result)) decline("composable main function")
        if (f.isOperator && f.name == "setValue") decline("composable delegate")
    }

    fun function(f: FunctionSymbol) {
        if (f.composable) composable(f)
        val ast = f.file!!.ast
        val c = f.owner as SourceClass?
        val m = modifiers(ast, f.node, functionModifiers)
        val hasBody = ast.has(f.node, BLOCK) || ast.has(f.node, EQ)
        if (explicit(ast, f.node, f.visibility, f.published, c, KW_OVERRIDE in m) && ast.has(f.node, EQ)) explicitType(ast, f.node)
        if (c == null && m.any { it in inheritance || it == KW_OVERRIDE || it == KW_PROTECTED }) decline("top-level modifier")
        member(c, m, f, hasBody)
        if (f.isExternal && (hasBody || f.modality == Modality.ABSTRACT || c?.isInterface == true || c?.value == true || f.isInline || f.isSuspend || f.isTailrec || c?.companionObject == true && f.traits?.static == true && c.outer!!.isInterface)) decline("external")
        // K2 leaves the function out of the class that the files share.
        if (f.isExternal && c == null && f.file?.multifile != null && f.visibility != Visibility.PRIVATE) decline("external function in a multifile class")
        if (f.isExpect && (hasBody || f.isExternal || f.isTailrec || f.visibility == Visibility.PRIVATE)) decline("expect function with a body")
        if (!hasBody && f.modality != Modality.ABSTRACT && !f.isExternal && !f.isExpect) decline("function without a body")
        if (hasBody && KW_ABSTRACT in m) decline("abstract function with a body")
        f.traits?.let { traits(it, f, c) }
        if (f.explicitName) renamed(f, c)
        // A subclass can have a function whose method for the defaults has the same name.
        if (c != null && f.name.endsWith("\$default")) decline("name of a JVM method")
        if (KW_OPERATOR in m) operator(f, c)
        if (KW_INFIX in m) infix(f, c)
        if (KW_TAILREC in m && (f.isInline || !f.closed && f.visibility != Visibility.PRIVATE)) decline("open tailrec function")
        if (f.isSuspend) suspend(f)
        contexts(f)
        if (f.isInline) {
            if (!f.isSuspend && f.params.any { !it.noinline && !it.crossinline && it.type.classType?.symbol?.isSuspendFunction == true }) decline("inline suspend parameter")
            if (c != null && !f.closed) decline("open inline function")
            if (f.params.any { !it.noinline && (it.type.classType?.symbol as? FunctionClass)?.packs == true }) decline("inline parameter of a large function type")
        }
        for (n in ast.children(ast.child(f.node, VALUE_PARAMETER_LIST), VALUE_PARAMETER)) {
            val pm = modifiers(ast, n, parameterModifiers)
            if ((KW_NOINLINE in pm || KW_CROSSINLINE in pm) && !f.isInline) decline("parameter modifier")
            if (ast.has(n, KW_VAL) || ast.has(n, KW_VAR)) decline("val on a function parameter")
            if (KW_NOINLINE in pm && KW_CROSSINLINE in pm) decline("parameter modifier")
        }
        for (p in f.params) {
            if ((p.noinline || p.crossinline) && p.type.classType?.symbol !is FunctionClass) decline("parameter modifier")
            if (ofNothing(p)) decline("vararg of Nothing")
            if (p.vararg?.classType?.symbol.let { it != null && it.value && it.id !in unsignedIntegers }) decline("vararg of a value class")
            if (f.isInline && !p.noinline && p.type.nullable && p.type.classType?.symbol is FunctionClass) decline("nullable inline parameter")
            bounds(p.type)
        }
        if (f.typeParams.any { it.reified } && !f.isInline) decline("reified parameter of a function that is not inline")
        for (p in f.typeParams) {
            if (p.variance != Variance.INV) decline("variance on a function parameter")
            checkBounds(p)
            p.bounds.forEach { bounds(it) }
        }
        f.receiver?.let { bounds(it) }
        bounds(f.result)
        // Nothing outside a body can use the members of a class that it declares.
        if (c?.nameless != true) {
            val level = effective(f)
            for (p in f.params) exposure(p.type, level, "parameter", f.owner)
            exposure(f.result, level, "result", f.owner)
            f.receiver?.let { exposure(it, level, "receiver", f.owner) }
            for (p in f.typeParams) for (b in p.bounds) exposure(b, level, "bound", f.owner)
        }
    }

    private fun infix(f: FunctionSymbol, c: SourceClass?) {
        if (f.params.size - f.contexts != 1 || c == null && f.receiver == null || f.params.last().vararg != null || f.params.last().default) decline("infix modifier")
    }

    private fun contexts(f: FunctionSymbol) {
        if (f.contexts == 0) return
        if (f.isInline && f.params.take(f.contexts).any { it.type.classType?.symbol is FunctionClass }) decline("inline context parameter")
        if (f.isOperator && f.name in setOf("getValue", "setValue", "provideDelegate")) decline("delegate operator with context parameters")
    }

    private fun suspend(f: FunctionSymbol) {
        if (f.notes.any { it.id == "kotlin/test/Test" }) decline("suspend test")
    }

    /** A local function has no place among the declarations that the other checks go through. */
    fun local(f: FunctionSymbol) {
        val m = modifiers(f.file!!.ast, f.node, localModifiers)
        if (KW_OPERATOR in m) operator(f, null)
        if (KW_INFIX in m) infix(f, null)
        if (f.isSuspend) suspend(f)
        contexts(f)
        if (f.typeParams.any { it.reified || it.variance != Variance.INV }) decline("type parameter of a local function")
        f.typeParams.forEach { p -> checkBounds(p); p.bounds.forEach { bounds(it) } }
        f.receiver?.let { bounds(it) }
        for (p in f.params) {
            modifiers(f.file!!.ast, p.node, setterParameterModifiers)
            if (p.noinline || p.crossinline || f.file!!.ast.has(p.node, KW_VAL) || f.file!!.ast.has(p.node, KW_VAR)) decline("parameter modifier")
            if (ofNothing(p)) decline("vararg of Nothing")
            if (p.vararg?.classType?.symbol.let { it != null && it.value && it.id !in unsignedIntegers }) decline("vararg of a value class")
            bounds(p.type)
        }
    }

    private fun ofNothing(p: Param): Boolean = p.vararg.let { it?.classType?.symbol === Builtins.nothing.symbol || (it as? ParamType)?.param?.bounds?.any { b -> b.classType?.symbol === Builtins.nothing.symbol } == true }

    private fun member(c: SourceClass?, m: KindSet, s: CallableSymbol, hasBody: Boolean) {
        if (c == null) return
        if (KW_ABSTRACT in m && !c.isInterface && c.modality != Modality.ABSTRACT && c.modality != Modality.SEALED && c.kind != ClassKind.ENUM) decline("abstract member of a class that is not abstract")
        if (KW_PRIVATE in m && (KW_OPEN in m || KW_ABSTRACT in m || KW_OVERRIDE in m)) decline("incompatible modifiers")
        if (c.isInterface) {
            if (KW_PROTECTED in m || KW_INTERNAL in m || KW_FINAL in m) decline("interface member modifier")
            if (KW_PRIVATE in m && !hasBody) decline("private abstract member")
            if (s.isInline && KW_PRIVATE !in m) decline("open inline function")
        }
        if (KW_OPEN in m && KW_OVERRIDE in m && c.modality == Modality.FINAL && c.kind == ClassKind.OBJECT) decline("open member of an object")
    }

    private fun operator(f: FunctionSymbol, c: SourceClass?) {
        if (c == null && f.receiver == null) decline("operator without a receiver")
        if (f.isSuspend && (f.name == "getValue" || f.name == "setValue" || f.name == "provideDelegate")) decline("suspend operator")
        val n = f.params.size - f.contexts
        val fine = when (f.name) {
            "invoke" -> true
            "get" -> n >= 1
            "set" -> n >= 2 && !f.params.last().default && f.params.last().vararg == null
            "equals" -> c != null && f.isOverride && n == 1
            else -> if (f.name.startsWith("component") && f.name.drop(9).toIntOrNull() != null) n == 0 else operators[f.name] == n && (f.name == "getValue" || f.params.none { it.vararg != null || it.default })
        }
        if (!fine) decline("operator modifier")
        val result = f.result
        val typed = when (f.name) {
            "contains", "hasNext", "equals" -> result == Builtins.boolean
            "compareTo" -> result == Builtins.int
            "plusAssign", "minusAssign", "timesAssign", "divAssign", "remAssign" -> result == Builtins.unit
            "inc", "dec" -> f.receiver?.let { infer.check { infer.sub(result, it) } } ?: infer.check { infer.sub(result, c!!.self) }
            "getValue", "setValue", "provideDelegate" -> f.params[1].type.classType?.symbol?.id.let { it == "kotlin/Any" || it != null && it.startsWith("kotlin/reflect/K") && "Property" in it || it == "kotlin/reflect/KCallable" }
            else -> true
        }
        if (!typed) decline("operator signature")
    }

    /** The rules for the JVM annotations of a function or accessor. */
    fun traits(t: Traits, s: CallableSymbol, c: SourceClass?, visibility: Visibility = s.visibility) {
        if (t.static) shared(s, c, visibility)
        // The copies in other classes would be hidden as well.
        if (t.synthetic && c != null && c.isInterface && s.modality != Modality.ABSTRACT) decline("synthetic member of an interface")
        if (t.synchronized && (s.isInline || s is FunctionSymbol && s.isSuspend || s.modality == Modality.ABSTRACT || c != null && (c.isInterface || c.value))) decline("synchronized method")
        if (c?.kind == ClassKind.ANNOTATION) decline("JVM annotation in an annotation class")
        if (!t.overloads) return
        val f = s as FunctionSymbol
        if (c != null && (c.isInterface || c.home != null || c.value) || f.modality == Modality.ABSTRACT || f.visibility == Visibility.PRIVATE || f.params.none { it.default }) decline("overloads for Java")
        if (f.typeParams.any { it.reified } || f.isConstructor && (c!!.kind != ClassKind.CLASS || c.inner || c.modality == Modality.SEALED)) decline("overloads for Java")
        if ((listOfNotNull(f.receiver, f.result) + f.params.map { it.type }).any { valueType(it) != null }) decline("overloads for Java with a value class")
    }

    private fun shared(s: CallableSymbol, c: SourceClass?, visibility: Visibility) {
        if (c == null || c.kind != ClassKind.OBJECT || c.anonymous) decline("static member outside an object")
        if (!c.companionObject) { if (s.isOverride) decline("static override") }
        else if (c.outer!!.kind == ClassKind.ANNOTATION || c.outer.isInterface && visibility != Visibility.PUBLIC) decline("static member of an interface")
    }

    private fun renamed(s: CallableSymbol, c: SourceClass?) {
        if (s.isOverride || c != null && c.kind != ClassKind.ANNOTATION && (c.modality != Modality.FINAL && !s.closed || c.isInterface || c.value)) decline("JVM name of a member that can be overridden")
    }

    /** What the Compose plugin of K2 reports at a composable property, and what the compiler has no code for. */
    private fun composable(p: PropertySymbol) {
        if (p.isVar) decline("composable property that can change")
        if (p.hasField) decline("composable property with a field")
        if (p.delegated || p.isInline || p.onValue || p.getter?.traits?.static == true) decline("composable property")
    }

    fun property(p: PropertySymbol) {
        if (p.composable) composable(p) else if (p.setterNotes.any { it.id == COMPOSABLE }) decline("composable setter")
        val ast = p.file!!.ast
        val c = p.owner as SourceClass?
        val quiet = c != null && (c.data || c.kind == ClassKind.ANNOTATION) || ast.has(ast.child(p.node, MODIFIER_LIST), KW_OVERRIDE)
        if (explicit(ast, p.node, p.visibility, p.published, c, quiet) && p.param == null) explicitType(ast, p.node)
        val static = p.notes.any { it.id == "kotlin/jvm/JvmStatic" }
        if (static) { if (p.isConst || p.jvmField) decline("static field") else shared(p, c, p.visibility) }
        p.getter?.traits?.let { traits(it, p, c) }
        p.setter?.traits?.let { traits(it, p, c, p.setterVisibility) }
        if ((p.getterNotes + p.setterNotes).any { it.id == "kotlin/jvm/JvmName" }) renamed(p, c)
        bounds(p.type)
        val level = effective(p)
        p.receiver?.let { bounds(it) }
        if (c?.nameless != true) {
            exposure(p.type, level, "property", c)
            p.receiver?.let { exposure(it, level, "receiver", c) }
            for (q in p.typeParams) for (b in q.bounds) exposure(b, level, "bound", c)
        }
        if (p.node >= 0 && (!p.isVar || p.delegated) && ast.children(ast.child(p.node, MODIFIER_LIST), ANNOTATION_ENTRY).any { annotationName(ast, it) == "Volatile" }) decline("volatile property")
        if (p.jvmField && (c == null && p.file?.multifile != null || p.customGetter || p.setterFrame != null || !p.closed || p.isOverride || p.delegated || p.isLateinit || p.isConst || p.visibility == Visibility.PRIVATE || c?.isObject == true && (c.anonymous || c.companionObject && c.outer!!.isInterface && !c.movesFields) || valueType(p.type) != null)) decline("JvmField")
        if (p.param != null) return
        val m = modifiers(ast, p.node, propertyModifiers)
        if (c == null && m.any { it in inheritance || it == KW_OVERRIDE || it == KW_PROTECTED }) decline("top-level modifier")
        val shown = ast.child(p.getterNode, TYPE_REFERENCE)
        if (p.getterNode >= 0 && shown >= 0 && module.typeOf(p.file!!, shown, p.scope!!) != p.type) decline("getter of another type")
        val initialized = ast.has(p.node, EQ)
        if (p.isExpect) {
            if (initialized || p.customGetter || p.customSetter != null || p.delegated || p.explicitField || p.isLateinit || p.isConst || p.visibility == Visibility.PRIVATE) decline("expect property with a value")
        }
        member(c, m, p, p.customGetter)
        if (c?.isInterface == true && (initialized || p.delegated)) decline("interface property initializer")
        if (p.modality == Modality.ABSTRACT) {
            if (initialized || p.customGetter || p.delegated || p.isLateinit) decline("abstract property with a value")
            if (p.setterNode >= 0 && ast.has(p.setterNode, BLOCK)) decline("abstract property with a setter")
        }
        if (c?.isInterface == true && p.modality != Modality.ABSTRACT && p.isVar && p.setterFrame == null) decline("interface property without a setter")
        if (c?.isInterface == true && p.modality != Modality.ABSTRACT && !p.customGetter && !p.delegated) decline("interface property with a field")
        if (p.receiver != null && (initialized || p.hasField)) decline("extension property with a field")
        if (initialized && !p.hasField) decline("initializer without a field")
        if (p.delegated && (p.customGetter || p.setterNode >= 0 && ast.has(p.setterNode, BLOCK))) decline("delegated property with accessors")
        if (p.explicitField) {
            val fine = !p.isVar && p.declaredType != null && !p.isLateinit && !p.isConst && !p.isInline && !p.delegated && !initialized && p.getterNode < 0 && p.receiver == null && !p.jvmField
            if (!fine || c != null && (!p.closed || c.isInterface || c.value) || p.visibility == Visibility.PRIVATE) decline("explicit backing field")
            if (ast.has(ast.child(p.node, BACKING_FIELD), MODIFIER_LIST)) decline("explicit backing field")
        }
        if (p.isInline || p.setterInline) {
            if (p.hasField || p.delegated || p.isLateinit || p.modality == Modality.ABSTRACT) decline("inline property with a field")
            if (c != null && !p.closed || p.isOverride) decline("open inline function")
            if (p.setterVisibility != p.visibility || p.setterInline && p.type.classType?.symbol is FunctionClass) decline("inline property")
        }
        if (p.contexts > 0) {
            if (p.hasField || p.delegated || p.explicitField || p.isLateinit) decline("property with context parameters and a field")
            if (p.contextParams.map { it.name }.filter { it != "_" }.let { it.toSet().size != it.size }) decline("redeclaration")
            for (q in p.contextParams) { bounds(q.type); if (c?.nameless != true) exposure(q.type, level, "parameter", p.owner) }
        }
        if (p.isConst) {
            if (p.isVar || p.customGetter || p.getterNode >= 0 || !initialized || p.delegated || c != null && !c.isObject || p.isOverride || ast.modifier(p.node, KW_OPEN)) decline("const property")
            if (p.type !is ClassType || p.type.nullable || (p.type as ClassType).symbol.id.let { it !in primitives && it !in unsignedIntegers && it != "kotlin/String" }) decline("const type")
        }
        if (p.isLateinit) {
            if (!p.isVar || initialized || p.customGetter || p.setterNode >= 0 && p.setterFrame != null || p.delegated || p.receiver != null || admitsNull(p.type) || p.type.classType?.symbol?.id in primitives || valueType(p.type) != null) decline("lateinit property")
        }
        if (p.setterNode >= 0 && ast.modifier(p.setterNode, KW_PROTECTED) && (c == null || c.isObject || c.kind == ClassKind.ENUM_ENTRY)) decline("setter visibility")
        if (p.isVar && (rank(p.setterVisibility) > rank(p.visibility) || setOf(p.setterVisibility, p.visibility) == setOf(Visibility.PROTECTED, Visibility.INTERNAL))) decline("setter visibility")
        if (c?.isInterface == true && p.setterVisibility != p.visibility && p.modality == Modality.ABSTRACT) decline("setter visibility")
        if (p.setterVisibility == Visibility.PRIVATE && p.visibility != Visibility.PRIVATE && !p.closed) decline("private setter of an open property")
        for (q in p.typeParams) { checkBounds(q); if (p.receiver == null || !mentions(p.receiver!!, q)) decline("type parameter of a property"); if (q.reified || q.variance != Variance.INV) decline("type parameter of a property") }
        if (p.isVar && !p.closed && c != null && p.hasField && !initialized && !p.isLateinit) decline("open property without an initializer")
        if (!initialized && p.hasField && !p.closed && c != null && !p.isLateinit) decline("open property without an initializer")
        if (!initialized && p.hasField && !p.isLateinit && (p.customGetter || p.setterFrame != null) && c != null) decline("property with an accessor and no initializer")
    }

    // ---- types ----

    /** Written type arguments must satisfy the bounds of their parameters. An [alias] is only asked for those that its use cannot change. */
    fun bounds(t: Type, alias: Boolean = false) {
        when (t) {
            is ClassType -> {
                if (t.args.isEmpty()) return
                val s = Subst.of(t.symbol.params, t.args.map { if (it.variance == Variance.STAR) Builtins.nothing else it.type })
                for ((i, a) in t.args.withIndex()) {
                    if (a.variance == Variance.STAR) continue
                    bounds(a.type, alias)
                    if (alias && (a.type as? ClassType)?.args?.isEmpty() != true) continue
                    for (b in t.symbol.params[i].bounds) if (b != Builtins.anyOrNull && !infer.check { infer.sub(a.type, within(b, t, s)) }) decline("type argument out of bounds")
                }
            }
            is InterType -> t.parts.forEach { bounds(it, alias) }
            else -> Unit
        }
    }

    /** The [bound] of a parameter of [t], where the arguments of [t] keep their projections. */
    private fun within(bound: Type, t: ClassType, plain: Subst): Type = if (bound is FlexType && bound.lower is ClassType) bound.map { within(it, t, plain) } else if (bound !is ClassType || t.args.all { it.variance == Variance.INV }) plain(bound) else
        ClassType(bound.symbol, bound.args.map { a ->
            val param = a.type.let { if (it is FlexType) it.lower else it } as? ParamType
            val at = if (a.variance == Variance.INV && param != null && !param.nullable && !param.definite) t.symbol.params.indexOf(param.param) else -1
            if (at >= 0) t.args[at] else if (a.variance == Variance.STAR) a else Arg(a.variance, within(a.type, t, plain))
        }, bound.nullable, bound.ext, contexts = bound.contexts)

    private fun effective(c: ClassSymbol): Seen = seen(c.visibility, c.outer)

    private fun effective(s: CallableSymbol): Seen = seen(s.visibility, s.owner)

    /** A declaration cannot show a type to code that cannot see the type itself. */
    private fun exposure(t: Type, level: Seen, what: String, inside: ClassSymbol?) {
        when (t) {
            is ClassType -> {
                if (t.symbol !is SourceClass && !effective(t.symbol).covers(level)) decline("exposed $what type")
                if (t.symbol is SourceClass) {
                    // Private declarations of one place may show each other.
                    if (!effective(t.symbol).covers(level)) decline("exposed $what type")
                    if (level.hidden && t.symbol.visibility == Visibility.PRIVATE && t.symbol.outer != null && inside != null && !within(inside, t.symbol.outer)) decline("exposed $what type")
                    if (t.symbol.home != null && !t.symbol.anonymous && !level.hidden) decline("exposed local type")
                }
                for (a in t.args) if (a.variance != Variance.STAR) exposure(a.type, level, what, inside)
            }
            is InterType -> t.parts.forEach { exposure(it, level, what, inside) }
            is FlexType -> exposure(t.lower, level, what, inside)
            else -> Unit
        }
    }

    private fun within(c: ClassSymbol, outer: ClassSymbol): Boolean = c === outer || c.outer?.let { within(it, outer) } ?: false
}

/** Who can see a declaration: everybody, the module or nobody outside, and of those only the subclasses of all classes in [within]. */
internal class Seen(private val internal: Boolean, val hidden: Boolean, private val within: List<ClassSymbol>) {
    /** Whether whoever sees a declaration with [other] sees this one too. */
    fun covers(other: Seen): Boolean = other.hidden || !hidden && (!internal || other.internal) && within.all { c -> other.within.any { it.ancestry.containsKey(c) } }

    /** Whether other modules can use it. */
    val isApi: Boolean get() = !internal && !hidden

    fun of(v: Visibility, owner: ClassSymbol?): Seen = when (v) {
        Visibility.PUBLIC -> this
        Visibility.PROTECTED -> if (owner == null) this else Seen(internal, hidden, within + owner)
        Visibility.INTERNAL -> if (internal || hidden) this else Seen(true, false, within)
        else -> NOBODY
    }

    companion object {
        val EVERYBODY = Seen(false, false, emptyList())
        val NOBODY = Seen(false, true, emptyList())
    }
}

internal fun seen(v: Visibility, owner: ClassSymbol?): Seen = (if (owner == null) Seen.EVERYBODY else seen(owner.visibility, owner.outer)).of(v, owner)

internal fun mentions(t: Type, p: TypeParam): Boolean = when (t) {
    is ParamType -> t.param === p
    is ClassType -> t.args.any { it.variance != Variance.STAR && mentions(it.type, p) }
    else -> false
}
