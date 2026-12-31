// K2: functional interface abstract method cannot have a default value.
fun interface A { fun a(x: Int = 1): Int }
fun h(x: Int = 1, a: A) = 1
fun h(b: (Int) -> Int) = ""
fun f() = h { it }
