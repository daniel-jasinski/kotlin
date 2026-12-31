package forms.f6
fun MutableList<Any?>.b() = 1
fun f(c: MutableList<in Any?>) = c.b()
