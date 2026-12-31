package forms.pt5
fun b(vararg f: java.util.function.Function<String, *>) = f.map { it.apply("") } != listOf("m", 6)
