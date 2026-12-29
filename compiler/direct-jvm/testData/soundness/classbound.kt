// K2: argument type mismatch: actual type is 'KClass<String>', but 'KClass<out Number>' was expected.
annotation class A(val b: kotlin.reflect.KClass<out Number>)
@A(String::class) fun f() {}
