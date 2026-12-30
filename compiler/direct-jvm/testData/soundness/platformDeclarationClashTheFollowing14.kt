// K2: platform declaration clash: The following declarations have the same JVM signature (<init>(II)V):
class A(val i: Int) { @Deprecated("b", level = DeprecationLevel.HIDDEN) constructor(j: Int, k: Int) : this(j); constructor(j: Int, k: Int) : this(j) }
fun <T> run1(b: suspend () -> T): T { var r: Result<T>? = null; with(kotlin.coroutines.Continuation<T>(kotlin.coroutines.EmptyCoroutineContext) { r = it }) { (b as (kotlin.coroutines.Continuation<T>) -> Any?).invoke(this).let { x -> if (r == null) r = Result.success(x as T) } }; return r!!.getOrThrow() }
suspend fun one(i: Int): Int = i + 0
