// K2: 'visitExport' overrides nothing. Potential signatures for overriding:
import org.jetbrains.org.objectweb.asm.*
open class M : ModuleVisitor(Opcodes.ASM9) { override fun visitExport(pack: String, access: Int, modules: Array<String>?) {} }
class L : M() { override fun visitExport(pack: String, access: Int, vararg modules: String) {} }
fun f(m: L) = m.visitExport("", 1, "a")
