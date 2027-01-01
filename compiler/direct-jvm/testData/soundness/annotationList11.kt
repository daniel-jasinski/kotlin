@Target(AnnotationTarget.FUNCTION) annotation class A
fun f(x: @[A] Int) = x
