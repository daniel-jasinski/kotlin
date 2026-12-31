package forms.vo2
import org.jetbrains.org.objectweb.asm.*
class M : ModuleVisitor(Opcodes.ASM9) { override fun visitExport(pack: String, access: Int, modules: Array<out String>) {} }
