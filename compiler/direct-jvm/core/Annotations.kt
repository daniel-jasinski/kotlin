package org.jetbrains.kotlin.direct

import java.lang.annotation.ElementType

/** An annotation with the values the compiler knows. */
class Note(val id: String, val visible: Boolean, val args: List<Pair<String, Any>>, val symbol: ClassSymbol? = null) {
    /** The JVM name of the annotation class that holds several of them on one declaration. */
    var container: String? = null

    /** No JVM code has the annotation. That there is one shows all the same. */
    val absent: Boolean get() = symbol?.optionalTargets != null
}

/** The annotations as Java wants them, which are those that repeat in one of their container. */
internal fun packed(all: List<Note>): List<Note> {
    if (all.size < 2) return all
    val groups = all.groupBy { it.symbol ?: it }
    if (groups.size == all.size) return all
    return groups.values.map { same -> if (same.size == 1) same[0] else Note(same[0].container!!, same[0].visible, listOf("value" to same)) }
}

/** The values of annotation arguments, beside numbers, strings, [Note]s and lists of values. */
class EntryValue(val enum: ClassSymbol, val name: String)
class ClassValue(val type: ClassType)

/** A class that the source does not have. */
class ClassName(val name: String)
class UnsignedValue(val number: Number)

/** What the declaration of an annotation class says about its use. */
class AnnotationRules(val targets: Set<String>, val retention: String, val container: String? = null, val fewer: Boolean = false)

internal val defaultTargets = setOf("CLASS", "PROPERTY", "FIELD", "LOCAL_VARIABLE", "VALUE_PARAMETER", "CONSTRUCTOR", "FUNCTION", "PROPERTY_GETTER", "PROPERTY_SETTER")

/** K2 looks for these before it resolves anything else. */
internal val required = setOf("Target", "SinceKotlin", "WasExperimental", "DeprecatedSinceKotlin", "JvmRecord", "JvmExposeBoxed")

/** Annotations the compiler gives a meaning to, or that say nothing about the output. Their arguments are checked by name. */
internal val known = setOf("Suppress", "OptIn", "UnsafeVariance", "Deprecated", "JvmName", "JvmStatic", "JvmField", "JvmOverloads", "Throws", "Synchronized", "Volatile", "Transient", "JvmInline", "JvmRecord", "JvmSynthetic")

/** Those of an annotation class that say how to use it. */
private val meta = setOf("kotlin/annotation/Target", RETENTION, "kotlin/annotation/MustBeDocumented", REPEATABLE, "kotlin/RequiresOptIn", "kotlin/DslMarker")

/** Those that Java gives a meaning to and that are as good in Kotlin. */
private val javaMeta = setOf("java/lang/annotation/Inherited", JAVA_REPEATABLE, JAVA_RETENTION, "java/lang/SuppressWarnings")

/** Those of a data class that say who sees its copy function. */
private val copying = setOf("kotlin/ConsistentCopyVisibility", "kotlin/ExposedCopyVisibility")

/** Those that a nullness of a Java type is written with. On a Kotlin type they would contradict it. */
private val nullnessNotes = setOf("NotNull", "Nullable", "UnknownNullability")

internal const val CONTAINER = "\$Container"
private const val REPEATABLE = "kotlin/annotation/Repeatable"
private const val JAVA_REPEATABLE = "java/lang/annotation/Repeatable"
private const val JAVA_RETENTION = "java/lang/annotation/Retention"
private const val RETENTION = "kotlin/annotation/Retention"
internal const val JVM_WILDCARD = "kotlin/jvm/JvmWildcard"
internal const val SUPPRESS_WILDCARDS = "kotlin/jvm/JvmSuppressWildcards"
private val wildcards = setOf(JVM_WILDCARD, SUPPRESS_WILDCARDS)

/** They give an interface or a class the other one of the two ways to compile bodies of interface members. */
private const val COMPATIBLE = "kotlin/jvm/JvmDefaultWithCompatibility"
private const val INCOMPATIBLE = "kotlin/jvm/JvmDefaultWithoutCompatibility"

/** Whether code from before JVM defaults finds the bodies of interface members in a class beside the interface, and in the classes that inherit them. */
internal fun Module.compatible(c: SourceClass): Boolean = c.otherDefaults != options.compatible

/** Whether an annotation of the class asks for the other way. */
internal fun Module.otherDefaults(file: SourceFile, node: Int, scope: Scope): Boolean {
    val ast = file.ast
    return ast.children(ast.child(node, MODIFIER_LIST), ANNOTATION_ENTRY).any { annotationName(ast, it).startsWith("JvmDefaultWith") && annotationClass(file, it, scope)?.id == (if (options.compatible) INCOMPATIBLE else COMPATIBLE) }
}

