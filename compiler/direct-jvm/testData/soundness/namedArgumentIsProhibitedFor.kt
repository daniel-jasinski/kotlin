// K2: named argument is prohibited for parameter with an ambiguous name.
interface A<T> { fun foo(x: T): String }
interface B { fun foo(y: Int): String }
abstract class C : A<Int>, B
fun t(c: C) = c.foo(x = 1)
