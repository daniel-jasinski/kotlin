// K2: type inference failed. The value of the type parameter 'K' must be mentioned in input types (argument types, receiver type, or expected t...
interface I
interface I2
open class Foo<P>(val data: MutableMap<P, Any?>) where P : I, P : I2
object C : I
fun t(n: Foo<*>) { n.data.get(C) }
