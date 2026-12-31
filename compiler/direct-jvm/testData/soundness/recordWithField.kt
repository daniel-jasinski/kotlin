// K2: non-constructor properties with backing field in '@JvmRecord' class are prohibited.
@JvmRecord data class A(val a: Int) { val b = 1 }
