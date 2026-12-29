// K2: functional interface abstract method cannot have a default value.
interface A { fun x(t: Int = 1) }
fun interface B : A
