package org.jetbrains.kotlin.direct

import org.jetbrains.kotlin.load.java.JvmAbi
import org.jetbrains.org.objectweb.asm.Label
import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.Type as AsmType

// Methods the compiler adds to a class for members that the class inherits.

private const val STATIC = Opcodes.ACC_STATIC
private const val FINAL = Opcodes.ACC_FINAL
private const val PUBLIC = Opcodes.ACC_PUBLIC
private const val SYNTHETIC = Opcodes.ACC_SYNTHETIC
private const val BRIDGE = Opcodes.ACC_BRIDGE
private const val ABSTRACT = Opcodes.ACC_ABSTRACT

/** Takes over the annotations that a class file has for the member [s], which its symbol does not keep. */
private fun ClassGen.annotate(copy: CallableSymbol, s: CallableSymbol) {
    if (s.origin != Origin.KOTLIN && s.origin != Origin.JAVA) return
    for (m in methods(s)) {
        val method = module.classFile(s.owner!!.jvmName)?.method(m.name, raw(m.desc)) ?: continue
        fun notes(all: List<AnnotationData>) = all.filter { it.desc != "Lorg/jetbrains/annotations/NotNull;" && it.desc != "Lorg/jetbrains/annotations/Nullable;" }.mapNotNull { a ->
            if (s.origin == Origin.JAVA && module.module.library.classFile(a.name) == null && module.module.classifierByPath(a.name.replace('$', '.')) != null) decline("annotation of an inherited member")
            module.module.library.let { if (s.origin == Origin.JAVA) it.javaNote(a) else it.note(a) } }
        for ((i, all) in method.paramAnnotations) {
            val notes = notes(all)
            if (notes.isEmpty()) continue
            // A method of Kotlin has its receiver among the parameters.
            val extended = s.origin == Origin.KOTLIN && s.receiver != null
            if (extended && i == s.contexts || copy is PropertySymbol && i < s.contexts) decline("annotation of an inherited member")
            if (copy is FunctionSymbol) copy.params[if (extended && i > s.contexts) i - 1 else i].notes = notes else (copy as PropertySymbol).setterParamNotes = notes
        }
        val notes = notes(method.annotations)
        if (copy is FunctionSymbol) copy.notes = notes else if (m.setter) (copy as PropertySymbol).setterNotes = notes else (copy as PropertySymbol).getterNotes = notes
    }
}

private fun Library.note(a: AnnotationData): Note = Note(a.name.replace('$', '.'), a.visible, a.values.map { (name, value) -> name to argument(value, a.enums[name]) }, classByJavaName(a.name))

/** An annotation of a Java member as K2 has it, which looks at the declaration of the annotation as if it was one of Kotlin. Without a declaration there is none. */
private fun Library.javaNote(a: AnnotationData): Note? {
    if (a.name == "java/lang/Deprecated") return Note("kotlin/Deprecated", true, listOf("message" to "Deprecated in Java"), classByJavaName("kotlin/Deprecated"))
    val kept = (classFile(a.name) ?: return null).annotations.find { it.name == "java/lang/annotation/Retention" || it.name == "kotlin/annotation/Retention" }?.values?.get("value")
    return note(a).let { Note(it.id, kept == null || kept == "RUNTIME", it.args, it.symbol) }
}

/** The method that gives the value of the parameter [name] of an annotation class. */
internal fun memberOf(annotation: ClassSymbol, name: String): String = annotation.properties(name).singleOrNull()?.getter?.name ?: name

/** The default of a parameter of a compiled annotation class. */
internal fun Library.defaultOf(annotation: ClassSymbol, p: Param): Any? {
    val default = classFile(annotation.jvmName)?.methods?.find { it.name == memberOf(annotation, p.name) }?.default ?: return null
    val element = p.type.classType?.let { if (it.symbol.id == "kotlin/Array") it.args[0].type.classType else it }
    if (element?.symbol?.id.orEmpty().removeSuffix("Array") in unsignedIntegers) return null
    return argument(default.values["value"], default.enums["value"])
}

private fun Library.argument(value: Any?, enum: String?): Any = when {
    value is List<*> -> value.map { argument(it, enum) }
    enum != null -> EntryValue(classByJavaName(enum.substring(1, enum.length - 1)) ?: decline("annotation of an inherited member"), value as String)
    value is AnnotationData -> note(value)
    value is AsmType && value.sort == AsmType.OBJECT -> ClassValue(classByJavaName(value.internalName)?.takeIf { it.jvmName == value.internalName && !it.value }?.plain(false) ?: decline("annotation of an inherited member"))
    value is IntArray -> value.toList()
    value is LongArray -> value.toList()
    value is ByteArray -> value.toList()
    value is ShortArray -> value.toList()
    value is CharArray -> value.toList()
    value is BooleanArray -> value.toList()
    value is FloatArray -> value.toList()
    value is DoubleArray -> value.toList()
    value is String || value is Number || value is Boolean || value is Char -> value
    else -> decline("annotation of an inherited member")
}

