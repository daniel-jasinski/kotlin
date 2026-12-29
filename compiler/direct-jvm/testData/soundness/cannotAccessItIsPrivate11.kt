// K2: cannot access 'typealias L = List<Int>': it is private in 'Foo'.
class Foo { private typealias L = List<Int> }
fun f(x: Foo.L) = x
