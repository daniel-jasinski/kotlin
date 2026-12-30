// K2: no value passed for parameter 'i'.
enum class N(val i: Int) { Q(1), R(); @Deprecated("b", level = DeprecationLevel.HIDDEN) constructor() : this(3) }
fun <T> run1(b: suspend () -> T): T { var r: Result<T>? = null; with(kotlin.coroutines.Continuation<T>(kotlin.coroutines.EmptyCoroutineContext) { r = it }) { (b as (kotlin.coroutines.Continuation<T>) -> Any?).invoke(this).let { x -> if (r == null) r = Result.success(x as T) } }; return r!!.getOrThrow() }
suspend fun one(i: Int): Int = i + 0
