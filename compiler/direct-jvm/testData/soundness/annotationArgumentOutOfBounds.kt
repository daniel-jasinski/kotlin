// K2: type argument is not within its bounds: type parameter 'T (of annotation class Bi<T : Number>)' must be subtype of 'Number', but actual: 'String'.
annotation class Bi<T : Number>(val n: Int = 3)
annotation class Co(val bi: Bi<*> = Bi<String>())
