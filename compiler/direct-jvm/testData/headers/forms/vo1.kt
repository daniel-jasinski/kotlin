package forms.vo1
import org.jetbrains.org.objectweb.asm.*
class M : ModuleVisitor(Opcodes.ASM9) { override fun visitExport(pack: String, access: Int, modules: Array<String>?) {} }
fun f(m: M) = m.visitExport("", 1, null)
fun g(m: ModuleVisitor) = m.visitExport("", 1, "a", "b")
