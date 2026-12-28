import org.jetbrains.kotlin.load.java.JvmAbi

/**
 * Check a closed graph of read-only source interfaces once per module.
 * A requirement keeps both the source type and the erased JVM contract.
 * Generic interfaces support invariant, unbounded type variables only.
 */
internal class InterfaceContracts(private val index: Index) {
    data class Requirement(val type: Ty, val erased: Boolean)
    private val visiting = hashSetOf<String>()
    private val resolved = hashMapOf<String,Map<String,Requirement>>()
    private val implementations = hashMapOf<String,Map<String,JvmProperty>>()

    init {
        for (c in index.sources.values) {
            if (c.info.parents.isNotEmpty() || c.info.flavor == "INTERFACE" || c.fields.isNotEmpty()) properties(c)
        }
    }

    fun field(key: String, name: String) = implementations.getValue(key).getValue(name)
    fun isInterface(t: Ty) = admitNotNull(index.sources[t.key]).info.flavor == "INTERFACE"

    fun validateType(type: Ty) {
        val classifier = index.get(type.key)
        admit(classifier?.underlying == null) { "Unsupported value class in a boxed signature" }
        if (classifier?.flavor == "JAVA") {
            // The dependency index cannot prove the arity of general Java types.
            index.checkFieldType(type)
            return
        }
        if (type.args.isEmpty()) {
            admit(classifier?.params.isNullOrEmpty()) { "Missing type arguments for $type" }
            return
        }
        val owner = admitNotNull(index.sources[type.key])
        admit(isInterface(type) && type.args.size == owner.info.params.size && !type.nullable)
        type.args.forEach(::boxed)
    }

    fun requirement(receiver: Ty, d: Def): Requirement {
        admit(index.asParent(receiver,d.home) != null)
        val raw = resolved.getValue(receiver.key).getValue(d.name)
        if (!raw.type.open) return raw
        val bindings = index.sources.getValue(receiver.key).info.substitutions(receiver)
        return raw.copy(type=raw.type.sub(bindings))
    }

    private fun properties(c: ClassDeclaration): Map<String,Requirement> {
        resolved[c.key]?.let { return it }
        admit(visiting.add(c.key)) { "Cyclic supertype ${c.key}" }
        val tree = c.file.t
        val inherited = linkedMapOf<String,Requirement>()
        val bases = c.info.parents
        val list = tree.child(c.node,"SUPER_TYPE_LIST")
        admit(tree.nodes(list,"SUPER_TYPE_ENTRY").size == bases.size)
        tree.each(list) { admit(tree.kind[it] == "COMMA" || tree.kind[it] == "SUPER_TYPE_ENTRY") }
        val parents = hashSetOf<String>()
        for (ty in bases) {
            admit(!ty.nullable && parents.add(ty.key)) { "Invalid or repeated parent" }
            val base = admitNotNull(index.sources[ty.key]) { "External supertype ${ty.key}" }
            admit(isInterface(ty) && ty.args.size == base.info.params.size)
            validateType(ty)
            if (base.file.t.mod(base.node) == "sealed") {
                admit(c.key.substringBeforeLast('.', "") == base.key) { "Only nested sealed cases are supported" }
            }
            val bindings = base.info.substitutions(ty)
            for ((name,raw) in properties(base)) {
                val requirement = if (raw.type.open) raw.copy(type=raw.type.sub(bindings)) else raw
                val previous = inherited.put(name,requirement)
                admit(previous == null || previous == requirement) { "Conflicting inherited property $name" }
            }
        }
        if (c.info.flavor == "INTERFACE") {
            for (p in c.file.declarations) {
                if (p.home != c.key || p.kind != "V") continue
                admit(inherited.put(p.name,Requirement(p.type,p.type.variable)) == null) {
                    "Duplicate or redeclared interface property ${p.name}"
                }
            }
            admit(inherited.keys.map(JvmAbi::getterName).distinct().size == inherited.size) { "Colliding getters" }
        } else {
            implementations[c.key] = c.fields.associate { p ->
                val contract = inherited.remove(p.name)
                val overrides = tree.mod(p.node) == "override"
                admit(overrides == (contract != null)) { "Incorrect override on ${c.key}.${p.name}" }
                if (contract != null) {
                    admit(p.type == contract.type || p.type.optional() == contract.type && jvmType(p.type) == jvmType(contract.type)) {
                        "Incompatible property ${p.name}"
                    }
                }
                p.name to JvmProperty(p.type,overrides,contract?.erased == true)
            }
            admit(inherited.isEmpty()) { "Missing implementation in ${c.key}" }
        }
        visiting.remove(c.key)
        resolved[c.key] = inherited
        return inherited
    }
}
