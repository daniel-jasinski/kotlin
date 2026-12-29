// K2: class 'JC' is not abstract and does not implement abstract base class member
import org.jetbrains.annotations.*
class JC(p: String) : JT<String>(p), JI { private var res: String? = null; override val cl: String? get() = rr().cl; val sub: String get() = ""; override val isRaw get() = true; fun rr(): JC = this
  private fun resolve() = res; override fun hashCode() = 1; override fun equals(other: Any?) = other is JC }
interface JI { val cl: String?; val isRaw: Boolean }
abstract class JT<P : CharSequence>(val psi: P) { override fun equals(other: Any?) = false; override fun hashCode() = 2; abstract fun hh(p: P) ; open val prim: String? get() = null; companion object Fac { fun x() {} } }
