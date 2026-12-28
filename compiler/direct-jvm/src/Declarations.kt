/** A source classifier has one declaration in the module. Both semantic lookup and
 * the JVM backend use this symbol, including any contributions from synthesis. */
class ClassDeclaration(val file: FileInfo, val node: Int, val info: ClassInfo) {
    val key get() = info.key
    val isData = file.t.has(file.t.child(node,"MODIFIER_LIST"),"data")
    val serialization = file.annotation(node, SERIALIZABLE, key.substringBeforeLast('.', file.pack))
    val introspection = file.annotation(node, INTROSPECT, key.substringBeforeLast('.', file.pack))
    var primary: Def? = null
        private set
    var serializer: Def? = null
        private set
    val fields = ArrayList<Def>()
    var bounds: Substitution = emptyMap()

    var delegates: Map<String,Int> = emptyMap()
        private set
    fun delegate(parent: Ty, expression: Int) { delegates = delegates + (parent.key to expression) }
    fun forwards(parent: Ty) = parent.key in delegates

    fun declareCompanion() {
        if (info.companionName != null || info.instance || serialization < 0 && introspection < 0) return
        val companion = ClassInfo("$key.Companion", flavor = "COMPANION_OBJECT")
        if (file.index.get(companion.key) != null) return
        file.index.define(companion)
        info.companionName = "Companion"
    }

    fun declareConstructor(d: Def) {
        primary = d
        file.index.add(d)
        file.declarations.add(d)
        if (!isData) return
        val copy = d.params.map { it.copy(optional = true) }
        file.index.add(Def(key,"copy","F",info.self,copy,origin="data"))
        for ((i,p) in d.params.withIndex()) {
            file.index.add(Def(key,"component${i+1}","F",p.type,origin="data"))
        }
    }

    fun declareField(p: Parameter) {
        val t = file.t
        if (!t.has(p.node,"val") && !t.has(p.node,"var")) return
        val property = Def(key,p.name,"V",p.type,tree=t,node=p.node,restricted=t.has(t.child(p.node,"MODIFIER_LIST"),"private"))
        fields.add(property)
        file.index.add(property)
        if (introspection < 0 || info.params.isNotEmpty() || property.restricted || p.type.invalid) return
        val companion = info.companionName ?: return
        val access = if (file.annotation(p.node,VIEW_ONLY,key) >= 0) "Viewer" else "Pointer"
        val type = Ty("simflow/data/accessors/$access",listOf(info.self,p.type))
        file.index.add(Def(file.pack,p.name,"V",type,ext=Ty("$key.$companion"),origin="introspection"))
    }

    fun declareSerializer() {
        val companion = info.companionName ?: return
        if (serialization < 0 || info.params.isNotEmpty()) return
        val result = Ty(SERIALIZER,listOf(info.self))
        val symbol = Def("$key.$companion","serializer","F",result,origin="serialization")
        serializer = symbol
        file.index.add(symbol)
    }

    companion object {
        const val SERIALIZABLE = "kotlinx/serialization/Serializable"
        const val SERIALIZER = "kotlinx/serialization/KSerializer"
        const val INTROSPECT = "simflow/data/Introspect"
        const val VIEW_ONLY = "simflow/data/ViewOnly"
    }
}

// Compare resolved classifiers. Spelling can be aliased, qualified, or shadowed.
private fun FileInfo.annotation(owner: Int, key: String, scope: String): Int {
    t.each(t.child(owner,"MODIFIER_LIST")) { entry ->
        if (t.kind[entry] == "ANNOTATION_ENTRY") {
            val callee = t.child(entry,"CONSTRUCTOR_CALLEE")
            val ref = t.child(callee,"TYPE_REFERENCE")
            if (ref >= 0 && typeName(t.raw(ref),scope) == key) return entry
        }
    }
    return -1
}

/** Synthetic members are separate from enum entries and never enter exhaustiveness checks. */
internal fun ClassInfo.enumMember(name: String, fn: Boolean, qualified: Boolean): Def? {
    if (flavor != "ENUM_CLASS") return null
    val result = when {
        !qualified && !fn && name == "name" -> stringType
        !qualified && !fn && name == "ordinal" -> intType
        qualified && !fn && name == "entries" -> Ty("kotlin/enums/EnumEntries",listOf(self))
        qualified && fn && name == "values" -> Ty("kotlin/Array",listOf(self))
        qualified && fn && name == "valueOf" -> self
        else -> return null
    }
    val params = if (name == "valueOf") listOf(Parameter("value",stringType)) else emptyList()
    return Def(key,name,if (fn) "F" else "V",result,params,origin="enum")
}
