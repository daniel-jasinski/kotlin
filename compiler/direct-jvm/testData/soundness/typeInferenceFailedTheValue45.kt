// K2: type inference failed. The value of the type parameter 'T' must be mentioned in input types (argument types, receiver type, or expected t...
interface I
interface I2
open class Foo<P> where P : I, P : I2 { fun g(): List<P> = listOf() }
object C : I
fun t(n: Foo<*>) { n.g().contains(C) }