/** An inherited member in the terms of [c], where [view] is the supertype that declares it. */
private fun copyInto(c: SourceClass, s: CallableSymbol, view: ClassType): CallableSymbol {
    val params = s.typeParams.map { TypeParam(it.name, it.variance, it.reified) }
    val outer = substOf(view)
    val subst = if (params.isEmpty()) outer else Subst.of(s.typeParams, params.map { it.type }).then(outer)
    for ((i, p) in s.typeParams.withIndex()) {
        params[i].boundsBy { p.bounds.map { subst(it) } }
        params[i].bounded = true
    }
    val copy = when (s) {
        is FunctionSymbol -> FunctionSymbol(s.name).also { f ->
            f.params = s.params.map { p -> Param(p.name, subst(p.type), p.default && !s.defaultsApart, p.vararg?.let { subst(it) }, p.crossinline, p.noinline).also { it.notes = p.notes } }
            f.contexts = s.contexts
            f.result = subst(s.result)
            f.isOperator = s.isOperator
            f.isInfix = s.isInfix
            f.isSuspend = s.isSuspend
            f.jvmName = s.jvmName
            f.explicitName = s.explicitName
        }
        is PropertySymbol -> PropertySymbol(s.name).also { p ->
            p.type = subst(s.type)
            p.contextParams = s.contextParams.map { Param(it.name, subst(it.type)) }
            p.isVar = s.isVar
            p.setterVisibility = s.setterVisibility
            p.customGetter = s.customGetter
            p.customSetter = s.customSetter
            p.getterNotes = s.getterNotes
            p.setterNotes = s.setterNotes
            p.setterParamNotes = s.setterParamNotes
            p.getter = accessor(p, s.getter?.base?.takeIf { s.origin != Origin.BUILTIN } ?: JvmAbi.getterName(s.name), setter = false)
            if (s.isVar) p.setter = accessor(p, s.setter?.base ?: JvmAbi.setterName(s.name), setter = true)
        }
    }
    copy.typeParams = params
    copy.receiver = s.receiver?.let { subst(it) }
    copy.composition = s.composition?.copy()
    copy.owner = c
    copy.file = c.file
    copy.pack = c.pack
    copy.jvmOwner = c.jvmName
    copy.visibility = s.visibility
    copy.modality = Modality.OPEN
    copy.isOverride = true
    copy.notes = s.notes
    copy.returnStatus = s.returnStatus
    return copy
}

private fun same(a: CallableSymbol, b: CallableSymbol, view: ClassType): Boolean = when {
    a is FunctionSymbol && b is FunctionSymbol -> overrides(a, Subst.NONE, b, substOf(view))
    a is PropertySymbol && b is PropertySymbol -> overridesProperty(a, Subst.NONE, b, substOf(view))
    else -> false
}

private fun declared(c: SourceClass, name: String): List<CallableSymbol> = c.functions(name) + c.properties(name)
private fun members(c: ClassSymbol, name: String): List<Member<out CallableSymbol>> = c.allFunctions(name) + c.allProperties(name)
private fun names(c: ClassSymbol): List<String> = c.ancestry.keys.flatMap { it.memberNames }.distinct()
private fun superclass(c: ClassSymbol): ClassSymbol? = c.supertypes.firstOrNull { !it.symbol.isInterface }?.symbol

/** One JVM method of a member: the function itself, a getter or a setter. */
private class Method(val symbol: CallableSymbol, val name: String, val desc: String, val setter: Boolean)

private fun methods(s: CallableSymbol): List<Method> = when (s) {
    is FunctionSymbol -> listOf(Method(s, boxName(s), boxDesc(s, s.desc()), false))
    is PropertySymbol -> listOfNotNull(s.getter?.let { Method(s, boxName(it), boxDesc(s, getterDesc(s)), false) }, s.setter?.takeIf { s.isVar }?.let { Method(s, boxName(it), boxDesc(s, setterDesc(s)), true) })
}

private fun ClassGen.headerOf(m: Method): Header =
    if (m.symbol is FunctionSymbol) header(m.symbol, m.name, m.desc) else if (m.setter) setterHeader(m.symbol as PropertySymbol) else getterHeader(m.symbol as PropertySymbol)

/** The exceptions that the declaration of a method names. */
private fun ClassGen.throws(m: Method): List<String> = when (val s = m.symbol) {
    is FunctionSymbol if s.origin == Origin.SOURCE -> s.throws
    is PropertySymbol if s.origin == Origin.SOURCE -> (if (m.setter) s.setter else s.getter)?.traits?.throws.orEmpty()
    else -> module.classFile(s.owner!!.jvmName)?.method(m.name, raw(m.desc))?.throws.orEmpty()
}

/** A method that stands for an inherited body names the same exceptions. */
private fun ClassGen.declareThrows(copy: CallableSymbol, s: CallableSymbol) {
    for (m in methods(s)) {
        val thrown = Traits().also { it.throws = throws(m) }.takeIf { it.throws.isNotEmpty() } ?: continue
        if (copy is FunctionSymbol) copy.traits = thrown else (copy as PropertySymbol).let { if (m.setter) it.setter else it.getter }?.traits = thrown
    }
}

private fun visibility(m: Method): Int = when ((if (m.setter) (m.symbol as PropertySymbol).setterVisibility else m.symbol.visibility)) {
    Visibility.PROTECTED -> Opcodes.ACC_PROTECTED
    else -> PUBLIC
}

/** Loads the parameters of a method as the ones of another method take them. */
private fun arguments(g: MethodGen, from: String, to: String, first: Int) {
    val have = paramDescs(from)
    val want = paramDescs(to)
    if (have.size != want.size) decline("inherited method shape")
    var at = first
    for ((i, d) in have.withIndex()) { g.load(d, at); g.coerce(d, want[i]); at += sizeOf(d) }
}

private fun giveBack(g: MethodGen, from: String, to: String) {
    val back = resultOf(to)
    g.coerce(resultOf(from), back)
    g.ret(back)
}

// ---- members from delegates ----

/** What a class has for a member of an interface that it, or a superclass, implements `by` a value. */
internal fun fromDelegate(c: ClassSymbol, s: CallableSymbol): CallableSymbol? {
    if (s.owner?.isInterface != true || s.modality != Modality.ABSTRACT && s.origin != Origin.SOURCE && s.origin != Origin.KOTLIN) return null
    val k = generateSequence(c) { superclass(it) }.firstOrNull { k -> k is SourceClass && k.delegates.any { (t, _) -> t.symbol.ancestry.containsKey(s.owner!!) } } as SourceClass? ?: return null
    return copyInto(k, s, k.ancestry.getValue(s.owner!!))
}

