// K2: value class cannot have delegated properties.
@JvmInline value class A(val x: Int) { val y by lazy { 1 } }
