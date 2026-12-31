package forms.dk2
sealed interface Call<S : Any, C : List<S>> { val m: S }
interface FCall<S : Any> : Call<S, List<S>> { val q: S }
fun f(c: Call<*, *>) = if (c is FCall) c.q else c.m
fun g(c: Call<*, *>?) = (c as? FCall)?.q
fun h(c: Call<out Number, *>) = if (c is FCall) c.q else c.m
fun i(c: Call<String, List<String>>) = if (c is FCall) c.q else c.m
