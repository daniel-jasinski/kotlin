package org.jetbrains.kotlin.direct

/** The mark of a declaration whose use is an error whatever the code around it says. */
internal const val FORBIDDEN = "deprecated"

/** The mark of an inline function from a class file that is newer than the ones to write. K2 does not copy its code. */
internal const val NEWER = "newer"

/**
 * The opt-in markers that the use of a declaration needs, by JVM name.
 *
 * [own] are those of the declaration itself. [types] are those of the classes
 * it is in or mentions. A value of such a class can go on to other places, so
 * that only an opt-in of the whole declaration around the use counts for them.
 */
class Needs(val own: List<String>, val types: List<String>) {
    /** What an override needs. That of a deprecated member is fine. */
    val overriding: Needs get() = if (FORBIDDEN !in own) this else Needs(own - FORBIDDEN, types)

    companion object { val none = Needs(emptyList(), emptyList()) }
}

/** What the use of [s] needs. With [inherited] a value of some subclass has the member, and only the types in its signature matter. */
internal fun Module.needs(s: CallableSymbol, inherited: Boolean = false): Needs {
    if (inherited) return if (s.owner!!.optIn.isEmpty()) needs(s) else needed(s, emptyList())
    return s.needs ?: needed(s, s.owner?.optIn.orEmpty()).also { s.needs = it }
}

private fun Module.needed(s: CallableSymbol, owner: List<String>): Needs {
    val types = LinkedHashSet(owner)
    s.receiver?.let { markers(it, types) }
    for (p in s.typeParams) for (b in p.bounds) markers(b, types)
    val own = if (s.origin == Origin.SOURCE) declared(s) else s.optIn
    when (s) {
        is FunctionSymbol -> { for (p in s.params) markers(p.type, types); markers(s.result, types) }
        is PropertySymbol -> { for (p in s.contextParams) markers(p.type, types); markers(s.type, types) }
    }
    return if (own.isEmpty() && types.isEmpty()) Needs.none else Needs(own, types.toList())
}

internal fun markers(t: Type, into: MutableCollection<String>) {
    if (t !is ClassType) return
    into.addAll(t.symbol.optIn)
    t.written?.alias?.let { into.addAll(it.optIn) }
    for (a in t.args) markers(a.type, into)
}

/** The markers in the source of a function or property. */
private fun Module.declared(s: CallableSymbol): List<String> {
    val file = (if (s is FunctionSymbol) s.file else (s as PropertySymbol).file) ?: return emptyList()
    val c = s.owner as? SourceClass
    val scope = c?.staticInside ?: file.scope
    val node = if (s is FunctionSymbol) s.node else (s as PropertySymbol).node
    if (node >= 0) return markers(file, node, scope, null)
    // What the compiler adds to a data class shows what its properties hold.
    return if (c != null && c.data) c.primary!!.params.flatMap { markers(file, it.node, scope) }.filter { it != FORBIDDEN } else emptyList()
}

/** The opt-in markers that a call of the getter, or with [setter] of the setter, needs beside those of the property. */
internal fun Module.accessorNeeds(p: PropertySymbol, setter: Boolean): List<String> {
    if (p.origin != Origin.SOURCE) return (if (setter) p.setter else p.getter)?.optIn.orEmpty()
    val file = p.file ?: return emptyList()
    val scope = (p.owner as? SourceClass)?.staticInside ?: file.scope
    val node = if (setter) p.setterNode else p.getterNode
    return (if (p.node < 0) emptyList() else markers(file, p.node, scope, if (setter) "set" else "get")) + if (node < 0) emptyList() else markers(file, node, scope)
}

/**
 * The opt-in markers among the annotations of a declaration whose violation
 * is an error. [site] is the accessor that they are written for.
 */
