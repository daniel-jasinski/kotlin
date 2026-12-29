// K2: 'isConst' hides member of supertype 'VD' and needs an 'override' modifier.
interface VP { val index: Int; val isC: Boolean get() = false; fun getName(): String }
open class VI(override val index: Int, override val isC: Boolean) : VD(), VP { companion object { @JvmStatic fun f(a: VP) = (a as? VI.W)?.index; @JvmStatic fun g(a: Int) = VI(a, true) }
  class W : VI(1, false) ; override fun getName() = "a"; fun isC() = 1; fun isConst() = false; override fun getCI(): Nothing? = null }
// FILE: VD.java
public abstract class VD { public boolean isConst() { return false; } public abstract Object getCI(); }
