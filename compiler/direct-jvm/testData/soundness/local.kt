// K2: redeclaration:
annotation class A(val x: Int)
fun f(): Int { @A(2) val x = 1; return x }
@Target(AnnotationTarget.FUNCTION) annotation class A
fun f(): Int { @A val x = 1; return x }
annotation class A
fun f(): Any { @A class L; return L() }
