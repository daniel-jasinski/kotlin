package forms.nm21
import kotlin.reflect.typeOf
import kotlin.reflect.javaType
fun ct(t: java.lang.reflect.Type) = 1
inline fun <reified C : Any> r(): Any = typeOf<C>()
fun q() = r<List<String?>>()
fun q2() = typeOf<Map<String, *>>()
