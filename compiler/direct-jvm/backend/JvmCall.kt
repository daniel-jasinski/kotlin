import org.jetbrains.org.objectweb.asm.MethodVisitor
import org.jetbrains.org.objectweb.asm.Opcodes.*

/** A resolved call, with all source arguments in evaluation order. The
 * expression emitter supplies receiver preparation and value conversion.
 * Reject reordering until we have temporary slots for named arguments. */
internal class JvmCall private constructor(
    private val site: Site,
    private val arguments: List<Int>,
    private val opcode: Int,
    private val owner: String,
    private val name: String,
    private val descriptor: String,
    private val mask: Int,
    private val marker: Boolean,
) {
    fun emit(m: MethodVisitor, argument: (node: Int, expected: Ty) -> Unit): Ty {
        if (opcode == INVOKESPECIAL) {
            m.visitTypeInsn(NEW,owner)
            m.visitInsn(DUP)
        }
        for (i in arguments.indices) argument(site.t.last(arguments[i]),site.def.params[i].type)
        if (mask != 0) {
            repeat(site.def.params.size - arguments.size) { m.visitInsn(ICONST_0) }
            m.constant(mask)
            m.visitInsn(ACONST_NULL)
        }
        if (marker) m.visitInsn(ACONST_NULL)
        m.visitMethodInsn(opcode,owner,name,descriptor,false)
        return site.type
    }

    companion object {
        fun plan(site: Site, arguments: List<Int>, opcode: Int, owner: String, name: String,
                 descriptor: String, marker: Boolean = false): JvmCall {
            val d = site.def
            admit(d.called && arguments.size <= d.params.size && arguments.size == site.names.size)
            admit(arguments.indices.all { site.names[it] == d.params[it].name })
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
            return JvmCall(site,arguments,opcode,owner,binary,desc,mask,marker)
        }
    }
}
