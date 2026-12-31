// K2: type argument is not within its bounds: type parameter 'S (of interface BaseStream<T : Any!, S : BaseStream<T
fun f(s: java.util.stream.BaseStream<Int, java.util.stream.Stream<String>>) = 1
