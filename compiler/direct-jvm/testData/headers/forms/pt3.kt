package forms.pt3
fun a(f: java.util.function.Function<String, *>) = f.apply("") != 1
fun b(f: java.util.function.Function<String, *>) = listOf(f).map { it.apply("") }
