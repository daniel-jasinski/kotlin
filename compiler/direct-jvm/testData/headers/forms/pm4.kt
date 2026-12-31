package forms.pm4
import java.util.function.Function
class A { fun f(x: Int) = 1; fun f(x: String) = 1 }
fun d(p: A) = Function<Int, Int>(p::f)
fun e(p: A): Function<Int, Int> = Function(p::f)
