// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
annotation class Bi<T>(val n: Int = 3)
annotation class Co(val bi: Bi<*> = Bi())
