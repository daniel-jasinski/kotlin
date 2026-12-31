// K2: platform declaration clash: The following declarations have the same JVM signature (f$k(I)I):
import java.util.function.Function
fun k(x: Int) = 1
class A { fun f() = Function<Int, Int>(::k); fun `f$k`(x: Int) = 1 }
