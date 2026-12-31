package forms.jsonA
import kotlin.reflect.KClass
interface J<N> { fun String.asJ(): N; fun String?.asV(): N; fun <T : Iterable<Pair<String, N>>> T.asJ(): N }
abstract class A<N : Any> : J<N> { abstract fun asJ(i: Any): N
  @JvmName("anyAsJ") fun Any.asJ(): N = asJ(this) }
