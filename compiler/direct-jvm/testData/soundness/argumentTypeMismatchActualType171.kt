// K2: argument type mismatch: actual type is 'KClass<B.X>', but 'KClass<out Annotation>' was expected.
@RequiresOptIn annotation class X
@X class Z
open class B { class X }
class A : B() { @OptIn(X::class) fun f() = println(Z()) }
