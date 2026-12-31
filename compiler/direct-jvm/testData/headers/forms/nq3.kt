package forms.nq3
fun <M : java.util.stream.BaseStream<*, M>> M.a(): M = this.parallel()
fun f(s: java.util.stream.Stream<String>) = s.a().map { it.length }