internal const val SUBCLASS_OPT_IN = "kotlin/SubclassOptInRequired"

/** What the declaration of an opt-in marker may not list, and the places where the compiler takes one. */
private val unmarkable = setOf("EXPRESSION", "FILE", "TYPE", "TYPE_PARAMETER")
private val marked = setOf("CLASS", "ANNOTATION_CLASS", "FUNCTION", "CONSTRUCTOR", "PROPERTY", "PROPERTY_SETTER", "TYPEALIAS")

/** Reads the rules of a compiled annotation class. */
internal fun Library.annotationRules(c: ClassSymbol): AnnotationRules = rules.getOrPut(c.jvmName) {
    c.optionalTargets?.let { return@getOrPut AnnotationRules(it, "BINARY") }
    val file = classFile(c.jvmName) ?: decline("annotation class without a class file")
    fun find(id: String) = file.annotations.find { it.desc == "L$id;" }
    if (find("kotlin/OptionalExpectation") != null && c.name !in known) decline("annotation with a meaning")
    val retention = find(JAVA_RETENTION)?.values?.get("value") as String? ?: "RUNTIME"
    val own = find(if (c.origin == Origin.JAVA) "java/lang/annotation/Target" else "kotlin/annotation/Target")?.values?.values?.singleOrNull() as List<*>?
    val container = (find(JAVA_REPEATABLE)?.values?.get("value") as? org.jetbrains.org.objectweb.asm.Type)?.internalName
    if (own == null) return@getOrPut AnnotationRules(defaultTargets, retention, container)
    if (c.origin != Origin.JAVA) return@getOrPut AnnotationRules(own.mapTo(HashSet()) { it as String }, retention, container)
    AnnotationRules(own.flatMapTo(HashSet()) {
        when (it) {
            "TYPE" -> listOf("CLASS", "FILE")
            "ANNOTATION_TYPE" -> listOf("ANNOTATION_CLASS")
            "METHOD" -> listOf("FUNCTION", "PROPERTY_GETTER", "PROPERTY_SETTER")
            "PARAMETER" -> listOf("VALUE_PARAMETER")
            "FIELD", "LOCAL_VARIABLE", "CONSTRUCTOR", "TYPE_PARAMETER" -> listOf(it as String)
            "TYPE_USE" -> listOf("TYPE")
            else -> emptyList()
        }
    }, retention, container)
}

/** Resolves the annotations in the source, checks where they stand and hands them to what carries them. */
internal class Annotations(private val module: Module, private val resolver: (SourceFile, Int, Scope, Frame) -> BodyResolver) {
    private class Applied(val symbol: ClassSymbol, val rules: AnnotationRules, val note: Note?, val site: String?, val throws: List<String>, val marker: Boolean) {
        fun fits(target: String) = target in rules.targets && (!marker || target in marked)
    }

    private val done = HashMap<Ast, HashSet<Int>>()
    private val rules = HashMap<SourceClass, AnnotationRules>()

    // ---- declarations ----

    fun function(f: FunctionSymbol) {
        val file = f.file!!
        val scope = f.scope!!
        if (f.node >= 0) {
            val all = plainly(file, f.node, scope, "FUNCTION")
            f.notes = notes(all)
            if (f.published && f.visibility != Visibility.INTERNAL) decline("published declaration that is not internal")
            f.traits?.throws = all.flatMap { it.throws }
        }
        for (p in f.params) p.notes = plain(file, p.node, scope, "VALUE_PARAMETER")
    }

    /** A local function becomes a method, which K2 annotates as well. */
    fun local(f: FunctionSymbol) {
        if (f.traits != null || f.explicitName) decline("JVM annotation of a local function")
        for (p in f.params) if (plainly(f.file!!, p.node, f.scope!!, "VALUE_PARAMETER").any { it.note != null }) decline("annotation of a parameter of a local function")
        f.notes = plain(f.file!!, f.node, f.scope!!, "FUNCTION")
        if (f.isSuspend && f.notes.isNotEmpty()) decline("annotation of a local function")
    }

    fun variable(file: SourceFile, n: Int, scope: Scope): List<Note> = plain(file, n, scope, "LOCAL_VARIABLE")

    fun expression(file: SourceFile, n: Int, scope: Scope) {
        if (module.library.composes && marked(file, n, scope)) return
        val all = ArrayList<Applied>()
        file.ast.each(n) { if (file.ast.kind(it) == ANNOTATION_ENTRY) all.add(apply(file, it, scope)) }
        distinct(all)
        if (all.any { it.site != null || !it.fits("EXPRESSION") }) decline("annotation of an expression")
    }

