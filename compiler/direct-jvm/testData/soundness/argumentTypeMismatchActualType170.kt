// K2: argument type mismatch: actual type is 'KClass<A.X>', but 'KClass<out Annotation>' was expected.
@RequiresOptIn annotation class X
@X class Z
class A { class X; @OptIn(X::class) fun f() = println(Z()) }