/** Forwards the members of interfaces implemented `by` a value, except those the class declares itself. */
internal fun ClassGen.delegated(c: SourceClass) {
    for ((type, field) in c.delegates) {
        val names = type.symbol.ancestry.keys.filter { it.isInterface }.flatMap { it.memberNames }.distinct()
        for (name in names) for (m in members(type.symbol, name)) {
            val s = m.symbol
            if (!s.owner!!.isInterface || s.visibility == Visibility.PRIVATE || s.isStatic) continue
            if ((s.origin == Origin.JAVA || s.origin == Origin.BUILTIN) && s.modality != Modality.ABSTRACT) continue
            val view = c.ancestry[s.owner!!] ?: decline("delegated member")
            if ((declared(c, name) + fromDelegates).any { it.name == name && same(it, s, view) }) continue
            val copy = copyInto(c, s, view)
            annotate(copy, s)
            adopted[s] = copy
            fromDelegates.add(copy)
            for ((own, target) in methods(copy).zip(methods(s))) method(visibility(own) or varargs(copy), own.name, own.desc, null, header = headerOf(own)) { g ->
                guards(g, own)
                val promises = s.origin == Origin.JAVA && copy is FunctionSymbol
                // Java promises that these are not null, and here code of Kotlin relies on it.
                if (promises) { var at = 1; for ((i, d) in paramDescs(own.desc).withIndex()) { if (!isPrimitive(raw(d)) && isPromised(copy.params[i].type)) check(g, at, copy.params[i].name); at += sizeOf(d) } }
                if (!field.fieldStatic) g.load(OBJECT, 0)
                g.field(field, false)
                g.coerce(fieldDesc(field), s.owner!!.reference)
                arguments(g, own.desc, target.desc, 1)
                g.iface(s.owner!!.jvmName, target.name, target.desc)
                if (promises && isPromised(copy.result) && copy.result.symbol != null) g.checkResult("${s.name}(...)")
                giveBack(g, target.desc, own.desc)
            }
        }
    }
}

/** The member with the more specific result comes first. */
internal fun narrower(a: Member<out CallableSymbol>, b: Member<out CallableSymbol>): Int {
    fun result(m: Member<out CallableSymbol>) = substOf(m.owner)(m.symbol.let { if (it is FunctionSymbol) it.result else (it as PropertySymbol).type })
    val x = result(a)
    val y = result(b)
    if (x == y) return 0
    val below = Infer().let { i -> i.check { i.sub(x, y) } }
    val above = Infer().let { i -> i.check { i.sub(y, x) } }
    // Of two that suit each other, the one that is sure about null says more.
    if (below && above && (x is FlexType) != (y is FlexType)) return if (x is FlexType) 1 else -1
    return if (below) -1 else if (above) 1 else 0
}

/** The flag of a method whose last parameter takes any number of values. In one that suspends, the continuation is the last. */
internal fun varargs(s: CallableSymbol) = if (s is FunctionSymbol && !s.isSuspend && s.params.lastOrNull()?.vararg != null) Opcodes.ACC_VARARGS else 0

private fun ClassGen.guards(g: MethodGen, m: Method) {
    val descs = paramDescs(m.desc)
    when (val s = m.symbol) {
        is FunctionSymbol -> checks(g, s, 1, descs)
        is PropertySymbol -> if (m.setter && refusesNull(descs.last(), s.type)) check(g, 1 + descs.dropLast(1).sumOf { sizeOf(it) }, "<set-?>")
    }
}

// ---- bodies from interfaces ----

/** Repeats the inherited interface methods that have a body, so that older code and Java see them in the class. */
internal fun ClassGen.defaultMethods(c: SourceClass) {
    val parent = superclass(c)
    val compatible = module.module.compatible(c)
    for (name in names(c)) for (m in members(c, name)) {
        val s = m.symbol
        if (!compiledDefault(s) || s in adopted || fromDelegates.any { it.name == name && same(it, s, m.owner) }) continue
        if (parent != null && parent.ancestry.containsKey(s.owner!!) && members(parent, name).any { it.symbol === s }) continue
        if (!compatible && methods(s).none { elsewhere(s, it) }) {
            // The superclass can have a method that calls the body of another interface.
            if (parent != null && members(parent, name).any { o -> compiledDefault(o.symbol) && methods(o.symbol).any { elsewhere(o.symbol, it) } }) decline("body of an interface in place of an inherited one")
            continue
        }
        val copy = copyInto(c, s, m.owner)
        annotate(copy, s)
        declareThrows(copy, s)
        adopted[s] = copy
        val from = c.supertypes.first { it.symbol.isInterface && it.symbol.ancestry.containsKey(s.owner!!) }.symbol
        for ((own, target) in methods(copy).zip(methods(s))) {
            if (declares(own.name, own.desc)) continue
            method(visibility(own) or BRIDGE or varargs(copy), own.name, own.desc, null, header = headerOf(own)) { g ->
                atClass(g)
                g.load(OBJECT, 0)
                arguments(g, own.desc, target.desc, 1)
                if (elsewhere(s, target)) g.static("${s.owner!!.jvmName}\$DefaultImpls", target.name, "(L${s.owner!!.jvmName};" + target.desc.substring(1))
                else g.special(from.jvmName, target.name, target.desc, true)
                giveBack(g, target.desc, own.desc)
            }
            if (c.value) {
                val desc = "(" + selfDesc(c) + own.desc.substring(1)
                val accessor = if (own.symbol is PropertySymbol) (if (own.setter) own.symbol.setter else own.symbol.getter) else null
                method(visibility(own) or STATIC or varargs(copy), accessor?.name ?: (copy as FunctionSymbol).binaryName(), desc, c, header = headerOf(own).onValue(c, own.desc)) { g ->
                    g.load(selfDesc(c), 0)
                    g.coerce(selfDesc(c), "L$name;")
                    var at = sizeOf(selfDesc(c))
                    for (d in paramDescs(own.desc)) { g.load(d, at); at += sizeOf(d) }
                    g.virtual(name, own.name, own.desc)
                    g.ret(resultOf(own.desc))
                }
            }
        }
    }
}

