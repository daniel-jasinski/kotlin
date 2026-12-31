// K2: argument type mismatch: actual type is 'KClass<B.X>', but 'KClass<out Annotation>' was expected.
@RequiresOptIn annotation class X
@X class Z
class B { class X; @OptIn(X::class) class A { val z = Z().hashCode() } }
