// K2: type inference failed. The value of the type parameter 'K' must be mentioned in input types (argument types, receiver type, or expected t...
import java.util.EnumMap
enum class E { A }
interface I
open class F<P>(val data: EnumMap<P, Any?>) where P : Enum<P>, P : I
fun t(n: F<*>) { n.data.get(E.A) }
