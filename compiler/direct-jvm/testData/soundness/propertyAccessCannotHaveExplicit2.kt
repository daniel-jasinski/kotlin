// K2: property access cannot have explicit type arguments.
class O<T> { fun <T> f() {} ; val y = 1 }
fun t(o: O<Int>) = o.y<Int>
