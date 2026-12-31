package forms.nj1
class C { private fun p() = 1; private inline fun a() = p(); internal inline fun c() = a() }
fun q() = C().c()