internal fun Module.markers(file: SourceFile, node: Int, scope: Scope, site: String? = null): List<String> {
    val ast = file.ast
    val list = ast.child(node, MODIFIER_LIST)
    if (list < 0 || !ast.has(list, ANNOTATION_ENTRY)) return emptyList()
    return ast.children(list, ANNOTATION_ENTRY).mapNotNull { a ->
        val target = site(ast, a)
        if (target.takeIf { it == "get" || it == "set" } != site) return@mapNotNull null
        val name = annotationName(ast, a)
        // No code can use a hidden function or property, so that the mark is for classes.
        if (name == "Deprecated" && deprecationLevel(ast, a) != "WARNING") return@mapNotNull FORBIDDEN
        if (name in harmless) return@mapNotNull null
        val c = annotationClass(file, a, scope)
        c?.jvmName?.takeIf { markerLevel(c) == "ERROR" }
    }
}

/** The markers that a source class asks of its subclasses. */
internal fun Module.subclassMarkers(file: SourceFile, node: Int, scope: Scope): List<String> {
    val ast = file.ast
    val a = ast.children(ast.child(node, MODIFIER_LIST), ANNOTATION_ENTRY).find { annotationName(ast, it) == "SubclassOptInRequired" && annotationClass(file, it, scope)?.id == SUBCLASS_OPT_IN } ?: return emptyList()
    return ast.children(ast.child(a, VALUE_ARGUMENT_LIST), VALUE_ARGUMENT).mapNotNull { arg ->
        val e = ast.last(arg)
        if (ast.kind(e) != CLASS_LITERAL_EXPRESSION) decline("opt-in of subclasses")
        val path = file.path(ast.first(e))
        val c = path.drop(1).fold(classifier(path.firstOrNull() ?: decline("opt-in of subclasses"), scope)) { c, name -> (c as? ClassSymbol)?.nested(name) } ?: classifierByPath(path.joinToString("/"))
        if (c !is ClassSymbol) decline("opt-in of subclasses")
        c.jvmName.takeIf { markerLevel(c) == "ERROR" }
    }
}

/** The annotations of a class that keep the receivers of nested scopes apart. */
internal fun Module.scopeMarkers(file: SourceFile, node: Int, scope: Scope): List<String> {
    val ast = file.ast
    val list = ast.child(node, MODIFIER_LIST)
    if (list < 0 || !ast.has(list, ANNOTATION_ENTRY)) return emptyList()
    return ast.children(list, ANNOTATION_ENTRY).mapNotNull { a ->
        val c = if (annotationName(ast, a) in harmless) null else annotationClass(file, a, scope)
        c?.takeIf { isScopeMarker(it) }?.jvmName
    }
}

internal fun Module.isScopeMarker(c: ClassSymbol): Boolean =
    if (c is SourceClass) c.file.ast.let { own -> own.children(own.child(c.node, MODIFIER_LIST), ANNOTATION_ENTRY).any { annotationName(own, it) == "DslMarker" } }
    else library.isScopeMarker(c.reference)

/** Whether an internal declaration says that public inline functions can use it. */
internal fun Module.published(file: SourceFile, node: Int, scope: Scope): Boolean {
    val ast = file.ast
    return ast.children(ast.child(node, MODIFIER_LIST), ANNOTATION_ENTRY).any { annotationName(ast, it) == "PublishedApi" && annotationClass(file, it, scope)?.id == PUBLISHED }
}

internal const val PUBLISHED = "kotlin/PublishedApi"

internal fun Module.annotationClass(file: SourceFile, a: Int, scope: Scope): ClassSymbol? = annotation(file, a, scope) as? ClassSymbol

/** The class or alias that the annotation [a] names. */
internal fun Module.annotation(file: SourceFile, a: Int, scope: Scope): Any? {
    val ast = file.ast
    return named(file, ast.child(ast.child(ast.child(a, CONSTRUCTOR_CALLEE), TYPE_REFERENCE), USER_TYPE), scope)
}

