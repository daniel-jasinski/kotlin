import org.jetbrains.org.objectweb.asm.Opcodes.*

internal enum class JvmKind(val width: Int, val load: Int, val store: Int, val exit: Int) {
    REFERENCE(1, ALOAD, ASTORE, ARETURN),
    INTEGER(1, ILOAD, ISTORE, IRETURN),
    LONG(2, LLOAD, LSTORE, LRETURN),
}

internal fun Index.kind(type: Ty): JvmKind = when (storage(type).first()) {
    'L', '[' -> JvmKind.REFERENCE
    'I', 'Z', 'C' -> JvmKind.INTEGER
    'J' -> JvmKind.LONG
    else -> decline("Unsupported local type $type")
}

/** JVM parameter annotations count parameters, local-variable indexes count
 * words. A long consumes two words even when followed by a reference. */
internal class JvmFrame(
    parameters: List<Parameter>,
    base: Int,
    private val index: Index,
    private val sites: Map<Int, Site>,
) {
    private var next = base
    private val slots = IntArray(parameters.size) { i ->
        val slot = next
        next += if (parameters[i].type == longType) 2 else 1
        slot
    }

    fun kind(type: Ty) = index.kind(type)

    fun stableLocal(node: Int): Boolean {
        val d = sites[node]?.def ?: return false
        return d.local && d.tree?.has(d.node, "var") == false
    }

    fun <T> withTemporaries(body: () -> T): T {
        val start = next
        try {
            return body()
        } finally {
            next = start
        }
    }

    fun parameter(i: Int) = slots[i]

    fun reserve(kind: JvmKind): Int {
        val slot = next
        next += kind.width
        return slot
    }
}