    /** Whether the annotated expression [n] is a lambda with `@Composable` as the only annotation. */
    fun marked(file: SourceFile, n: Int, scope: Scope): Boolean {
        val ast = file.ast
        if (ast.kind(ast.last(n)) != LAMBDA_EXPRESSION) return false
        val entry = ast.children(n, ANNOTATION_ENTRY).singleOrNull() ?: return false
        return apply(file, entry, scope).let { it.site == null && it.symbol.id == COMPOSABLE }
    }

    fun alias(a: AliasSymbol) {
        val file = a.file!!
        a.notes = plain(file, a.node, (a.owner as SourceClass?)?.staticInside ?: file.scope, "TYPEALIAS")
        a.annotated = file.ast.has(file.ast.child(a.node, MODIFIER_LIST), ANNOTATION_ENTRY)
        // K2 loses the annotation where the alias is used.
        fun loses(t: Type): Boolean = t is ParamType && t.notes.isNotEmpty() || t is ClassType && t.args.any { loses(it.type) }
        if (module.options.serialization && a.params.isNotEmpty() && loses(a.target)) decline("annotated type parameter in an alias")
    }

    fun constructor(c: SourceClass, f: FunctionSymbol) {
        if (f.node >= 0) {
            f.traits = module.traits(module.annotations(c.file.ast, f.node).keys)
            val all = plainly(c.file, f.node, c.staticInside, "CONSTRUCTOR")
            f.notes = notes(all)
            f.traits?.throws = all.flatMap { it.throws }
        }
        if (!f.primary) for (p in f.params) p.notes = plain(c.file, p.node, c.staticInside, "VALUE_PARAMETER")
        else for (p in f.params) if (c.allDeclaredProperties.none { it.param === p }) p.notes = plain(c.file, p.node, c.staticInside, "VALUE_PARAMETER", "param")
    }

    fun entry(e: PropertySymbol, c: SourceClass) {
        val all = applied(e.file!!, e.node, c.staticInside)
        if (all.any { it.site != null || !it.fits("PROPERTY") && !it.fits("FIELD") }) decline("annotation target")
        e.notes = notes(all)
    }

    /** The annotations of the file itself that are not for the compiler. */
    fun file(file: SourceFile) {
        val names = fileAnnotations(file.ast).filter { annotationName(file.ast, it) !in known && annotationName(file.ast, it) != "JvmMultifileClass" }
        if (names.isEmpty()) return
        val all = names.map { apply(file, it, file.scope) }
        for (a in all) if (a.site != "file" || !a.fits("FILE")) decline("annotation target")
        file.serialNotes = notes(all)
    }

    fun header(c: SourceClass) {
        val all = applied(c.file, c.node, c.outside)
        for (a in all) if (a.site != null || !a.fits("CLASS") && !(c.kind == ClassKind.ANNOTATION && a.fits("ANNOTATION_CLASS"))) decline("annotation target")
        c.notes = notes(all)
        val copies = c.notes.count { it.id in copying }
        if (copies > 1 || copies == 1 && !c.data) decline("annotation for copies")
        if (c.notes.any { it.id == SUBCLASS_OPT_IN }) subclassMarkers(c)
        if (c.kind == ClassKind.ANNOTATION) declared(c)
        for (a in c.aliases.values) alias(a)
        // The serialization library finds a companion object with its own name by this.
        if (c.companionObject && c.name != "Companion" && (c.outer as SourceClass).offersSerializer) module.library.classOrNull(SERIAL_INTERNAL + "NamedCompanion")?.let {
            if (c.notes.any { n -> n.symbol === it }) decline("annotation that the compiler adds")
            c.notes += Note(it.id, true, emptyList(), it)
        }
    }

    /** Only a class or interface that other code can extend freely says what a subclass has to opt in to. */
    private fun subclassMarkers(c: SourceClass) {
        val extendable = (c.kind == ClassKind.CLASS || c.kind == ClassKind.INTERFACE) && c.modality != Modality.FINAL && c.modality != Modality.SEALED && !c.functional && c.visibility != Visibility.LOCAL
        val markers = c.notes.first { it.id == SUBCLASS_OPT_IN }.args.single().second as List<*>
        if (!extendable || markers.any { m -> (m as ClassValue).type.classType?.symbol?.let { module.markerLevel(it) } == null }) decline("opt-in of subclasses")
    }

