import org.jetbrains.kotlin.metadata.ProtoBuf
import org.jetbrains.kotlin.metadata.builtins.BuiltInsBinaryVersion
import org.jetbrains.kotlin.metadata.deserialization.NameResolverImpl

/** The fast built-in table contains only a subset of the available members.
 * A missing entry cannot prove that a same-named extension wins. Consult
 * the compiler distribution's declarations before committing to one. */
internal object BuiltinMembers {
    private val functions = buildMap {
        val stream = requireNotNull(Unit::class.java.getResourceAsStream("/kotlin/kotlin.kotlin_builtins"))
        val fragment = stream.use {
            val version = BuiltInsBinaryVersion.readFrom(it)
            check(version.isCompatibleWithCurrentCompilerVersion()) { "Unsupported built-ins version $version" }
            ProtoBuf.PackageFragment.parseFrom(it)
        }
        val names = NameResolverImpl(fragment.strings, fragment.qualifiedNames)
        for (c in fragment.class_List) {
            val key = names.getQualifiedClassName(c.fqName)
            put(key, c.functionList.groupBy({ names.getString(it.name) }, { it.valueParameterCount }))
        }
    }

    fun competes(receiver: Ty, name: String, arity: Int): Boolean {
        if (receiver.nullable) return false
        return functions[receiver.key]?.get(name)?.contains(arity) == true ||
                functions[anyType.key]?.get(name)?.contains(arity) == true
    }
}
