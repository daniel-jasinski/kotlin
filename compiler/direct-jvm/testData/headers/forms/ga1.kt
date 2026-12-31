package forms.ga1
typealias R<T> = Pair<T, String>
val a = R::class
fun f(x: String) = x == R::class.qualifiedName
