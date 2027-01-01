package org.jetbrains.kotlin.direct

import java.util.IdentityHashMap

/**
 * Finds what stands behind the `expect` declarations that a source set sees,
 * and holds both to the rules of K2. The tables of the module then only have
 * the `actual` one, so that its name means that for all code.
 */
internal class Pairs(private val module: Module) {
    private val behind = IdentityHashMap<CallableSymbol, CallableSymbol>()
    private val members = ArrayList<Pairing<out CallableSymbol>>()
    private val classes = ArrayList<Pair<SourceClass, ClassSymbol>>()
    private val matched: MutableSet<Any> = java.util.Collections.newSetFromMap(IdentityHashMap())

    private class Pairing<S : CallableSymbol>(val expect: S, val actual: S, val view: Subst, val of: Subst, val around: SourceClass?, val within: ClassSymbol?)

    private val declared = IdentityHashMap<CallableSymbol, Type>()

    /** The result of a Java function as the code in [file] sees it. Common code knows it from an `expect` declaration, which leaves nothing open about null. */
    fun result(f: FunctionSymbol, file: SourceFile): Type = (if (f.origin != Origin.JAVA || declared.isEmpty() || file.fragment === module.options.fragments.last()) null else declared[f]) ?: f.result

    /** The name of the `expect` class that the code in [file] means by [t], if another class stands behind it. */
    fun named(t: ClassType, file: SourceFile): String? {
        return generateSequence(t.written?.alias) { (it.target as? ClassType)?.written?.alias }.firstOrNull { it.id in module.actual }?.takeUnless { it.file?.fragment in file.fragment!!.seen }?.id
    }

    /** The declaration behind [s], if the source set has one. */
    fun of(s: CallableSymbol): CallableSymbol? = behind[s]

    // ---- which declarations belong together ----

    fun link(functions: MutableMap<String, ArrayList<FunctionSymbol>>, properties: MutableMap<String, ArrayList<PropertySymbol>>) {
        for (file in module.files) {
            for (c in file.replaced.toList()) {
                val standing = module.classifier(file.pack, (c as SourceClass).name) ?: decline("expect without actual")
                val home = (standing as? SourceClass)?.file ?: (standing as AliasSymbol).file!!
                if (!matched.add(standing)) decline("several expect declarations")
                hides(home, file)
                if (standing is AliasSymbol) plain(standing)
                link(c, c.stand!!, Subst.NONE, standing is AliasSymbol)
            }
            replace(file, file.functions, functions) { a, e -> matches(a, Subst.NONE, e, Subst.NONE) && sameBounds(e, a, Subst.NONE) }
            replace(file, file.properties, properties) { a, e -> matchesProperty(a, Subst.NONE, e, Subst.NONE) }
        }
        for (file in module.files) {
            for (s in file.functions + file.properties) lone(s)
            for (a in file.aliases) if (file.ast.modifier(a.node, KW_ACTUAL) && a !in matched) decline("actual without expect")
            for (c in file.allClasses()) {
                if (c.isActual && c !in matched) decline("actual without expect")
                if (module.complete && c.isExpect) decline("expect without actual")
                for (s in c.allDeclaredFunctions + c.allDeclaredProperties + c.constructors) lone(s)
            }
        }
    }

    /** An alias behind a class is another name for a class and nothing more. */
    private fun plain(a: AliasSymbol) {
        val t = a.target
        if (t !is ClassType || t.nullable || t.written?.alias != null || t.symbol === Builtins.nothing.symbol) decline("actual alias to something else than a class")
        if (t.symbol.params.any { it.variance != Variance.INV }) decline("actual alias to a class with variance")
        if (t.args.size != a.params.size || t.args.indices.any { i -> t.args[i].let { it.variance != Variance.INV || (it.type as? ParamType)?.let { p -> p.param === a.params[i] && !p.nullable && !p.definite } != true } }) decline("actual alias with other type arguments")
    }

