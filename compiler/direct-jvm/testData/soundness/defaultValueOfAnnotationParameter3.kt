// K2: default value of annotation parameter must be a compile-time constant.
annotation class A(val Any: Array<String>, val k: kotlin.reflect.KClass<*> = Any::class)
