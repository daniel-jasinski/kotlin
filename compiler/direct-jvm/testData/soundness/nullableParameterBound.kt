// K2: cannot infer type for type parameter 'Y'. Specify it explicitly.
interface Inv<T>
fun <Y> bar(l: Inv<Y>): Y = TODO()
fun <Y : X?, X : Inv<out String>> foo(y: Y) { bar(y).length }
fun box() = "OK"
