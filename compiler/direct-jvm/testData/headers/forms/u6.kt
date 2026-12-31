package forms.u6
inline fun <reified T> f() = when (T::class.java) { String::class.java -> 1; else -> 2 }
fun g(c: Class<*>) = c == String::class.java || Int::class.java.isAssignableFrom(c)
val x: Class<out Any> = String::class.java
val y: Class<in String> = String::class.java
val z: Any = String::class.java