private fun compiledDefault(s: CallableSymbol) =
    s.owner!!.isInterface && s.modality != Modality.ABSTRACT && s.visibility != Visibility.PRIVATE && !s.isStatic && (s.origin == Origin.SOURCE || s.origin == Origin.KOTLIN)

/** The method a class has for a member that it inherits with a body from an interface. */
internal fun ClassGen.inheritedMethod(c: ClassSymbol, s: CallableSymbol, setter: Boolean): Pair<String, String>? {
    if (!compiledDefault(s)) return null
    val k = generateSequence(c) { superclass(it) }.lastOrNull { it.ancestry.containsKey(s.owner!!) } ?: return null
    val view = k.ancestry.getValue(s.owner!!)
    if (k is SourceClass && !module.module.compatible(k) && methods(s).none { elsewhere(s, it) }) return null
    if (k is SourceClass) return methods(copyInto(k, s, view)).firstOrNull { it.setter == setter }?.let { it.name to it.desc }
    val name = methods(s).firstOrNull { it.setter == setter }?.name ?: return null
    val subst = substOf(view)
    val types = if (s is PropertySymbol) s.inputs + (if (setter) listOf(s.type) else emptyList()) else (s as FunctionSymbol).inputs
    val params = types.joinToString("", "(", ")") { descOf(subst(it)) }
    return module.classFile(k.jvmName)?.methods?.firstOrNull { it.name == name && it.desc.startsWith(raw(params)) && it.access and SYNTHETIC == 0 }?.let { it.name to it.desc }
}

/** Whether an older compiler put the body in a separate class. */
private fun ClassGen.elsewhere(s: CallableSymbol, m: Method): Boolean =
    s.origin == Origin.KOTLIN && module.classFile(s.owner!!.jvmName)?.method(m.name, raw(m.desc))?.let { it.access and ABSTRACT != 0 } == true

/** The class that holds static versions of the methods with a body, for code compiled when interfaces could not have them. */
internal class DefaultImpls(private val gen: ClassGen, private val c: SourceClass) {
    private val out: ClassGen by lazy(LazyThreadSafetyMode.NONE) { gen.module.defaultImpls(gen) }

    /** Without compatibility only the bodies that an older compiler put into such a class need one here. */
    private val compatible = gen.module.module.compatible(c)

    fun write() {
        // The members of an annotation have no code, but what stands on them needs a place.
        if (c.kind == ClassKind.ANNOTATION) { for (p in c.allDeclaredProperties) if (p.annotated) out.annotationsOf(p); return }
        if (compatible) for (f in c.allDeclaredFunctions) {
            if (f.visibility == Visibility.PRIVATE) continue
            if (f.modality != Modality.ABSTRACT) for (m in methods(f)) add(m, m)
            if (!f.composable && f.params.any { it.default }) forward(f.binaryName() + "\$default", gen.module.defaultDesc(f), gen.defaultsHeader(f))
        }
        if (compatible) for (p in c.allDeclaredProperties) {
            if (p.modality != Modality.ABSTRACT && p.visibility != Visibility.PRIVATE) for (m in methods(p)) if (!m.setter || p.setterVisibility != Visibility.PRIVATE) add(m, m)
            if (p.annotated) out.annotationsOf(p)
        }
        for (name in names(c)) for (m in members(c, name)) {
            val s = m.symbol
            if (s.owner === c || !compiledDefault(s) || !compatible && methods(s).none { gen.elsewhere(s, it) }) continue
            val copy = copyInto(c, s, m.owner)
            gen.annotate(copy, s)
            gen.declareThrows(copy, s)
            for ((own, target) in methods(copy).zip(methods(s))) add(own, target)
        }
    }

    private fun forward(name: String, desc: String, header: Header) = out.method(PUBLIC or STATIC or SYNTHETIC, name, desc, null, header = header) { g ->
        gen.atClass(g)
        arguments(g, desc, desc, 0)
        g.static(gen.name, name, desc, true)
        g.ret(resultOf(desc))
    }

    private fun add(own: Method, target: Method) {
        val s = own.symbol
        val full = "(L${gen.name};" + own.desc.substring(1)
        val name = "access$${own.name}\$jd"
        val there = gen.elsewhere(target.symbol, target)
        if (!there) gen.method(PUBLIC or STATIC or SYNTHETIC or varargs(s), name, full, null) { g ->
            gen.atClass(g)
            g.load(OBJECT, 0)
            arguments(g, own.desc, target.desc, 1)
            g.special(gen.name, target.name, target.desc, true)
            giveBack(g, target.desc, own.desc)
        }
        val inner = gen.headerOf(own)
        // A library of an older mode has nothing but such a method itself, so the one here is not old either.
        val header = Header(gen.staticSignature(c, s, own.setter), inner.result, listOf(if (c.isLocal || s.isHidden) null else NOT_NULL) + inner.params, if (there) inner.notes else inner.notes + Note("java/lang/Deprecated", true, emptyList()), deprecated = !there, hidden = s.isHidden,
            paramNotes = if (inner.paramNotes.isEmpty()) emptyList() else listOf(emptyList<Note>()) + inner.paramNotes, throws = inner.throws?.asList().orEmpty())
        out.method(PUBLIC or STATIC or varargs(s), own.name, full, null, header = header) { g ->
            gen.atClass(g)
            if (there) {
                g.load(OBJECT, 0)
                arguments(g, own.desc, target.desc, 1)
                g.static("${target.symbol.owner!!.jvmName}\$DefaultImpls", target.name, "(L${target.symbol.owner!!.jvmName};" + target.desc.substring(1))
                giveBack(g, target.desc, own.desc)
            } else {
                arguments(g, full, full, 0)
                g.static(gen.name, name, full, true)
                g.ret(resultOf(full))
            }
        }
    }
}

