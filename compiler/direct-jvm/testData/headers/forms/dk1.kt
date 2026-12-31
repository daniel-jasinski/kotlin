package forms.dk1
interface Sym; interface FSym : Sym { val ps: List<Int> }; interface VSym : Sym { val t: Any }
interface Sig<out S : Sym>; interface FSig<out S : FSym> : Sig<S>; interface VSig<out S : VSym> : Sig<S>
sealed interface Call<S : Sym, C : Sig<S>> { val m: S }
interface FCall<S : FSym> : Call<S, FSig<S>>
interface VCall : Call<VSym, VSig<VSym>>
fun f(c: Call<*, *>) = when (c) { is FCall -> c.m.ps; is VCall -> listOf(c.m.t.hashCode()) }
