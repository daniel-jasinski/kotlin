package forms.f7
fun b(c: Class<Any>) = 1
fun f(c: Class<Any>) = b(c.superclass)
fun g(c: Class<Any>) = c.superclass?.let { b(it) }