// ---- collections ----

private const val COLLECTIONS = "kotlin/collections/"
private val mutable = listOf("Collection", "Set", "List", "Map", "Map.Entry", "Iterable", "Iterator", "ListIterator")
    .associate { COLLECTIONS + it to COLLECTIONS + if (it == "Map.Entry") "MutableMap.MutableEntry" else "Mutable$it" }

/** Methods with a body that Java adds to its collections and that change them. */
private val javaMutators = mapOf(
    "MutableCollection" to listOf("removeIf"),
    "MutableList" to listOf("replaceAll", "sort", "addFirst", "addLast", "removeFirst", "removeLast"),
    "MutableMap" to listOf("computeIfAbsent", "computeIfPresent", "compute", "merge", "putIfAbsent", "replaceAll", "replace"),
)

/**
 * Java collections can be changed. A class that implements only the read-only
 * Kotlin view refuses to do so. The result is what Java needs beside the
 * members of the class that take the place of a refusal.
 */
internal fun ClassGen.mutators(c: SourceClass): List<String> {
    val chosen = readOnlyViews(c)
    if (chosen.isEmpty()) return emptyList()
    val needed = ArrayList<String>()
    val present = HashSet<String>()
    var k = superclass(c)
    while (k != null) {
        for (id in readOnlyViews(k)) for (f in mutating(id)) stub(c, id, f).let { present.add(it.name + it.desc()) }
        k = superclass(k)
    }
    for (id in chosen) for (f in mutating(id)) {
        val copy = stub(c, id, f)
        if (!present.add(copy.name + copy.desc())) continue
        val named = c.allFunctions(f.name)
        if (named.any { it.symbol.visibility == Visibility.INTERNAL && it.symbol.params.size == copy.params.size }) decline("internal member with the name of one of a Java collection")
        val own = named.filter { has(c, it, copy) }
        if (own.isNotEmpty()) {
            // The class inherits a body from the interface as it is.
            if (own.all { m -> compiledDefault(m.symbol) && m.symbol !in adopted && methods(m.symbol).any { it.name == copy.jvmName && raw(it.desc) == raw(f.desc()) } }) continue
            if (superclass(c).let { k -> k == null || readOnlyViews(k).isEmpty() || own.none { it.symbol.owner!! in k.ancestry } }) needed.add((if (f.name == "removeAt") "remove" else copy.jvmName) + raw(f.desc()))
            continue
        }
        if (f.name == "remove") { copy.params.forEach { it.type = Builtins.anyOrNull }; copy.typedDesc = null }
        // An element that the function returns is in a box even if it is a primitive value, and Java takes it so too.
        if (f.name != "removeAt" && isPrimitive(returnDesc(copy.result)) && !isPrimitive(returnDesc(f.result))) copy.result = copy.result.with(true)
        if (f.origin == Origin.JAVA) copy.params.forEach { if (isPrimitive(descOf(it.type))) it.type = it.type.with(true) }
        copy.typedDesc = null
        val hashed = copy.binaryName()
        if (f.name == "remove") { copy.mangled = null; copy.explicitName = true }
        if (f.name == "removeAt") { copy.mangled = null; copy.jvmName = "remove"; copy.explicitName = true }
        val name = copy.binaryName()
        val desc = copy.desc()
        fun refuse(access: Int, desc: String, header: Header?) = method(access, if (header == null) copy.jvmName else name, desc, null, header = header) { g -> unsupported(g) }
        if (c.allDeclaredFunctions.any { it.name == f.name && !it.isOverride && it.jvmName == copy.jvmName && raw(it.desc()) == raw(desc) }) decline("accidental override")
        if (declares(name, desc)) continue
        val signature = when (f.name) {
            "removeAll", "retainAll" -> "(Ljava/util/Collection<*>;)Z"
            "addAll", "putAll" -> SignatureWriter().method(copy.typeParams, copy.params.map { it.type }, copy.result.takeIf { f.name == "addAll" }, wildcards = true)
            else -> header(copy, name, desc).signature
        }
        // K2 takes the removal of a value class for a bridge to a function with a hash in its name.
        val final = if (f.name == "remove" && hashed != name) FINAL else 0
        if (final != 0) method(PUBLIC, hashed, desc, null) { g -> unsupported(g) }
        refuse(PUBLIC or if (final != 0) FINAL or BRIDGE else 0, desc, Header(signature, null, emptyList()))
        val erased = f.desc()
        if (erased != desc && !declares(copy.jvmName, erased)) refuse(PUBLIC or SYNTHETIC or BRIDGE or final, erased, null)
    }
    return needed
}

private fun unsupported(g: MethodGen) {
    g.type(Opcodes.NEW, "java/lang/UnsupportedOperationException")
    g.op(Opcodes.DUP)
    g.mv.visitLdcInsn("Operation is not supported for read-only collection")
    g.special("java/lang/UnsupportedOperationException", "<init>", "(Ljava/lang/String;)V")
    g.op(Opcodes.ATHROW)
}

private fun readOnlyViews(c: ClassSymbol): List<String> {
    if (c.origin == Origin.JAVA) return emptyList()
    val ids = c.ancestry.keys.mapTo(HashSet()) { it.id }
    val found = mutable.keys.filter { it in ids && mutable.getValue(it) !in ids }
    return found.filter { a -> found.none { b -> a != b && c.ancestry.keys.first { it.id == b }.ancestry.keys.any { it.id == a } } }
}

private fun ClassGen.mutating(readOnly: String): List<FunctionSymbol> {
    val id = mutable.getValue(readOnly)
    val c = module.module.library.classOrNull(id) ?: decline("missing collection")
    return c.memberNames.flatMap { c.functions(it) } + javaMutators[id.removePrefix(COLLECTIONS)].orEmpty().flatMap { (c as KotlinClass).platformFunctions(it) }
}

