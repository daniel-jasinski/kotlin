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
    fun emit(m: MethodVisitor, frame: JvmFrame, receiver: Int? = null, argument: (node: Int, expected: Ty) -> Unit): Ty {
        if (opcode == INVOKESPECIAL) {
            m.visitTypeInsn(NEW,owner)
            m.visitInsn(DUP)
        }
        if (permutation == null) {
            if (receiver != null) argument(receiver, admitNotNull(site.def.ext))
            for (i in arguments.indices) argument(site.t.last(arguments[i]), site.def.params[i].type)
        } else frame.withTemporaries {
            orderedArguments(m, frame, receiver, permutation, argument)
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
        receiver: Int?,
        permutation: IntArray,
        emit: (Int, Ty) -> Unit,
    ) {
        // A source extension receiver is both the first expression evaluated
        // and the first JVM argument. Spill it only when later effects need
        // to run before reloading the arguments in declaration order.
        val offset = if (receiver == null) 0 else 1
        val nodes = IntArray(arguments.size + offset)
        val slots = IntArray(nodes.size) { -1 }
        fun type(i: Int) = if (i < offset) admitNotNull(site.def.ext) else site.def.params[i - offset].type
        fun stable(node: Int) = site.t.kind[node] == "REFERENCE_EXPRESSION" && frame.stableLocal(node)
        val lastEffect = arguments.indexOfLast { !stable(site.t.last(it)) }

        fun prepare(i: Int, node: Int, sourceIndex: Int) {
            nodes[i] = node
            if (stable(node) || i == 0 && sourceIndex >= lastEffect) return
            val formal = type(i)
            val kind = frame.kind(formal)
            emit(node, formal)
            val slot = frame.reserve(kind)
            m.visitVarInsn(kind.store, slot)
            slots[i] = slot
        }

        if (receiver != null) prepare(0, receiver, -1)
        for ((i, parameter) in permutation.withIndex()) {
            prepare(parameter + offset, site.t.last(arguments[i]), i)
        }
        for ((i, slot) in slots.withIndex()) {
            val formal = type(i)
            if (slot < 0) emit(nodes[i], formal)
            else m.visitVarInsn(frame.kind(formal).load, slot)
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
