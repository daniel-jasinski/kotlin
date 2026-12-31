// K2: argument type mismatch: actual type is 'KClass<<anonymous>.X>', but 'KClass<out Annotation>' was expected.
@RequiresOptIn annotation class X
@X class Z
fun z() { val o = object { inner class X; @OptIn(X::class) fun q() { println(Z()) } }; println(o) }