private fun ClassGen.stub(c: SourceClass, readOnly: String, f: FunctionSymbol): FunctionSymbol {
    val view = c.ancestry.entries.first { it.key.id == readOnly }.value
    val result = copyInto(c, f, ClassType(f.owner!!, view.args, false)) as FunctionSymbol
    result.notes = emptyList()
    result.onlyOnBox = true
    // A read-only collection already promises the read-only result.
    val lifted = when (f.name) { "iterator" -> "Iterator"; "listIterator" -> "ListIterator"; "subList" -> "List"; else -> return result }
    result.result = ClassType(module.module.library.classOrNull(COLLECTIONS + lifted)!!, (result.result as ClassType).args, false)
    return result
}

/** Whether the class has a function that can stand for a stub. */
private fun ClassGen.has(c: SourceClass, m: Member<FunctionSymbol>, stub: FunctionSymbol): Boolean {
    val s = m.symbol
    if (s.modality == Modality.ABSTRACT && s.owner !== c && s !in adopted) return false
    // Java's own methods of the collection are the ones to refuse.
    if (s.owner!!.let { it.isInterface && it.origin != Origin.SOURCE && it.jvmName.startsWith("java/util/") }) return false
    if (s.params.size != stub.params.size || s.typeParams.size != stub.typeParams.size || s.receiver != null || s.isSuspend || s.visibility == Visibility.INTERNAL) return false
    val view = substOf(m.owner)
    return s.params.indices.all { view(s.params[it].type) == stub.params[it].type } && Infer().let { it.check { it.sub(view(s.result), stub.result) } }
}

/** `Collection.toArray`, which Kotlin does not declare. */
internal fun ClassGen.toArray(c: SourceClass) {
    fun collection(k: ClassSymbol) = k.ancestry.keys.any { it.id == "kotlin/collections/Collection" }
    if (collection(c) && declared(c, "toArray").any { it.visibility != Visibility.PUBLIC }) decline("toArray that is not public")
    // Only the form of Java overrides that of Java.
    if (collection(c) && declared(c, "toArray").any { f -> f is FunctionSymbol && f.params.size == 1 && f.desc() == "([$OBJECT)[$OBJECT" && (f.typeParams.size != 1 || listOf(f.params[0].type, f.result).any { t -> t.classType?.args?.singleOrNull().let { it == null || it.variance == Variance.IN || (it.type as? ParamType)?.param !== f.typeParams[0] } }) }) decline("toArray of another form")
    if (!collection(c) || generateSequence(superclass(c)) { superclass(it) }.any(::collection)) return
    val runtime = "kotlin/jvm/internal/CollectionToArray"
    if (!declares("toArray", "([$OBJECT)[$OBJECT")) method(PUBLIC, "toArray", "([$OBJECT)[$OBJECT", null, header = Header("<T:$OBJECT>([TT;)[TT;", null, emptyList())) { g ->
        g.load(OBJECT, 0)
        g.load(OBJECT, 1)
        g.static(runtime, "toArray", "(Ljava/util/Collection;[$OBJECT)[$OBJECT")
        g.ret("[$OBJECT")
    }
    if (!declares("toArray", "()[$OBJECT")) method(PUBLIC, "toArray", "()[$OBJECT", null) { g ->
        g.load(OBJECT, 0)
        g.static(runtime, "toArray", "(Ljava/util/Collection;)[$OBJECT")
        g.ret("[$OBJECT")
    }
}

// ---- bridges ----

/** How many leading parameters of a builtin member Java declares as plain objects, for the members where Kotlin is stricter. */
internal val asks = mapOf(
    "Collection.contains/1" to 1, "MutableCollection.remove/1" to 1, "Map.containsKey/1" to 1, "Map.containsValue/1" to 1, "MutableMap.remove/2" to 2,
    "List.indexOf/1" to 1, "List.lastIndexOf/1" to 1, "Map.getOrDefault/2" to 1, "Map.get/1" to 1, "MutableMap.remove/1" to 1,
)
private val generic = setOf("Map.getOrDefault/2", "Map.get/1", "MutableMap.remove/1", "Map.keys", "Map.values", "Map.entries", "MutableList.removeAt/1")
private val twice = setOf("Map.getOrDefault/2", "Map.get/1", "MutableMap.remove/1")
private val renamed = setOf("Collection.size", "Map.size", "Map.keys", "Map.values", "Map.entries", "MutableList.removeAt/1")

/** Methods that lead from the signatures of supertypes to the ones a class really has. */
internal class Bridges(private val gen: ClassGen, private val c: SourceClass) {
    /** A builtin member that Java names or types differently. */
    private class Special(val key: String, val method: Method) {
        val checked get() = asks[key] ?: 0

        /** The signature of Java, with the result of [own] when Java makes it a type argument. */
        fun desc(own: String): String {
            if (key !in generic) return method.desc
            val params = paramDescs(method.desc)
            val given = paramDescs(own)
            return params.indices.joinToString("", "(", ")") { if (it < checked) params[it] else given[it] } + resultOf(own)
        }
    }

    private val parent = superclass(c)

    fun write() {
        for (name in names(c)) for (m in members(c, name)) {
            val s = m.symbol
            if (s.visibility == Visibility.PRIVATE || s.isStatic) continue
            val copy = gen.adopted[s]
            if (copy != null) { for ((own, _) in methods(copy).zip(methods(s))) target(own, Member(copy, c.self), true); continue }
            // The copy of an equal member stands for this one too.
            if (s.owner !== c && gen.adopted.values.any { it.name == name && same(it, s, m.owner) }) continue
            for (t in methods(s)) target(t, m, s.owner === c)
        }
    }

