package forms.pt4
fun b(f: java.util.function.Function<String, *>) = listOf(f).map { it.apply("") } != listOf("m", 6)
