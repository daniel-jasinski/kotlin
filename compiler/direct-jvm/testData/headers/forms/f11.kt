package forms.f11
class M<T : Any> 
fun M<Any>.b() = 1
fun f(c: M<in Any>) = c.b()
