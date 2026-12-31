package forms.zb1
fun interface F : (String) -> String
interface RM<R, F>
abstract class RH<R, F, S : RM<R, F>> : RM<R, F> { fun w(s: String): S = null!! }
class HH : RH<String, F, HH>()
class WH : RH<Int, F, WH>()
fun f(h: Any?, w: WH?): List<RH<out Any, out (Nothing) -> Any?, *>> = listOfNotNull(h?.let { when (it) { is HH -> it.w(""); else -> HH() } }, w?.let { when (it) { is WH -> it.w(""); else -> WH() } })
