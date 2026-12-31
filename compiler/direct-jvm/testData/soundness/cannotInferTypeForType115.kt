// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
class F(val message: String)
fun h(f: F) = java.util.function.ToIntFunction(F::message)
