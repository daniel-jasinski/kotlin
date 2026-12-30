// K2: suspend functional parameters with default values are not yet supported in inline functions.
suspend inline fun f(a: Int, s: suspend (Int) -> Int = { it + 1 }): Int = s(a) + one(a)
fun main() { println(run1 { f(1) }) }
fun <T> run1(b: suspend () -> T): T { var r: Result<T>? = null; with(kotlin.coroutines.Continuation<T>(kotlin.coroutines.EmptyCoroutineContext) { r = it }) { (b as (kotlin.coroutines.Continuation<T>) -> Any?).invoke(this).let { x -> if (r == null) r = Result.success(x as T) } }; return r!!.getOrThrow() }
suspend fun one(i: Int): Int = i + 0
