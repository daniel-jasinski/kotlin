// K2: redeclaration:
annotation class A
fun f() { @A 1 + 1 }
@Target(AnnotationTarget.EXPRESSION) @Retention(AnnotationRetention.SOURCE) annotation class A
fun f(): Int { return @A 1 }
@Target(AnnotationTarget.EXPRESSION) annotation class A
