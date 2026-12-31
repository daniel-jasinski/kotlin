// K2: argument type mismatch: actual type is 'String', but 'Array<String>?' was expected.
import org.jetbrains.org.objectweb.asm.*
class M : ModuleVisitor(Opcodes.ASM9) { override fun visitExport(pack: String, access: Int, modules: Array<String>?) {} }
fun f(m: M) = m.visitExport("", 1, "a")
