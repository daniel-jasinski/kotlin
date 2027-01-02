package org.jetbrains.kotlin.direct

/**
 * What the plugin for Poko adds to the class [c]: the members of a data class
 * that compare it and turn it into text, over the properties of its primary
 * constructor. Without [equality] or [text] the class asks for only one part.
 */
internal class Poko(private val c: SourceClass, private val equality: Boolean, private val text: Boolean) {
    /** The properties that do not count, and the arrays whose content does. */
    private val skipped = HashSet<PropertySymbol>()
    private val deep = HashSet<PropertySymbol>()

    val fields: List<PropertySymbol> get() = c.allDeclaredProperties.filter { it.param != null && it !in skipped }

    /** The names of the members that are missing in the class, given the functions [declared] in it. */
    fun missing(declared: (String) -> List<FunctionSymbol>): List<String> = names().filter { name -> declared(name).none(::matches) && overridable(name) }

    private fun names() = (if (equality) listOf("equals", "hashCode") else emptyList()) + if (text) listOf("toString") else emptyList()

    private fun matches(f: FunctionSymbol) = f.receiver == null && f.params.drop(f.contexts).map { it.type } == if (f.name == "equals") listOf(Builtins.anyOrNull) else emptyList()

    /** Whether the nearest superclass that has the member lets the class override it. */
    private fun overridable(name: String): Boolean {
        for (k in generateSequence(c.superclass) { it.superclass }) {
            if (k === Builtins.any.symbol) break
            val above = k.functions(name)
            // The plugin fails when it asks for the types of the parameters.
            if (k.origin == Origin.JAVA && (above + k.staticFunctions(name)).any { it.params.isNotEmpty() }) decline("Poko class with a member of a Java class")
            val f = above.firstOrNull(::matches) ?: continue
            return f.visibility != Visibility.PRIVATE && f.modality != Modality.FINAL
        }
        return true
    }

    /** Notes the annotations of the property [p], which are those with the names [ids]. */
    fun annotate(p: PropertySymbol, ids: List<String>) {
        val own = c.file.module.options.poko
        if ("$own.Skip" in ids) skipped.add(p)
        if ("$own.ReadArrayContent" in ids) deep.add(p)
    }

    /** Declines what the plugin reports. */
    fun check() {
        if (fields.isEmpty()) decline("Poko class without properties")
        // For a type that can hold an array the plugin looks at the value. That is not there yet.
        if (fields.any { it in deep && !isArray(it.type) }) decline("content of something else than an array")
    }

    fun readsContent(p: PropertySymbol) = p in deep

    private fun isArray(t: Type) = t.classType?.symbol?.id.let { it == "kotlin/Array" || it?.removeSuffix("Array") in primitives && it!!.endsWith("Array") }

    companion object {
        /** The marks of the class, if it has any. */
        fun of(c: SourceClass, outside: Scope): Poko? {
            val module = c.file.module
            val own = module.options.poko ?: return null
            val ast = c.file.ast
            val found = ast.children(ast.child(c.node, MODIFIER_LIST), ANNOTATION_ENTRY).mapNotNull { a ->
                when (val s = module.annotation(c.file, a, outside)) {
                    is ClassSymbol -> s.id
                    is AliasSymbol -> if (s.target.classType?.symbol?.id?.startsWith(own) == true) decline("alias of a Poko annotation") else null
                    else -> null
                }
            }
            val whole = own in found
            // With an annotation for each part the plugin sees only the first.
            val equality = whole || "$own.EqualsAndHashCode" in found
            val poko = Poko(c, equality, whole || !equality && "$own.ToString" in found)
            if (!poko.equality && !poko.text) return null
            if (c.kind != ClassKind.CLASS || c.data || c.value || c.inner || c.primary == null) decline("Poko on this kind of class")
            // The plugin does not find the annotation of a local class.
            if (c.isLocal || c.isExpect || c.isActual || c.serializable) decline("Poko on this kind of class")
            return poko
        }
    }
}
