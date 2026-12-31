package forms.f14
fun b(c: Class<Any>) = 1
fun f(c: Class<Any>): Class<*>? { var k: Class<in Any>? = c; while (k != null) { b(k); k = k.superclass }; return k }