    /** The source set of an `actual` declaration sees that of the `expect` one, which is another. */
    private fun hides(actual: SourceFile, expect: SourceFile) {
        if (actual.fragment === expect.fragment || expect.fragment!! !in actual.fragment!!.seen) decline("expect and actual in unrelated source sets")
    }

    private fun lone(s: CallableSymbol) {
        if (s.isActual && s !in matched) decline("actual without expect")
        if (s.isExpect && module.complete) decline("expect without actual")
    }

    private fun <S : CallableSymbol> replace(file: SourceFile, all: MutableList<S>, table: MutableMap<String, ArrayList<S>>, matches: (S, S) -> Boolean) {
        val gone = ArrayList<S>()
        for (e in all) {
            if (!e.isExpect) continue
            val known = table[file.pack + "/" + e.name]!!
            val a = known.filter { it.isActual && matches(it, e) }.also { if (it.size > 1) decline("several actual declarations") }.singleOrNull() ?: continue
            hides(a.file!!, file)
            pair(e, a, Subst.NONE, null, null)
            known.remove(e)
            gone.add(e)
        }
        all.removeAll(gone.toSet())
        file.replaced.addAll(gone)
    }

    private fun <S : CallableSymbol> pair(e: S, a: S, view: Subst, around: SourceClass?, within: ClassSymbol?, of: Subst = Subst.NONE) {
        if (!matched.add(a)) decline("several expect declarations")
        behind[e] = a
        members.add(Pairing(e, a, view, of, around, within))
        if (e !is FunctionSymbol) return
        if (a.origin == Origin.JAVA && !e.isConstructor) {
            val type = closed((a as FunctionSymbol).result, e.result)
            if (declared.put(a, type).let { it != null && it != type }) decline("Java function behind several expect declarations")
        }
        if (e.params.none { it.default }) return
        // The parameters of an annotation class can have their values on both sides, which then have to be the same.
        if (around?.kind == ClassKind.ANNOTATION) decline("default in an expect annotation class")
        if (within != null && within !is SourceClass || (a as FunctionSymbol).owner !== within) decline("default in an expect declaration for an inherited one")
        for ((i, p) in e.params.withIndex()) if (p.default) a.params[i].let { if (it.default) decline("default in an actual declaration"); it.default = true; it.expected = e }
    }

    /** The Java type [t] with what it leaves open about null and about writing as [by] says it. */
    private fun closed(t: Type, by: Type): Type = when (t) {
        is FlexType -> closed(if (by is ClassType && t.lower.classType?.symbol?.id != by.symbol.id && t.upper.classType?.symbol?.id == by.symbol.id) t.upper else t.lower, by).with(by.nullable)
        is ClassType -> if (by !is ClassType || by.args.size != t.args.size) t
            else ClassType(t.symbol, t.args.zip(by.args) { x, y -> if (x.variance == Variance.STAR || y.variance == Variance.STAR) x else Arg(x.variance, closed(x.type, y.type)) }, by.nullable, t.ext, if (by.args.isEmpty()) by.written else t.written, t.contexts)
        else -> t
    }

    private fun sameBounds(e: CallableSymbol, a: CallableSymbol, view: Subst): Boolean {
        val s = Subst.of(e.typeParams, a.typeParams.map { it.type }).then(view)
        return e.typeParams.indices.all { i -> sameBounds(e.typeParams[i], a.typeParams[i], s) }
    }

    private fun sameBounds(e: TypeParam, a: TypeParam, s: Subst): Boolean =
        e.bounds.size == a.bounds.size && e.bounds.indices.all { alike(s(e.bounds[it]), a.bounds[it]) }

