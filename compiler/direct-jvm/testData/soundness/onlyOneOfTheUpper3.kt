// K2: only one of the upper bounds can be a class.
fun <P> f(p: P) where P : Number, P : Any {}
