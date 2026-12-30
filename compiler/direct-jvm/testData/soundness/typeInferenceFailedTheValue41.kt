// K2: type inference failed. The value of the type parameter 'K' must be mentioned in input types (argument types, receiver type, or expected t...
interface I
open class Foo<P>(val data: Map<P, Any?>) where P : I, P : List<Int>
object C : I
fun t(n: Foo<*>) { val m = n.data; m.get(C) }
