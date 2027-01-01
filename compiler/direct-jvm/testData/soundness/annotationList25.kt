annotation class A
@Retention(AnnotationRetention.SOURCE) @Target(AnnotationTarget.EXPRESSION) annotation class E
fun f(): Int { @[E] return 1 }
fun g(x: Int) = @[E] x + 1
fun h(x: Int) = @[E] { x }
fun i(x: Any) = (@[E] x) is String
