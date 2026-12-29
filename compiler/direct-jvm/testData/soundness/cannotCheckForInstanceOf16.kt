// K2: cannot check for instance of erased type 'C<String>'.
class C<T : Number>
fun t(x: Any) = x is C<String>
