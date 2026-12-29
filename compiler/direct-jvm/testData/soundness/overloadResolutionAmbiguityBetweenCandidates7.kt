// K2: overload resolution ambiguity between candidates:
fun f(l: List<String>) { val a = l.sumOf { if (it.isEmpty()) return@sumOf 0L; it.length }; a + 1 }
