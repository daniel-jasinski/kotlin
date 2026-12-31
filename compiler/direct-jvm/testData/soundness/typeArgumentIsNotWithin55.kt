// K2: type argument is not within its bounds: type parameter 'S (of interface BaseStream<T : Any!, S : BaseStream<T
fun <M : java.util.stream.BaseStream<Int, java.util.stream.Stream<String>>> f(s: M) = 1
