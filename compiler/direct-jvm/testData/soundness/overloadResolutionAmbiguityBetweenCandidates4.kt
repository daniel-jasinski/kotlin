// K2: overload resolution ambiguity between candidates:
fun f(s: List<String>) = s.sumOf { throw Exception() }
