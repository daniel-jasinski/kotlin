package forms.nf6
interface Od<T>: Iterable<T>
fun <T> O(vararg o: Iterable<T>): T = TODO()
fun i2(a: Od<out String>, b: Od<out String>) = O(a, b)
fun <T> i3(a: Od<out T>, b: Od<out T>) = O(a, b)
fun <T> i4(a: Od<out T?>, b: Od<out T?>) = O(a, b)
fun <T:Any> i5(a: Od<out T?>, b: Od<out T?>) = O(a, b)
