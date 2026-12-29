// K2: one type argument expected for 'class Foo<T> : Any'.
class Foo<T>(val z: T) { class N(val s: String) }
val x = Foo::N