    private fun link(e: SourceClass, a: ClassSymbol, outer: Subst, aliased: Boolean) {
        // Only what is written for an `expect` class says so.
        fun said(s: Boolean) { if (!s && !aliased && a is SourceClass) decline("actual modifier missing") }
        classes.add(e to a)
        if (e.params.size != a.params.size) decline("actual class with other type parameters")
        val view = if (e.params.isEmpty()) outer else Subst.of(e.params, a.params.map { it.type }).then(outer)
        if (aliased && (e.allDeclaredFunctions + e.constructors).any { f -> f.params.any { it.default } }) decline("default in an expect class behind an alias")
        // K2 then names a class that does not exist.
        if (aliased && e.nestedList.isNotEmpty()) decline("alias behind an expect class with others in it")
        for (k in e.nestedList) {
            val within = a.nested(k.name) ?: decline("expect member without actual")
            said((within as? SourceClass)?.isActual == true)
            matched.add(within)
            link(k, within, view, aliased = false)
        }
        if (e.aliases.isNotEmpty()) decline("alias in an expect class")
        for (f in e.allDeclaredFunctions) if (f.node >= 0) member(f, a.allFunctions(f.name).filter { matches(it.symbol, substOf(it.owner), f, view) && sameBounds(f, it.symbol, view) }, view, e, a, ::said)
        for (p in e.allDeclaredProperties) member(p, a.allProperties(p.name).filter { it.symbol.origin != Origin.JAVA && matchesProperty(it.symbol, substOf(it.owner), p, view) }, view, e, a, ::said)
        if (e.kind == ClassKind.ENUM || e.kind == ClassKind.OBJECT || e.kind == ClassKind.INTERFACE) return
        for (k in e.constructors) {
            val fits = a.constructors.filter { c ->
                c.params.size == k.params.size && matches(c, Subst.NONE, k, view) || e.kind == ClassKind.ANNOTATION && k.params.isEmpty() && c.params.all { it.default }
            }
            val c = fits.singleOrNull() ?: decline("expect constructor without actual")
            val implied = c.node < 0 || a.kind == ClassKind.ANNOTATION || a.value && c.primary
            said(c.isActual || implied)
            pair(k, c, view, e, a)
        }
    }

    private fun <S : CallableSymbol> member(e: S, fits: List<Member<S>>, view: Subst, around: SourceClass, within: ClassSymbol, said: (Boolean) -> Unit) {
        val a = fits.singleOrNull() ?: decline("expect member without actual")
        val own = a.symbol.owner === within
        if (own) said(a.symbol.isActual || (a.symbol as? FunctionSymbol)?.intrinsic != null || within.kind == ClassKind.ANNOTATION || within.value && (a.symbol as? PropertySymbol)?.param != null)
        // One inherited member can stand behind those of several classes.
        if (!own) matched.remove(a.symbol)
        pair(e, a.symbol, view, around, within, substOf(a.owner))
    }

    // ---- whether they fit ----

    /** Holds the pairs to the rules, once the module knows the types that only a body tells. */
    fun check() {
        for ((e, a) in classes) classes(e, a)
        for (p in members) fits(p)
    }

    private fun classes(e: SourceClass, a: ClassSymbol) {
        val plain = e.kind == ClassKind.CLASS && e.modality == Modality.FINAL && e.constructors.isEmpty()
        if (e.kind != a.kind && !(plain && a.kind == ClassKind.OBJECT)) decline("actual class of another kind")
        if (e.kind == a.kind && !fits(e.modality, a.modality)) decline("actual class with another modality")
        if (e.companionObject != a.companionObject || e.inner != a.inner || e.value != a.value || a is SourceClass && e.isInlineClass != a.isInlineClass) decline("actual class with other modifiers")
        if (e.functional && !a.functional) decline("actual class with other modifiers")
        if (a !is SourceClass && (e.value || e.data)) decline("alias of a value class behind an expect class")
        if (e.visibility != a.visibility && !(e.visibility == Visibility.INTERNAL && a.visibility == Visibility.PUBLIC)) decline("actual class with another visibility")
        val view = Subst.of(e.params, a.params.map { it.type })
        for ((i, p) in e.params.withIndex()) {
            val q = a.params[i]
            if (p.variance != q.variance || a is SourceClass && p.name != q.name || !sameBounds(p, q, view)) decline("actual class with other type parameters")
        }
        for (t in e.supertypes) {
            if (t.symbol === Builtins.any.symbol || t.symbol.id == "kotlin/Enum") continue
            if (t.symbol === a || a.ancestry[t.symbol]?.let { alike(view(t), it) } != true) decline("actual class without a supertype")
        }
        if (e.kind == ClassKind.ANNOTATION && (e.marks() || a.optIn.isNotEmpty() || a !is SourceClass || a.marks())) decline("actual annotation class")
        if (e.kind == ClassKind.ENUM && !a.entries.mapTo(HashSet()) { it.name }.containsAll(e.entries.map { it.name })) decline("actual enum class without an entry")
        inherited(e, a, view)
    }

