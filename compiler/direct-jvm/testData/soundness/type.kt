// K2: cannot use 'T' as reified type parameter. Use a class instead.
annotation class A(val x: kotlin.reflect.KClass<*>)
class C<T> { @A(T::class) fun f() {} }