    /** What an annotation class tells Java about itself. */
    private fun declared(c: SourceClass) {
        val rules = rules(c)
        if (rules.retention != "SOURCE" && "EXPRESSION" in rules.targets) decline("retention of an annotation for expressions")
        if (module.markerLevel(c) != null && (rules.retention == "SOURCE" || rules.targets.any { it in unmarkable })) decline("opt-in marker")
        val java = ArrayList<Note>()
        fun entry(kind: String, name: String) = EntryValue(module.library.classOrNull("java/lang/annotation/$kind")!!, name)
        if (c.notes.any { it.id == "kotlin/annotation/MustBeDocumented" }) java.add(Note("java/lang/annotation/Documented", true, emptyList()))
        if (c.notes.any { it.id == JAVA_RETENTION }) {
            // The front end of K2 knows nothing of this one.
            if ("EXPRESSION" in rules.targets || module.markerLevel(c) != null || c.notes.any { it.id == RETENTION } || c.notes.any { it.id == REPEATABLE } && c.notes.none { it.id == JAVA_REPEATABLE }) decline("retention for Java")
        } else java.add(Note(JAVA_RETENTION, true, listOf("value" to entry("RetentionPolicy", if (rules.retention == "BINARY") "CLASS" else rules.retention))))
        if (c.notes.any { it.id == "kotlin/annotation/Target" }) {
            val targets = rules.targets.mapNotNull {
                when (it) {
                    "CLASS" -> "TYPE"; "ANNOTATION_CLASS" -> "ANNOTATION_TYPE"; "FUNCTION", "PROPERTY_GETTER", "PROPERTY_SETTER" -> "METHOD"; "VALUE_PARAMETER" -> "PARAMETER"; "TYPE" -> "TYPE_USE"
                    "CONSTRUCTOR", "LOCAL_VARIABLE", "FIELD", "TYPE_PARAMETER" -> it
                    else -> null
                }
            }.distinct().sortedBy { ElementType.valueOf(it) }
            java.add(Note("java/lang/annotation/Target", true, listOf("value" to targets.map { entry("ElementType", it) })))
        }
        val explicit = c.notes.find { it.id == JAVA_REPEATABLE }
        if (explicit != null) checkContainer(c, rules, (explicit.args.single().second as ClassValue).type.symbol)
        else if (c.notes.any { it.id == REPEATABLE }) {
            if (c.nested("Container") != null) decline("repeatable annotation with a class of its own for them")
            c.container = c.notes.filter { it.id == RETENTION || it.id == "kotlin/annotation/Target" || it.id == "java/lang/annotation/Inherited" } +
                Note("kotlin/jvm/internal/RepeatableContainer", true, emptyList()) + java.filter { it.id != "java/lang/annotation/Documented" }
            java.add(Note(JAVA_REPEATABLE, true, listOf("value" to ClassName(c.jvmName + CONTAINER))))
        }
        c.javaNotes = java
        for (p in c.primary!!.params) {
            val value = c.file.ast.after(p.node, EQ).takeIf { it >= 0 } ?: continue
            p.constant = value(c.file, value, p.type, c.staticInside)
        }
    }

    /** A class that the source names for the repetitions of [c] has to be able to hold them. */
    private fun checkContainer(c: SourceClass, rules: AnnotationRules, holder: ClassSymbol) {
        if (holder.kind != ClassKind.ANNOTATION) decline("container of an annotation")
        val params = holder.constructors.single().params
        val value = params.find { it.name == "value" }?.let { it.vararg ?: elementOf(it.type as? ClassType ?: decline("container of an annotation")) }
        if (value?.classType?.symbol !== c || params.any { it.name != "value" && !it.default }) decline("container of an annotation")
        val others = rules(holder)
        if (others.retention != rules.retention || !rules.targets.containsAll(others.targets)) decline("container of an annotation")
    }