/** Common annotations that need no look at their class. Another class of such a name is refused elsewhere. */
private val harmless = setOf("Suppress", "OptIn", "Deprecated", "JvmName", "JvmStatic", "JvmField", "JvmOverloads", "Throws", "JvmInline", "JvmRecord")

/** `ERROR` or `WARNING` for the class of an opt-in marker, null for any other class. */
internal fun Module.markerLevel(c: ClassSymbol): String? {
    if (c.kind != ClassKind.ANNOTATION) return null
    if (c !is SourceClass) return if (c.origin == Origin.JAVA) null else library.markerLevel(c.jvmName)
    val ast = c.file.ast
    val a = ast.children(ast.child(c.node, MODIFIER_LIST), ANNOTATION_ENTRY).find { annotationName(ast, it) == "RequiresOptIn" } ?: return null
    val warns = ast.children(ast.child(a, VALUE_ARGUMENT_LIST), VALUE_ARGUMENT).any {
        var e = ast.last(it)
        if (ast.kind(e) == DOT_QUALIFIED_EXPRESSION) e = ast.last(e)
        ast.kind(e) == REFERENCE_EXPRESSION && ast.name(e) == "WARNING"
    }
    return if (warns) "WARNING" else "ERROR"
}

/** K2 lets no option opt in to a marker whose use is an error. */
internal fun Module.checkOptions() {
    for (name in options.optIn) {
        val c = classifierByPath(name.replace('.', '/')) as? ClassSymbol ?: continue
        if (FORBIDDEN in c.optIn && markerLevel(c) != null) decline("option to opt in to a deprecated marker")
    }
}

/** Refuses a use at [n] unless the code around it has every marker the use needs. */
internal fun Module.checkUse(file: SourceFile, n: Int, needs: Needs) {
    if (needs === Needs.none) return
    for (marker in needs.own) if (!optedIn(file, marker, n)) refuse(marker)
    for (marker in needs.types) if (!optedIn(file, marker, n)) refuse(marker)
}

/** Whether only a part of some body in the file opts in to something, so that types get out of the code that may use them. */
internal fun optsInWithin(ast: Ast): Boolean = ast.annotations.any { a ->
    annotationName(ast, a).let { it == "OptIn" || it !in harmless } &&
        generateSequence(ast.parent(a)) { ast.parent(it) }.takeWhile { it >= 0 }.any { ast.kind(it) == BLOCK || ast.kind(it) == ANNOTATED_EXPRESSION }
}

private fun refuse(marker: String): Nothing = decline(when (marker) { FORBIDDEN -> "deprecated declaration"; NEWER -> "inline function for a newer JVM"; else -> "opt-in required: $marker" })

/** Whether the file, the code at [n] or a declaration around it opts in to a marker or has it. */
private fun Module.optedIn(file: SourceFile, marker: String, n: Int): Boolean {
    if (marker == FORBIDDEN) return suppressed(file, n, "DEPRECATION_ERROR")
    if (marker.replace('/', '.').replace('$', '.') in options.optIn) return true
    val ast = file.ast
    fun holds(list: List<Int>) = list.any { a -> opens(file, a, marker) }
    fun holds(list: Int) = holds(ast.children(list, ANNOTATION_ENTRY))
    var found = false
    var at = n
    while (at >= 0) {
        if (!found && ast.has(at, MODIFIER_LIST) && holds(ast.child(at, MODIFIER_LIST))) found = true
        if (ast.kind(at) == ANNOTATED_EXPRESSION && holds(at)) found = true
        at = ast.parent(at)
    }
    return found || holds(fileAnnotations(ast))
}

