// K2: unresolved reference 'foo' on receiver of type 'Nothing'.
abstract class T<K : Nothing> { fun b(): K = TODO() }
fun t(x: T<*>) { x.b().foo() }
