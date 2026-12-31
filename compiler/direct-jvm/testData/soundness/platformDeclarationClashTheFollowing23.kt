// K2: platform declaration clash: The following declarations have the same JVM signature (f$default(LC;IILjava/lang
class C { companion object { @JvmStatic @JvmName("f\$default") fun g(c: C, x: Int, m: Int, a: Any?) {} } ; fun f(x: Int = 1) {} }