    private fun SourceClass.marks(): Boolean = file.ast.children(file.ast.child(node, MODIFIER_LIST), ANNOTATION_ENTRY).any { annotationName(file.ast, it).endsWith("RequiresOptIn") }

    /** What the `expect` class inherits is a member as well, which the class behind it can have changed. */
    private fun inherited(e: SourceClass, a: ClassSymbol, view: Subst) {
        val names = HashSet<String>()
        for (k in e.ancestry.keys) if (k !== e) names.addAll(k.memberNames)
        for (name in names) {
            for (m in e.allFunctions(name)) if (m.symbol.owner !== e && !ofEveryEnum(e, m.symbol)) {
                val own = view(m.owner) as ClassType
                val b = a.allFunctions(name).singleOrNull { matches(it.symbol, substOf(it.owner), m.symbol, substOf(own)) } ?: if (m.symbol.owner === Builtins.any.symbol) continue else decline("inherited member without actual")
                if (b.symbol !== m.symbol) fits(Pairing(m.symbol, b.symbol, substOf(own), substOf(b.owner), e, a), inherited = true)
            }
            for (m in e.allProperties(name)) if (m.symbol.owner !== e && !ofEveryEnum(e, m.symbol)) {
                val own = view(m.owner) as ClassType
                val b = a.allProperties(name).singleOrNull { matchesProperty(it.symbol, substOf(it.owner), m.symbol, substOf(own)) } ?: decline("inherited member without actual")
                if (b.symbol !== m.symbol) fits(Pairing(m.symbol, b.symbol, substOf(own), substOf(b.owner), e, a), inherited = true)
            }
        }
    }

    private fun ofEveryEnum(e: SourceClass, s: CallableSymbol) = e.kind == ClassKind.ENUM && s.owner!!.id in setOf("kotlin/Enum", "kotlin/Comparable")

    private fun fits(expect: Modality, actual: Modality): Boolean = expect == actual || expect == Modality.FINAL && actual == Modality.OPEN

    /** A Java class has what Kotlin takes for abstract where the member goes by another name in Java. */
    private fun concrete(a: CallableSymbol, within: ClassSymbol?): Modality =
        if (a.modality == Modality.ABSTRACT && within?.origin == Origin.JAVA && !within.isInterface && within.modality == Modality.OPEN) Modality.OPEN else a.modality

    private fun fits(expect: Visibility, actual: Visibility, final: Boolean): Boolean =
        expect == actual || final && actual == Visibility.PUBLIC && (expect == Visibility.INTERNAL || expect == Visibility.PROTECTED || expect == Visibility.PRIVATE)

