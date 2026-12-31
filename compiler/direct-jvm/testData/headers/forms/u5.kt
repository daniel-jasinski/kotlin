package forms.u5
import kotlin.reflect.KClass
fun f(k: KClass<*>, l: KClass<out Number>) = java.util.Objects.equals(k.java, l.java)
fun g(k: KClass<out Number>) = listOf(k.java)
fun h(l: List<KClass<*>>) = l.map { it.java }
fun <T : Any> i(k: KClass<T>) = java.lang.reflect.Array.newInstance(k.java, 1)
fun <T : Any> j(k: KClass<T>): T = k.java.cast(null)
