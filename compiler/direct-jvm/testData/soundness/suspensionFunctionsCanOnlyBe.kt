// K2: suspension functions can only be called within coroutine body.
suspend inline fun f(a: Int, s: (Int) -> Int = { one(it) }): Int = s(a) + one(a)
fun main() { println(run1 { f(1) }) }
fun <T> run1(b: suspend () -> T): T { var r: Result<T>? = null; with(kotlin.coroutines.Continuation<T>(kotlin.coroutines.EmptyCoroutineContext) { r = it }) { (b as (kotlin.coroutines.Continuation<T>) -> Any?).invoke(this).let { x -> if (r == null) r = Result.success(x as T) } }; return r!!.getOrThrow() }
suspend fun one(i: Int): Int = i + 0
