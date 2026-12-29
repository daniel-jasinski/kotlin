// K2: annotation argument must be class literal (T::class).
annotation class A(val b: kotlin.reflect.KClass<*>)
@A("a"::class) fun f() {}
