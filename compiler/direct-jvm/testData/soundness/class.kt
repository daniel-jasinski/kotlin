// K2: redeclaration:
annotation class A(val b: kotlin.reflect.KClass<*>)
@A(String::class) fun f() {}
annotation class A(val b: kotlin.reflect.KClass<out Number>)
@A(String::class) fun f() {}
annotation class A(val b: kotlin.reflect.KClass<*>)
@A("a"::class) fun f() {}
