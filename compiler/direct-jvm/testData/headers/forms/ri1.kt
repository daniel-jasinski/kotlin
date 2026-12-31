package forms.ri1
object J { inline fun <reified T : Any> String.asA(): T = T::class.simpleName as T; inline fun <reified T : Any> Int.asA(x: Int = 1): T = x as T }
interface N { operator fun get(s: String): String?; fun has(s: String): Boolean }
object P { inline fun <reified T : Any> String.asA(): T = T::class.simpleName as T }
inline fun <reified T : Any> M.asN(n: String): T? = if (has(n)) with(J) { this@asN[n]!!.asA() } else null
interface M : N
inline fun <reified T : Any> M.non(n: String): T = with(J) { this@non[n]!!.asA() }
fun a(m: M): String? = m.asN("a")
fun b(m: M): String = m.non("a")
