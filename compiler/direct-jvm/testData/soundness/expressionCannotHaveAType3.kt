// K2: expression cannot have a type of 'Array<Nothing>'.
class B<T>(val x: Array<T>)
fun g(b: B<Nothing>) { b.x }
