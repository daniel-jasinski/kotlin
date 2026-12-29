// K2: this class can only be used as an annotation.
annotation class K(val k: kotlin.reflect.KClass<*>)
@K(OptIn::class) class X
