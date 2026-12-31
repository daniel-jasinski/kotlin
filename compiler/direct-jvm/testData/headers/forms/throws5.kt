package forms.throws5
sealed class DP(val n: Boolean = false) { abstract val name: String?
  data class De(override val name: String?, val k: Boolean = false) : DP(k)
  object O : DP() { override val name: String? = null } }
sealed class DQ(val n: Boolean = false)
abstract class DR(val n: Boolean = false)
open class DS protected constructor(val n: Boolean = false)
open class DT internal constructor(val n: Boolean = false)
sealed class DU protected constructor(val n: Boolean = false)
sealed class DW(val n: Boolean = false, val m: Int = 1)
class DX private constructor(val n: Boolean = false)
sealed class DY { constructor(a: Int = 1) }
enum class EA(val n: Boolean = false) { A }
