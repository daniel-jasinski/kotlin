import org.jetbrains.org.objectweb.asm.MethodVisitor
import org.jetbrains.org.objectweb.asm.Opcodes.*

/** A resolved call, with all source arguments in evaluation order. The
 * expression emitter supplies receiver preparation and value conversion.
 * Permutations require storage only for operands that cannot move. */
internal class JvmCall private constructor(
    private val site: Site,
    private val arguments: List<Int>,
    private val permutation: IntArray?,
    private val opcode: Int,
    private val owner: String,
    private val name: String,
    private val descriptor: String,
    private val mask: Int,
    private val marker: Boolean,
) {
    fun emit(m: MethodVisitor, frame: JvmFrame, argument: (node: Int, expected: Ty) -> Unit): Ty {
        if (opcode == INVOKESPECIAL) {
            m.visitTypeInsn(NEW,owner)
            m.visitInsn(DUP)
        }
        if (permutation == null) {
            for (i in arguments.indices) argument(site.t.last(arguments[i]), site.def.params[i].type)
        } else frame.withTemporaries {
            orderedArguments(m, frame, permutation, argument)
        }
        if (mask != 0) {
            repeat(site.def.params.size - arguments.size) { m.visitInsn(ICONST_0) }
            m.constant(mask)
            m.visitInsn(ACONST_NULL)
        }
        if (marker) m.visitInsn(ACONST_NULL)
        m.visitMethodInsn(opcode,owner,name,descriptor,false)
        return site.type
    }

    private fun orderedArguments(
        m: MethodVisitor,
        frame: JvmFrame,
        permutation: IntArray,
        emit: (Int, Ty) -> Unit,
    ) {
        // Evaluate calls in source order. The final expression can remain
        // on the stack when it is also the first JVM argument.
        val slots = IntArray(arguments.size) { -1 }
        val nodes = IntArray(arguments.size)
        for ((i, parameter) in permutation.withIndex()) {
            val node = site.t.last(arguments[i])
            nodes[parameter] = node
            if (i == arguments.lastIndex && parameter == 0) continue
            if (site.t.kind[node] == "REFERENCE_EXPRESSION" && frame.stableLocal(node)) continue
            val type = site.def.params[parameter].type
            val kind = frame.kind(type)
            emit(node, type)
            val slot = frame.reserve(kind)
            m.visitVarInsn(kind.store, slot)
            slots[parameter] = slot
        }
        for ((i, slot) in slots.withIndex()) {
            val type = site.def.params[i].type
            if (slot < 0) emit(nodes[i], type)
            else m.visitVarInsn(frame.kind(type).load, slot)
        }
    }

    companion object {
        fun plan(site: Site, arguments: List<Int>, opcode: Int, owner: String, name: String,
                 descriptor: String, marker: Boolean = false): JvmCall {
            val d = site.def
            admit(d.called && arguments.size <= d.params.size && arguments.size == site.names.size)
            val permutation = if (arguments.indices.all { site.names[it] == d.params[it].name }) null else {
                admit(arguments.size == d.params.size && d.params.none { it.type.open } && opcode == INVOKESTATIC)
                val assigned = BooleanArray(arguments.size)
                IntArray(arguments.size) { i ->
                    val target = d.params.indexOfFirst { it.name == site.names[i] }
                    admit(target >= 0 && !assigned[target])
                    assigned[target] = true
                    target
                }
            }
            admit(d.params.none { it.many })
            admit(opcode == INVOKESTATIC || opcode == INVOKEVIRTUAL || opcode == INVOKESPECIAL)
            admit(!marker || opcode == INVOKESPECIAL)
            if (opcode == INVOKESPECIAL) admit(d.kind == "C" && name == "<init>" && descriptor.endsWith(")V"))
            d.jvm?.let {
                admit(it.owner == owner && it.name == name && it.descriptor == descriptor && it.inlineOwner == null)
            }
            var mask = 0
            if (arguments.size < d.params.size) {
                admit(opcode == INVOKESTATIC && d.jvm != null && d.params.size <= Int.SIZE_BITS)
                for (i in arguments.size until d.params.size) {
                    val p = d.params[i]
                    admit(p.optional && p.type == bool)
                    mask = mask or (1 shl i)
                }
            }
            val suffix = when {
                mask != 0 -> "I$OBJECT"
                marker -> MARKER
                else -> ""
            }
            val binary = if (mask == 0) name else name+"\$default"
            val desc = if (suffix.isEmpty()) descriptor else descriptor.replace(")","$suffix)")
            return JvmCall(site,arguments,permutation,opcode,owner,binary,desc,mask,marker)
        }
    }
}