    fun property(p: PropertySymbol) {
        val file = p.file!!
        val ast = file.ast
        val owner = p.owner as SourceClass?
        val param = p.param
        val scope = if (param != null) owner!!.staticInside else p.scope!!
        val carried = HashMap<String, ArrayList<Applied>>()
        fun add(to: String, a: Applied) { carried.getOrPut(to) { ArrayList(1) }.add(a) }
        // Those without a site of their own come behind the others.
        val moved = ArrayList<Applied>(0)
        val field = p.hasField && owner?.kind != ClassKind.ANNOTATION
        // An annotation for the accessor that a private property does without is lost.
        val unseen = p.visibility == Visibility.PRIVATE && !p.jvmField && !p.isConst && !p.delegated
        for (a in applied(file, p.node, scope)) when (a.site) {
            null -> {
                if (a.marker && param != null) decline("annotation target")
                val onParam = param != null && a.fits("VALUE_PARAMETER")
                if (onParam) add("param", a)
                if (a.fits("PROPERTY")) add("property", a)
                else if (a.fits("FIELD") && field) moved.add(a)
                else if (!onParam) decline("annotation target")
            }
            "param" -> if (param != null && a.fits("VALUE_PARAMETER")) add("param", a) else decline("annotation target")
            "property" -> if (a.fits("PROPERTY")) add("property", a) else decline("annotation target")
            "field" -> if (a.fits("FIELD") && field) add("field", a) else decline("annotation target")
            "delegate" -> if (a.fits("FIELD") && p.delegated && a.symbol.id != "kotlin/jvm/JvmSynthetic") add("delegate", a) else decline("annotation target")
            "get" -> if (a.fits("PROPERTY_GETTER") && (p.getter != null || a.note == null || unseen)) add("get", a) else decline("annotation target")
            "set" -> if (a.fits("PROPERTY_SETTER") && p.isVar && (p.setter != null || a.note == null || unseen)) add("set", a) else decline("annotation target")
            "all" -> {
                if (p.delegated || a.marker || owner?.kind == ClassKind.ANNOTATION || !a.fits("PROPERTY") || a.symbol.pack.startsWith("kotlin") && a.symbol.id != "kotlin/Deprecated") decline("annotation target all")
                if (param != null && a.fits("VALUE_PARAMETER")) add("param", a)
                add("property", a)
                moved.add(a)
            }
            "setparam" -> if (a.fits("VALUE_PARAMETER") && p.isVar && (p.setter != null || a.note == null)) add("setparam", a) else decline("annotation target")
            else -> decline("annotation target ${a.site}")
        }
        fun accessor(n: Int, to: String, target: String) {
            if (n < 0) return
            for (a in applied(file, n, scope)) {
                if (a.site != null || !a.fits(target) || a.note != null && (if (to == "get") p.getter else p.setter) == null) decline("annotation target")
                add(to, a)
            }
        }
        accessor(p.getterNode, "get", "PROPERTY_GETTER")
        accessor(p.setterNode, "set", "PROPERTY_SETTER")
        if (p.published && p.visibility != Visibility.INTERNAL) decline("published declaration that is not internal")
        if (p.setterNode >= 0) for (n in ast.children(ast.child(p.setterNode, VALUE_PARAMETER_LIST), VALUE_PARAMETER)) accessor(n, "setparam", "VALUE_PARAMETER")
        for (a in moved) {
            if (a.fits("FIELD")) add("field", a)
            if (a.site == null) continue
            if (a.fits("PROPERTY_GETTER") && p.getter != null) add("get", a)
            if (a.fits("VALUE_PARAMETER") && p.setter != null) add("setparam", a)
        }
        for (list in carried.values) distinct(list)
        fun of(to: String) = notes(carried[to].orEmpty())
        p.notes = of("property")
        p.annotated = "property" in carried
        if (p.annotated && param != null) owner!!.poko?.annotate(p, carried.getValue("property").map { it.symbol.id })
        p.fieldNotes = of("field").filter { it.id != "kotlin/jvm/JvmField" }
        p.getterNotes = of("get")
        p.setterNotes = of("set")
        p.setterParamNotes = of("setparam")
        p.delegateField?.fieldNotes = of("delegate")
        p.getter?.traits?.throws = carried["get"].orEmpty().flatMap { it.throws }
        p.setter?.traits?.throws = carried["set"].orEmpty().flatMap { it.throws }
        if (param == null) return
        param.notes = of("param")
        if (owner!!.data) owner.allDeclaredFunctions.first { it.intrinsic == "data:copy" }.params[owner.primary!!.params.indexOf(param)].notes = param.notes
    }

    private val types = HashMap<Pair<Ast, Int>, TypeAnnotation>()

    /** The annotation of a type at the entry [n]. The type can stand in a header, where nothing resolves yet. */
    fun type(file: SourceFile, n: Int, scope: Scope): TypeAnnotation = types.getOrPut(file.ast to n) {
        TypeAnnotation {
            val a = apply(file, n, scope)
            if (!a.fits("TYPE")) decline("annotation target")
            a.note
        }
    }

    /** Checks the annotations of all types. */
    fun types() { for (t in types.values.toList()) t.note }

    /** Refuses the annotations nothing above has looked at. */
    fun rest(file: SourceFile) {
        val seen = done[file.ast].orEmpty()
        for (n in file.ast.annotations) {
            if (n in seen) continue
            val name = annotationName(file.ast, n)
            if (name !in known && !(name == "JvmMultifileClass" && n in fileAnnotations(file.ast))) decline("annotation $name")
            if (name == "Suppress") module.checkAnnotation(file.ast, n)
            if (name == "OptIn") module.checkMarkers(file, n)
            if ((module.classifier(name, file.scope) as? ClassSymbol)?.id.let { it != "kotlin/$name" && it != "kotlin/jvm/$name" } || file.allClasses().any { it.isAround(n) && nestedClass(it, name) != null }) decline("annotation name taken")
        }
    }

    // ---- entries ----

    private fun plain(file: SourceFile, n: Int, scope: Scope, target: String, site: String? = null): List<Note> = notes(plainly(file, n, scope, target, site))

