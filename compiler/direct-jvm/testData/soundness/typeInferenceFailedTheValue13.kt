// K2: type inference failed. The value of the type parameter 'K' must be mentioned in input types (argument types, receiver type, or expected t...
open class B; class D : B()
fun foo(m: (B) -> String?) {}
fun t(m: Map<D?, String>) { foo(m::get) }
