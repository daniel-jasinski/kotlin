package forms.zb2
fun interface F : (String) -> String
interface RM<R, F>
abstract class RH<R, F, S : RM<R, F>> : RM<R, F> { fun w(s: String): S = null!! }
class HH : RH<String, F, HH>()
fun f(h: HH?): List<RH<out Any, out (Nothing) -> Any?, *>> = listOfNotNull(h)
