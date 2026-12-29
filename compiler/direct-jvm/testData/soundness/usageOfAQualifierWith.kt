// K2: usage of a qualifier with type arguments to call nested class constructor is deprecated. The type arguments must be removed.
class C<T> { class N }
fun t() = C<Int>.N()