    private fun target(m: Method, member: Member<out CallableSymbol>, own: Boolean) {
        val s = m.symbol
        if (c.isInterface && !own) return
        val view = member.owner
        val shapes = ArrayList<Method>()
        for ((a, v) in c.ancestry) {
            if (a === s.owner && !(own && a !== c)) continue
            // An interface has the bridges of its own bodies.
            if (!own && compiledDefault(s) && s.owner!!.ancestry.containsKey(a)) continue
            for (o in if (s is FunctionSymbol) a.functions(s.name) else a.properties(s.name)) {
                if (o === s || o.visibility == Visibility.PRIVATE || o.isStatic || !covers(s, view, o, v)) continue
                methods(o).firstOrNull { it.setter == m.setter }?.let { shapes.add(it) }
            }
        }
        // A builtin interface with a body needs no bridge: the method is the one of Java.
        val special = if (!own && s.origin == Origin.BUILTIN && s.modality != Modality.ABSTRACT && parent?.ancestry?.containsKey(s.owner!!) != true) null else shapes.firstNotNullOfOrNull { special(it) } ?: if (own) null else special(m)
        if (shapes.any { it.name == m.name && it.desc != m.desc && raw(it.desc) == raw(m.desc) }) decline("bridge that only boxes a value class")
        val blocked = HashSet<String>()
        if (own || s.modality == Modality.FINAL) blocked.add(m.name + m.desc)
        var name = m.name
        var desc = m.desc
        val header = if (own) gen.headerOf(m) else null
        val noted = header?.notes.orEmpty()
        val throws = header?.throws?.asList().orEmpty()
        if (special != null) {
            val mine = if (own) m else methods(copyInto(c, s, view)).first { it.setter == m.setter }
            val java = special.method
            val desired = special.desc(mine.desc)
            val finals = finals(special, s)
            if (java.name + desired !in blocked && java.name + desired !in finals && (own || mine.name + mine.desc != java.name + desired)) {
                if (!own) {
                    val found = above(special, m)
                    if (found == null) {
                        if (!gen.declares(mine.name, mine.desc)) gen.method(visibility(mine) or ABSTRACT, mine.name, mine.desc, null, header = Header(gen.headerOf(mine).signature, null, emptyList()), code = null)
                    } else if (s.modality != Modality.FINAL && !gen.declares(mine.name, mine.desc)) {
                        gen.method(visibility(mine) or BRIDGE, mine.name, mine.desc, null) { g ->
                            g.load(OBJECT, 0)
                            arguments(g, mine.desc, found.second, 1)
                            g.special(parent!!.jvmName, found.first, found.second)
                            giveBack(g, found.second, mine.desc)
                        }
                    }
                    name = mine.name
                    desc = mine.desc
                }
                val flags = if (c.isInterface) PUBLIC or BRIDGE else if (c.value && s is PropertySymbol) PUBLIC or SYNTHETIC or BRIDGE else PUBLIC or FINAL or BRIDGE
                if (special.key in twice && java.desc != desired && java.name + java.desc !in blocked && java.name + java.desc !in finals && !gen.declares(java.name, java.desc)) lead(flags or SYNTHETIC, java.name, java.desc, name, desc, special, null, noted, throws)
                if (!gen.declares(java.name, desired)) {
                    val back = resultOf(mine.desc)
                    val signature = if (special.key in generic && flags and SYNTHETIC == 0) SignatureWriter().method(s.typeParams, (mine.symbol as? FunctionSymbol)?.params.orEmpty().mapIndexed { i, p -> if (i < special.checked) Builtins.anyOrNull else p.type }, result(mine.symbol), !isPrimitive(resultOf(desired)) && !isMarked(back)) else null
                    lead(flags, java.name, desired, name, desc, special, signature, noted, throws)
                }
                blocked.add(name + desc)
            }
            blocked.addAll(finals)
        }
        // An abstract member that no body stands behind has nothing to lead to.
        if (!own && !implemented(s) || !own && c.isInterface) return
        for (shape in shapes) {
            if (!own && parent != null && parent.ancestry.containsKey(s.owner!!) && shapes.any { it.name == shape.name && it.desc == shape.desc && parent.ancestry.containsKey(it.symbol.owner!!) }) continue
            if (shape.name + shape.desc in blocked || shape.name == name && shape.desc == desc || gen.declares(shape.name, shape.desc)) continue
            if (shape.symbol.modality == Modality.FINAL || closed(shape)) continue
            lead(PUBLIC or SYNTHETIC or BRIDGE, shape.name, shape.desc, name, desc, null, null, noted, if (shape.symbol.origin == Origin.JAVA) throws else gen.throws(shape).ifEmpty { throws })
        }
    }

    private fun result(s: CallableSymbol): Type = if (s is FunctionSymbol) s.result else (s as PropertySymbol).type

    private fun covers(s: CallableSymbol, view: ClassType, o: CallableSymbol, v: ClassType): Boolean = when {
        s is FunctionSymbol && o is FunctionSymbol -> overrides(s, if (view.symbol === c) Subst.NONE else substOf(view), o, substOf(v))
        s is PropertySymbol && o is PropertySymbol -> overridesProperty(s, if (view.symbol === c) Subst.NONE else substOf(view), o, substOf(v))
        else -> false
    }

    private fun implemented(s: CallableSymbol): Boolean = s.modality != Modality.ABSTRACT || parent != null && parent.origin == Origin.JAVA && parent.ancestry.containsKey(s.owner!!)

    private fun special(m: Method): Special? {
        val s = m.symbol
        if (s.origin != Origin.BUILTIN || m.setter) return null
        val owner = s.owner!!.id
        val key = owner.removePrefix(COLLECTIONS) + "." + s.name + if (s is FunctionSymbol) "/${s.params.size}" else ""
        val known = if (owner.startsWith(COLLECTIONS)) key in asks || key in renamed else when (owner) {
            "kotlin/CharSequence" -> s.name == "length" || s.name == "get"
            "kotlin/Number" -> s.name.startsWith("to") && s.name != "toChar"
            else -> false
        }
        return if (known) Special(key, m) else null
    }

