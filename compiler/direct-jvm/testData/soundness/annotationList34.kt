@Target(AnnotationTarget.TYPE) annotation class A
fun f(x: @[A] (y: Int) -> Int, z: @[A]
(Int) -> Int) = x(1) + z(2)
