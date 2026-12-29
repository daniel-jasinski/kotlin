// K2: this declaration needs opt-in. Its usage must be marked with '@kotlin.contracts.ExperimentalContracts' or '@OptIn(kotlin.contracts.Experi...
class Reg(val u: String?) { fun f(o: Reg?) { val r = o?.nx; run2(r != null) { "x" }; r.u; } ; val nx: Reg? = null }
inline fun run2(b: Boolean, m: () -> String) { kotlin.contracts.contract { returns() implies b }; if (!b) error(m()) }
fun box() = "OK"