    private fun plainly(file: SourceFile, n: Int, scope: Scope, target: String, site: String? = null): List<Applied> {
        val all = applied(file, n, scope)
        for (a in all) if (a.site != null && a.site != site || !a.fits(target)) decline("annotation target")
        return all
    }

    private fun notes(all: List<Applied>): List<Note> { distinct(all); return all.mapNotNull { it.note } }

    private fun distinct(all: List<Applied>) {
        if (all.size < 2) return
        for ((c, same) in all.groupBy { it.symbol }) if (same.size > 1) {
            val container = same[0].rules.container ?: decline("repeated annotation")
            if (all.any { it.symbol.jvmName == container }) decline("repeated annotation beside its container")
            if (same[0].rules.fewer) decline("repeated annotation")
            // The container has a retention of its own.
            if (c !is SourceClass && same[0].note != null && module.library.classFile(container)?.annotations?.find { it.desc == "Ljava/lang/annotation/Retention;" }?.values?.get("value") != same[0].rules.retention.let { if (it == "BINARY") "CLASS" else it }) decline("repeated annotation")
            for (a in same) a.note?.container = container
        }
    }

    private fun applied(file: SourceFile, n: Int, scope: Scope): List<Applied> {
        val ast = file.ast
        val list = ast.child(n, MODIFIER_LIST)
        if (list < 0 || !ast.has(list, ANNOTATION_ENTRY)) return emptyList()
        return ast.children(list, ANNOTATION_ENTRY).map { apply(file, it, scope) }
    }

    private fun apply(file: SourceFile, n: Int, scope: Scope): Applied {
        val ast = file.ast
        done.getOrPut(ast) { HashSet() }.add(n)
        val site = site(ast, n)
        val c = symbol(file, n, scope)
        val rules = rules(c)
        val name = annotationName(ast, n)
        if (name in required && c.id != "kotlin/$name" && c.id != "kotlin/annotation/$name" && c.id != "kotlin/jvm/$name") decline("annotation name taken")
        val note = if (name in known) {
            if (c.id != "kotlin/$name" && c.id != "kotlin/jvm/$name") decline("annotation name taken")
            module.checkAnnotation(ast, n)
            if (name == "Deprecated") {
                val level = module.deprecationLevel(ast, n)
                val args = arguments(file, n, c, scope)
                if (args.none { (name, value) -> name == "level" && (value as EntryValue).name == level } && level != "WARNING") decline("deprecation")
                return Applied(c, rules, Note(c.id, true, args, c), site, emptyList(), false)
            }
            if (name == "OptIn") arguments(file, n, c, scope)
            module.note(ast, name, n)
        } else {
            if (c.optionalTargets == null) allowed(c) else if (file.fragment.let { it == null || it === module.options.fragments.last() }) decline("annotation for common code only")
            if (c.id == PUBLISHED) {
                val of = ast.parent(ast.parent(n))
                // An override can have its visibility from above.
                if (!ast.modifier(of, KW_INTERNAL) && (!ast.modifier(of, KW_OVERRIDE) || ast.kind(of) != FUNCTION && ast.kind(of) != PROPERTY)) decline("published declaration that is not internal")
            }
            val args = arguments(file, n, c, scope)
            if (rules.retention == "SOURCE") null else Note(c.id, rules.retention == "RUNTIME", args, c)
        }
        val throws = if (name != "Throws") emptyList() else (arguments(file, n, c, scope).single().second as List<*>).map { raw(descOf((it as ClassValue).type)).removeSurrounding("L", ";") }.distinct()
        return Applied(c, rules, note, site, throws, module.markerLevel(c) != null)
    }

    private fun symbol(file: SourceFile, n: Int, scope: Scope): ClassSymbol {
        val ast = file.ast
        val type = module.typeOf(file, ast.child(ast.child(n, CONSTRUCTOR_CALLEE), TYPE_REFERENCE), scope)
        if (type !is ClassType || type.nullable || type.args.isNotEmpty() || type.symbol.kind != ClassKind.ANNOTATION) decline("annotation class expected")
        return type.symbol
    }

    private fun allowed(c: ClassSymbol) {
        val pack = c.pack
        if (c.id == (if (module.options.compatible) INCOMPATIBLE else COMPATIBLE)) return
        if (module.markerLevel(c) != null) return
        if ((pack == "kotlin" || pack.startsWith("kotlin/")) && c.id !in meta && c.id !in copying && c.id != PUBLISHED && c.id != SUBCLASS_OPT_IN && c.id !in wildcards && c.id != "kotlin/IgnorableReturnValue" && pack != "kotlin/test") decline("annotation ${c.name}")
        if (pack.startsWith("java/lang") && c.id !in javaMeta || c.name in nullnessNotes) decline("annotation ${c.name}")
    }

