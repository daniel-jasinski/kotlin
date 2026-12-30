// OPTIONS: -Xconsistent-data-class-copy-visibility
// ACCEPTED: exposed
@ExposedCopyVisibility data class A private constructor(val x: Int) { companion object { val a = A(1) } }
fun f() = A.a.copy(x = 2)
// REFUSED: hidden
data class A private constructor(val x: Int) { companion object { val a = A(1) } }
fun f() = A.a.copy(x = 2)
