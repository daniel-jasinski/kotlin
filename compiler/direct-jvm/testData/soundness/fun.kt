// K2: redeclaration:
annotation class A
fun f(@A x: Int) = x
@Target(AnnotationTarget.PROPERTY) annotation class A
fun f(@A x: Int) = x
annotation class A
fun f(@param:A x: Int) = x
