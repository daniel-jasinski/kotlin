// K2: platform declaration clash: The following declarations have the same JVM signature (<init>(I)V):
open class A(val i: Int) { @Deprecated("b", level = DeprecationLevel.HIDDEN) constructor(j: Int, k: String = "q") : this(1); @Deprecated("e", level = DeprecationLevel.ERROR) constructor(j: Long) : this(2); @Deprecated("b", level = DeprecationLevel.HIDDEN) protected constructor(z: Char): this(1) ; @Deprecated("b", level = DeprecationLevel.HIDDEN) constructor(z: UInt): this(1) }
sealed class B { @Deprecated("b", level = DeprecationLevel.HIDDEN) constructor(z: Char) ; constructor() }
fun main() { for (c in listOf(A::class.java, B::class.java)) println(c.declaredConstructors.map { it.toString() + it.isSynthetic + it.annotations.toList().size }.sorted()) }
fun <T> run1(b: suspend () -> T): T { var r: Result<T>? = null; with(kotlin.coroutines.Continuation<T>(kotlin.coroutines.EmptyCoroutineContext) { r = it }) { (b as (kotlin.coroutines.Continuation<T>) -> Any?).invoke(this).let { x -> if (r == null) r = Result.success(x as T) } }; return r!!.getOrThrow() }
suspend fun one(i: Int): Int = i + 0
