// K2: functional interface cannot have an abstract method with type parameters.
fun interface G { fun <T> given(x: T): T }
class H { fun run(dsl: G): Int = 1 }
fun f(): String = H().run { "OK" }
