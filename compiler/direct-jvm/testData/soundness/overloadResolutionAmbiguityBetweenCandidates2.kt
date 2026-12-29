// K2: overload resolution ambiguity between candidates:
fun f(s: String): String = s.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it }