    private fun fits(p: Pairing<out CallableSymbol>, inherited: Boolean = false) {
        val e: CallableSymbol = p.expect
        val a: CallableSymbol = p.actual
        val final = p.around?.modality == Modality.FINAL
        val within = p.within
        if (!fits(if (final) Modality.FINAL else e.modality, if (within != null && within.modality == Modality.FINAL && within.kind != ClassKind.ENUM) Modality.FINAL else concrete(a, within))) decline("actual member with another modality")
        val closed = final || e.modality == Modality.FINAL
        if (!fits(e.visibility, a.visibility, closed)) decline("actual declaration with another visibility")
        if (e.contexts != a.contexts || e.typeParams.indices.any { i -> e.typeParams[i].let { x -> val y = a.typeParams[i]; x.name != y.name || x.reified != y.reified } }) decline("actual declaration with other type parameters")
        val view = Subst.of(e.typeParams, a.typeParams.map { it.type }).then(p.view)
        if (e is FunctionSymbol) functions(e, a as FunctionSymbol, view, p.of, inherited, p.around)
        else properties(e as PropertySymbol, a as PropertySymbol, view, p.of, closed)
    }

    private fun functions(e: FunctionSymbol, a: FunctionSymbol, view: Subst, of: Subst, inherited: Boolean, around: SourceClass?) {
        if (!e.isConstructor && !alike(view(e.result), of(a.result))) decline("actual function with another result")
        if (e.composable != a.composable) decline("actual function that is composable on one side")
        if (e.isSuspend != a.isSuspend || e.isInfix && !a.isInfix || e.isInline && !a.isInline || e.isOperator && !a.isOperator) decline("actual function with other modifiers")
        if (e.params.size != a.params.size) return
        for ((i, x) in e.params.withIndex()) {
            val y = a.params[i]
            if (x.name != y.name && e.stableNames && a.stableNames) decline("actual function with other parameter names")
            if ((x.vararg == null) != (y.vararg == null)) decline("actual function with another vararg")
            if (e.isInline && (x.noinline != y.noinline || x.crossinline != y.crossinline)) decline("actual function with other modifiers")
            if (around?.kind == ClassKind.ANNOTATION) continue
            if (inherited) { if (e.hasDefault(i) != a.hasDefault(i)) decline("default in an actual declaration") }
            else if (y.default && y.expected !== e) decline("default in an actual declaration")
            // The defaults of what both override are no declaration of their own.
            else if (a.defaultSource(i)?.symbol !== e.defaultSource(i)?.symbol) decline("default in an actual declaration")
        }
    }

    private fun properties(e: PropertySymbol, a: PropertySymbol, view: Subst, of: Subst, closed: Boolean) {
        if (!alike(view(e.type), of(a.type))) decline("actual property with another type")
        if (e.composable != a.composable) decline("actual property that is composable on one side")
        if (e.isVar != a.isVar || e.isLateinit != a.isLateinit || e.isConst && !a.isConst) decline("actual property with other modifiers")
        if (e.isVar && !fits(e.setterVisibility, a.setterVisibility, closed)) decline("actual property with another visibility")
        if (e.contextParams.indices.any { e.contextParams[it].name != a.contextParams[it].name }) decline("actual property with other parameter names")
    }

    // ---- defaults ----

    /** The file of an `expect` function for a default value that another one states. It has no declarations, so that private ones are out of sight. */
    fun shadow(e: FunctionSymbol): SourceFile = e.file!!.let { SourceFile(module, it.ast, it.number, it.fragment) }

    /** The names around [e] as its declaration has them, except that an `expect` class is what stands behind it. */
    fun around(e: FunctionSymbol, file: SourceFile): Scope {
        fun header(c: SourceClass): Scope {
            val outer = c.outer as SourceClass?
            val outside = if (outer == null) file.scope else ClassScope(outer.stand!!, if (c.inner) header(outer) else header(outer).parent!!, static = !c.inner)
            return ParamScope((c.stand as SourceClass).declaredParams, outside)
        }
        val c = e.owner as SourceClass?
        val base = if (c == null) file.scope else ClassScope(c.stand!!, header(c), static = e.isConstructor)
        val own = (of(e) as FunctionSymbol).typeParams
        return if (own.isEmpty()) base else ParamScope(own, base)
    }
}
