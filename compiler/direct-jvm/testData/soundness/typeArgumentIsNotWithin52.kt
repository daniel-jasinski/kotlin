// K2: type argument is not within its bounds: type parameter 'M (of class X<M : BaseStream<Int, M>>)' must be subty
class X<M : java.util.stream.BaseStream<Int, M>>
fun f(s: X<java.util.stream.Stream<String>>) = 1
