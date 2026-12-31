package forms.pm1
import java.util.function.Function
fun <T, R> pl(f: Function<T, R>) = f
fun d(p: Int) = pl<Int, Int>(p::plus)
