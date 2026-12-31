package forms.nm23
sealed class El; class E1<T> : El() 
data class P<T>(val t: T)
fun <T> f(x: List<P<P<T>>>, e: P<T>) = x.filterNot { it == e }