    private fun rules(c: ClassSymbol): AnnotationRules {
        if (c !is SourceClass) return module.library.annotationRules(c)
        return rules.getOrPut(c) {
            val ast = c.file.ast
            var targets = defaultTargets
            var retention = "RUNTIME"
            var container: String? = null
            var holder: ClassSymbol? = null
            for (n in ast.children(ast.child(c.node, MODIFIER_LIST), ANNOTATION_ENTRY)) {
                val s = symbol(c.file, n, c.outside)
                if (s.id == REPEATABLE && container == null) container = c.jvmName + CONTAINER
                if (s.id != JAVA_REPEATABLE && s.id != JAVA_RETENTION && s.id !in meta) continue
                val value = arguments(c.file, n, s, c.outside).singleOrNull()?.second
                if (s.name == "Target") targets = (value as List<*>).mapTo(LinkedHashSet()) { (it as EntryValue).name }
                if (s.name == "Retention" && value != null) retention = (value as EntryValue).name.let { if (it == "CLASS") "BINARY" else it }
                if (s.id == JAVA_REPEATABLE) container = (value as ClassValue).type.symbol.also { holder = it }.jvmName
            }
            AnnotationRules(targets, retention, container, holder != null && rules(holder).targets != targets)
        }
    }

    // ---- arguments ----

    private fun arguments(file: SourceFile, n: Int, c: ClassSymbol, scope: Scope): List<Pair<String, Any>> {
        val ast = file.ast
        val params = c.constructors.single().params
        val given = LinkedHashMap<Param, Any>()
        var named = false
        var at = 0
        for (a in ast.children(ast.child(n, VALUE_ARGUMENT_LIST), VALUE_ARGUMENT)) {
            val name = ast.child(a, VALUE_ARGUMENT_NAME)
            val e = ast.last(a)
            val spread = ast.has(a, MUL)
            if (name >= 0) {
                val wanted = ast.name(ast.last(name))
                // Positions still count as long as every name stands at its own.
                if (!named && params.getOrNull(at)?.let { it.name == wanted && it.vararg == null } == true) at++ else named = true
                val p = params.find { it.name == wanted } ?: decline("unknown annotation argument")
                if (spread || given.put(p, value(file, e, p.type, scope)) != null) decline("annotation argument")
                continue
            }
            if (named) decline("annotation argument after a named one")
            val p = params.getOrNull(at) ?: decline("too many annotation arguments")
            if (p.vararg == null) {
                if (spread || c.origin == Origin.JAVA && p.name != "value") decline("annotation argument")
                given[p] = value(file, e, p.type, scope)
                at++
                continue
            }
            val v = value(file, e, if (spread) p.type else p.vararg, scope)
            given[p] = (given[p] as List<*>?).orEmpty() + if (spread) v as List<*> else listOf(v)
        }
        for (p in params) if (p !in given) {
            if (p.vararg != null && !p.default) given[p] = emptyList<Any>()
            else if (!p.default) decline("missing annotation argument")
        }
        return given.map { (p, v) -> p.name to v }
    }

    private fun value(file: SourceFile, n: Int, type: Type, scope: Scope): Any {
        val ast = file.ast
        val c = type.classType?.takeIf { !it.nullable }?.symbol ?: decline("annotation argument type")
        val element = elementOf(type as ClassType)
        if (ast.kind(n) == COLLECTION_LITERAL_EXPRESSION) {
            if (element == null || module.options.literals) decline("annotation argument")
            val items = ArrayList<Any>()
            ast.each(n) { items.add(value(file, it, element, scope)) }
            return items
        }
        if (element != null) return items(file, n, type, element, scope)
        if (c.kind == ClassKind.ANNOTATION) {
            // The class can be a nested one, as in `Outer.Inner("…")`.
            val call = if (ast.kind(n) == DOT_QUALIFIED_EXPRESSION) ast.last(n) else n
            if (ast.kind(call) != CALL_EXPRESSION || ast.has(call, LAMBDA_ARGUMENT)) decline("annotation argument")
            val path = (if (call == n) emptyList() else file.path(ast.first(n))) + file.path(ast.first(call))
            val first = module.classifier(path.firstOrNull() ?: decline("annotation argument"), scope)
            val found = if (first == null) module.classifierByPath(path.joinToString("/")) else path.drop(1).fold(first) { of: Any?, name -> (of as? ClassSymbol)?.nested(name) }
            if (found !== c || taken(file, n, path[0])) decline("annotation argument")
            // Nothing keeps the type arguments.
            val given = ast.children(ast.child(call, TYPE_ARGUMENT_LIST), TYPE_PROJECTION).map {
                if (ast.has(it, MUL) || ast.has(it, MODIFIER_LIST) || ast.raw(ast.child(it, TYPE_REFERENCE)) == "_") decline("projected type argument")
                module.typeOf(file, ast.child(it, TYPE_REFERENCE), scope).also { t -> file.bodies.checkBounds(t) }
            }
            if (given.size != c.params.size) decline("type argument count")
            if (given.isNotEmpty()) file.bodies.checkBounds(ClassType(c, given.map { Arg(Variance.INV, it) }, false))
            if (c.id != "kotlin/ReplaceWith") allowed(c)
            return Note(c.id, true, arguments(file, call, c, scope), c)
        }
        for (i in n until ast.next(n)) if (ast.kind(i) == ANNOTATION_ENTRY) decline("annotation argument")
        val frame = Frame(null, null, "<annotation>")
        frame.isStatic = true
        val r = resolver(file, n, LocalScope(scope), frame)
        val e = r.full(n, type)
        r.convertOrDecline(e, type)
        if (c.kind == ClassKind.ENUM) return EntryValue(c, (e as? GetProp)?.prop?.takeIf { it.enumEntry === c }?.name ?: decline("annotation argument"))
        if (e is ClassLit) {
            val of = e.of as? ClassType
            if (of == null || of.symbol is SourceClass && of.symbol.isLocal) decline("class literal in an annotation")
            return ClassValue(of)
        }
        if (c.id in unsignedIntegers) {
            return UnsignedValue(Constants.of(e, type) as? Number ?: decline("annotation argument"))
        }
        return Constants.of(e, type) ?: decline("annotation argument")
    }

