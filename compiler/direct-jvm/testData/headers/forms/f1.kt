package forms.f1
fun Class<Any>.a() = 1
fun f(c: Class<in Any>) = c.a()