    /** The signatures that a superclass from Kotlin has already closed for this member. */
    private fun finals(special: Special, s: CallableSymbol): Set<String> {
        val result = HashSet<String>()
        val java = special.method
        var k = parent
        while (k != null) {
            if (k.origin != Origin.SOURCE) for (m in gen.module.classFile(k.jvmName)?.methods.orEmpty()) if (m.name == java.name && m.access and FINAL != 0) result.add(m.name + m.desc)
            if (k is SourceClass && k.ancestry.containsKey(java.symbol.owner!!)) {
                val there = members(k, s.name).firstOrNull { m -> m.symbol::class == s::class && (m.symbol !is FunctionSymbol || m.symbol.params.size == (s as FunctionSymbol).params.size) && reaches(m, java.symbol, k) }
                if (there != null) {
                    val mine = methods(if (there.symbol.owner === k) there.symbol else copyInto(k, there.symbol, there.owner)).first { !it.setter }
                    for (desc in listOf(special.desc(mine.desc)) + if (special.key in twice) listOf(java.desc) else emptyList()) if (java.name + desc != mine.name + mine.desc) result.add(java.name + desc)
                }
            }
            k = superclass(k)
        }
        return result
    }

    private fun reaches(m: Member<out CallableSymbol>, o: CallableSymbol, k: SourceClass): Boolean {
        val s = m.symbol
        if (s === o) return true
        val v = k.ancestry[o.owner!!] ?: return false
        val view = if (s.owner === k) Subst.NONE else substOf(m.owner)
        return if (s is FunctionSymbol) overrides(s, view, o as FunctionSymbol, substOf(v)) else overridesProperty(s as PropertySymbol, view, o as PropertySymbol, substOf(v))
    }

    /** The method with a body that a superclass has for an inherited member, or null when there is none. */
    private fun above(special: Special, m: Method): Pair<String, String>? {
        val s = m.symbol
        if (s.origin != Origin.BUILTIN && !s.owner!!.isInterface) return if (s.modality == Modality.ABSTRACT) null else m.name to m.desc
        var k = parent
        while (k != null) {
            if (k is SourceClass) {
                if (k.delegates.any { (t, _) -> t.symbol.ancestry.containsKey(s.owner!!) }) return methods(copyInto(k, s, k.ancestry.getValue(s.owner!!))).first { it.setter == m.setter }.let { it.name to it.desc }
            } else {
                val file = gen.module.classFile(k.jvmName)
                // A method of Java can have a narrower result. Its bridge would lead back here.
                for ((n, d) in listOf(special.method.name to raw(special.method.desc), m.name to raw(m.desc))) if (k.origin == Origin.JAVA)
                    file?.methods?.find { it.name == n && it.access and (STATIC or BRIDGE) == 0 && it.desc != d && it.desc.substringBefore(')') == d.substringBefore(')') }?.let { return if (it.access and ABSTRACT != 0) null else n to it.desc }
                for ((n, d) in listOf(special.method.name to special.method.desc, m.name to m.desc)) file?.method(n, raw(d))?.let { return if (it.access and ABSTRACT != 0) null else n to d }
            }
            k = superclass(k)
        }
        return if (s.owner!!.isInterface && s.modality != Modality.ABSTRACT) m.name to m.desc else null
    }

    /**
     * Whether a library superclass has a final method in place of the bridge. Any other method there does not replace
     * the bridge, not even one with the flag of a bridge: K2 also sets it on a method that calls the body in an interface.
     */
    private fun closed(shape: Method): Boolean = generateSequence(parent) { superclass(it) }.any { k ->
        k.origin != Origin.SOURCE && gen.module.classFile(k.jvmName)?.method(shape.name, raw(shape.desc))?.let { it.access and (FINAL or Opcodes.ACC_PRIVATE) == FINAL } == true
    }

    /** Writes a method that calls the method [name] of this class. */
    private fun lead(access: Int, from: String, shape: String, name: String, desc: String, special: Special?, signature: String?, notes: List<Note>, throws: List<String>) {
        gen.method(access, from, shape, null, header = Header(signature, null, emptyList(), notes, throws = throws)) { g ->
            gen.atClass(g)
            val have = paramDescs(shape)
            val want = paramDescs(desc)
            if (have.size != want.size) decline("bridge shape")
            // Java lets any object be asked for. A Kotlin collection of another type does not contain it.
            var at = 1
            for (i in 0 until (special?.checked ?: 0)) {
                if (have[i] == OBJECT && want[i] != OBJECT) refuse(g, at, want[i], special!!, i, shape)
                at += sizeOf(have[i])
            }
            g.load(OBJECT, 0)
            arguments(g, shape, desc, 1)
            if (gen.isInterface) g.iface(gen.name, name, desc) else g.virtual(gen.name, name, desc)
            giveBack(g, desc, shape)
        }
    }

    private fun refuse(g: MethodGen, slot: Int, want: String, special: Special, i: Int, shape: String) {
        val fine = Label()
        if (nullable(special, i)) { g.load(OBJECT, slot); g.mv.visitJumpInsn(Opcodes.IFNULL, fine) }
        g.load(OBJECT, slot)
        g.type(Opcodes.INSTANCEOF, internalName(boxed(want)))
        g.mv.visitJumpInsn(Opcodes.IFNE, fine)
        val back = resultOf(shape)
        if (special.key == "Map.getOrDefault/2") { g.load(paramDescs(shape)[1], 2); g.coerce(paramDescs(shape)[1], back) } else if (back == "I") g.int(-1) else g.default(back)
        g.ret(back)
        g.mv.visitLabel(fine)
    }

    /** Whether the class can hold a null that is asked for. */
    private fun nullable(special: Special, i: Int): Boolean {
        val o = special.method.symbol as FunctionSymbol
        return admitsNull(substOf(c.ancestry.getValue(o.owner!!))(o.params[i].type))
    }
}
