// K2: type inference failed. The value of the type parameter 'K' must be mentioned in input types (argument types, receiver type, or expected t...
interface I
enum class E : I { A }
class F<P>(val data: HashMap<out P, Any?>) where P : Enum<P>, P : I
fun t(n: F<*>) { n.data.get(E.A) }
