package forms.f12
class M<T : CharSequence> 
fun M<CharSequence>.b() = 1
fun f(c: M<in CharSequence>) = c.b()