/** Whether the file, or a declaration or an expression around [n], silences a message of the compiler. */
internal fun Module.suppressed(file: SourceFile, n: Int, message: String): Boolean {
    val ast = file.ast
    fun holds(list: List<Int>) = list.any { a ->
        annotationName(ast, a) == "Suppress" && annotationClass(file, a, file.scope)?.id == "kotlin/Suppress" &&
            ast.children(ast.child(a, VALUE_ARGUMENT_LIST), VALUE_ARGUMENT).any { ast.raw(ast.last(it)) == "\"$message\"" }
    }
    fun holds(list: Int) = holds(ast.children(list, ANNOTATION_ENTRY))
    if (holds(fileAnnotations(ast))) return true
    return generateSequence(n) { ast.parent(it) }.takeWhile { it >= 0 }.any { at ->
        ast.has(at, MODIFIER_LIST) && holds(ast.child(at, MODIFIER_LIST)) || ast.kind(at) == ANNOTATED_EXPRESSION && holds(at)
    }
}

/** Whether an annotation is the marker itself or an `@OptIn` that names it. */
private fun Module.opens(file: SourceFile, a: Int, marker: String): Boolean {
    val ast = file.ast
    val simple = marker.substringAfterLast('/').substringAfterLast('$')
    if (annotationName(ast, a) != "OptIn") {
        if (annotationName(ast, a) != simple) return false
        val type = ast.child(ast.child(ast.child(a, CONSTRUCTOR_CALLEE), TYPE_REFERENCE), USER_TYPE)
        return means(file, a, ast.raw(type).split('.').map { it.trim() }, marker, simple)
    }
    return ast.children(ast.child(a, VALUE_ARGUMENT_LIST), VALUE_ARGUMENT).any { arg ->
        val e = ast.last(arg)
        ast.kind(e) == CLASS_LITERAL_EXPRESSION && means(file, a, file.path(ast.first(e)), marker, simple)
    }
}

/** Declines an `@OptIn` that names something unknown. */
internal fun Module.checkMarkers(file: SourceFile, a: Int) {
    val ast = file.ast
    for (arg in ast.children(ast.child(a, VALUE_ARGUMENT_LIST), VALUE_ARGUMENT)) {
        val e = ast.last(arg)
        if (ast.kind(e) != CLASS_LITERAL_EXPRESSION) decline("opt-in argument")
        val path = file.path(ast.first(e))
        val found = classifier(path[0], file.scope)?.let { first -> path.drop(1).fold(first as Any?) { c, name -> (c as? ClassSymbol)?.nested(name) } } ?: classifierByPath(path.joinToString("/"))
        if (found == null && allClasses().none { it.name == path.last() }) decline("unresolved opt-in marker")
        if (found is ClassSymbol && found.kind != ClassKind.ANNOTATION) decline("opt-in argument")
    }
}

/** Whether a name in the annotation [a] is that of the marker. Where a class around it can have a nested class of that name, only a full name tells. */
private fun Module.means(file: SourceFile, a: Int, path: List<String>, marker: String, simple: String): Boolean {
    if (path.lastOrNull() != simple) return false
    var found = if (path.size == 1) classifier(simple, file.scope) else classifier(path[0], file.scope)?.let { first ->
        path.drop(1).fold(first as Any?) { c, name -> (c as? ClassSymbol)?.nested(name) }
    } ?: classifierByPath(path.joinToString("/"))
    if (path.size == 1) {
        // An annotation of a class does not see what is in that class.
        val list = file.ast.parent(a)
        val owner = if (file.ast.kind(list) == MODIFIER_LIST) file.ast.parent(list) else list
        val around = generateSequence(file.ast.parent(owner)) { file.ast.parent(it) }.takeWhile { it >= 0 }
        if (found != null && around.none { file.ast.kind(it) == CLASS || file.ast.kind(it) == OBJECT_DECLARATION }) return (found as? ClassSymbol)?.jvmName == marker
        val namesakes = allClasses().filter { it.name == simple }
        // A class around the use can have another of that name in it. One at the top level of some other package is not meant.
        if (namesakes.any { it.jvmName != marker && (found == null || it.outer != null) }) return false
        // The marker can be in a class around the use.
        if (found == null) found = namesakes.singleOrNull()
    }
    return (found as? ClassSymbol)?.jvmName == marker
}
