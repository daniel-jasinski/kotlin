// K2: conflicting declarations:
fun main() { val f = { a: Int, a: Int -> 1 }; println(f(1, 2)) }
