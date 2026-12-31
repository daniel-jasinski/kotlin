package forms.rp7
class Q { operator fun invoke(x: Int) = "" }
fun a(x: Int) = Q()
class C { val a by lazy { a(1) }; val b = a(2) }
