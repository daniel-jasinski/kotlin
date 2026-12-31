package forms.aliasL
const val W = "no"
@Deprecated("a" + W, level = DeprecationLevel.WARNING) typealias A = List<String>
fun f(a: A) = a.size
