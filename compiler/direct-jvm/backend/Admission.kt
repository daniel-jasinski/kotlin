private val parameterSyntax = setOf("IDENTIFIER","COLON","TYPE_REFERENCE")
private val rootSyntax = setOf("PACKAGE_DIRECTIVE","IMPORT_LIST","FUNCTION","CLASS","PROPERTY","OBJECT_DECLARATION")
/** The partial resolver deliberately tolerates unknown declarations while
 * collecting evidence. Emitting code needs a narrower contract. Reject any
 * syntax whose declaration semantics the direct backend cannot validate. */
internal fun checkDeclarations(file: FileInfo) {
    admit(!file.pack.startsWith("kotlin/")) { "Package reserved for Kotlin" }
    val tree = file.t
    tree.each(0) {
        admit(tree.kind[it] in rootSyntax) {
            "Unsupported top-level declaration ${tree.kind[it]} in ${tree.file.substringAfterLast('/')}"
        }
    }
    val imports = tree.nodes(tree.child(0,"IMPORT_LIST"),"IMPORT_DIRECTIVE")
    admit(file.stars.isEmpty() && imports.size == file.explicit.size) { "Unsupported or conflicting imports" }
    for ((name,path) in file.explicit) {
        val key = file.index.canonical(path)
        val classifier = key != null && file.index.get(key)?.flavor != "ALIAS"
        val callable = !classifier && file.index.group(path.substringBeforeLast('/')+"/",name).any { it.jvm != null && it.kind == "F" }
        admit(name == path.substringAfterLast('/') && (classifier || callable)) {
            "Unresolved or unsupported class import $name"
        }
    }
    for (node in 0 until tree.size) {
        when (tree.kind[node]) {
            "VALUE_ARGUMENT" -> {
                // Varargs currently support individual arguments only.
                admit(!tree.has(node,"MUL")) { "Unsupported spread argument" }
            }
            "ANNOTATION_ENTRY" -> {
                val mods = tree.up[node]
                val owner = tree.up[mods]
                val info = admitNotNull(file.classAt[owner])
                val source = file.index.sources.getValue(info.key)
                val callee = tree.child(node,"CONSTRUCTOR_CALLEE")
                val ref = tree.child(callee,"TYPE_REFERENCE")
                val inline = info.flavor == "CLASS" && tree.modifier(owner,"value") &&
                    file.typeName(tree.raw(ref),file.pack) == "kotlin/jvm/JvmInline"
                admit(inline || info.flavor == "ENUM_CLASS" && source.serialization == node && source.serializer != null)
                tree.each(node) { admit(tree.kind[it] == "AT" || tree.kind[it] == "CONSTRUCTOR_CALLEE") }
            }
            "ANNOTATION","FILE_ANNOTATION_LIST","CONTEXT_PARAMETER_LIST",
            "TYPE_CONSTRAINT_LIST","IMPORT_ALIAS","FUNCTION_TYPE","TYPE_ALIAS" ->
                decline("Unsupported declaration syntax at ${tree.begin[node]}")
            "BLOCK" -> {
                val names = HashSet<String>()
                tree.each(node) {
                    if (tree.kind[it] == "PROPERTY") admit(identifiers.matches(tree.name(it)) && names.add(tree.name(it))) { "Duplicate local" }
                }
            }
        }
    }
    for (d in file.declarations) {
        if (d.kind != "F") continue
        val vars = tree.vars(d.node)
        admit(vars.size == d.vars.size && vars.distinctBy { tree.name(it) }.size == vars.size)
        for (variable in vars) {
            val scoped = file.index.sources[d.home]
            val bound = scoped != null && (scoped.info.params.isNotEmpty() || scoped.info.flavor == "COMPANION_OBJECT") &&
                tree.raw(tree.child(variable,"TYPE_REFERENCE")) == "Any"
            admit(identifiers.matches(tree.name(variable)) && (!tree.has(variable, "COLON") || bound) && tree.mod(variable).isEmpty()) { "Unsupported type parameter" }
        }
        for (p in d.params) {
            admit(identifiers.matches(p.name) && !p.type.invalid && tree.has(p.node,"TYPE_REFERENCE"))
            tree.each(p.node) {
                admit(tree.kind[it] in parameterSyntax) {
                    "Unsupported function parameter syntax ${tree.kind[it]}"
                }
            }
        }
    }
}

/** Classifiers and properties share a name in each package or nested owner.
 * The fully qualified source id preserves that boundary across files. */
internal fun checkDeclarationConflicts(files: List<FileInfo>) {
    val names = HashSet<String>()
    val constructors = HashMap<String,List<Parameter>>()
    for (file in files) {
        for (type in file.classAt.values) {
            admit(names.add(type.key)) { "Conflicting classifier ${type.key}" }
            if (type.flavor == "ENUM_CLASS") constructors[type.key] = emptyList()
        }
        for (d in file.declarations) {
            when {
                d.kind == "C" && d.home.substringAfterLast('/').indexOf('.') < 0 -> constructors[d.home] = d.params
                d.kind == "V" -> admit(names.add(d.id)) { "Conflicting property ${d.id}" }
            }
        }
    }
    if (constructors.isEmpty()) return
    for (file in files) for (d in file.declarations) {
        if (d.kind != "F" || d.ext != null || d.vars.isNotEmpty()) continue
        val params = constructors[d.id] ?: continue
        admit(params.size != d.params.size || params.indices.any { params[it].type != d.params[it].type }) {
            "Function conflicts with constructor ${d.id}"
        }
    }
}

// A body node is validated during expression lowering. All remaining
// children must belong to a declaration form we know how to serialize.
private val memberSyntax = mapOf(
    "PRIMARY_CONSTRUCTOR" to setOf("MODIFIER_LIST","constructor","VALUE_PARAMETER_LIST"),
    "VALUE_PARAMETER" to setOf("val","IDENTIFIER","COLON","TYPE_REFERENCE"),
    "FUNCTION" to setOf("MODIFIER_LIST","fun","IDENTIFIER","VALUE_PARAMETER_LIST","COLON","TYPE_REFERENCE","EQ"),
    "PROPERTY" to setOf("val","IDENTIFIER","COLON","TYPE_REFERENCE","EQ","PROPERTY_ACCESSOR"),
    "PROPERTY_ACCESSOR" to setOf("get","VALUE_PARAMETER_LIST","COLON","TYPE_REFERENCE","EQ"),
    "TYPE_REFERENCE" to setOf("USER_TYPE"),
)

internal fun checkMemberSyntax(t: Tree, node: Int, members: List<Def>) {
    fun checkChildren(parent: Int, expression: Int = -1) {
        val allowed = memberSyntax.getValue(t.kind[parent])
        t.each(parent) { child ->
            admit(child == expression || t.kind[child] in allowed) { "Unsupported ${t.kind[parent]} child ${t.kind[child]}" }
        }
    }
    val constructor = t.child(node,"PRIMARY_CONSTRUCTOR")
    if (constructor >= 0) {
        checkChildren(constructor)
        for (p in t.parameters(constructor)) checkChildren(p)
    }
    for (d in members) {
        checkChildren(d.node,d.body)
        for (accessor in t.nodes(d.node,"PROPERTY_ACCESSOR")) checkChildren(accessor,d.body)
    }
    for (i in node until t.after[node]) if (t.kind[i] == "TYPE_REFERENCE") checkChildren(i)
}
