// K2: cannot infer type for type parameter 'D'. Specify it explicitly.
import java.util.ArrayList
class Res<D>(val m: List<Pair<D, Map<Inc<D>, Collection<D>>>>)
sealed class Inc<out D> { class CS<D>(val u: List<Pair<D, Map<Inc<D>, Collection<D>>>>) : Inc<D>(); object En : Inc<Nothing>() }
interface Mk; class M1 : Mk
fun f(b: Boolean): Inc<*>? { val un = ArrayList<Pair<Mk, Map<Inc<Mk>, List<Mk?>>>>(); if (b) return null; return Inc.CS(un) }
fun box() = if (f(false) is Inc.CS<*>) "OK" else "F"
