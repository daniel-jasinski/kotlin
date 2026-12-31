// K2: argument type mismatch: actual type is 'KClass<X>', but 'KClass<out Annotation>' was expected.
@RequiresOptIn annotation class X
@X class Z
fun z() { class X { }; run { @OptIn(X::class) println(Z()) } }
