package forms.pd15
class Q<A, B : CharSequence>
typealias R<T> = Q<List<T>, String>
val a = R::class
fun f() = a.simpleName
