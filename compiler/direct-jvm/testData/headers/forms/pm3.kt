package forms.pm3
import java.util.function.Function
fun <T, R> pl(f: Function<T, R>) = f
class A { fun f(x: Int) = 1; fun f(x: String) = 1 }
fun d(p: A) = pl<Int, Int>(p::f)
