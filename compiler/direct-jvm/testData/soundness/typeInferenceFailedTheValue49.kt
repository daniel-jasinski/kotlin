// K2: type inference failed. The value of the type parameter 'T' must be mentioned in input types (argument types, receiver type, or expected t...
enum class E { A }
open class F<P>(val data: List<P>) where P : Enum<P>, P : () -> Unit
fun t(n: F<*>) { n.data.contains(E.A) }