    /** `arrayOf(…)` and the like. */
    private fun items(file: SourceFile, n: Int, type: ClassType, element: Type, scope: Scope): List<Any> {
        val ast = file.ast
        val name = if (type.symbol.id == "kotlin/Array") "arrayOf" else type.symbol.name.replaceFirstChar { it.lowercaseChar() } + "Of"
        val called = if (ast.kind(n) == CALL_EXPRESSION && ast.kind(ast.first(n)) == REFERENCE_EXPRESSION) ast.name(ast.first(n)) else ""
        if (called != name && !(called == "emptyArray" && name == "arrayOf") || taken(file, n, called) || module.classifier(called, scope) != null || element.classType?.symbol?.id in unsignedIntegers)
            decline("annotation argument")
        if (ast.has(n, TYPE_ARGUMENT_LIST) || ast.has(n, LAMBDA_ARGUMENT)) decline("annotation argument")
        if (called == "emptyArray") return if (ast.child(ast.child(n, VALUE_ARGUMENT_LIST), VALUE_ARGUMENT) < 0) emptyList() else decline("annotation argument")
        val items = ArrayList<Any>()
        for (a in ast.children(ast.child(n, VALUE_ARGUMENT_LIST), VALUE_ARGUMENT)) {
            if (ast.has(a, VALUE_ARGUMENT_NAME)) decline("annotation argument")
            if (ast.has(a, MUL)) items.addAll((value(file, ast.last(a), type, scope) as List<*>).map { it!! }) else items.add(value(file, ast.last(a), element, scope))
        }
        return items
    }

    /** Whether the code at [n] could mean something else by the name of a function. */
    private fun taken(file: SourceFile, n: Int, name: String): Boolean = name in module.callables && inReach(file, n, name) || file.imports.any { !it.star && (it.alias ?: it.path.substringAfterLast('/')) == name && module.classifierByPath(it.path) !is ClassSymbol }

    /** Whether some declaration of the module with the name is in the file or its package, imported with a star or possibly inherited. Nobody can call the parameter of an annotation. */
    private fun inReach(file: SourceFile, n: Int, name: String): Boolean {
        val ast = file.ast
        fun has(pack: String) = module.ownFunctions(pack, name).isNotEmpty() || module.ownProperties(pack, name).isNotEmpty()
        return name in file.callables || file.allClasses().any { it.kind != ClassKind.ANNOTATION && name in it.memberNames } || has(file.pack) || file.imports.any { it.star && (has(it.path) || module.classifierByPath(it.path) != null) } ||
            generateSequence(n) { ast.parent(it) }.takeWhile { it >= 0 }.any { ast.has(it, SUPER_TYPE_LIST) }
    }

    private fun elementOf(t: ClassType): Type? = when (t.symbol.id) {
        "kotlin/Array" -> t.args[0].type
        in primitiveArrays -> module.library.classOrNull(t.symbol.id.removeSuffix("Array"))!!.plain(false)
        else -> if (t.symbol.id.endsWith("Array") && t.symbol.id.removeSuffix("Array") in unsignedIntegers) module.library.classOrNull(t.symbol.id.removeSuffix("Array"))!!.plain(false) else null
    }
}
