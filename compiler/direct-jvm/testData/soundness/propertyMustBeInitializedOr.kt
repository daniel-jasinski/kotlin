// K2: property must be initialized or be abstract.
class A(expand: () -> Int) { val e: Boolean; val t: Int by lazy { expand().also { e = true } } }
