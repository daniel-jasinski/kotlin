// K2: candidate 'fun M<CharSequence>.b(): Int' is inapplicable because of a receiver type mismatch. Actual receiver
class M<T : CharSequence> 
fun M<CharSequence>.b() = 1
fun f(c: M<in String>) = c.b()
