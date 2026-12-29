// K2: annotation argument must be a compile-time constant.
annotation class A(val x: Array<String>)
@A(arrayOf("a")) fun arrayOf(s: String) = arrayOf<String>()
