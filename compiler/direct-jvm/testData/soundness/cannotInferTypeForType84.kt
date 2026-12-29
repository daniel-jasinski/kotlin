// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun <T> List<T>.foo(): T = "led" as T
val <T> (() -> T).baz: T get() = this()
fun t() { fun <T> List<*>.goo(): T = "led" as T
 fun <T> t3(): () -> T = List<T>::goo::baz }
