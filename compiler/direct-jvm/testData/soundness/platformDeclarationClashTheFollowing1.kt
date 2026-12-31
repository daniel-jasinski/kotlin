// K2: platform declaration clash: The following declarations have the same JVM signature (asA(Ljava/lang/String;Lko
import kotlin.reflect.KClass
abstract class M { fun <T : Any> String.asA(t: KClass<T>): T = asA(this, t); abstract fun <T : Any> asA(i: String, t: KClass<T>): T
 inline fun <reified T : Any> asA(i: String): T = asA(i, T::class) }
abstract class A<N : Any> : M() { abstract fun <T : Any> asA(j: N, t: KClass<T>): T
  @JvmName("nodeAsA") fun <T : Any> N.asA(t: KClass<T>): T = asA(this, t) }
