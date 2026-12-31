// K2: null cannot be a value of a non-null type 'Int'.
fun a(b: Boolean) = if (b) mapOf("" to 1) else buildMap { put("a", null) }
