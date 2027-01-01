// WITH_STDLIB
import kotlin.reflect.KClass
fun <T : Any> name(c: KClass<T>): String = c.simpleName!!
fun <A, B> pair(a: A, b: B) = b
fun f(l: List<KClass<*>>) = pair(1, name(l[0])) + name(l.first()) + l.withIndex().map { (i, e) -> name(l[i]) + name(e) }
fun box(): String = f(listOf(String::class)).let { if (it == "StringString[StringString]") "OK" else it }
