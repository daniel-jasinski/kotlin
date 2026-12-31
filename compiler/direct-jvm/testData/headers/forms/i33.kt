package forms.i33
import java.util.function.Predicate
val m: Predicate<String> = { it.isEmpty() }
val n: Predicate<String?> = { it == null }
fun h(p: Predicate<String>?) : Predicate<String> { p?.let { return it }; return { true } }
