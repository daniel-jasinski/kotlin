// K2: redeclaration:
enum class E { X }
annotation class A(val e: E)
val v = E.X
@A(v) fun f() {}
annotation class A
enum class E { @A X, Y }
@Target(AnnotationTarget.CLASS) annotation class A
enum class E { @A X, Y }
